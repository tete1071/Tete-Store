package com.example.auto.mirror

import android.app.Activity
import android.app.KeyguardManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.YolDostuApplication

class ScreenMirrorService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenReceiverRegistered: Boolean = false
    @Volatile
    private var isScreenLocked: Boolean = false
    private var lastFramePushMs: Long = 0L
    private var lastCaptureW: Int = 0
    private var lastCaptureH: Int = 0

    // Double-buffered bitmap pool eliminates per-frame allocations & GC churn while keeping Compose reads safe
    private val fullBitmapPool = arrayOfNulls<Bitmap>(2)
    private val croppedBitmapPool = arrayOfNulls<Bitmap>(2)
    private var poolIndex = 0
    private val srcRect = Rect()
    private val dstRect = Rect()

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenLocked = true
                    holder()?.setScreenLocked(true)
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    val locked = isDeviceLocked()
                    isScreenLocked = locked
                    holder()?.setScreenLocked(locked)
                    lastFramePushMs = 0L
                }
            }
        }
    }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopMirroringInternal()
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        registerScreenReceiverIfNeeded()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val projection = mediaProjection ?: return
        val handler = captureHandler ?: return
        val (capW, capH, dpi) = computeCaptureGeometry()
        if (capW != lastCaptureW || capH != lastCaptureH) {
            handler.post {
                runCatching {
                    reconfigureCaptureSurfaceLocked(projection, capW, capH, dpi, handler)
                }.onFailure { err ->
                    Log.w(TAG, "Failed to reconfigure ScreenMirrorService after rotation", err)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMirroringInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                val fgError = startForegroundSafe()
                if (fgError != null) {
                    holder()?.setMirrorError(fgError)
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    holder()?.setMirrorError("Ekran yakalama izni alınamadı.")
                    stopSelf()
                    return START_NOT_STICKY
                }

                acquireWakeLockSafe()
                isScreenLocked = isDeviceLocked()
                holder()?.setScreenLocked(isScreenLocked)
                startProjection(resultCode, resultData)
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep active mirroring alive while user is connected to Android Auto.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        unregisterScreenReceiverIfNeeded()
        stopMirroringInternal()
        super.onDestroy()
    }

    private fun startForegroundSafe(): String? {
        return try {
            val notif = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
            null
        } catch (err: Throwable) {
            Log.e(TAG, "ScreenMirrorService startForeground failed", err)
            "Ekran yansıtma servisi başlatılamadı (${err.javaClass.simpleName})."
        }
    }

    private fun computeCaptureGeometry(): Triple<Int, Int, Int> {
        val dm = resources.displayMetrics
        val srcW = dm.widthPixels.coerceAtLeast(360)
        val srcH = dm.heightPixels.coerceAtLeast(640)
        val scale = (MAX_CAPTURE_DIMENSION.toFloat() / maxOf(srcW, srcH)).coerceAtMost(1f)
        val capW = (srcW * scale).toInt().coerceAtLeast(240)
        val capH = (srcH * scale).toInt().coerceAtLeast(240)
        return Triple(capW, capH, dm.densityDpi.coerceAtLeast(160))
    }

    private fun acquireReusableBitmap(pool: Array<Bitmap?>, slot: Int, width: Int, height: Int): Bitmap {
        val existing = pool[slot]
        if (existing != null && !existing.isRecycled && existing.width == width && existing.height == height) {
            return existing
        }
        val created = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        pool[slot] = created
        return created
    }

    private fun reconfigureCaptureSurfaceLocked(
        projection: MediaProjection,
        capW: Int,
        capH: Int,
        densityDpi: Int,
        handler: Handler
    ) {
        val oldReader = imageReader
        val oldVd = virtualDisplay
        val appHolder = holder()
        val reader = ImageReader.newInstance(capW, capH, PixelFormat.RGBA_8888, 2)
        reader.setOnImageAvailableListener({ ir ->
            val image = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                if (isScreenLocked) return@setOnImageAvailableListener
                val now = System.currentTimeMillis()
                if (now - lastFramePushMs < MIN_FRAME_INTERVAL_MS) {
                    return@setOnImageAvailableListener
                }
                lastFramePushMs = now
                val plane = image.planes.firstOrNull() ?: return@setOnImageAvailableListener
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                if (pixelStride <= 0) return@setOnImageAvailableListener
                val rowPadding = rowStride - pixelStride * capW
                val paddedWidth = capW + (rowPadding / pixelStride)
                val slot = poolIndex
                poolIndex = (poolIndex + 1) % 2
                val fullBitmap = acquireReusableBitmap(fullBitmapPool, slot, paddedWidth, capH)
                buffer.rewind()
                fullBitmap.copyPixelsFromBuffer(buffer)
                val outputBitmap = if (paddedWidth != capW) {
                    val cropped = acquireReusableBitmap(croppedBitmapPool, slot, capW, capH)
                    srcRect.set(0, 0, capW, capH)
                    dstRect.set(0, 0, capW, capH)
                    Canvas(cropped).drawBitmap(fullBitmap, srcRect, dstRect, null)
                    cropped
                } else {
                    fullBitmap
                }
                appHolder?.updateFrame(outputBitmap.asImageBitmap(), capW, capH)
            } catch (err: Throwable) {
                Log.w(TAG, "Mirror frame dropped", err)
            } finally {
                runCatching { image.close() }
            }
        }, handler)

        val vd = if (oldVd != null) {
            oldVd.resize(capW, capH, densityDpi)
            oldVd.surface = reader.surface
            oldVd
        } else {
            projection.createVirtualDisplay(
                "YolDostuMirrorVirtualDisplay",
                capW,
                capH,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            )
        }
        imageReader = reader
        virtualDisplay = vd
        lastCaptureW = capW
        lastCaptureH = capH
        if (oldReader != null && oldReader !== reader) {
            runCatching { oldReader.setOnImageAvailableListener(null, null) }
            runCatching { oldReader.close() }
        }
        appHolder?.setMirroringStarted(capW, capH)
    }

    private fun startProjection(resultCode: Int, resultData: Intent) {
        stopProjectionResourcesOnly()
        val appHolder = holder()
        val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        val projection = runCatching {
            projectionManager?.getMediaProjection(resultCode, resultData)
        }.onFailure { err ->
            Log.e(TAG, "getMediaProjection failed", err)
        }.getOrNull()

        if (projection == null) {
            appHolder?.setMirrorError("MediaProjection başlatılamadı.")
            stopMirroringInternal()
            stopSelf()
            return
        }

        val (capW, capH, densityDpi) = computeCaptureGeometry()
        val thread = HandlerThread("YolDostuMirrorThread").apply { start() }
        val handler = Handler(thread.looper)
        captureThread = thread
        captureHandler = handler

        runCatching {
            projection.registerCallback(projectionCallback, handler)
            mediaProjection = projection
            reconfigureCaptureSurfaceLocked(projection, capW, capH, densityDpi, handler)
            if (isScreenLocked) {
                appHolder?.setScreenLocked(true)
            }
        }.onFailure { err ->
            Log.e(TAG, "startProjection failed", err)
            appHolder?.setMirrorError(err.localizedMessage ?: "Ekran yansıtma başlatılamadı.")
            stopMirroringInternal()
            stopSelf()
        }
    }

    private fun stopMirroringInternal() {
        stopProjectionResourcesOnly()
        releaseWakeLockSafe()
        holder()?.setMirroringStopped()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    }

    private fun stopProjectionResourcesOnly() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.setOnImageAvailableListener(null, null) }
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaProjection?.unregisterCallback(projectionCallback) }
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        runCatching { captureThread?.quitSafely() }
        captureThread = null
        captureHandler = null
        lastCaptureW = 0
        lastCaptureH = 0
        // Drop references so GC reclaims buffers cleanly after Compose clears latestFrame
        for (i in fullBitmapPool.indices) fullBitmapPool[i] = null
        for (i in croppedBitmapPool.indices) croppedBitmapPool[i] = null
    }

    private fun acquireWakeLockSafe() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "YolDostu:ScreenMirrorWakeLock"
                ).apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(MAX_WAKE_LOCK_MS)
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed to acquire mirror WakeLock", err)
        }
    }

    private fun releaseWakeLockSafe() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed to release mirror WakeLock", err)
        }
    }

    private fun registerScreenReceiverIfNeeded() {
        if (screenReceiverRegistered) return
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(
                this,
                screenStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenReceiverRegistered = true
        }
    }

    private fun unregisterScreenReceiverIfNeeded() {
        if (!screenReceiverRegistered) return
        runCatching { unregisterReceiver(screenStateReceiver) }
        screenReceiverRegistered = false
    }

    private fun isDeviceLocked(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return (pm?.isInteractive == false) || (km?.isKeyguardLocked == true)
    }

    private fun holder(): ScreenMirrorStateHolder? {
        return (application as? YolDostuApplication)?.screenMirrorHolder
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ScreenMirrorService::class.java).apply {
            action = ACTION_STOP
        }
        val pendingStop = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, YolDostuApplication.CHANNEL_SCREEN_MIRROR)
            .setContentTitle(getString(R.string.notif_mirror_title))
            .setContentText(getString(R.string.notif_mirror_text))
            .setSmallIcon(R.drawable.ic_car_speed)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingOpen)
            .addAction(R.drawable.ic_car_stop, "Durdur", pendingStop)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.auto.mirror.START"
        const val ACTION_STOP = "com.example.auto.mirror.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val TAG = "ScreenMirrorService"
        private const val NOTIFICATION_ID = 2002
        private const val MAX_CAPTURE_DIMENSION = 900
        private const val MIN_FRAME_INTERVAL_MS = 66L
        private const val MAX_WAKE_LOCK_MS = 2L * 60L * 60L * 1000L

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenMirrorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenMirrorService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
