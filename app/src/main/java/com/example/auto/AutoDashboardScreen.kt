package com.example.auto

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Tab
import androidx.car.app.model.TabContents
import androidx.car.app.model.TabTemplate
import androidx.car.app.model.Template
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.YolDostuApplication
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.media.AutoMediaLibraryService
import com.example.media.AutoMediaLibraryService.Companion.toMediaItem
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class AutoDashboardScreen(
    carContext: CarContext,
    private val app: YolDostuApplication
) : Screen(carContext), DefaultLifecycleObserver {

    private var activeTabId: String = TAB_SPEED
    private var telemetry: TelemetryState = app.telemetryHolder.state.value
    private var weatherState: WeatherUiState = app.weatherRepository.weatherState.value
    private var channels: List<TvChannel> = app.tvChannelRepository.builtInChannels
    private var radioStations: List<RadioStation> = app.radioRepository.builtInStations
    private var activeMediaName: String? = null

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var collectJob: Job? = null
    private var lastInvalidationTime: Long = 0L

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        val sessionToken = SessionToken(
            carContext,
            ComponentName(carContext, AutoMediaLibraryService::class.java)
        )
        val future = MediaController.Builder(carContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                mediaController = future.get()
                activeMediaName = mediaController?.currentMediaItem?.mediaMetadata?.title?.toString()
                invalidateSafe()
            }
        }, MoreExecutors.directExecutor())

        collectJob?.cancel()
        collectJob = lifecycleScope.launch {
            launch {
                app.telemetryHolder.state.collect { state ->
                    telemetry = state
                    throttledInvalidate()
                }
            }
            launch {
                app.weatherRepository.weatherState.collect { state ->
                    weatherState = state
                    invalidateSafe()
                }
            }
            launch {
                app.tvChannelRepository.channels.collect { list ->
                    channels = list
                    invalidateSafe()
                }
            }
            launch {
                app.radioRepository.stations.collect { list ->
                    radioStations = list
                    invalidateSafe()
                }
            }
            launch {
                app.weatherRepository.refreshForLocation(
                    telemetry.lastLatitude,
                    telemetry.lastLongitude
                )
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        collectJob?.cancel()
        collectJob = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun throttledInvalidate() {
        val now = System.currentTimeMillis()
        if (now - lastInvalidationTime >= 1000L) {
            lastInvalidationTime = now
            invalidate()
        }
    }

    private fun invalidateSafe() {
        lastInvalidationTime = System.currentTimeMillis()
        invalidate()
    }

    override fun onGetTemplate(): Template {
        return if (carContext.carAppApiLevel >= 6) {
            buildTabTemplate()
        } else {
            buildFallbackMenuTemplate()
        }
    }

    private fun buildTabTemplate(): Template {
        val speedIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_car_speed)
        ).build()
        val weatherIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_car_weather)
        ).build()
        val radioIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_car_radio)
        ).build()
        val tvIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_car_tv)
        ).build()

        val embeddedTemplate = when (activeTabId) {
            TAB_WEATHER -> buildWeatherListTemplate(includeHeader = false)
            TAB_RADIO -> buildRadioCategoryListTemplate(includeHeader = false)
            TAB_TV -> buildTvListTemplate(includeHeader = false)
            else -> buildSpeedPaneTemplate(includeHeader = false)
        }

        return TabTemplate.Builder(object : TabTemplate.TabCallback {
            override fun onTabSelected(tabContentId: String) {
                activeTabId = tabContentId
                invalidateSafe()
            }
        })
            .setHeaderAction(Action.APP_ICON)
            .addTab(
                Tab.Builder()
                    .setTitle("Hız & Yol")
                    .setContentId(TAB_SPEED)
                    .setIcon(speedIcon)
                    .build()
            )
            .addTab(
                Tab.Builder()
                    .setTitle("Hava")
                    .setContentId(TAB_WEATHER)
                    .setIcon(weatherIcon)
                    .build()
            )
            .addTab(
                Tab.Builder()
                    .setTitle("Radyo")
                    .setContentId(TAB_RADIO)
                    .setIcon(radioIcon)
                    .build()
            )
            .addTab(
                Tab.Builder()
                    .setTitle("Canlı TV")
                    .setContentId(TAB_TV)
                    .setIcon(tvIcon)
                    .build()
            )
            .setActiveTabContentId(activeTabId)
            .setTabContents(TabContents.Builder(embeddedTemplate).build())
            .build()
    }

    private fun buildFallbackMenuTemplate(): Template {
        val listBuilder = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle("Anlık: ${telemetry.currentSpeedKmh.roundToInt()} km/s • Ort: ${telemetry.avgSpeedKmh.roundToInt()} km/s")
                    .addText("Maks: ${telemetry.maxSpeedKmh.roundToInt()} km/s • Mesafe: ${formatDistance(telemetry.distanceMeters)}")
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_SPEED))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Hava Durumu")
                    .addText(weatherSummaryLine())
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_WEATHER))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Dünya Radyoları")
                    .addText("Kategorilere ayrılmış dünya radyolarını dinle")
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_RADIO))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Canlı TV (Ses Modu)")
                    .addText("Araçta güvenli ses yayını için kanalları aç")
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_TV))
                    }
                    .build()
            )

        return ListTemplate.Builder()
            .setTitle("YolDostu")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(listBuilder.build())
            .build()
    }

    internal fun buildSpeedPaneTemplate(includeHeader: Boolean): PaneTemplate {
        val hasLocationPermission = ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                carContext,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val statusLabel = when {
            !hasLocationPermission -> "Telefondan konum izni verin (güvenli bir anda)"
            telemetry.isTracking -> "Rota Kaydı Aktif (${telemetry.pointCount} nokta)"
            else -> "Kayda Hazır"
        }

        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle("Anlık Hız: ${telemetry.currentSpeedKmh.roundToInt()} km/s")
                    .addText(statusLabel)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle("Ortalama: ${telemetry.avgSpeedKmh.roundToInt()} km/s  |  En Yüksek: ${telemetry.maxSpeedKmh.roundToInt()} km/s")
                    .addText("Mesafe: ${formatDistance(telemetry.distanceMeters)}  •  Süre: ${formatDuration(telemetry.elapsedSeconds)}")
                    .build()
            )

        val toggleAction = Action.Builder()
            .setTitle(if (telemetry.isTracking) "Kaydı Bitir" else "Kaydı Başlat")
            .setBackgroundColor(if (telemetry.isTracking) CarColor.RED else CarColor.PRIMARY)
            .setOnClickListener {
                if (!hasLocationPermission) {
                    CarToast.makeText(
                        carContext,
                        "Güvenli bir anda telefon ekranından konum izni verin.",
                        CarToast.LENGTH_LONG
                    ).show()
                } else {
                    app.telemetryHolder.toggleTripRecording()
                    invalidateSafe()
                }
            }
            .build()

        val refreshWeatherAction = Action.Builder()
            .setTitle("Hava Yenile")
            .setOnClickListener {
                lifecycleScope.launch {
                    app.weatherRepository.refreshForLocation(
                        telemetry.lastLatitude,
                        telemetry.lastLongitude
                    )
                }
                CarToast.makeText(carContext, "Hava durumu güncelleniyor", CarToast.LENGTH_SHORT).show()
            }
            .build()

        paneBuilder.addAction(toggleAction).addAction(refreshWeatherAction)

        val templateBuilder = PaneTemplate.Builder(paneBuilder.build())
        if (includeHeader) {
            templateBuilder.setTitle("Hız & Yol Kaydı").setHeaderAction(Action.BACK)
        }
        return templateBuilder.build()
    }

    internal fun buildWeatherListTemplate(includeHeader: Boolean): ListTemplate {
        val listBuilder = ItemList.Builder()
        when (val state = weatherState) {
            WeatherUiState.Loading -> {
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("Hava durumu yükleniyor...")
                        .addText("Konuma göre tahmin alınıyor")
                        .build()
                )
            }
            is WeatherUiState.Error -> {
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("Hava bilgisi alınamadı")
                        .addText(state.message)
                        .setOnClickListener {
                            lifecycleScope.launch {
                                app.weatherRepository.refreshForLocation(
                                    telemetry.lastLatitude,
                                    telemetry.lastLongitude
                                )
                            }
                        }
                        .build()
                )
            }
            is WeatherUiState.Success -> {
                val info = state.info
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("${info.locationName}: ${info.temperatureC}°C • ${info.conditionText}")
                        .addText("Hissedilen ${info.feelsLikeC}°C • Rüzgar ${info.windSpeedKmh} km/s • Nem %${info.humidityPercent}")
                        .build()
                )
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("Sürüş Koşulu")
                        .addText(info.drivingAdvice)
                        .build()
                )
                info.hourly.take(4).forEach { hour ->
                    listBuilder.addItem(
                        Row.Builder()
                            .setTitle("${hour.timeLabel} — ${hour.tempC}°C")
                            .addText("${hour.conditionText} • Yağış %${hour.precipChance}")
                            .build()
                    )
                }
            }
        }

        val builder = ListTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle("Hava Durumu").setHeaderAction(Action.BACK)
        }
        return builder.build()
    }

    internal fun buildRadioCategoryListTemplate(includeHeader: Boolean): ListTemplate {
        val grouped = radioStations.groupBy { it.category }
        val listBuilder = ItemList.Builder()
        val maxCategories = if (mediaController?.isPlaying == true) 5 else 6

        if (mediaController?.isPlaying == true) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Durdur: ${activeMediaName.orEmpty()}")
                    .addText("Çalan radyo veya ses yayınını duraklat")
                    .setOnClickListener {
                        mediaController?.pause()
                        activeMediaName = null
                        invalidateSafe()
                    }
                    .build()
            )
        }

        grouped.entries.take(maxCategories).forEach { (category, stationsInCat) ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(category)
                    .addText("${stationsInCat.size} radyo istasyonu")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(
                            AutoRadioCategoryScreen(
                                carContext = carContext,
                                category = category,
                                stations = stationsInCat,
                                activeMediaName = activeMediaName,
                                onSelectStation = { station ->
                                    playRadioStation(station)
                                }
                            )
                        )
                    }
                    .build()
            )
        }

        val builder = ListTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle("Dünya Radyoları").setHeaderAction(Action.BACK)
        }
        return builder.build()
    }

    internal fun buildTvListTemplate(includeHeader: Boolean): ListTemplate {
        val listBuilder = ItemList.Builder()
        listBuilder.addItem(
            Row.Builder()
                .setTitle("Güvenli Araç Ses Modu")
                .addText(
                    activeMediaName?.let { "Şu an çalıyor: $it" }
                        ?: "Sürüş sırasında video yerine canlı ses yayını oynatılır."
                )
                .build()
        )

        channels.take(4).forEach { channel ->
            val isPlayingThis = activeMediaName == channel.name && mediaController?.isPlaying == true
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(if (isPlayingThis) "▶ ${channel.name}" else channel.name)
                    .addText("${channel.category} • Canlı Ses Yayını")
                    .setOnClickListener {
                        playAudioChannel(channel)
                    }
                    .build()
            )
        }

        if (mediaController?.isPlaying == true) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Yayını Durdur")
                    .addText("Canlı ses yayınını kapat")
                    .setOnClickListener {
                        mediaController?.pause()
                        activeMediaName = null
                        invalidateSafe()
                    }
                    .build()
            )
        }

        val builder = ListTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle("Canlı TV (Ses)").setHeaderAction(Action.BACK)
        }
        return builder.build()
    }

    private fun playAudioChannel(channel: TvChannel) {
        val controller = mediaController
        if (controller == null) {
            CarToast.makeText(carContext, "Ses oynatıcı hazırlanıyor...", CarToast.LENGTH_SHORT).show()
            return
        }
        controller.setMediaItem(channel.toMediaItem())
        controller.prepare()
        controller.play()
        activeMediaName = channel.name
        CarToast.makeText(carContext, "${channel.name} ses yayını başlatıldı", CarToast.LENGTH_SHORT).show()
        invalidateSafe()
    }

    private fun playRadioStation(station: RadioStation) {
        val controller = mediaController
        if (controller == null) {
            CarToast.makeText(carContext, "Radyo oynatıcı hazırlanıyor...", CarToast.LENGTH_SHORT).show()
            return
        }
        controller.setMediaItem(station.toMediaItem())
        controller.prepare()
        controller.play()
        activeMediaName = station.name
        CarToast.makeText(carContext, "${station.name} çalınıyor", CarToast.LENGTH_SHORT).show()
        invalidateSafe()
    }

    private fun weatherSummaryLine(): String = when (val state = weatherState) {
        WeatherUiState.Loading -> "Hava verisi yükleniyor..."
        is WeatherUiState.Error -> "Bağlantı bekleniyor"
        is WeatherUiState.Success -> "${state.info.locationName}: ${state.info.temperatureC}°C, ${state.info.conditionText}"
    }

    companion object {
        const val TAB_SPEED = "tab_speed"
        const val TAB_WEATHER = "tab_weather"
        const val TAB_RADIO = "tab_radio"
        const val TAB_TV = "tab_tv"

        fun formatDistance(meters: Double): String {
            return if (meters < 1000.0) {
                "${meters.roundToInt()} m"
            } else {
                String.format(Locale.forLanguageTag("tr-TR"), "%.2f km", meters / 1000.0)
            }
        }

        fun formatDuration(seconds: Long): String {
            val hrs = seconds / 3600
            val mins = (seconds % 3600) / 60
            val secs = seconds % 60
            return if (hrs > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }
    }
}

class AutoRadioCategoryScreen(
    carContext: CarContext,
    private val category: String,
    private val stations: List<RadioStation>,
    private var activeMediaName: String?,
    private val onSelectStation: (RadioStation) -> Unit
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()
        stations.take(6).forEach { station ->
            val isSelected = activeMediaName == station.name
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(if (isSelected) "▶ ${station.name}" else station.name)
                    .addText("${station.country} • ${station.genre}")
                    .setOnClickListener {
                        activeMediaName = station.name
                        onSelectStation(station)
                        invalidate()
                    }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setTitle(category)
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }
}

class AutoDetailScreen(
    carContext: CarContext,
    private val app: YolDostuApplication,
    private val mode: String
) : Screen(carContext) {
    private val helper = AutoDashboardScreen(carContext, app)

    override fun onGetTemplate(): Template {
        return when (mode) {
            AutoDashboardScreen.TAB_WEATHER -> helper.buildWeatherListTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_RADIO -> helper.buildRadioCategoryListTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_TV -> helper.buildTvListTemplate(includeHeader = true)
            else -> helper.buildSpeedPaneTemplate(includeHeader = true)
        }
    }
}
