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

    @Test
    fun `garage repository persists reminders fuel logs and route pins`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<YolDostuApplication>()
        val remId = app.garageRepository.addReminder(
            com.example.data.local.MaintenanceReminderEntity(
                title = "TÜVTÜRK Muayene",
                category = "Muayene",
                dueOdometerKm = 120_000
            )
        )
        assertTrue(remId > 0L)
        val reminders = app.garageRepository.reminders.first()
        assertTrue(reminders.any { it.id == remId && it.title == "TÜVTÜRK Muayene" })

        val fuelId = app.garageRepository.addFuelLog(
            com.example.data.local.FuelLogEntity(
                fuelType = "Benzin",
                litersOrKwh = 42.5,
                totalCost = 1950.0,
                odometerKm = 115_200,
                stationName = "Opet"
            )
        )
        assertTrue(fuelId > 0L)
        val logs = app.garageRepository.fuelLogs.first()
        assertTrue(logs.any { it.id == fuelId && it.stationName == "Opet" })

        val pinId = app.garageRepository.addRoutePin(
            com.example.data.local.RoutePinEntity(
                tripId = 77L,
                latitude = 39.921,
                longitude = 32.855,
                label = "Mola",
                category = "BREAK"
            )
        )
        assertTrue(pinId > 0L)
        val pins = app.garageRepository.observePinsForTrip(77L).first()
        assertEquals(1, pins.size)
        assertEquals("Mola", pins.first().label)
    }

    @Test
    fun `overpass poi parser extracts categories distances and fallback labels`() {
        val json = """
            {
              "elements": [
                {"id": 1, "lat": 39.925, "lon": 32.855, "tags": {"amenity": "fuel", "name": "Shell Çankaya"}},
                {"id": 2, "lat": 39.921, "lon": 32.854, "tags": {"amenity": "charging_station", "operator": "ZES"}},
                {"id": 3, "lat": 39.930, "lon": 32.860, "tags": {"amenity": "hospital"}}
              ]
            }
        """.trimIndent()
        val pois = com.example.data.poi.OverpassPoiRepository.parseOverpassJson(json, 39.920, 32.854)
        assertEquals(3, pois.size)
        assertEquals(com.example.data.poi.PoiCategory.CHARGING, pois[0].category)
        assertEquals("ZES", pois[0].name)
        assertEquals(com.example.data.poi.PoiCategory.FUEL, pois[1].category)
        assertEquals("Shell Çankaya", pois[1].name)
        assertEquals(com.example.data.poi.PoiCategory.HOSPITAL, pois[2].category)
        assertEquals("Sağlık Kurumu", pois[2].name)
    }

    @Test
    fun `user preferences persist theme eq places odometer and auto resume`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<YolDostuApplication>()
        val repo = app.userPreferencesRepository
        repo.setThemePreset(com.example.data.local.CockpitThemePreset.SPORT_RED)
        repo.setEqualizerPreset(com.example.data.local.EqualizerPreset.BASS_BOOST)
        repo.setMapFollowHeading(true)
        repo.setAutoResumeRadio(false)
        repo.setBreakReminderMinutes(90)
        repo.setOdometerKm(100_000.0)
        repo.incrementOdometerMeters(25_000.0)
        repo.saveHomePlace(41.0082, 28.9784, "Fatih, İstanbul")
        repo.saveWorkPlace(41.0800, 29.0100, "Levent, İstanbul")

        val prefs = repo.preferences.first()
        assertEquals(com.example.data.local.CockpitThemePreset.SPORT_RED, prefs.themePreset)
        assertEquals(com.example.data.local.EqualizerPreset.BASS_BOOST, prefs.equalizerPreset)
        assertTrue(prefs.mapFollowHeading)
        assertFalse(prefs.autoResumeRadio)
        assertEquals(90, prefs.breakReminderMinutes)
        assertEquals(100_025.0, prefs.odometerKm, 0.1)
        assertEquals("Fatih, İstanbul", prefs.homePlace?.address)
        assertEquals("Levent, İstanbul", prefs.workPlace?.address)
    }

    @Test
    fun `road slope percentage calculates climb grade accurately`() {
        val climb = com.example.location.TelemetryStateHolder.computeSlopePercent(
            altDeltaMeters = 8.0,
            segmentDistanceMeters = 100.0
        )
        assertNotNull(climb)
        assertEquals(8.0f, climb!!, 0.01f)
        assertNull(
            com.example.location.TelemetryStateHolder.computeSlopePercent(
                altDeltaMeters = 2.0,
                segmentDistanceMeters = 5.0
            )
        )
    }

    @Test
    fun `m3u parser classifies tv and radio entries and extracts metadata`() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="trt1" tvg-name="TRT 1 HD" group-title="Ulusal",TRT 1
            https://tv-trt1.medya.trt.com.tr/master.m3u8
            #EXTINF:-1 group-title="Haber, Ekonomi",Bloomberght
            https://example.com/bloomberg.m3u8
            #EXTINF:-1 radio="true" tvg-country="Türkiye" group-title="Pop",Radyo Test
            https://stream.example.com/radyo.aac
            #EXTGRP:Rock FM
            #EXTINF:-1,Slow Rock 99 FM
            https://icecast.example.com/rock.mp3
            # invalid line should be ignored
            not_a_url
        """.trimIndent()

        val parsed = com.example.media.M3uParser.parseM3uContent(sampleM3u)
        assertEquals(4, parsed.size)

        assertEquals("TRT 1", parsed[0].name)
        assertEquals("Ulusal", parsed[0].group)
        assertFalse(parsed[0].isLikelyRadio)

        assertEquals("Bloomberght", parsed[1].name)
        assertEquals("Haber, Ekonomi", parsed[1].group)
        assertFalse(parsed[1].isLikelyRadio)

        assertEquals("Radyo Test", parsed[2].name)
        assertEquals("Türkiye", parsed[2].country)
        assertTrue(parsed[2].isLikelyRadio)

        assertEquals("Slow Rock 99 FM", parsed[3].name)
        assertEquals("Rock FM", parsed[3].group)
        assertTrue(parsed[3].isLikelyRadio)
    }

    @Test
    fun `tv and radio batch m3u import deduplicates and persists cleanly`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<YolDostuApplication>()
        val tvEntries = listOf(
            com.example.media.M3uEntry("Özel TV 1", "Spor", "https://example.com/tv1.m3u8", false),
            com.example.media.M3uEntry("TRT 1 Tekrar", "Genel", "https://tv-trt1.medya.trt.com.tr/master.m3u8", false),
            com.example.media.M3uEntry("Özel TV 2", "Belgesel", "https://example.com/tv2.m3u8", false)
        )
        val tvBatch = app.tvChannelRepository.addCustomChannelsBatch(tvEntries)
        assertEquals(2, tvBatch.addedCount)
        assertEquals(1, tvBatch.skippedDuplicates)
        val channelsAfter = app.tvChannelRepository.channels.first()
        assertTrue(channelsAfter.any { it.name == "Özel TV 1" && it.isCustom })

        val radioEntries = listOf(
            com.example.media.M3uEntry("Özel FM 1", "Pop", "https://example.com/fm1.mp3", true, "Türkiye"),
            com.example.media.M3uEntry("Özel FM 1 Tekrar", "Pop", "https://example.com/fm1.mp3", true, "Türkiye")
        )
        val radioBatch = app.radioRepository.addCustomStationsBatch(radioEntries)
        assertEquals(1, radioBatch.addedCount)
        assertEquals(1, radioBatch.skippedDuplicates)

        app.tvChannelRepository.clearCustomChannels()
        app.radioRepository.clearCustomStations()
        assertFalse(app.tvChannelRepository.channels.first().any { it.isCustom })
        assertFalse(app.radioRepository.stations.first().any { it.isCustom })
    }
}
