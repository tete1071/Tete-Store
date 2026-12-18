package com.example.auto.mirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.graphics.Point
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AutoAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Gesture-only service; no window scraping needed.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun dispatchNormalizedTap(normX: Float, normY: Float): Boolean {
        val (width, height) = currentScreenDimensions()
        val px = (normX.coerceIn(0f, 1f) * width).coerceIn(1f, (width - 1).toFloat())
        val py = (normY.coerceIn(0f, 1f) * height).coerceIn(1f, (height - 1).toFloat())
        val path = Path().apply { moveTo(px, py) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return runCatching { dispatchGesture(gesture, null, null) }.getOrDefault(false)
    }

    fun dispatchNormalizedSwipe(
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float,
        durationMs: Long = 220L
    ): Boolean {
        val (width, height) = currentScreenDimensions()
        val sx = (startNormX.coerceIn(0f, 1f) * width).coerceIn(1f, (width - 1).toFloat())
        val sy = (startNormY.coerceIn(0f, 1f) * height).coerceIn(1f, (height - 1).toFloat())
        val ex = (endNormX.coerceIn(0f, 1f) * width).coerceIn(1f, (width - 1).toFloat())
        val ey = (endNormY.coerceIn(0f, 1f) * height).coerceIn(1f, (height - 1).toFloat())
        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(60L, 800L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return runCatching { dispatchGesture(gesture, null, null) }.getOrDefault(false)
    }

    fun performGlobalBack(): Boolean = runCatching {
        performGlobalAction(GLOBAL_ACTION_BACK)
    }.getOrDefault(false)

    fun performGlobalHome(): Boolean = runCatching {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }.getOrDefault(false)

    fun performGlobalRecents(): Boolean = runCatching {
        performGlobalAction(GLOBAL_ACTION_RECENTS)
    }.getOrDefault(false)

    private fun currentScreenDimensions(): Pair<Int, Int> {
        return runCatching {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.currentWindowMetrics.bounds
                bounds.width().coerceAtLeast(320) to bounds.height().coerceAtLeast(320)
            } else {
                val pt = Point()
                @Suppress("DEPRECATION")
                wm.defaultDisplay.getRealSize(pt)
                pt.x.coerceAtLeast(320) to pt.y.coerceAtLeast(320)
            }
        }.getOrElse {
            val dm = resources.displayMetrics
            dm.widthPixels.coerceAtLeast(320) to dm.heightPixels.coerceAtLeast(320)
        }
    }

    companion object {
        @Volatile
        var instance: AutoAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isAccessibilityEnabled(context: Context): Boolean {
            if (instance != null && _isConnected.value) return true
            return runCatching {
                val enabled = Settings.Secure.getInt(
                    context.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
                )
                if (enabled != 1) return false
                val expected = ComponentName(context, AutoAccessibilityService::class.java).flattenToString()
                val enabledServices = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
            }.getOrDefault(false)
        }
    }
}
