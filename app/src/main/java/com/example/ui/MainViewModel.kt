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
import com.example.data.local.FuelType
import com.example.data.local.MapTileStyle
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.data.local.UserPreferences
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.location.GeocoderHelper
import com.example.location.TelemetryState
import com.example.media.AutoMediaLibraryService
import com.example.media.AutoMediaLibraryService.Companion.toMediaItem
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as YolDostuApplication
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(application)

    val telemetryState: StateFlow<TelemetryState> = app.telemetryHolder.state
    val weatherState: StateFlow<WeatherUiState> = app.weatherRepository.weatherState
    val userPreferences: StateFlow<UserPreferences> = app.userPreferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())
    val trips: StateFlow<List<TripEntity>> = app.tripRepository.allTrips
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

    private var passiveCallback: LocationCallback? = null
    private var initialWeatherFetchedForGps = false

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
        refreshWeather()
    }

    fun observeTrip(tripId: Long): Flow<TripEntity?> = app.tripRepository.observeTrip(tripId)

    fun observeTripPoints(tripId: Long): Flow<List<TrackPointEntity>> =
        app.tripRepository.observeTrackPoints(tripId)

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
        ensureRadioController { controller ->
            controller.setMediaItem(station.toMediaItem())
            controller.prepare()
            controller.play()
        }
    }

    fun toggleRadioPlayPause() {
        val currentStation = radioStations.value.firstOrNull { it.id == _selectedRadioId.value }
            ?: radioStations.value.firstOrNull()
            ?: return

        ensureRadioController { controller ->
            val currentMediaId = controller.currentMediaItem?.mediaId
            if (controller.isPlaying) {
                controller.pause()
            } else if (currentMediaId == currentStation.id && controller.playbackState != Player.STATE_IDLE) {
                controller.play()
            } else {
                _radioError.value = null
                _isRadioBuffering.value = true
                controller.setMediaItem(currentStation.toMediaItem())
                controller.prepare()
                controller.play()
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
            fusedClient.removeLocationUpdates(it)
            passiveCallback = null
        }
    }

    override fun onCleared() {
        stopForegroundLocationUpdates()
        radioController?.removeListener(radioPlayerListener)
        radioControllerFuture?.let { MediaController.releaseFuture(it) }
        radioController = null
        radioControllerFuture = null
        super.onCleared()
    }
}
