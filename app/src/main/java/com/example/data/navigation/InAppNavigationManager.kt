package com.example.data.navigation

import com.example.data.local.UserPreferencesRepository
import com.example.location.TelemetryStateHolder
import com.example.location.VoiceAlertManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InAppNavigationState(
    val activeRoute: ActiveNavigationRoute? = null,
    val progress: NavigationProgress? = null,
    val searchResults: List<PlaceSearchResult> = emptyList(),
    val lastQuery: String = "",
    val isSearching: Boolean = false,
    val isRouting: Boolean = false,
    val isRerouting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Shared singleton controller keeping in-app turn-by-turn navigation state alive
 * across phone and Android Auto screens, with voice announcements and automatic rerouting.
 */
class InAppNavigationManager(
    private val telemetryHolder: TelemetryStateHolder,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val voiceAlertManager: VoiceAlertManager,
    private val repository: NavigationRepository = NavigationRepository()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(InAppNavigationState())
    val state: StateFlow<InAppNavigationState> = _state.asStateFlow()

    @Volatile
    private var latestTomTomKey: String = ""
    private var searchJob: Job? = null
    private var routeJob: Job? = null
    private val announcedKeys = LinkedHashSet<String>()
    private var lastRerouteMillis: Long = 0L

    init {
        scope.launch {
            userPreferencesRepository.preferences.collect { prefs ->
                latestTomTomKey = prefs.tomtomApiKey.trim()
            }
        }
        scope.launch {
            telemetryHolder.state
                .distinctUntilChanged { old, new ->
                    old.lastLatitude == new.lastLatitude &&
                        old.lastLongitude == new.lastLongitude &&
                        old.accuracyMeters == new.accuracyMeters
                }
                .collect { telemetry ->
                    val lat = telemetry.lastLatitude ?: return@collect
                    val lon = telemetry.lastLongitude ?: return@collect
                    if (_state.value.activeRoute != null) {
                        onLocationUpdate(lat, lon, telemetry.currentSpeedKmh, telemetry.accuracyMeters)
                    }
                }
        }
    }

    fun search(query: String) {
        val clean = query.trim()
        searchJob?.cancel()
        if (clean.length < 2) {
            _state.update {
                it.copy(lastQuery = clean, searchResults = emptyList(), isSearching = false, errorMessage = null)
            }
            return
        }
        val telemetry = telemetryHolder.state.value
        _state.update {
            it.copy(lastQuery = clean, isSearching = true, errorMessage = null, statusMessage = null)
        }
        searchJob = scope.launch {
            val results = repository.searchPlaces(
                query = clean,
                nearLat = telemetry.lastLatitude,
                nearLon = telemetry.lastLongitude,
                tomtomApiKey = latestTomTomKey
            )
            _state.update {
                it.copy(
                    searchResults = results,
                    isSearching = false,
                    errorMessage = if (results.isEmpty()) "\"$clean\" için sonuç bulunamadı." else null
                )
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _state.update {
            it.copy(searchResults = emptyList(), lastQuery = "", isSearching = false, errorMessage = null)
        }
    }

    fun startRouteTo(result: PlaceSearchResult) {
        val telemetry = telemetryHolder.state.value
        val sLat = telemetry.lastLatitude
        val sLon = telemetry.lastLongitude
        if (sLat == null || sLon == null) {
            _state.update { it.copy(errorMessage = "GPS konumu henüz alınamadı.") }
            return
        }
        startRouteToCoords(sLat, sLon, result.latitude, result.longitude, result.title, isReroute = false)
    }

    fun startRouteToCoords(
        startLat: Double,
        startLon: Double,
        destLat: Double,
        destLon: Double,
        destinationName: String,
        isReroute: Boolean = false
    ) {
        routeJob?.cancel()
        _state.update {
            it.copy(
                isRouting = !isReroute,
                isRerouting = isReroute,
                errorMessage = null,
                statusMessage = if (isReroute) "Rota yeniden hesaplanıyor..." else "$destinationName için rota hesaplanıyor..."
            )
        }
        routeJob = scope.launch {
            val route = repository.calculateRoute(
                startLat = startLat,
                startLon = startLon,
                destLat = destLat,
                destLon = destLon,
                destinationName = destinationName,
                tomtomApiKey = latestTomTomKey
            )
            if (route == null) {
                _state.update {
                    it.copy(
                        isRouting = false,
                        isRerouting = false,
                        errorMessage = "Rota hesaplanamadı. İnternet bağlantınızı kontrol edin."
                    )
                }
                return@launch
            }
            announcedKeys.clear()
            val initialProgress = NavigationProgressCalculator.compute(route, startLat, startLon)
            _state.update {
                it.copy(
                    activeRoute = route,
                    progress = initialProgress,
                    isRouting = false,
                    isRerouting = false,
                    searchResults = emptyList(),
                    errorMessage = null,
                    statusMessage = null
                )
            }
            if (!isReroute) {
                val etaText = NavigationMath.formatDurationTr(route.durationSeconds)
                val distText = NavigationMath.formatDistanceTr(route.distanceMeters)
                val trafficText = if (route.trafficDelaySeconds >= 120) {
                    " ${route.trafficDelaySeconds / 60} dakika trafik gecikmesi var."
                } else ""
                voiceAlertManager.speakExternalRemark("$destinationName rotası hazır. $distText, tahmini $etaText.$trafficText")
            } else {
                voiceAlertManager.speakExternalRemark("Rota güncellendi.")
            }
        }
    }

    fun startRouteByQuery(query: String, onOutcome: (Boolean, String) -> Unit = { _, _ -> }) {
        val clean = query.trim()
        if (clean.length < 2) {
            onOutcome(false, "Hedef adres anlaşılamadı.")
            return
        }
        val telemetry = telemetryHolder.state.value
        val sLat = telemetry.lastLatitude
        val sLon = telemetry.lastLongitude
        if (sLat == null || sLon == null) {
            onOutcome(false, "GPS konumu bekleniyor.")
            return
        }
        _state.update { it.copy(isSearching = true, lastQuery = clean, errorMessage = null) }
        scope.launch {
            val results = repository.searchPlaces(clean, sLat, sLon, latestTomTomKey)
            val first = results.firstOrNull()
            if (first == null) {
                _state.update {
                    it.copy(isSearching = false, errorMessage = "\"$clean\" bulunamadı.")
                }
                onOutcome(false, "$clean adresi bulunamadı.")
                return@launch
            }
            _state.update { it.copy(isSearching = false, searchResults = results) }
            startRouteToCoords(sLat, sLon, first.latitude, first.longitude, first.title, isReroute = false)
            onOutcome(true, "${first.title} için rota hesaplanıyor.")
        }
    }

    fun cancelRoute() {
        routeJob?.cancel()
        announcedKeys.clear()
        _state.update {
            it.copy(
                activeRoute = null,
                progress = null,
                isRouting = false,
                isRerouting = false,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    private fun markAnnounced(key: String): Boolean {
        if (announcedKeys.contains(key)) return false
        if (announcedKeys.size >= 24) {
            val first = announcedKeys.iterator()
            if (first.hasNext()) {
                first.next()
                first.remove()
            }
        }
        announcedKeys.add(key)
        return true
    }

    private fun onLocationUpdate(
        lat: Double,
        lon: Double,
        speedKmh: Float = 0f,
        accuracyMeters: Float? = null
    ) {
        val route = _state.value.activeRoute ?: return
        val progress = NavigationProgressCalculator.compute(route, lat, lon)
        _state.update { it.copy(progress = progress) }

        if (progress.arrived) {
            val key = "arrived_${route.createdAtMillis}"
            if (markAnnounced(key)) {
                voiceAlertManager.speakExternalRemark("${route.destinationName} hedefine ulaştınız.")
            }
            return
        }

        // Speed-aware voice turn-by-turn announcements so highway speeds never skip a bucket
        val step = progress.nextStep
        if (step != null && step.instruction.isNotBlank()) {
            val bucket = pickAnnouncementBucket(progress.distanceToNextStepMeters, speedKmh)
            if (bucket != null) {
                val key = "${step.latitude}_${step.longitude}_$bucket"
                if (markAnnounced(key)) {
                    val spoken = when (bucket) {
                        "500" -> "500 metre sonra ${step.instruction}"
                        "150" -> "150 metre sonra ${step.instruction}"
                        else -> "Şimdi ${step.instruction}"
                    }
                    voiceAlertManager.speakExternalRemark(spoken)
                }
            }
        }

        // Gate automatic rerouting on reliable GPS accuracy so tunnel jumps don't cancel routes
        val accuracyReliable = accuracyMeters == null || !accuracyMeters.isFinite() || accuracyMeters <= MAX_REROUTE_ACCURACY_METERS
        val now = System.currentTimeMillis()
        if (accuracyReliable &&
            progress.offRouteMeters > NavigationProgressCalculator.OFF_ROUTE_THRESHOLD_METERS &&
            !_state.value.isRerouting &&
            now - lastRerouteMillis > 20_000L
        ) {
            lastRerouteMillis = now
            startRouteToCoords(lat, lon, route.destinationLat, route.destinationLon, route.destinationName, isReroute = true)
        }
    }

    companion object {
        const val MAX_REROUTE_ACCURACY_METERS = 50f

        fun pickAnnouncementBucket(distanceMeters: Double, speedKmh: Float): String? {
            if (!distanceMeters.isFinite() || distanceMeters < 0.0) return null
            val speedMps = (speedKmh.coerceAtLeast(0f) / 3.6).coerceAtMost(45.0)
            // Expand upper lead window by ~2.5s of travel so fast highway fixes don't skip buckets
            val lead = speedMps * 2.5
            return when {
                distanceMeters <= 55.0 + (lead * 0.45) -> "45"
                distanceMeters <= 190.0 + (lead * 0.7) -> "150"
                distanceMeters <= 560.0 + lead -> "500"
                else -> null
            }
        }
    }
}
