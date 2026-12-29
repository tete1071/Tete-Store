package com.example

import android.content.Context
import android.content.res.XmlResourceParser
import androidx.test.core.app.ApplicationProvider
import com.example.data.navigation.InAppNavigationManager
import com.example.data.navigation.NavigationRepository
import com.example.data.poi.OverpassPoiRepository
import com.example.location.TelemetryStateHolder
import com.example.media.ActiveMediaTarget
import com.example.media.AutoWebMediaBridge
import com.example.media.AutoWebMediaJs
import com.example.media.WebMediaAction
import com.example.update.AppUpdateChecker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StabilityFixesTest {

    private val owner = Any()

    @Before
    fun setUp() {
        AutoWebMediaBridge.resetSession()
    }

    @After
    fun tearDown() {
        AutoWebMediaBridge.clearHandlers(owner)
        AutoWebMediaBridge.resetSession()
    }

    @Test
    fun automotiveDescriptorDeclaresTemplateAndMedia() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val declared = mutableSetOf<String>()
        val parser = context.resources.getXml(R.xml.automotive_app_desc)
        var eventType = parser.eventType
        while (eventType != XmlResourceParser.END_DOCUMENT) {
            if (eventType == XmlResourceParser.START_TAG && parser.name == "uses") {
                val name = parser.getAttributeValue(null, "name")
                if (!name.isNullOrBlank()) declared.add(name)
            }
            eventType = parser.next()
        }
        assertTrue("automotive_app_desc.xml must declare template", declared.contains("template"))
        assertTrue("automotive_app_desc.xml must declare media", declared.contains("media"))
    }

    @Test
    fun webMediaExecutePlayDoesNotForcePlayingBeforeJsConfirms() {
        val received = mutableListOf<WebMediaAction>()
        AutoWebMediaBridge.registerHandlers(
            ownerToken = owner,
            onAction = { received.add(it) },
            onPauseOnly = {}
        )
        AutoWebMediaBridge.updateWebStatus(
            isMusic = true,
            isPlaying = false,
            title = "Paused Track",
            url = "https://music.youtube.com/watch?v=abc"
        )
        assertTrue(AutoWebMediaBridge.executeAction(WebMediaAction.PLAY))
        assertEquals(ActiveMediaTarget.WEB_BROWSER, AutoWebMediaBridge.state.value.target)
        assertFalse(
            "PLAY should wait for JS poll confirmation instead of optimistically setting isPlaying=true",
            AutoWebMediaBridge.state.value.isPlaying
        )
        assertEquals(listOf(WebMediaAction.PLAY), received)

        // Confirm JS poll updates isPlaying accurately
        AutoWebMediaBridge.updateWebStatus(
            isMusic = true,
            isPlaying = true,
            title = "Paused Track",
            url = "https://music.youtube.com/watch?v=abc"
        )
        assertTrue(AutoWebMediaBridge.state.value.isPlaying)
    }

    @Test
    fun duckMuteScriptUsesGentleDuckingAndNextGuardsLiveStreams() {
        assertTrue(AutoWebMediaJs.DUCK_MUTE.contains("0.22"))
        assertFalse(AutoWebMediaJs.DUCK_MUTE.contains("el.volume = 0;"))
        assertTrue(AutoWebMediaJs.NEXT.contains("target.duration > 5"))
    }

    @Test
    fun parsePollDetailsHandlesFivePartFormatWithArtworkAndTimestamps() {
        val raw = "\"1|45|210|https://i.ytimg.com/vi/abc/hqdefault.jpg|Hande Yener - Naber\""
        val details = AutoWebMediaJs.parsePollDetails(raw)
        assertNotNull(details)
        assertEquals(true, details?.isPlaying)
        assertEquals(45_000L, details?.positionMs)
        assertEquals(210_000L, details?.durationMs)
        assertEquals("https://i.ytimg.com/vi/abc/hqdefault.jpg", details?.artworkUrl)
        assertEquals("Hande Yener - Naber", details?.title)
    }

    @Test
    fun tomTomStepDistanceUsesSegmentDeltaNotCumulativeOffset() {
        assertEquals(350.0, NavigationRepository.computeTomTomStepDistanceMeters(100.0, 450.0), 0.001)
        assertEquals(0.0, NavigationRepository.computeTomTomStepDistanceMeters(500.0, 450.0), 0.001)
        assertEquals(0.0, NavigationRepository.computeTomTomStepDistanceMeters(Double.NaN, 300.0), 0.001)
    }

    @Test
    fun speedAwareAnnouncementBucketsExpandForHighwaySpeeds() {
        // At 120 km/h (33.3 m/s), 610m should already trigger the 500m lead window
        assertEquals("500", InAppNavigationManager.pickAnnouncementBucket(610.0, 120f))
        // At 20 km/h city speed, 610m should still be outside the 500m window
        assertNull(InAppNavigationManager.pickAnnouncementBucket(610.0, 20f))
        // At 120 km/h, 230m triggers 150m alert early enough for safe lane change
        assertEquals("150", InAppNavigationManager.pickAnnouncementBucket(230.0, 120f))
        // At 120 km/h, 80m triggers immediate "Şimdi" prompt
        assertEquals("45", InAppNavigationManager.pickAnnouncementBucket(80.0, 120f))
        assertNull(InAppNavigationManager.pickAnnouncementBucket(-5.0, 60f))
    }

    @Test
    fun averageSpeedPrefersMovingSecondsOverElapsedIdleTime() {
        // 1000m driven in 50s moving time (72 km/h), even with 100s total elapsed including red light
        val movingAvg = TelemetryStateHolder.computeAverageSpeedKmh(
            distanceMeters = 1000.0,
            elapsedSeconds = 100L,
            movingSeconds = 50L
        )
        assertEquals(72.0f, movingAvg, 0.1f)

        // When movingSeconds < 5s (trip just started), falls back to elapsedSeconds
        val fallbackAvg = TelemetryStateHolder.computeAverageSpeedKmh(
            distanceMeters = 20.0,
            elapsedSeconds = 4L,
            movingSeconds = 2L
        )
        assertEquals(18.0f, fallbackAvg, 0.1f)

        assertEquals(0f, TelemetryStateHolder.computeAverageSpeedKmh(0.0, 100L, 50L), 0.001f)
    }

    @Test
    fun overpassRoadInfoParsesTurkishNameAndMphLimit() {
        val json = """
            {
              "elements": [
                {
                  "tags": {
                    "name": "Sample Way",
                    "name:tr": "Atatürk Bulvarı",
                    "maxspeed": "50 mph",
                    "highway": "primary"
                  }
                }
              ]
            }
        """.trimIndent()
        val info = OverpassPoiRepository.parseRoadSpeedInfo(json)
        assertNotNull(info)
        assertEquals("Atatürk Bulvarı", info?.roadName)
        assertEquals(80, info?.maxSpeedKmh)
    }

    @Test
    fun versionComparisonHandlesSemanticAndMixedVersions() {
        assertTrue(AppUpdateChecker.isNewerVersion("1.2.10", "1.2.9"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.0", "1.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "1.2.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.1.9", "1.2.0"))
    }
}
