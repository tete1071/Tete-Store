package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.car.app.connection.CarConnection
import com.example.ai.GeminiRoadAssistant
import com.example.auto.mirror.PhoneAppsRepository
import com.example.auto.mirror.ScreenMirrorStateHolder
import com.example.data.local.GarageRepository
import com.example.data.local.TripRepository
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.YolDostuDatabase
import com.example.data.navigation.InAppNavigationManager
import com.example.data.poi.OverpassPoiRepository
import com.example.data.radio.RadioRepository
import com.example.data.tv.TvChannelRepository
import com.example.data.weather.WeatherRepository
import com.example.location.MotionSensorTracker
import com.example.location.TelemetryStateHolder
import com.example.location.VoiceAlertManager
import com.example.obd.ObdManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class YolDostuApplication : Application() {

    lateinit var database: YolDostuDatabase
        private set
    lateinit var tripRepository: TripRepository
        private set
    lateinit var garageRepository: GarageRepository
        private set
    lateinit var poiRepository: OverpassPoiRepository
        private set
    lateinit var motionSensorTracker: MotionSensorTracker
        private set
    lateinit var userPreferencesRepository: UserPreferencesRepository
        private set
    lateinit var weatherRepository: WeatherRepository
        private set
    lateinit var tvChannelRepository: TvChannelRepository
        private set
    lateinit var radioRepository: RadioRepository
        private set
    lateinit var voiceAlertManager: VoiceAlertManager
        private set
    lateinit var telemetryHolder: TelemetryStateHolder
        private set
    lateinit var screenMirrorHolder: ScreenMirrorStateHolder
        private set
    lateinit var phoneAppsRepository: PhoneAppsRepository
        private set
    lateinit var navigationManager: InAppNavigationManager
        private set
    lateinit var geminiRoadAssistant: GeminiRoadAssistant
        private set
    lateinit var obdManager: ObdManager
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()

        database = YolDostuDatabase.getInstance(this)
        tripRepository = TripRepository(database.tripDao())
        garageRepository = GarageRepository(database.garageDao())
        poiRepository = OverpassPoiRepository()
        motionSensorTracker = MotionSensorTracker(this)
        userPreferencesRepository = UserPreferencesRepository(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { userPreferencesRepository.ensureBronzeLuxeMigration() }
        }
        weatherRepository = WeatherRepository(this)
        tvChannelRepository = TvChannelRepository(this)
        radioRepository = RadioRepository(this)
        voiceAlertManager = VoiceAlertManager(this)
        geminiRoadAssistant = GeminiRoadAssistant(this)
        telemetryHolder = TelemetryStateHolder(
            context = this,
            tripRepository = tripRepository,
            userPreferencesRepository = userPreferencesRepository,
            voiceAlertManager = voiceAlertManager
        )
        telemetryHolder.restoreActiveTripIfNeeded()
        screenMirrorHolder = ScreenMirrorStateHolder()
        phoneAppsRepository = PhoneAppsRepository(this)
        navigationManager = InAppNavigationManager(
            telemetryHolder = telemetryHolder,
            userPreferencesRepository = userPreferencesRepository,
            voiceAlertManager = voiceAlertManager
        )
        obdManager = ObdManager(
            context = this,
            telemetryHolder = telemetryHolder,
            voiceAlertManager = voiceAlertManager,
            userPreferencesRepository = userPreferencesRepository,
            garageRepository = garageRepository,
            poiRepository = poiRepository,
            geminiRoadAssistant = geminiRoadAssistant
        )

        if (hasCarConnectionProvider(this)) {
            runCatching {
                CarConnection(this).type.observeForever { connectionType ->
                    telemetryHolder.updateAutoConnection(
                        connectionType == CarConnection.CONNECTION_TYPE_PROJECTION
                    )
                }
            }
        }
    }

    override fun onTerminate() {
        obdManager.disconnect(speakSummary = false)
        motionSensorTracker.stop()
        voiceAlertManager.shutdown()
        super.onTerminate()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val tripChannel = NotificationChannel(
                CHANNEL_TRIP_TRACKING,
                getString(R.string.notif_channel_trip_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_trip_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(tripChannel)

            val mirrorChannel = NotificationChannel(
                CHANNEL_SCREEN_MIRROR,
                getString(R.string.notif_channel_mirror_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_mirror_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(mirrorChannel)
        }
    }

    companion object {
        const val CHANNEL_TRIP_TRACKING = "trip_tracking_channel"
        const val CHANNEL_SCREEN_MIRROR = "screen_mirror_channel"
        private const val CAR_CONNECTION_AUTHORITY = "androidx.car.app.connection"

        fun hasCarConnectionProvider(context: android.content.Context): Boolean {
            return runCatching {
                context.packageManager.resolveContentProvider(CAR_CONNECTION_AUTHORITY, 0) != null
            }.getOrDefault(false)
        }
    }
}
