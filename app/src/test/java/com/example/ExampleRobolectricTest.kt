package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FuelType
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.location.GpxExporter
import com.example.location.TripAnalyticsCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

        suspend fun awaitTracking(expected: Boolean) {
            repeat(40) {
                if (app.telemetryHolder.state.value.isTracking == expected) return
                delay(50L)
            }
        }

        app.telemetryHolder.updateAutoConnection(true)
        awaitTracking(true)
        assertTrue("Expected trip recording to auto-start on Android Auto connect", app.telemetryHolder.state.value.isTracking)

        // Manual stop should not immediately re-trigger while still connected
        app.telemetryHolder.stopTripRecording(manual = true)
        awaitTracking(false)
        assertFalse("Expected manual stop to halt tracking", app.telemetryHolder.state.value.isTracking)
        app.telemetryHolder.updateAutoConnection(true)
        delay(150L)
        assertFalse("Expected manual stop to stay respected while connected", app.telemetryHolder.state.value.isTracking)

        // Disconnect and reconnect should auto-start again
        app.telemetryHolder.updateAutoConnection(false)
        app.telemetryHolder.updateAutoConnection(true)
        awaitTracking(true)
        assertTrue("Expected trip recording to auto-start again on reconnect", app.telemetryHolder.state.value.isTracking)

        // Disconnect should auto-stop an auto-started trip
        app.telemetryHolder.updateAutoConnection(false)
        awaitTracking(false)
        assertFalse("Expected auto-started trip to stop on disconnect", app.telemetryHolder.state.value.isTracking)
    }

    @Test
    fun `trip analytics calculates driving score idle time and elevation gain`() {
        val baseTime = 1_700_000_000_000L
        val points = listOf(
            TrackPointEntity(tripId = 1L, latitude = 39.920, longitude = 32.854, speedKmh = 0f, altitudeMeters = 850.0, timestampMillis = baseTime),
            TrackPointEntity(tripId = 1L, latitude = 39.920, longitude = 32.854, speedKmh = 1f, altitudeMeters = 850.0, timestampMillis = baseTime + 15_000L),
            TrackPointEntity(tripId = 1L, latitude = 39.921, longitude = 32.856, speedKmh = 60f, altitudeMeters = 855.0, timestampMillis = baseTime + 18_000L),
            TrackPointEntity(tripId = 1L, latitude = 39.923, longitude = 32.860, speedKmh = 105f, altitudeMeters = 865.0, timestampMillis = baseTime + 26_000L),
            TrackPointEntity(tripId = 1L, latitude = 39.924, longitude = 32.861, speedKmh = 20f, altitudeMeters = 865.0, timestampMillis = baseTime + 30_000L)
        )

        val result = TripAnalyticsCalculator.analyze(points, speedLimitKmh = 90)
        assertEquals(1, result.speedLimitExceedCount)
        assertTrue("Expected elevation gain >= 15m", result.elevationGainMeters >= 15.0)
        assertTrue("Expected idle seconds >= 15", result.idleSeconds >= 15L)
        assertTrue("Expected moving seconds > 0", result.movingSeconds > 0L)
        assertTrue("Expected driving score < 100", result.drivingScore < 100)
        assertTrue("Expected at least one stop spot", result.stopSpots.isNotEmpty())
    }

    @Test
    fun `gpx exporter creates valid gpx xml and cache file`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val trip = TripEntity(
            id = 42L,
            title = "Ankara - Çorum",
            startTimeMillis = 1_700_000_000_000L,
            distanceMeters = 5200.0,
            avgSpeedKmh = 72f,
            maxSpeedKmh = 98f,
            startAddress = "Çankaya, Ankara",
            endAddress = "Merkez, Çorum",
            drivingScore = 94
        )
        val points = listOf(
            TrackPointEntity(tripId = 42L, latitude = 39.920, longitude = 32.854, speedKmh = 65f, altitudeMeters = 850.0, timestampMillis = 1_700_000_000_000L),
            TrackPointEntity(tripId = 42L, latitude = 39.925, longitude = 32.860, speedKmh = 80f, altitudeMeters = 862.0, timestampMillis = 1_700_000_060_000L)
        )
        val file = GpxExporter.writeGpxFile(context, trip, points)
        assertTrue(file.exists())
        val xml = file.readText()
        assertTrue(xml.contains("<gpx version=\"1.1\""))
        assertTrue(xml.contains("<trkpt lat=\"39.92\" lon=\"32.854\">"))
    }

    @Test
    fun `radio tv favorites and parked car preferences persist`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<YolDostuApplication>()
        val firstRadio = app.radioRepository.builtInStations.first()
        app.radioRepository.toggleFavorite(firstRadio.id)
        val stations = app.radioRepository.stations.first()
        assertTrue(stations.first { it.id == firstRadio.id }.isFavorite)

        val firstTv = app.tvChannelRepository.builtInChannels.first()
        app.tvChannelRepository.toggleFavorite(firstTv.id)
        val channels = app.tvChannelRepository.channels.first()
        assertTrue(channels.first { it.id == firstTv.id }.isFavorite)

        app.userPreferencesRepository.updateVehicleProfile(FuelType.DIESEL, 6.0, 45.0)
        app.userPreferencesRepository.saveParkedCar(39.92, 32.85, "Çankaya, Ankara")
        val prefs = app.userPreferencesRepository.preferences.first()
        assertEquals(FuelType.DIESEL, prefs.vehicleProfile.fuelType)
        assertNotNull(prefs.parkedCar)
        assertEquals(270.0, prefs.vehicleProfile.estimateCost(100_000.0), 0.1)

        app.userPreferencesRepository.clearParkedCar()
        val cleared = app.userPreferencesRepository.preferences.first()
        assertNull(cleared.parkedCar)
    }
}
