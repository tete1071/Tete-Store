package com.example

import com.example.data.navigation.ActiveNavigationRoute
import com.example.data.navigation.NavigationMath
import com.example.data.navigation.NavigationProgressCalculator
import com.example.data.navigation.RouteStep
import com.example.data.navigation.TurkishManeuverFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationLogicTest {

    @Test
    fun calculatesRemainingDistanceEtaNextTurnAndArrival() {
        val route = ActiveNavigationRoute(
            destinationName = "Kadıköy",
            destinationLat = 40.9900,
            destinationLon = 29.0200,
            points = listOf(
                40.9800 to 29.0200,
                40.9850 to 29.0200,
                40.9900 to 29.0200
            ),
            distanceMeters = 1112.0,
            durationSeconds = 180.0,
            trafficDelaySeconds = 120,
            steps = listOf(
                RouteStep("Bağdat Caddesi üzerinden yola çıkın", 0.0, 40.9800, 29.0200, "depart", ""),
                RouteStep("Rıhtım yönüne sağa dönün", 556.0, 40.9850, 29.0200, "turn", "right"),
                RouteStep("Hedefe ulaştınız", 1112.0, 40.9900, 29.0200, "arrive", "")
            )
        )

        val midProgress = NavigationProgressCalculator.compute(route, 40.9825, 29.0200)
        assertFalse(midProgress.arrived)
        assertTrue(midProgress.distanceRemainingMeters in 700.0..950.0)
        assertTrue(midProgress.etaSeconds in 110.0..160.0)
        assertNotNull(midProgress.nextStep)
        assertEquals("turn", midProgress.nextStep?.maneuverType)
        assertTrue(midProgress.offRouteMeters < 320.0)

        val offRoute = NavigationProgressCalculator.compute(route, 40.9850, 29.0250)
        assertTrue(offRoute.offRouteMeters > NavigationProgressCalculator.OFF_ROUTE_THRESHOLD_METERS)

        val arrived = NavigationProgressCalculator.compute(route, 40.9901, 29.0200)
        assertTrue(arrived.arrived)
        assertEquals(0.0, arrived.distanceRemainingMeters, 0.01)
    }

    @Test
    fun formatsTurkishManeuversAndDistancesCleanly() {
        assertEquals(
            "Atatürk Bulvarı yönüne sağa dönün",
            TurkishManeuverFormatter.formatOsrmStep("turn", "right", "Atatürk Bulvarı", null)
        )
        assertEquals(
            "Döner kavşaktan 2. çıkıştan çıkın",
            TurkishManeuverFormatter.formatOsrmStep("roundabout", "", "", 2)
        )
        assertEquals("Hedefe ulaştınız", TurkishManeuverFormatter.formatOsrmStep("arrive", "", "", null))
        assertEquals("250 m", NavigationMath.formatDistanceTr(248.0))
        assertEquals("2 dk", NavigationMath.formatDurationTr(125.0))
        assertEquals("1 sa 15 dk", NavigationMath.formatDurationTr(4500.0))
    }
}
