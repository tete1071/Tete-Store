package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.location.VoiceAlertManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssistantAndTrafficFixesTest {

    @Test
    fun dynamicWelcomePartsIncludeDistrictAndWeatherAndVaryPhrasing() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val manager = VoiceAlertManager(context)
        try {
            val generatedBodies = (1..6).map {
                val parts = manager.buildDynamicWelcomeParts(
                    rawName = "Hakan Bey",
                    rawCustomMessage = "",
                    locationName = "Çankaya",
                    temperatureC = 14,
                    conditionText = "Parçalı Bulutlu",
                    witty = true
                )
                assertEquals(2, parts.size)
                assertTrue("Salutation must contain driver name", parts[0].contains("Hakan Bey"))
                assertTrue("Body must contain district name", parts[1].contains("Çankaya"))
                assertTrue("Body must contain temperature", parts[1].contains("14"))
                assertTrue("Body must contain weather condition", parts[1].contains("Parçalı Bulutlu"))
                parts[1]
            }
            assertTrue(
                "Expected varied greetings across consecutive calls, got: $generatedBodies",
                generatedBodies.toSet().size >= 3
            )
            // Immediately consecutive greetings must never be identical
            for (i in 1 until generatedBodies.size) {
                assertTrue(
                    "Consecutive greeting repeated: ${generatedBodies[i]}",
                    generatedBodies[i] != generatedBodies[i - 1]
                )
            }
        } finally {
            manager.shutdown()
        }
    }

    @Test
    fun customWelcomeStillSpeaksHitapMessageAndDistrictWeatherSeparately() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val manager = VoiceAlertManager(context)
        try {
            val parts = manager.buildDynamicWelcomeParts(
                rawName = "Kaptan",
                rawCustomMessage = "Hoş geldiniz",
                locationName = "Kadıköy",
                temperatureC = 21,
                conditionText = "Açık",
                witty = true
            )
            assertEquals(3, parts.size)
            assertEquals("Kaptan.", parts[0])
            assertEquals("Hoş geldiniz.", parts[1])
            assertTrue(parts[2].contains("Kadıköy"))
            assertTrue(parts[2].contains("21"))
        } finally {
            manager.shutdown()
        }
    }
}
