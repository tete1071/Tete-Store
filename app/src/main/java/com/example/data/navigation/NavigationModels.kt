package com.example.data.navigation

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class PlaceSearchResult(
    val id: String,
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double? = null
)

data class RouteStep(
    val instruction: String,
    val distanceMeters: Double,
    val latitude: Double,
    val longitude: Double,
    val maneuverType: String = "straight",
    val maneuverModifier: String = ""
)

data class ActiveNavigationRoute(
    val destinationName: String,
    val destinationLat: Double,
    val destinationLon: Double,
    val points: List<Pair<Double, Double>>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val trafficDelaySeconds: Int = 0,
    val steps: List<RouteStep> = emptyList(),
    val sourceLabel: String = "OSRM",
    val isTrafficAware: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class NavigationProgress(
    val distanceRemainingMeters: Double,
    val etaSeconds: Double,
    val nextStep: RouteStep?,
    val distanceToNextStepMeters: Double,
    val arrived: Boolean,
    val offRouteMeters: Double,
    val closestPointIndex: Int
)

object NavigationMath {
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_M * c
    }

    fun formatDistanceTr(meters: Double): String {
        return when {
            !meters.isFinite() || meters < 0 -> ""
            meters < 1000.0 -> "${(meters / 10.0).roundToInt() * 10} m"
            meters < 10_000.0 -> String.format(java.util.Locale.forLanguageTag("tr-TR"), "%.1f km", meters / 1000.0)
            else -> "${(meters / 1000.0).roundToInt()} km"
        }
    }

    fun formatDurationTr(seconds: Double): String {
        val totalMinutes = (seconds / 60.0).roundToInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours <= 0 -> "$mins dk"
            mins == 0 -> "$hours sa"
            else -> "$hours sa $mins dk"
        }
    }
}

object NavigationProgressCalculator {
    const val ARRIVAL_THRESHOLD_METERS = 55.0
    const val OFF_ROUTE_THRESHOLD_METERS = 130.0

    fun compute(
        route: ActiveNavigationRoute,
        currentLat: Double,
        currentLon: Double
    ): NavigationProgress {
        if (route.points.isEmpty()) {
            val direct = NavigationMath.haversineMeters(currentLat, currentLon, route.destinationLat, route.destinationLon)
            return NavigationProgress(
                distanceRemainingMeters = direct,
                etaSeconds = (direct / 14.0).coerceAtLeast(30.0),
                nextStep = route.steps.firstOrNull(),
                distanceToNextStepMeters = direct,
                arrived = direct <= ARRIVAL_THRESHOLD_METERS,
                offRouteMeters = direct,
                closestPointIndex = 0
            )
        }

        val distToDest = NavigationMath.haversineMeters(
            currentLat,
            currentLon,
            route.destinationLat,
            route.destinationLon
        )

        var bestIdx = 0
        var bestDist = Double.MAX_VALUE
        for (i in route.points.indices) {
            val pt = route.points[i]
            val d = NavigationMath.haversineMeters(currentLat, currentLon, pt.first, pt.second)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }

        val startIndexForTail = if (bestIdx < route.points.lastIndex) {
            val nextPt = route.points[bestIdx + 1]
            val segLen = NavigationMath.haversineMeters(
                route.points[bestIdx].first, route.points[bestIdx].second,
                nextPt.first, nextPt.second
            )
            val distToNext = NavigationMath.haversineMeters(currentLat, currentLon, nextPt.first, nextPt.second)
            if (distToNext < segLen) bestIdx + 1 else bestIdx
        } else {
            bestIdx
        }
        var remaining = NavigationMath.haversineMeters(
            currentLat, currentLon,
            route.points[startIndexForTail].first, route.points[startIndexForTail].second
        )
        for (i in startIndexForTail until route.points.lastIndex) {
            val a = route.points[i]
            val b = route.points[i + 1]
            remaining += NavigationMath.haversineMeters(a.first, a.second, b.first, b.second)
        }
        val effectiveRemaining = maxOf(remaining, 0.0)
        val ratio = if (route.distanceMeters > 1.0) {
            (effectiveRemaining / route.distanceMeters).coerceIn(0.0, 1.5)
        } else 0.0
        val etaSeconds = if (route.durationSeconds > 1.0) {
            route.durationSeconds * ratio
        } else {
            effectiveRemaining / 14.0
        }

        val arrived = distToDest <= ARRIVAL_THRESHOLD_METERS ||
            (bestIdx >= route.points.lastIndex - 1 && distToDest <= 80.0)

        val upcoming = findNextStep(route, bestIdx, currentLat, currentLon)

        return NavigationProgress(
            distanceRemainingMeters = if (arrived) 0.0 else effectiveRemaining,
            etaSeconds = if (arrived) 0.0 else etaSeconds,
            nextStep = if (arrived) null else upcoming.first,
            distanceToNextStepMeters = if (arrived) 0.0 else upcoming.second,
            arrived = arrived,
            offRouteMeters = bestDist,
            closestPointIndex = bestIdx
        )
    }

    private fun findNextStep(
        route: ActiveNavigationRoute,
        closestRouteIndex: Int,
        currentLat: Double,
        currentLon: Double
    ): Pair<RouteStep?, Double> {
        if (route.steps.isEmpty()) return null to 0.0
        // Pick first step whose coordinate is near or ahead of closestRouteIndex along route
        var bestAhead: RouteStep? = null
        var bestAheadDist = Double.MAX_VALUE
        for (step in route.steps) {
            if (step.maneuverType == "depart") continue
            val stepIdx = nearestPointIndex(route.points, step.latitude, step.longitude)
            if (stepIdx >= closestRouteIndex) {
                val dist = NavigationMath.haversineMeters(currentLat, currentLon, step.latitude, step.longitude)
                if (dist > 18.0 || step.maneuverType == "arrive") {
                    bestAhead = step
                    bestAheadDist = dist
                    break
                }
            }
        }
        val chosen = bestAhead ?: route.steps.lastOrNull()
        val chosenDist = if (bestAhead != null) {
            bestAheadDist
        } else {
            chosen?.let { NavigationMath.haversineMeters(currentLat, currentLon, it.latitude, it.longitude) } ?: 0.0
        }
        return chosen to chosenDist
    }

    private fun nearestPointIndex(points: List<Pair<Double, Double>>, lat: Double, lon: Double): Int {
        var bestIdx = 0
        var bestDist = Double.MAX_VALUE
        for (i in points.indices) {
            val d = NavigationMath.haversineMeters(lat, lon, points[i].first, points[i].second)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return bestIdx
    }
}

object TurkishManeuverFormatter {
    fun formatOsrmStep(type: String, modifier: String, streetName: String, exit: Int?): String {
        val roadPrefix = if (streetName.isNotBlank()) "$streetName yönüne " else ""
        return when (type.lowercase()) {
            "depart" -> if (streetName.isNotBlank()) "$streetName üzerinden yola çıkın" else "Rotaya başlayın"
            "arrive" -> "Hedefe ulaştınız"
            "roundabout", "rotary" -> {
                val exitText = if (exit != null && exit > 0) "$exit. çıkıştan " else ""
                "Döner kavşaktan ${exitText}${roadPrefix}çıkın".trim()
            }
            "turn", "end of road", "fork", "ramp", "on ramp", "off ramp" -> when (modifier.lowercase()) {
                "left" -> "${roadPrefix}sola dönün"
                "slight left" -> "${roadPrefix}hafif sola dönün"
                "sharp left" -> "${roadPrefix}keskin sola dönün"
                "right" -> "${roadPrefix}sağa dönün"
                "slight right" -> "${roadPrefix}hafif sağa dönün"
                "sharp right" -> "${roadPrefix}keskin sağa dönün"
                "uturn" -> "U dönüşü yapın"
                else -> "${roadPrefix}düz devam edin"
            }
            "merge" -> "${roadPrefix}ana yola katılın"
            "new name", "continue" -> if (streetName.isNotBlank()) "$streetName üzerinden devam edin" else "Düz devam edin"
            else -> if (streetName.isNotBlank()) "$streetName üzerinden devam edin" else "Düz devam edin"
        }.replaceFirstChar { it.uppercase(java.util.Locale.forLanguageTag("tr-TR")) }
    }
}
