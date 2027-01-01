package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import android.util.Log
import com.example.BuildConfig
import com.example.YolDostuApplication
import com.example.ai.DrivingContextSnapshot
import com.example.ai.GeminiAssistantUiState
import com.example.ai.GeminiRoadAssistant
import com.example.ai.activeAppCheckProvider
import com.example.ai.getLocalAppCheckDebugToken
import com.example.location.VoiceTtsStatus
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateUiState
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.CloudSyncUiState
import com.example.data.cloud.GoogleAuthManager
import com.example.data.cloud.GoogleUserProfile
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.toGoogleUserProfile
import com.example.data.local.AutoHomeLayout
import com.example.data.local.AutoRightPanelMode
import com.example.data.local.AutoWallpaperStyle
import com.example.data.local.BackupUiState
import com.example.data.local.CarBrandBadge
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.drop
import com.example.data.local.SettingsBackupManager
import com.example.data.local.CockpitThemePreset
import com.example.data.local.EqualizerPreset
import com.example.data.local.FuelLogEntity
import com.example.data.local.FuelType
import com.example.data.local.MaintenanceReminderEntity
import com.example.data.local.MapTileStyle
import com.example.data.local.RoutePinEntity
import com.example.data.local.SpeedometerStyle
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.data.local.UserPreferences
import com.example.data.poi.PoiUiState
import com.example.data.radio.RadioCountry
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.location.GeocoderHelper
import com.example.location.MotionTelemetry
import com.example.location.TelemetryState
import com.example.media.AutoMediaLibraryService
import com.example.media.AutoMediaLibraryService.Companion.toMediaItem
import com.example.media.M3uBatchResult
import com.example.media.M3uParser
import com.example.media.M3uTargetMode
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface M3uImportUiState {
    data object Idle : M3uImportUiState
    data object Loading : M3uImportUiState
    data class Success(val message: String, val tvAdded: Int, val radioAdded: Int) : M3uImportUiState
    data class Error(val message: String) : M3uImportUiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as YolDostuApplication
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(application)

    val telemetryState: StateFlow<TelemetryState> = app.telemetryHolder.state
    val weatherState: StateFlow<WeatherUiState> = app.weatherRepository.weatherState
    val poiState: StateFlow<PoiUiState> = app.poiRepository.state
    val motionTelemetry: StateFlow<MotionTelemetry> = app.motionSensorTracker.state
    val userPreferences: StateFlow<UserPreferences> = app.userPreferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())
    val trips: StateFlow<List<TripEntity>> = app.tripRepository.allTrips
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val reminders: StateFlow<List<MaintenanceReminderEntity>> = app.garageRepository.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val fuelLogs: StateFlow<List<FuelLogEntity>> = app.garageRepository.fuelLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allPins: StateFlow<List<RoutePinEntity>> = app.garageRepository.allPins
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tvChannels: StateFlow<List<TvChannel>> = app.tvChannelRepository.channels
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            app.tvChannelRepository.builtInChannels
        )
    val radioStations: StateFlow<List<RadioStation>> = app.radioRepository.stations
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            app.radioRepository.builtInStations
        )
    val radioCountries: StateFlow<List<RadioCountry>> = app.radioRepository.countries
    val isLoadingRadioCountries: StateFlow<Boolean> = app.radioRepository.isLoadingCountries
    val radioCountriesError: StateFlow<String?> = app.radioRepository.countriesError
    val selectedRadioCountry: StateFlow<RadioCountry?> = app.radioRepository.selectedCountry
    val directoryRadioStations: StateFlow<List<RadioStation>> = app.radioRepository.directoryStations
    val isLoadingDirectoryStations: StateFlow<Boolean> = app.radioRepository.isLoadingDirectoryStations
    val hasMoreDirectoryStations: StateFlow<Boolean> = app.radioRepository.hasMoreDirectoryStations
    val directoryStationsError: StateFlow<String?> = app.radioRepository.directoryStationsError

    private val _selectedChannelId = MutableStateFlow(app.tvChannelRepository.builtInChannels.first().id)
    val selectedChannelId: StateFlow<String> = _selectedChannelId.asStateFlow()

    private val _selectedRadioId = MutableStateFlow(app.radioRepository.builtInStations.first().id)
    val selectedRadioId: StateFlow<String> = _selectedRadioId.asStateFlow()

    private val _isRadioPlaying = MutableStateFlow(false)
    val isRadioPlaying: StateFlow<Boolean> = _isRadioPlaying.asStateFlow()

    private val _isRadioBuffering = MutableStateFlow(false)
    val isRadioBuffering: StateFlow<Boolean> = _isRadioBuffering.asStateFlow()

    private val _radioError = MutableStateFlow<String?>(null)
    val radioError: StateFlow<String?> = _radioError.asStateFlow()

    private val _passengerConfirmed = MutableStateFlow(false)
    val passengerConfirmed: StateFlow<Boolean> = _passengerConfirmed.asStateFlow()

    private val _citySearchError = MutableStateFlow<String?>(null)
    val citySearchError: StateFlow<String?> = _citySearchError.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSec: StateFlow<Int?> = _sleepTimerRemainingSec.asStateFlow()

    private val _m3uImportState = MutableStateFlow<M3uImportUiState>(M3uImportUiState.Idle)
    val m3uImportState: StateFlow<M3uImportUiState> = _m3uImportState.asStateFlow()

    private val _updateUiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateUiState: StateFlow<AppUpdateUiState> = _updateUiState.asStateFlow()

    private val _updateBannerDismissed = MutableStateFlow(false)
    val updateBannerDismissed: StateFlow<Boolean> = _updateBannerDismissed.asStateFlow()

    private val _backupUiState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val backupUiState: StateFlow<BackupUiState> = _backupUiState.asStateFlow()

    private val _googleUser = MutableStateFlow<GoogleUserProfile?>(null)
    val googleUser: StateFlow<GoogleUserProfile?> = _googleUser.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncUiState>(CloudSyncUiState.Idle)
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    val lastWittyRemark: StateFlow<String?> = app.voiceAlertManager.lastRemark
    val ttsStatus: StateFlow<VoiceTtsStatus> = app.voiceAlertManager.ttsStatus

    private val geminiAssistant: GeminiRoadAssistant
        get() = app.geminiRoadAssistant
    private val _geminiState = MutableStateFlow<GeminiAssistantUiState>(GeminiAssistantUiState.Idle)
    val geminiState: StateFlow<GeminiAssistantUiState> = _geminiState.asStateFlow()
    private var geminiJob: Job? = null

    private var cloudSyncRepo: CloudSyncRepository? = null
    private var autoSyncJob: Job? = null
    private var authObserveJob: Job? = null
    @Volatile
    private var suppressAutoPushUntilMillis: Long = 0L
    private var lastSyncedUid: String? = null

    private var sleepTimerJob: Job? = null
    private var passiveCallback: LocationCallback? = null
    private var initialWeatherFetchedForGps = false
    private var initialPoiFetchedForGps = false

    private var radioControllerFuture: ListenableFuture<MediaController>? = null
    private var radioController: MediaController? = null
    private val pendingControllerActions = mutableListOf<(MediaController) -> Unit>()

    private val radioPlayerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isRadioPlaying.value = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _isRadioBuffering.value = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY) {
                _radioError.value = null
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _isRadioBuffering.value = false
            _isRadioPlaying.value = false
            _radioError.value = "Radyo yayını açılamadı (${error.errorCodeName}). İnterneti kontrol edin veya başka bir istasyon seçin."
        }
    }

    init {
        refreshWeatherOnStartupAndGreet()
        checkForAppUpdateSilentlyOnStartup()
        observeAuthAndCloudSync()
    }

    private fun ensureCloudRepo(): CloudSyncRepository? {
        if (cloudSyncRepo != null) return cloudSyncRepo
        return runCatching {
            if (FirebaseApp.getApps(app).isEmpty()) return null
            CloudSyncRepository(app).also { cloudSyncRepo = it }
        }.getOrNull()
    }

    private fun observeAuthAndCloudSync() {
        authObserveJob?.cancel()
        if (runCatching { FirebaseApp.getApps(app).isEmpty() }.getOrDefault(true)) return
        authObserveJob = viewModelScope.launch {
            runCatching { Firebase.auth }.getOrNull()?.authStateFlow()?.collect { user ->
                _googleUser.value = user?.toGoogleUserProfile()
                if (user != null) {
                    if (lastSyncedUid != user.uid) {
                        lastSyncedUid = user.uid
                        syncWithCloudAfterSignIn()
                    }
                    startAutoSettingsSync(user.uid)
                } else {
                    lastSyncedUid = null
                    autoSyncJob?.cancel()
                    autoSyncJob = null
                    _cloudSyncState.value = CloudSyncUiState.Idle
                }
            }
        }
    }

    private fun startAutoSettingsSync(uid: String) {
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            userPreferences.drop(1).collect { prefs ->
                if (_googleUser.value?.uid != uid) return@collect
                if (System.currentTimeMillis() < suppressAutoPushUntilMillis) return@collect
                delay(2_500L)
                val repo = ensureCloudRepo() ?: return@collect
                val favTv = app.tvChannelRepository.getFavoriteIdsOnce()
                val favRadio = app.radioRepository.getFavoriteIdsOnce()
                repo.uploadSettingsOnly(prefs, favTv, favRadio)
            }
        }
    }

    private fun enrichCloudError(err: Throwable): String {
        val base = err.localizedMessage ?: "Bulut eşitleme başarısız oldu."
        if (!base.contains("PERMISSION_DENIED", ignoreCase = true)) {
            return base
        }
        val provider = activeAppCheckProvider
        val debugToken = getLocalAppCheckDebugToken(app)
        return when {
            provider == "debug" && !debugToken.isNullOrBlank() ->
                "$base\nApp Check (debug) aktif — cihaz token'ı kayıtlı olmalı."
            else ->
                "$base\nApp Check sağlayıcısı: $provider"
        }
    }

    private fun syncWithCloudAfterSignIn() {
        val repo = ensureCloudRepo() ?: return
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncUiState.Syncing("Bulut verileri eşleniyor...")
            suppressAutoPushUntilMillis = System.currentTimeMillis() + 6_000L
            val result = repo.syncOnSignIn(
                prefsRepo = app.userPreferencesRepository,
                tvRepo = app.tvChannelRepository,
                radioRepo = app.radioRepository,
                garageRepo = app.garageRepository
            )
            _cloudSyncState.value = result.fold(
                onSuccess = { msg -> CloudSyncUiState.Success(msg) },
                onFailure = { err -> CloudSyncUiState.Error(enrichCloudError(err)) }
            )
        }
    }

    fun onGoogleSignInError(message: String) {
        _authError.value = message
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun syncAllToCloudNow() {
        val repo = ensureCloudRepo() ?: run {
            _cloudSyncState.value = CloudSyncUiState.Error("Firebase yapılandırması hazır değil.")
            return
        }
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncUiState.Syncing("Ayarlar ve kayıtlar buluta yedekleniyor...")
            val result = repo.uploadAllToCloud(
                prefsRepo = app.userPreferencesRepository,
                tvRepo = app.tvChannelRepository,
                radioRepo = app.radioRepository,
                garageRepo = app.garageRepository
            )
            _cloudSyncState.value = result.fold(
                onSuccess = { count -> CloudSyncUiState.Success("Buluta yedeklendi! ($count kayıt güncellendi)") },
                onFailure = { err -> CloudSyncUiState.Error(enrichCloudError(err)) }
            )
        }
    }

    fun restoreAllFromCloudNow() {
        val repo = ensureCloudRepo() ?: run {
            _cloudSyncState.value = CloudSyncUiState.Error("Firebase yapılandırması hazır değil.")
            return
        }
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncUiState.Syncing("Bulut yedeği geri yükleniyor...")
            suppressAutoPushUntilMillis = System.currentTimeMillis() + 6_000L
            val result = repo.restoreAllFromCloud(
                prefsRepo = app.userPreferencesRepository,
                tvRepo = app.tvChannelRepository,
                radioRepo = app.radioRepository,
                garageRepo = app.garageRepository
            )
            _cloudSyncState.value = result.fold(
                onSuccess = { count -> CloudSyncUiState.Success("Geri yüklendi! ($count kayıt eşlendi)") },
                onFailure = { err -> CloudSyncUiState.Error(enrichCloudError(err)) }
            )
        }
    }

    fun signOutGoogle(context: android.content.Context) {
        GoogleAuthManager.signOut(
            context = context,
            scope = viewModelScope,
            beforeSignOut = {
                autoSyncJob?.cancel()
                autoSyncJob = null
                lastSyncedUid = null
            },
            onSignOutComplete = {
                _googleUser.value = null
                _cloudSyncState.value = CloudSyncUiState.Idle
            }
        )
    }

    private fun refreshWeatherOnStartupAndGreet() {
        viewModelScope.launch {
            app.userPreferencesRepository.ensureBronzeLuxeMigration()
            val prefs = app.userPreferencesRepository.preferences.first()
            app.voiceAlertManager.isEnabled = prefs.voiceAlertsEnabled
            app.voiceAlertManager.isSpeedLimitAlertEnabled = prefs.speedLimitAlertEnabled
            app.voiceAlertManager.isWittyModeEnabled = prefs.wittyVoiceEnabled
            app.voiceAlertManager.driverName = prefs.driverName
            app.voiceAlertManager.welcomeMessage = prefs.welcomeMessage

            // 1. Try telemetry coords first, then device last/current GPS fix.
            val currentState = telemetryState.value
            if (currentState.lastLatitude != null && currentState.lastLongitude != null) {
                initialWeatherFetchedForGps = true
                app.weatherRepository.refreshForLocation(currentState.lastLatitude, currentState.lastLongitude)
            } else {
                val deviceLoc = fetchBestDeviceLocation()
                if (deviceLoc != null) {
                    initialWeatherFetchedForGps = true
                    app.telemetryHolder.onLocationUpdate(deviceLoc)
                    app.weatherRepository.refreshForLocation(deviceLoc.latitude, deviceLoc.longitude)
                } else if (app.weatherRepository.hasSavedRealLocation()) {
                    app.weatherRepository.refreshForLocation()
                }
            }
            checkWeatherHazardAlert()

            // 2. Speak startup greeting with live district & weather (never a hardcoded city).
            if (!prefs.voiceAlertsEnabled) return@launch
            val weatherSuccess = withTimeoutOrNull(5_500L) {
                weatherState.first {
                    (it is WeatherUiState.Success && it.info.isFromRealLocation) || it is WeatherUiState.Error
                }
            } as? WeatherUiState.Success
            val welcomeParts = if (weatherSuccess != null && weatherSuccess.info.isFromRealLocation) {
                val info = weatherSuccess.info
                app.voiceAlertManager.buildDynamicWelcomeParts(
                    rawName = prefs.driverName,
                    rawCustomMessage = prefs.welcomeMessage,
                    locationName = info.locationName,
                    temperatureC = info.temperatureC,
                    conditionText = info.conditionText,
                    witty = prefs.wittyVoiceEnabled
                )
            } else {
                app.voiceAlertManager.buildDynamicWelcomeParts(
                    rawName = prefs.driverName,
                    rawCustomMessage = prefs.welcomeMessage,
                    witty = prefs.wittyVoiceEnabled
                )
            }
            app.voiceAlertManager.announceWelcomeParts(welcomeParts)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchBestDeviceLocation(): Location? {
        val hasFine = ContextCompat.checkSelfPermission(
            app,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            app,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        val lastLoc = withTimeoutOrNull(2_000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                runCatching {
                    fusedClient.lastLocation
                        .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
        if (lastLoc != null) return lastLoc

        return withTimeoutOrNull(4_500L) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                runCatching {
                    fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                        .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
    }

    fun observeTrip(tripId: Long): Flow<TripEntity?> = app.tripRepository.observeTrip(tripId)

    fun observeTripPoints(tripId: Long): Flow<List<TrackPointEntity>> =
        app.tripRepository.observeTrackPoints(tripId)

    fun observeTripPins(tripId: Long): Flow<List<RoutePinEntity>> =
        app.garageRepository.observePinsForTrip(tripId)

    fun toggleTripRecording() {
        app.telemetryHolder.toggleTripRecording()
    }

    fun ensureAutoTripStarted() {
        app.telemetryHolder.ensureAutoTripStarted()
    }

    fun setSpeedLimit(limitKmh: Int) {
        app.telemetryHolder.setSpeedLimit(limitKmh)
    }

    fun resetTripMetrics() {
        app.telemetryHolder.resetSessionMetrics()
    }

    fun acknowledgeBreakReminder() {
        app.telemetryHolder.acknowledgeBreakReminder()
    }

    fun deleteTrip(tripId: Long) {
        viewModelScope.launch {
            app.tripRepository.deleteTrip(tripId)
        }
    }

    fun toggleVoiceAlerts() {
        val next = !userPreferences.value.voiceAlertsEnabled
        app.voiceAlertManager.isEnabled = next
        if (!next) {
            app.voiceAlertManager.stopSpeaking()
        }
        viewModelScope.launch {
            app.userPreferencesRepository.setVoiceAlertsEnabled(next)
        }
    }

    fun updateVehicleProfile(fuelType: FuelType, consumptionPer100Km: Double, pricePerUnit: Double) {
        viewModelScope.launch {
            app.userPreferencesRepository.updateVehicleProfile(fuelType, consumptionPer100Km, pricePerUnit)
        }
    }

    fun setMapTileStyle(style: MapTileStyle) {
        viewModelScope.launch {
            app.userPreferencesRepository.setMapTileStyle(style)
        }
    }

    fun toggleMapFollowHeading() {
        val next = !userPreferences.value.mapFollowHeading
        viewModelScope.launch {
            app.userPreferencesRepository.setMapFollowHeading(next)
        }
    }

    fun setTomTomApiKey(apiKey: String) {
        com.example.ui.components.TrafficTileCache.clearAuthError()
        viewModelScope.launch {
            app.userPreferencesRepository.setTomTomApiKey(apiKey)
        }
    }

    fun setTrafficLayerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.userPreferencesRepository.setTrafficLayerEnabled(enabled)
        }
    }

    fun setThemePreset(preset: CockpitThemePreset) {
        viewModelScope.launch {
            app.userPreferencesRepository.setThemePreset(preset)
        }
    }

    fun setAutoWallpaperStyle(style: AutoWallpaperStyle) {
        viewModelScope.launch {
            app.userPreferencesRepository.setAutoWallpaperStyle(style)
        }
    }

    fun setCarBrandBadge(badge: CarBrandBadge) {
        viewModelScope.launch {
            app.userPreferencesRepository.setCarBrandBadge(badge)
        }
    }

    fun setCarModelLabel(label: String) {
        viewModelScope.launch {
            app.userPreferencesRepository.setCarModelLabel(label)
        }
    }

    fun setLicensePlate(plate: String) {
        viewModelScope.launch {
            app.userPreferencesRepository.setLicensePlate(plate)
        }
    }

    fun setCinemaNightMode(enabled: Boolean) {
        viewModelScope.launch {
            app.userPreferencesRepository.setCinemaNightMode(enabled)
        }
    }

    fun setAmbientEdgeGlowEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.userPreferencesRepository.setAmbientEdgeGlowEnabled(enabled)
        }
    }

    fun setAutoRightPanelMode(mode: AutoRightPanelMode) {
        viewModelScope.launch {
            app.userPreferencesRepository.setAutoRightPanelMode(mode)
        }
    }

    fun setAutoHomeLayout(layout: AutoHomeLayout) {
        viewModelScope.launch {
            app.userPreferencesRepository.setAutoHomeLayout(layout)
        }
    }

    fun setSpeedometerStyle(style: SpeedometerStyle) {
        viewModelScope.launch {
            app.userPreferencesRepository.setSpeedometerStyle(style)
        }
    }

    fun setAutoHideCockpitChrome(enabled: Boolean) {
        viewModelScope.launch {
            app.userPreferencesRepository.setAutoHideCockpitChrome(enabled)
        }
    }

    fun setDriverName(name: String) {
        val cleaned = name.trim().take(30)
        app.voiceAlertManager.driverName = cleaned
        viewModelScope.launch {
            app.userPreferencesRepository.setDriverName(cleaned)
        }
    }

    fun setWelcomeMessage(message: String) {
        val cleaned = message.trim().take(120)
        app.voiceAlertManager.welcomeMessage = cleaned
        viewModelScope.launch {
            app.userPreferencesRepository.setWelcomeMessage(cleaned)
        }
    }

    fun setSpeedLimitAlertEnabled(enabled: Boolean) {
        app.voiceAlertManager.isSpeedLimitAlertEnabled = enabled
        viewModelScope.launch {
            app.userPreferencesRepository.setSpeedLimitAlertEnabled(enabled)
        }
    }

    fun setWittyVoiceEnabled(enabled: Boolean) {
        app.voiceAlertManager.isWittyModeEnabled = enabled
        viewModelScope.launch {
            app.userPreferencesRepository.setWittyVoiceEnabled(enabled)
        }
    }

    fun testWittyRoadRemark() {
        app.voiceAlertManager.speakRandomWittyDemo()
    }

    private fun buildDrivingSnapshot(): DrivingContextSnapshot {
        val tel = telemetryState.value
        val prefs = userPreferences.value
        val weatherInfo = (weatherState.value as? WeatherUiState.Success)?.info?.takeIf { it.isFromRealLocation }
        val weatherText = weatherInfo?.let {
            "${it.locationName}, ${it.temperatureC}°C, ${it.conditionText}"
        }
        return DrivingContextSnapshot(
            driverName = prefs.driverName,
            speedKmh = tel.currentSpeedKmh.toInt(),
            speedLimitKmh = tel.speedLimitKmh,
            avgSpeedKmh = tel.avgSpeedKmh.toInt(),
            distanceKm = tel.distanceMeters / 1000.0,
            elapsedMinutes = (tel.elapsedSeconds / 60L).toInt(),
            slopePercent = tel.roadSlopePercent,
            weatherSummary = weatherText,
            carModel = prefs.carModelLabel.ifBlank { prefs.carBrandBadge.label },
            wittyMode = prefs.wittyVoiceEnabled,
            districtName = weatherInfo?.locationName
        )
    }

    fun requestGeminiRoadRemark() {
        runGeminiRequest { snapshot, onPartial ->
            geminiAssistant.streamRoadRemark(snapshot, onPartial)
        }
    }

    fun requestGeminiBriefing() {
        runGeminiRequest { snapshot, onPartial ->
            geminiAssistant.streamBriefing(snapshot, onPartial)
        }
    }

    fun askGeminiRoadAssistant(question: String) {
        val cleaned = question.trim()
        if (cleaned.isBlank()) return
        runGeminiRequest { snapshot, onPartial ->
            geminiAssistant.streamReply(cleaned, snapshot, onPartial)
        }
    }

    fun clearGeminiState() {
        geminiJob?.cancel()
        geminiJob = null
        _geminiState.value = GeminiAssistantUiState.Idle
    }

    private fun runGeminiRequest(
        block: suspend (DrivingContextSnapshot, (String) -> Unit) -> String
    ) {
        geminiJob?.cancel()
        val snapshot = buildDrivingSnapshot()
        geminiJob = viewModelScope.launch {
            _geminiState.value = GeminiAssistantUiState.Loading
            try {
                val reply = block(snapshot) { partial ->
                    if (partial.isNotBlank()) {
                        _geminiState.value = GeminiAssistantUiState.Streaming(partial)
                    }
                }
                if (reply.isNotBlank()) {
                    _geminiState.value = GeminiAssistantUiState.Success(reply)
                    app.voiceAlertManager.speakExternalRemark(reply, flush = true)
                } else {
                    _geminiState.value = GeminiAssistantUiState.Error(
                        "Gemini boş yanıt döndürdü. Lütfen tekrar deneyin."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("MainViewModel", "Gemini assistant timed out", e)
                _geminiState.value = GeminiAssistantUiState.Error(
                    "Bağlantı zaman aşımına uğradı. İnterneti kontrol edip tekrar deneyin."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MainViewModel", "Gemini assistant failed", e)
                val rawMessage = e.localizedMessage ?: "Gemini yanıtı alınamadı."
                val isTooManyAttempts = rawMessage.contains("too many attempts", ignoreCase = true) ||
                    rawMessage.contains("rate limit", ignoreCase = true) ||
                    rawMessage.contains("quota", ignoreCase = true) ||
                    rawMessage.contains("429")
                val isAppCheckError = rawMessage.contains("App Check", ignoreCase = true) ||
                    rawMessage.contains("attestation", ignoreCase = true) ||
                    rawMessage.contains("recaptcha", ignoreCase = true)
                when {
                    isTooManyAttempts -> {
                        _geminiState.value = GeminiAssistantUiState.Error(
                            "Çok fazla doğrulama denemesi yapıldı. Lütfen biraz bekleyip tekrar deneyin. Klasik sesli asistan ve hız uyarıları çalışmaya devam eder."
                        )
                    }
                    isAppCheckError -> {
                        // Do NOT call diagnoseAppCheck() here on release builds — it sends a second
                        // reCAPTCHA token request and quickly triggers the "Too many attempts" lockout.
                        val debugSecret = if (BuildConfig.DEBUG) getLocalAppCheckDebugToken(app) else null
                        val hint = if (BuildConfig.DEBUG && !debugSecret.isNullOrBlank()) {
                            "Güvenlik doğrulaması (debug) başarısız. Bu debug token'ı kopyalayıp Firebase Console > App Check > Manage debug tokens bölümüne ekleyin."
                        } else {
                            "Güvenlik doğrulaması şu anda tamamlanamadı. VPN veya özel DNS varsa kapatıp bir süre sonra tekrar deneyin. Klasik sesli asistan çalışmaya devam eder."
                        }
                        _geminiState.value = GeminiAssistantUiState.Error(
                            message = hint,
                            debugToken = debugSecret
                        )
                    }
                    else -> {
                        _geminiState.value = GeminiAssistantUiState.Error(rawMessage)
                    }
                }
            }
        }
    }

    fun testWelcomeGreeting(
        nameInput: String,
        messageInput: String = userPreferences.value.welcomeMessage
    ) {
        val cleanedName = nameInput.trim().take(30)
        val cleanedMsg = messageInput.trim().take(120)
        app.voiceAlertManager.driverName = cleanedName
        app.voiceAlertManager.welcomeMessage = cleanedMsg
        viewModelScope.launch {
            app.userPreferencesRepository.setDriverName(cleanedName)
            app.userPreferencesRepository.setWelcomeMessage(cleanedMsg)
        }
        val weatherInfo = (weatherState.value as? WeatherUiState.Success)?.info?.takeIf { it.isFromRealLocation }
        val parts = app.voiceAlertManager.buildDynamicWelcomeParts(
            rawName = cleanedName,
            rawCustomMessage = cleanedMsg,
            locationName = weatherInfo?.locationName,
            temperatureC = weatherInfo?.temperatureC,
            conditionText = weatherInfo?.conditionText,
            witty = userPreferences.value.wittyVoiceEnabled
        )
        app.voiceAlertManager.speakTestGreetingParts(parts)
    }

    fun setGithubUpdateRepo(repo: String) {
        viewModelScope.launch {
            app.userPreferencesRepository.setGithubUpdateRepo(AppUpdateChecker.normalizeRepo(repo))
        }
    }

    private fun checkForAppUpdateSilentlyOnStartup() {
        viewModelScope.launch {
            if (!AppUpdateChecker.shouldRunAutoCheck(app)) return@launch
            val prefs = app.userPreferencesRepository.preferences.first()
            val repo = AppUpdateChecker.normalizeRepo(prefs.githubUpdateRepo)
            if (repo.isBlank()) return@launch
            AppUpdateChecker.markAutoCheckRan(app)
            val result = AppUpdateChecker.checkLatestGitHubRelease(
                rawRepo = repo,
                currentVersionName = BuildConfig.VERSION_NAME
            )
            if (result is AppUpdateUiState.UpdateAvailable) {
                _updateBannerDismissed.value = false
                _updateUiState.value = result
                AppUpdateChecker.maybeShowUpdateNotification(app, result.info)
            }
        }
    }

    fun checkForAppUpdate(repoInput: String) {
        val normalized = AppUpdateChecker.normalizeRepo(repoInput)
        viewModelScope.launch {
            app.userPreferencesRepository.setGithubUpdateRepo(normalized)
            AppUpdateChecker.markAutoCheckRan(app)
            _updateUiState.value = AppUpdateUiState.Checking
            val result = AppUpdateChecker.checkLatestGitHubRelease(
                rawRepo = normalized,
                currentVersionName = BuildConfig.VERSION_NAME
            )
            _updateUiState.value = result
            if (result is AppUpdateUiState.UpdateAvailable) {
                _updateBannerDismissed.value = false
                AppUpdateChecker.maybeShowUpdateNotification(app, result.info)
            }
        }
    }

    fun dismissUpdateBanner() {
        _updateBannerDismissed.value = true
    }

    fun clearUpdateState() {
        _updateUiState.value = AppUpdateUiState.Idle
    }

    fun exportSettingsBackup(uri: Uri) {
        viewModelScope.launch {
            _backupUiState.value = BackupUiState.Working
            _backupUiState.value = SettingsBackupManager.exportToUri(
                context = app,
                uri = uri,
                userPreferencesRepository = app.userPreferencesRepository,
                tvChannelRepository = app.tvChannelRepository,
                radioRepository = app.radioRepository
            )
        }
    }

    fun importSettingsBackup(uri: Uri) {
        viewModelScope.launch {
            _backupUiState.value = BackupUiState.Working
            _backupUiState.value = SettingsBackupManager.importFromUri(
                context = app,
                uri = uri,
                userPreferencesRepository = app.userPreferencesRepository,
                tvChannelRepository = app.tvChannelRepository,
                radioRepository = app.radioRepository
            )
        }
    }

    fun clearBackupState() {
        _backupUiState.value = BackupUiState.Idle
    }

    fun setEqualizerPreset(preset: EqualizerPreset) {
        viewModelScope.launch {
            app.userPreferencesRepository.setEqualizerPreset(preset)
        }
    }

    fun setAutoResumeRadio(enabled: Boolean) {
        viewModelScope.launch {
            app.userPreferencesRepository.setAutoResumeRadio(enabled)
        }
    }

    fun setBreakReminderMinutes(minutes: Int) {
        viewModelScope.launch {
            app.userPreferencesRepository.setBreakReminderMinutes(minutes)
        }
    }

    fun setOdometerKm(km: Double) {
        viewModelScope.launch {
            app.userPreferencesRepository.setOdometerKm(km)
        }
    }

    fun addMaintenanceReminder(title: String, category: String, dueDays: Int?, dueOdometerKm: Int?) {
        val dueMillis = dueDays?.let { System.currentTimeMillis() + it * 86_400_000L }
        viewModelScope.launch {
            app.garageRepository.addReminder(
                MaintenanceReminderEntity(
                    title = title,
                    category = category,
                    dueDateMillis = dueMillis,
                    dueOdometerKm = dueOdometerKm
                )
            )
        }
    }

    fun toggleMaintenanceReminder(reminder: MaintenanceReminderEntity) {
        viewModelScope.launch {
            app.garageRepository.toggleReminderCompleted(reminder)
        }
    }

    fun deleteMaintenanceReminder(id: Long) {
        viewModelScope.launch {
            app.garageRepository.deleteReminder(id)
        }
    }

    fun addFuelLog(litersOrKwh: Double, totalCost: Double, odometerKm: Int?, stationName: String) {
        viewModelScope.launch {
            app.garageRepository.addFuelLog(
                FuelLogEntity(
                    fuelType = userPreferences.value.vehicleProfile.fuelType.label,
                    litersOrKwh = litersOrKwh,
                    totalCost = totalCost,
                    odometerKm = odometerKm,
                    stationName = stationName
                )
            )
            if (odometerKm != null && odometerKm > userPreferences.value.odometerKm) {
                app.userPreferencesRepository.setOdometerKm(odometerKm.toDouble())
            }
        }
    }

    fun deleteFuelLog(id: Long) {
        viewModelScope.launch {
            app.garageRepository.deleteFuelLog(id)
        }
    }

    fun dropRoutePin(category: String, label: String) {
        val lat = telemetryState.value.lastLatitude ?: return
        val lon = telemetryState.value.lastLongitude ?: return
        val tripId = telemetryState.value.activeTripId
        viewModelScope.launch {
            app.garageRepository.addRoutePin(
                RoutePinEntity(
                    tripId = tripId,
                    latitude = lat,
                    longitude = lon,
                    label = label,
                    category = category
                )
            )
        }
    }

    fun saveHomeHere() {
        val lat = telemetryState.value.lastLatitude ?: return
        val lon = telemetryState.value.lastLongitude ?: return
        viewModelScope.launch {
            val addr = GeocoderHelper.reverseGeocodeLabel(app, lat, lon)
            app.userPreferencesRepository.saveHomePlace(lat, lon, addr)
        }
    }

    fun clearHome() {
        viewModelScope.launch {
            app.userPreferencesRepository.clearHomePlace()
        }
    }

    fun saveWorkHere() {
        val lat = telemetryState.value.lastLatitude ?: return
        val lon = telemetryState.value.lastLongitude ?: return
        viewModelScope.launch {
            val addr = GeocoderHelper.reverseGeocodeLabel(app, lat, lon)
            app.userPreferencesRepository.saveWorkPlace(lat, lon, addr)
        }
    }

    fun clearWork() {
        viewModelScope.launch {
            app.userPreferencesRepository.clearWorkPlace()
        }
    }

    fun refreshNearbyPois(force: Boolean = true) {
        val lat = telemetryState.value.lastLatitude ?: return
        val lon = telemetryState.value.lastLongitude ?: return
        viewModelScope.launch {
            app.poiRepository.fetchNearbyPois(lat, lon, forceRefresh = force)
        }
    }

    fun startMotionSensors() {
        app.motionSensorTracker.start()
    }

    fun stopMotionSensors() {
        app.motionSensorTracker.stop()
    }

    fun resetPeakG() {
        app.motionSensorTracker.resetPeak()
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _sleepTimerRemainingSec.value = null
            return
        }
        val totalSec = minutes * 60
        _sleepTimerRemainingSec.value = totalSec
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining -= 1
                _sleepTimerRemainingSec.value = remaining
            }
            if (isActive && remaining <= 0) {
                radioController?.pause()
                _sleepTimerRemainingSec.value = 0
                delay(1200L)
                _sleepTimerRemainingSec.value = null
            }
        }
    }

    fun saveManualParkedCar() {
        app.telemetryHolder.saveManualParkedCar()
    }

    fun clearParkedCar() {
        viewModelScope.launch {
            app.userPreferencesRepository.clearParkedCar()
        }
    }

    fun backfillTripAddresses(trip: TripEntity, points: List<TrackPointEntity>) {
        if (points.isEmpty()) return
        viewModelScope.launch {
            val first = points.first()
            val last = points.last()
            val startAddr = trip.startAddress ?: GeocoderHelper.reverseGeocodeLabel(app, first.latitude, first.longitude)
            val endAddr = trip.endAddress ?: GeocoderHelper.reverseGeocodeLabel(app, last.latitude, last.longitude)
            if (startAddr != null || endAddr != null) {
                app.tripRepository.updateTripAddresses(trip.id, startAddr, endAddr)
            }
        }
    }

    fun refreshWeather(useGpsIfAvailable: Boolean = true) {
        viewModelScope.launch {
            val state = telemetryState.value
            if (useGpsIfAvailable && state.lastLatitude != null && state.lastLongitude != null) {
                app.weatherRepository.refreshForLocation(state.lastLatitude, state.lastLongitude)
            } else if (useGpsIfAvailable) {
                val deviceLoc = fetchBestDeviceLocation()
                if (deviceLoc != null) {
                    initialWeatherFetchedForGps = true
                    app.telemetryHolder.onLocationUpdate(deviceLoc)
                    app.weatherRepository.refreshForLocation(deviceLoc.latitude, deviceLoc.longitude)
                } else {
                    app.weatherRepository.refreshForLocation()
                }
            } else {
                app.weatherRepository.refreshForLocation()
            }
            checkWeatherHazardAlert()
        }
    }

    private fun checkWeatherHazardAlert() {
        val info = (weatherState.value as? WeatherUiState.Success)?.info ?: return
        val hazardousCode = info.weatherCode in setOf(45, 48, 51, 53, 55, 61, 63, 65, 71, 73, 75, 80, 81, 82, 95, 96, 99)
        if (hazardousCode || info.temperatureC <= 2 || info.windSpeedKmh >= 45) {
            app.voiceAlertManager.announceWeatherHazard(info.drivingAdvice)
        }
    }

    fun searchCity(query: String) {
        viewModelScope.launch {
            _citySearchError.value = null
            val ok = app.weatherRepository.searchAndSelectCity(query)
            if (!ok) {
                _citySearchError.value = "Şehir bulunamadı. Başka bir ad deneyin."
            }
        }
    }

    fun clearCitySearchError() {
        _citySearchError.value = null
    }

    fun selectChannel(channel: TvChannel) {
        _selectedChannelId.value = channel.id
    }

    fun toggleTvFavorite(channelId: String) {
        viewModelScope.launch {
            app.tvChannelRepository.toggleFavorite(channelId)
        }
    }

    fun addCustomChannel(name: String, category: String, url: String) {
        viewModelScope.launch {
            app.tvChannelRepository.addCustomChannel(name, category, url)
        }
    }

    fun removeCustomChannel(id: String) {
        viewModelScope.launch {
            app.tvChannelRepository.removeCustomChannel(id)
        }
    }

    fun clearCustomTvChannels() {
        viewModelScope.launch {
            app.tvChannelRepository.clearCustomChannels()
        }
    }

    fun importM3uFromUrl(url: String, mode: M3uTargetMode) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            _m3uImportState.value = M3uImportUiState.Error("Lütfen bir M3U veya M3U8 adresi girin.")
            return
        }
        viewModelScope.launch {
            _m3uImportState.value = M3uImportUiState.Loading
            val fetched = M3uParser.fetchM3uFromUrl(trimmed)
            fetched.onSuccess { text ->
                processAndSaveM3u(text, mode)
            }.onFailure { err ->
                _m3uImportState.value = M3uImportUiState.Error(
                    err.message ?: "M3U listesi indirilemedi."
                )
            }
        }
    }

    fun importM3uFromContent(rawText: String, mode: M3uTargetMode) {
        if (rawText.isBlank()) {
            _m3uImportState.value = M3uImportUiState.Error("M3U içeriği boş. Dosya seçin veya metin yapıştırın.")
            return
        }
        viewModelScope.launch {
            _m3uImportState.value = M3uImportUiState.Loading
            processAndSaveM3u(rawText, mode)
        }
    }

    fun clearM3uImportState() {
        _m3uImportState.value = M3uImportUiState.Idle
    }

    private suspend fun processAndSaveM3u(rawText: String, mode: M3uTargetMode) {
        val entries = withContext(Dispatchers.Default) {
            M3uParser.parseM3uContent(rawText)
        }
        if (entries.isEmpty()) {
            _m3uImportState.value = M3uImportUiState.Error(
                "Geçerli bir TV veya FM radyo akışı bulunamadı. Bağlantıların http/https olduğundan emin olun."
            )
            return
        }

        var tvResult = M3uBatchResult(0, 0)
        var radioResult = M3uBatchResult(0, 0)

        when (mode) {
            M3uTargetMode.TV_ONLY -> {
                tvResult = app.tvChannelRepository.addCustomChannelsBatch(entries)
            }
            M3uTargetMode.RADIO_ONLY -> {
                radioResult = app.radioRepository.addCustomStationsBatch(entries)
            }
            M3uTargetMode.AUTO -> {
                val (radioEntries, tvEntries) = entries.partition { it.isLikelyRadio }
                if (tvEntries.isNotEmpty()) {
                    tvResult = app.tvChannelRepository.addCustomChannelsBatch(tvEntries)
                }
                if (radioEntries.isNotEmpty()) {
                    radioResult = app.radioRepository.addCustomStationsBatch(radioEntries)
                }
            }
        }

        val totalAdded = tvResult.addedCount + radioResult.addedCount
        val totalSkipped = tvResult.skippedDuplicates + radioResult.skippedDuplicates

        if (totalAdded == 0 && totalSkipped > 0) {
            _m3uImportState.value = M3uImportUiState.Success(
                message = "Listedeki tüm kanallar ($totalSkipped adet) zaten ekli.",
                tvAdded = 0,
                radioAdded = 0
            )
            return
        }

        val parts = buildList {
            if (tvResult.addedCount > 0) add("${tvResult.addedCount} TV kanalı")
            if (radioResult.addedCount > 0) add("${radioResult.addedCount} FM radyo")
        }
        val baseMsg = "${parts.joinToString(" ve ")} eklendi."
        val finalMsg = if (totalSkipped > 0) {
            "$baseMsg ($totalSkipped tekrar atlandı)"
        } else {
            baseMsg
        }
        _m3uImportState.value = M3uImportUiState.Success(
            message = finalMsg,
            tvAdded = tvResult.addedCount,
            radioAdded = radioResult.addedCount
        )
    }

    fun loadRadioCountries(force: Boolean = false) {
        viewModelScope.launch {
            app.radioRepository.loadCountries(force = force)
        }
    }

    fun selectRadioCountry(country: RadioCountry) {
        viewModelScope.launch {
            app.radioRepository.selectCountry(country)
        }
    }

    fun backToRadioCountries() {
        app.radioRepository.clearSelectedCountry()
    }

    fun loadMoreRadioStations() {
        viewModelScope.launch {
            app.radioRepository.loadMoreCountryStations()
        }
    }

    fun searchRadioDirectory(query: String, countryCode: String? = null) {
        viewModelScope.launch {
            app.radioRepository.searchDirectoryStations(query, countryCode)
        }
    }

    fun toggleRadioFavorite(stationId: String) {
        viewModelScope.launch {
            app.radioRepository.toggleFavorite(stationId)
        }
    }

    fun toggleRadioFavoriteStation(station: RadioStation) {
        viewModelScope.launch {
            app.radioRepository.toggleFavorite(station)
        }
    }

    fun connectRadioControllerIfNeeded() {
        ensureRadioController()
    }

    fun playRadioStationWithQueue(station: RadioStation, queue: List<RadioStation>) {
        if (queue.isNotEmpty()) {
            app.radioRepository.setPlaybackQueue(queue)
        }
        playRadioStation(station)
    }

    fun playRadioStation(station: RadioStation) {
        _selectedRadioId.value = station.id
        _radioError.value = null
        _isRadioBuffering.value = true
        viewModelScope.launch {
            app.userPreferencesRepository.setLastRadioStationId(station.id)
        }
        ensureRadioController { controller ->
            runCatching {
                controller.setMediaItem(station.toMediaItem())
                controller.prepare()
                controller.play()
            }.onFailure { err ->
                _isRadioBuffering.value = false
                _isRadioPlaying.value = false
                _radioError.value = "Radyo açılamadı (${err.localizedMessage ?: "Geçersiz yayın adresi"})."
            }
        }
    }

    private fun resolveRadioStationById(stationId: String): RadioStation? {
        return directoryRadioStations.value.firstOrNull { it.id == stationId }
            ?: app.radioRepository.playbackQueue.value.firstOrNull { it.id == stationId }
            ?: radioStations.value.firstOrNull { it.id == stationId }
    }

    fun toggleRadioPlayPause() {
        val currentStation = resolveRadioStationById(_selectedRadioId.value)
            ?: directoryRadioStations.value.firstOrNull()
            ?: radioStations.value.firstOrNull()
            ?: return

        ensureRadioController { controller ->
            runCatching {
                val currentMediaId = controller.currentMediaItem?.mediaId
                if (controller.isPlaying) {
                    controller.pause()
                } else if (currentMediaId == currentStation.id && controller.playbackState != Player.STATE_IDLE) {
                    controller.play()
                } else {
                    _radioError.value = null
                    _isRadioBuffering.value = true
                    viewModelScope.launch {
                        app.userPreferencesRepository.setLastRadioStationId(currentStation.id)
                    }
                    controller.setMediaItem(currentStation.toMediaItem())
                    controller.prepare()
                    controller.play()
                }
            }.onFailure { err ->
                _isRadioBuffering.value = false
                _isRadioPlaying.value = false
                _radioError.value = "Radyo açılamadı (${err.localizedMessage ?: "Geçersiz yayın adresi"})."
            }
        }
    }

    fun playAdjacentRadio(stationsInView: List<RadioStation>, step: Int) {
        val pool = stationsInView.ifEmpty {
            app.radioRepository.playbackQueue.value.ifEmpty {
                directoryRadioStations.value.ifEmpty { radioStations.value }
            }
        }
        if (pool.isEmpty()) return
        val currentIndex = pool.indexOfFirst { it.id == _selectedRadioId.value }
        val nextIndex = if (currentIndex == -1) {
            0
        } else {
            Math.floorMod(currentIndex + step, pool.size)
        }
        playRadioStation(pool[nextIndex])
    }

    fun addCustomRadio(name: String, category: String, country: String, url: String) {
        viewModelScope.launch {
            app.radioRepository.addCustomStation(name, category, country, url)
        }
    }

    fun removeCustomRadio(id: String) {
        viewModelScope.launch {
            app.radioRepository.removeCustomStation(id)
        }
    }

    fun clearCustomRadioStations() {
        viewModelScope.launch {
            app.radioRepository.clearCustomStations()
        }
    }

    private fun ensureRadioController(onReady: ((MediaController) -> Unit)? = null) {
        val existing = radioController
        if (existing != null) {
            onReady?.invoke(existing)
            return
        }
        if (onReady != null) {
            pendingControllerActions.add(onReady)
        }
        if (radioControllerFuture != null) return

        runCatching {
            val sessionToken = SessionToken(
                app,
                ComponentName(app, AutoMediaLibraryService::class.java)
            )
            val future = MediaController.Builder(app, sessionToken).buildAsync()
            radioControllerFuture = future
            future.addListener({
                runCatching {
                    val controller = future.get()
                    radioController = controller
                    controller.addListener(radioPlayerListener)
                    _isRadioPlaying.value = controller.isPlaying
                    _isRadioBuffering.value = controller.playbackState == Player.STATE_BUFFERING
                    controller.currentMediaItem?.mediaId?.let { id ->
                        if (radioStations.value.any { it.id == id }) {
                            _selectedRadioId.value = id
                        }
                    }
                    val queued = pendingControllerActions.toList()
                    pendingControllerActions.clear()
                    queued.forEach { action -> action(controller) }
                }.onFailure {
                    pendingControllerActions.clear()
                    _isRadioBuffering.value = false
                }
            }, MoreExecutors.directExecutor())
        }.onFailure {
            pendingControllerActions.clear()
            _isRadioBuffering.value = false
        }
    }

    fun confirmPassengerOverride() {
        _passengerConfirmed.value = true
    }

    fun resetPassengerOverride() {
        _passengerConfirmed.value = false
    }

    @SuppressLint("MissingPermission")
    fun startForegroundLocationUpdates() {
        if (passiveCallback != null) return
        val hasFine = ContextCompat.checkSelfPermission(
            app,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            app,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        fusedClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                app.telemetryHolder.onLocationUpdate(location)
                if (!initialWeatherFetchedForGps) {
                    initialWeatherFetchedForGps = true
                    viewModelScope.launch {
                        app.weatherRepository.refreshForLocation(location.latitude, location.longitude)
                    }
                }
                if (!initialPoiFetchedForGps) {
                    initialPoiFetchedForGps = true
                    viewModelScope.launch {
                        app.poiRepository.fetchNearbyPois(location.latitude, location.longitude, forceRefresh = false)
                    }
                }
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
            .setMinUpdateIntervalMillis(800L)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { loc ->
                    app.telemetryHolder.onLocationUpdate(loc)
                    if (!initialWeatherFetchedForGps) {
                        initialWeatherFetchedForGps = true
                        viewModelScope.launch {
                            app.weatherRepository.refreshForLocation(loc.latitude, loc.longitude)
                        }
                    }
                    if (!initialPoiFetchedForGps) {
                        initialPoiFetchedForGps = true
                        viewModelScope.launch {
                            app.poiRepository.fetchNearbyPois(loc.latitude, loc.longitude, forceRefresh = false)
                        }
                    }
                }
            }
        }
        passiveCallback = callback
        runCatching {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        }
    }

    fun stopForegroundLocationUpdates() {
        passiveCallback?.let {
            runCatching { fusedClient.removeLocationUpdates(it) }
            passiveCallback = null
        }
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        stopForegroundLocationUpdates()
        radioController?.removeListener(radioPlayerListener)
        radioControllerFuture?.let { MediaController.releaseFuture(it) }
        radioController = null
        radioControllerFuture = null
        super.onCleared()
    }
}
