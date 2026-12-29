package com.example.auto

import android.Manifest
import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.WindowManager
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.connection.CarConnection
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.Speed
import androidx.car.app.validation.HostValidator
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.example.YolDostuApplication
import com.example.ui.theme.YolDostuTheme
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class AutoDriveCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session {
        return AutoDriveSession(application as YolDostuApplication)
    }
}

class AutoDriveSession(
    private val app: YolDostuApplication
) : Session(), DefaultLifecycleObserver, SavedStateRegistryOwner {

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    val surfaceState = MutableStateFlow(AutoSurfaceState())
    val actionsState = MutableStateFlow<AutoSurfaceActions?>(null)
    val scrollEvents = MutableSharedFlow<Float>(extraBufferCapacity = 32)

    private var speedListener: OnCarDataAvailableListener<Speed>? = null
    private var fusedLocationClient: FusedLocationProviderClient? = null
    private var sessionLocationCallback: LocationCallback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var composeViewRef: ComposeView? = null
    private var connectionObserverRegistered: Boolean = false
    private var sessionWakeLock: PowerManager.WakeLock? = null
    private var lastScrollUptimeMs: Long = 0L

    private val mainHandler = Handler(Looper.getMainLooper())

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            val block = {
                attachSurfacePresentation(surfaceContainer)
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                block()
            } else {
                mainHandler.post(block)
            }
        }

        private fun attachSurfacePresentation(surfaceContainer: SurfaceContainer) {
            if (lifecycle.currentState == Lifecycle.State.DESTROYED) return
            val surface = surfaceContainer.surface ?: return
            if (!surface.isValid) return
            if (surfaceContainer.width <= 0 || surfaceContainer.height <= 0) return

            releasePresentation()

            runCatching {
                val displayManager = carContext.getSystemService(DisplayManager::class.java) ?: return@runCatching
                val densityDpi = surfaceContainer.dpi.coerceAtLeast(160)
                val vd = runCatching {
                    displayManager.createVirtualDisplay(
                        "YolDostuAutoDisplay",
                        surfaceContainer.width,
                        surfaceContainer.height,
                        densityDpi,
                        surface,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
                    )
                }.getOrNull() ?: displayManager.createVirtualDisplay(
                    "YolDostuAutoDisplay",
                    surfaceContainer.width,
                    surfaceContainer.height,
                    densityDpi,
                    surface,
                    0
                )
                val display = vd?.display ?: error("VirtualDisplay creation returned null display")
                virtualDisplay = vd

                surfaceState.update {
                    it.copy(
                        surfaceWidth = surfaceContainer.width,
                        surfaceHeight = surfaceContainer.height,
                        surfaceFailed = false
                    )
                }

                // Use the Presentation's own themed display context so window tokens, themes,
                // ripples, and inflated child views resolve safely on Android 12-16 / One UI.
                val pres = Presentation(carContext, display, R.style.Theme_MyApplication)
                runCatching {
                    pres.window?.setFlags(
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                    )
                }
                val composeView = ComposeView(pres.context).apply {
                    setViewTreeLifecycleOwner(this@AutoDriveSession)
                    setViewTreeSavedStateRegistryOwner(this@AutoDriveSession)
                    setContent {
                        val currentSurfaceState = surfaceState.collectAsStateWithLifecycle()
                        val currentActions = actionsState.collectAsStateWithLifecycle()
                        val prefs = app.userPreferencesRepository.preferences.collectAsStateWithLifecycle(
                            initialValue = com.example.data.local.UserPreferences()
                        )
                        YolDostuTheme(darkTheme = true, themePreset = prefs.value.themePreset) {
                            AutoSurfaceCockpit(
                                app = app,
                                surfaceState = currentSurfaceState.value,
                                actions = currentActions.value,
                                scrollEvents = scrollEvents
                            )
                        }
                    }
                }
                composeViewRef = composeView
                // Attach ViewTree owners on the Presentation DecorView so Compose WindowRecomposer
                // always resolves lifecycle & saved state reliably across reconnects on Android 12-16.
                pres.window?.decorView?.let { decor ->
                    decor.setViewTreeLifecycleOwner(this@AutoDriveSession)
                    decor.setViewTreeSavedStateRegistryOwner(this@AutoDriveSession)
                }
                pres.setContentView(composeView)
                if (lifecycle.currentState == Lifecycle.State.DESTROYED || !surface.isValid) {
                    runCatching { composeView.disposeComposition() }
                    runCatching { vd.release() }
                    virtualDisplay = null
                    composeViewRef = null
                    return@runCatching
                }
                pres.show()
                presentation = pres
                invalidateTopScreenSafe()
            }.onFailure { error ->
                Log.e(TAG, "Failed to create Android Auto surface presentation", error)
                releasePresentation()
                surfaceState.update { it.copy(surfaceFailed = true) }
                invalidateTopScreenSafe()
            }
        }

        override fun onVisibleAreaChanged(visibleArea: Rect) {
            surfaceState.update { it.copy(visibleArea = visibleArea) }
        }

        override fun onClick(x: Float, y: Float) {
            if (!x.isFinite() || !y.isFinite()) return
            // Suppress accidental taps triggered right as a scroll gesture ends on car head units.
            if (SystemClock.uptimeMillis() - lastScrollUptimeMs < 260L) return
            val dispatch = {
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    val view = composeViewRef
                    if (view != null && view.isAttachedToWindow) {
                        val downTime = SystemClock.uptimeMillis()
                        val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
                        val upEvent = MotionEvent.obtain(downTime, downTime + 35L, MotionEvent.ACTION_UP, x, y, 0)
                        try {
                            runCatching {
                                view.dispatchTouchEvent(downEvent)
                                view.dispatchTouchEvent(upEvent)
                            }.onFailure { err ->
                                Log.w(TAG, "Ignoring Android Auto click dispatch error", err)
                            }
                        } finally {
                            downEvent.recycle()
                            upEvent.recycle()
                        }
                    }
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                dispatch()
            } else {
                mainHandler.post(dispatch)
            }
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            if (!distanceX.isFinite() || !distanceY.isFinite()) return
            lastScrollUptimeMs = SystemClock.uptimeMillis()
            val state = surfaceState.value
            val isScrollableGridTab = state.activeTabId == AutoDashboardScreen.TAB_TV ||
                state.activeTabId == AutoDashboardScreen.TAB_RADIO ||
                state.activeTabId == AutoDashboardScreen.TAB_APPS
            val isBrowserActive = com.example.media.AutoWebMediaBridge.isBrowserSlotVisible ||
                (state.activeTabId == AutoDashboardScreen.TAB_SPEED && (
                    state.rightPanelOverride == AutoRightPanelContent.YOUTUBE ||
                        state.rightPanelOverride == AutoRightPanelContent.YT_MUSIC
                    ))
            if ((isScrollableGridTab || isBrowserActive) && !state.isMapFullscreen && !state.showMainMenu) {
                if (kotlin.math.abs(distanceY) >= 1f) {
                    scrollEvents.tryEmit(distanceY)
                }
                return
            }

            val dispatch = {
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    val view = composeViewRef
                    if (view != null && view.isAttachedToWindow) {
                        val startX = (state.surfaceWidth / 2f).coerceAtLeast(1f)
                        val startY = (state.surfaceHeight / 2f).coerceAtLeast(1f)
                        val dragX = if (kotlin.math.abs(distanceX) in 0.5f..28f) kotlin.math.sign(distanceX) * 32f else distanceX
                        val dragY = if (kotlin.math.abs(distanceY) in 0.5f..28f) kotlin.math.sign(distanceY) * 32f else distanceY
                        val downTime = SystemClock.uptimeMillis()
                        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, startX, startY, 0)
                        val move = MotionEvent.obtain(
                            downTime,
                            downTime + 16L,
                            MotionEvent.ACTION_MOVE,
                            startX - dragX,
                            startY - dragY,
                            0
                        )
                        val up = MotionEvent.obtain(
                            downTime,
                            downTime + 32L,
                            MotionEvent.ACTION_UP,
                            startX - dragX,
                            startY - dragY,
                            0
                        )
                        try {
                            runCatching {
                                view.dispatchTouchEvent(down)
                                view.dispatchTouchEvent(move)
                                view.dispatchTouchEvent(up)
                            }.onFailure { err ->
                                Log.w(TAG, "Ignoring Android Auto scroll dispatch error", err)
                            }
                        } finally {
                            down.recycle()
                            move.recycle()
                            up.recycle()
                        }
                    }
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                dispatch()
            } else {
                mainHandler.post(dispatch)
            }
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                releasePresentation()
            } else {
                mainHandler.post { releasePresentation() }
            }
        }
    }

    init {
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycle.addObserver(this)
    }

    override fun onCreateScreen(intent: Intent): Screen {
        runCatching {
            carContext.getCarService(AppManager::class.java).setSurfaceCallback(surfaceCallback)
        }.onFailure { error ->
            Log.e(TAG, "Failed to register Android Auto SurfaceCallback", error)
        }
        return AutoDashboardScreen(carContext, app, surfaceState, actionsState)
    }

    override fun onStart(owner: LifecycleOwner) {
        if (!connectionObserverRegistered && YolDostuApplication.hasCarConnectionProvider(carContext)) {
            connectionObserverRegistered = true
            runCatching {
                CarConnection(carContext).type.observe(this) { connectionType ->
                    app.telemetryHolder.updateAutoConnection(
                        connectionType == CarConnection.CONNECTION_TYPE_PROJECTION
                    )
                }
            }.onFailure { error ->
                connectionObserverRegistered = false
                Log.w(TAG, "Failed to observe CarConnection type", error)
            }
        }
        acquireSessionWakeLockSafe()
        if (!connectionObserverRegistered) {
            app.telemetryHolder.updateAutoConnection(true)
        }
        app.telemetryHolder.ensureAutoTripStarted()

        if (carContext.carAppApiLevel >= 3 &&
            ContextCompat.checkSelfPermission(
                carContext,
                "com.google.android.gms.permission.CAR_SPEED"
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            runCatching {
                val carInfo = carContext.getCarService(CarHardwareManager::class.java).carInfo
                val listener = OnCarDataAvailableListener<Speed> { speedData ->
                    val displaySpeedMps = speedData.displaySpeedMetersPerSecond
                    val rawSpeedMps = speedData.rawSpeedMetersPerSecond
                    val displayVal = displaySpeedMps.value
                    val rawVal = rawSpeedMps.value
                    val speedValue = when {
                        displaySpeedMps.status == CarValue.STATUS_SUCCESS && displayVal != null ->
                            displayVal * 3.6f
                        rawSpeedMps.status == CarValue.STATUS_SUCCESS && rawVal != null ->
                            rawVal * 3.6f
                        else -> null
                    }
                    app.telemetryHolder.updateCarHardwareSpeed(speedValue)
                }
                speedListener = listener
                carInfo.addSpeedListener(ContextCompat.getMainExecutor(carContext), listener)
            }.onFailure { error ->
                Log.w(TAG, "Failed to register CAR_SPEED hardware listener", error)
            }
        }
        startSessionLocationUpdates()
    }

    @SuppressLint("MissingPermission")
    private fun startSessionLocationUpdates() {
        if (sessionLocationCallback != null) return
        val hasFine = ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        runCatching {
            val client = fusedLocationClient ?: LocationServices.getFusedLocationProviderClient(carContext).also {
                fusedLocationClient = it
            }
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                .setMinUpdateIntervalMillis(500L)
                .setMaxUpdateDelayMillis(1000L)
                .setMinUpdateDistanceMeters(0f)
                .setWaitForAccurateLocation(false)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.locations.forEach { loc ->
                        app.telemetryHolder.onLocationUpdate(loc)
                    }
                }
            }
            sessionLocationCallback = callback
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        }.onFailure { error ->
            sessionLocationCallback = null
            Log.w(TAG, "Failed to start Android Auto session GPS updates", error)
        }
    }

    private fun stopSessionLocationUpdates() {
        val cb = sessionLocationCallback ?: return
        runCatching { fusedLocationClient?.removeLocationUpdates(cb) }
            .onFailure { error -> Log.w(TAG, "Failed to stop session GPS updates", error) }
        sessionLocationCallback = null
    }

    override fun onStop(owner: LifecycleOwner) {
        stopSessionLocationUpdates()
        speedListener?.let { listener ->
            runCatching {
                carContext.getCarService(CarHardwareManager::class.java)
                    .carInfo
                    .removeSpeedListener(listener)
            }.onFailure { error ->
                Log.w(TAG, "Failed to remove CAR_SPEED hardware listener", error)
            }
            speedListener = null
        }
        app.telemetryHolder.updateCarHardwareSpeed(null)
        if (!connectionObserverRegistered) {
            app.telemetryHolder.updateAutoConnection(false)
        }
        releaseSessionWakeLockSafe()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        mainHandler.removeCallbacksAndMessages(null)
        actionsState.value = null
        releasePresentation()
        releaseSessionWakeLockSafe()
        super.onDestroy(owner)
    }

    private fun acquireSessionWakeLockSafe() {
        runCatching {
            val pm = carContext.getSystemService(PowerManager::class.java) ?: return
            if (sessionWakeLock == null) {
                sessionWakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "YolDostu:AutoSessionWakeLock"
                ).apply { setReferenceCounted(false) }
            }
            if (sessionWakeLock?.isHeld == false) {
                sessionWakeLock?.acquire(MAX_SESSION_WAKE_LOCK_MS)
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to acquire session WakeLock", error)
        }
    }

    private fun releaseSessionWakeLockSafe() {
        runCatching {
            if (sessionWakeLock?.isHeld == true) {
                sessionWakeLock?.release()
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to release session WakeLock", error)
        }
    }

    private fun invalidateTopScreenSafe() {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) return
        runCatching {
            carContext.getCarService(ScreenManager::class.java).top.invalidate()
        }.onFailure { error ->
            Log.w(TAG, "Failed to invalidate top Car screen", error)
        }
    }

    private fun releasePresentation() {
        val composeView = composeViewRef
        composeViewRef = null
        runCatching { composeView?.disposeComposition() }
        runCatching { presentation?.dismiss() }
        presentation = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
    }

    companion object {
        private const val TAG = "AutoDriveSession"
        private const val MAX_SESSION_WAKE_LOCK_MS = 6L * 60L * 60L * 1000L
    }
}
