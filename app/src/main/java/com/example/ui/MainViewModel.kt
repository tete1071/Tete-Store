package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.YolDostuApplication
import com.example.ai.AiChatMessage
import com.example.ai.AiUiState
import com.example.ai.AssistantAction
import com.example.ai.VoiceListenState
import com.example.data.local.CockpitThemePreset
import com.example.data.local.EqualizerPreset
import com.example.data.local.FuelLogEntity
import com.example.data.local.FuelType
import com.example.data.local.MaintenanceReminderEntity
import com.example.data.local.MapTileStyle
import com.example.data.local.RoutePinEntity
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.data.local.UserPreferences
import com.example.data.poi.PoiUiState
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
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    val aiMessages: StateFlow<List<AiChatMessage>> = app.aiAssistantStateHolder.messages
    val aiUiState: StateFlow<AiUiState> = app.aiAssistantStateHolder.uiState
    val aiVoiceListenState: StateFlow<VoiceListenState> = app.aiAssistantStateHolder.voiceListenState
    val isAiSpeaking: StateFlow<Boolean> = app.aiAssistantStateHolder.isSpeaking
    val aiAutoSpeakReplies: StateFlow<Boolean> = app.aiAssistantStateHolder.autoSpeakReplies
    val aiHandsFreeMode: StateFlow<Boolean> = app.aiAssistantStateHolder.handsFreeMode

    private val _aiNavigationEvents = MutableSharedFlow<AssistantAction>(extraBufferCapacity = 4)
    val aiNavigationEvents: SharedFlow<AssistantAction> = _aiNavigationEvents.asSharedFlow()

    private var lastAiPrompt: String? = null
    private var wasSpeakingForHandsFree = false

    init {
        refreshWeather()
        viewModelScope.launch {
            isAiSpeaking.collect { speaking ->
                val justFinished = wasSpeakingForHandsFree && !speaking
                wasSpeakingForHandsFree = speaking
                if (justFinished &&
                    aiHandsFreeMode.value &&
                    aiUiState.value is AiUiState.Idle &&
                    aiVoiceListenState.value !is VoiceListenState.Listening
                ) {
                    val hasMic = ContextCompat.checkSelfPermission(
                        app,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        delay(380L)
                        if (aiHandsFreeMode.value &&
                            !isAiSpeaking.value &&
                            aiUiState.value is AiUiState.Idle
                        ) {
                            startAiVoiceListening()
                        }
                    }
                }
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

    fun setThemePreset(preset: CockpitThemePreset) {
        viewModelScope.launch {
            app.userPreferencesRepository.setThemePreset(preset)
        }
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

    fun toggleRadioFavorite(stationId: String) {
        viewModelScope.launch {
            app.radioRepository.toggleFavorite(stationId)
        }
    }

    fun connectRadioControllerIfNeeded() {
        ensureRadioController()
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

    fun toggleRadioPlayPause() {
        val currentStation = radioStations.value.firstOrNull { it.id == _selectedRadioId.value }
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
        val pool = stationsInView.ifEmpty { radioStations.value }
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

    fun sendAiPrompt(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        lastAiPrompt = trimmed
        val activeStation = radioStations.value.firstOrNull { it.id == _selectedRadioId.value }
            ?: radioStations.value.firstOrNull()
        viewModelScope.launch {
            app.aiAssistantStateHolder.submitPrompt(
                rawPrompt = trimmed,
                telemetry = telemetryState.value,
                weatherState = weatherState.value,
                poiState = poiState.value,
                activeRadioName = activeStation?.name,
                isRadioPlaying = _isRadioPlaying.value,
                availableRadioNames = radioStations.value.map { it.name },
                executeAction = { action, param -> executeAiAction(action, param) }
            )
        }
    }

    fun retryLastAiPrompt() {
        val prompt = lastAiPrompt ?: return
        app.aiAssistantStateHolder.dismissError()
        sendAiPrompt(prompt)
    }

    fun startAiVoiceListening() {
        app.aiAssistantStateHolder.stopSpeaking()
        app.voiceChatController.startListening { spokenText ->
            sendAiPrompt(spokenText)
        }
    }

    fun stopAiVoiceListening() {
        app.voiceChatController.stopListening()
    }

    fun toggleAiAutoSpeak() {
        app.aiAssistantStateHolder.toggleAutoSpeak()
    }

    fun toggleAiHandsFreeMode() {
        app.aiAssistantStateHolder.toggleHandsFreeMode()
    }

    fun stopAiSpeaking() {
        app.aiAssistantStateHolder.stopSpeaking()
    }

    fun clearAiConversation() {
        lastAiPrompt = null
        app.aiAssistantStateHolder.clearConversation()
    }

    fun dismissAiError() {
        app.aiAssistantStateHolder.dismissError()
    }

    private fun executeAiAction(action: AssistantAction, param: String?): String? {
        return when (action) {
            AssistantAction.NONE -> null
            AssistantAction.PLAY_RADIO -> {
                val query = param?.trim().orEmpty()
                val match = if (query.isNotEmpty()) {
                    radioStations.value.firstOrNull { it.name.contains(query, ignoreCase = true) }
                        ?: radioStations.value.firstOrNull { it.category.contains(query, ignoreCase = true) }
                } else {
                    null
                }
                val target = match
                    ?: radioStations.value.firstOrNull { it.id == _selectedRadioId.value }
                    ?: radioStations.value.firstOrNull()
                if (target != null) {
                    playRadioStation(target)
                    "${target.name} çalınıyor"
                } else {
                    null
                }
            }
            AssistantAction.PAUSE_RADIO -> {
                radioController?.pause()
                "Radyo duraklatıldı"
            }
            AssistantAction.NEXT_RADIO -> {
                playAdjacentRadio(radioStations.value, step = 1)
                "Sonraki radyo"
            }
            AssistantAction.PREV_RADIO -> {
                playAdjacentRadio(radioStations.value, step = -1)
                "Önceki radyo"
            }
            AssistantAction.START_TRIP -> {
                if (!telemetryState.value.isTracking) {
                    toggleTripRecording()
                }
                "Yol kaydı başlatıldı"
            }
            AssistantAction.STOP_TRIP -> {
                if (telemetryState.value.isTracking) {
                    toggleTripRecording()
                }
                "Yol kaydı durduruldu"
            }
            AssistantAction.DROP_PIN -> {
                val label = param?.takeIf { it.isNotBlank() } ?: "Mola"
                val category = if (label.contains("radar", ignoreCase = true)) "RADAR" else "BREAK"
                dropRoutePin(category, label)
                if (telemetryState.value.lastLatitude != null) {
                    "$label iğnesi bırakıldı"
                } else {
                    "GPS bekleniyor (iğne kaydedilemedi)"
                }
            }
            AssistantAction.SAVE_PARKED_CAR -> {
                saveManualParkedCar()
                "Park konumu kaydedildi"
            }
            AssistantAction.OPEN_WEATHER -> {
                _aiNavigationEvents.tryEmit(action)
                "Hava Durumu açılıyor"
            }
            AssistantAction.OPEN_RADIO -> {
                _aiNavigationEvents.tryEmit(action)
                "Radyo ekranı açılıyor"
            }
            AssistantAction.OPEN_TV -> {
                _aiNavigationEvents.tryEmit(action)
                "Canlı TV açılıyor"
            }
            AssistantAction.OPEN_YOUTUBE -> {
                _aiNavigationEvents.tryEmit(action)
                "YouTube açılıyor"
            }
            AssistantAction.OPEN_YT_MUSIC -> {
                _aiNavigationEvents.tryEmit(action)
                "YT Music açılıyor"
            }
            AssistantAction.OPEN_POIS -> {
                _aiNavigationEvents.tryEmit(action)
                "Yakın İstasyonlar açılıyor"
            }
            AssistantAction.OPEN_GARAGE -> {
                _aiNavigationEvents.tryEmit(action)
                "Garaj & Bakım açılıyor"
            }
            AssistantAction.OPEN_HUD -> {
                _aiNavigationEvents.tryEmit(action)
                "HUD Modu açılıyor"
            }
            AssistantAction.OPEN_EMERGENCY -> {
                _aiNavigationEvents.tryEmit(action)
                "Acil 112 ekranı açılıyor"
            }
        }
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        stopForegroundLocationUpdates()
        app.voiceChatController.stopListening()
        radioController?.removeListener(radioPlayerListener)
        radioControllerFuture?.let { MediaController.releaseFuture(it) }
        radioController = null
        radioControllerFuture = null
        super.onCleared()
    }
}
