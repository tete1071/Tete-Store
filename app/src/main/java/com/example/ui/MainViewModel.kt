package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.YolDostuApplication
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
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
    val trips: StateFlow<List<TripEntity>> = app.tripRepository.allTrips
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tvChannels: StateFlow<List<TvChannel>> = app.tvChannelRepository.channels
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            app.tvChannelRepository.builtInChannels
        )

    private val _selectedChannelId = MutableStateFlow(app.tvChannelRepository.builtInChannels.first().id)
    val selectedChannelId: StateFlow<String> = _selectedChannelId.asStateFlow()

    private val _passengerConfirmed = MutableStateFlow(false)
    val passengerConfirmed: StateFlow<Boolean> = _passengerConfirmed.asStateFlow()

    private val _citySearchError = MutableStateFlow<String?>(null)
    val citySearchError: StateFlow<String?> = _citySearchError.asStateFlow()

    private var passiveCallback: LocationCallback? = null
    private var initialWeatherFetchedForGps = false

    init {
        refreshWeather()
    }

    fun observeTrip(tripId: Long): Flow<TripEntity?> = app.tripRepository.observeTrip(tripId)

    fun observeTripPoints(tripId: Long): Flow<List<TrackPointEntity>> =
        app.tripRepository.observeTrackPoints(tripId)

    fun toggleTripRecording() {
        app.telemetryHolder.toggleTripRecording()
    }

    fun deleteTrip(tripId: Long) {
        viewModelScope.launch {
            app.tripRepository.deleteTrip(tripId)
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
        super.onCleared()
    }
}
