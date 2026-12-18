package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `android auto connection starts and stops trip recording automatically`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<YolDostuApplication>()
        shadowOf(app as Application).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)

        app.telemetryHolder.updateAutoConnection(true)
        delay(250L)
        assertTrue("Expected trip recording to auto-start on Android Auto connect", app.telemetryHolder.state.value.isTracking)

        // Manual stop should not immediately re-trigger while still connected
        app.telemetryHolder.stopTripRecording(manual = true)
        assertFalse("Expected manual stop to halt tracking", app.telemetryHolder.state.value.isTracking)
        app.telemetryHolder.updateAutoConnection(true)
        delay(100L)
        assertFalse("Expected manual stop to stay respected while connected", app.telemetryHolder.state.value.isTracking)

        // Disconnect and reconnect should auto-start again
        app.telemetryHolder.updateAutoConnection(false)
        app.telemetryHolder.updateAutoConnection(true)
        delay(250L)
        assertTrue("Expected trip recording to auto-start again on reconnect", app.telemetryHolder.state.value.isTracking)

        // Disconnect should auto-stop an auto-started trip
        app.telemetryHolder.updateAutoConnection(false)
        assertFalse("Expected auto-started trip to stop on disconnect", app.telemetryHolder.state.value.isTracking)
    }
}
