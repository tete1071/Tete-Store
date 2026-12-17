package com.example.auto

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Tab
import androidx.car.app.model.TabContents
import androidx.car.app.model.TabTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.YolDostuApplication
import com.example.data.radio.RadioRepository
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.media.AutoMediaLibraryService
import com.example.media.AutoMediaLibraryService.Companion.toMediaItem
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class AutoDashboardScreen(
    carContext: CarContext,
    private val app: YolDostuApplication,
    private val surfaceState: MutableStateFlow<AutoSurfaceState>? = null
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
        return when {
            carContext.carAppApiLevel >= 7 && surfaceState != null -> buildMapCockpitTemplate()
            carContext.carAppApiLevel >= 6 -> buildTabTemplate()
            else -> buildFallbackMenuTemplate()
        }
    }

    private fun tintedIcon(@DrawableRes resId: Int, color: CarColor? = null): CarIcon {
        val builder = CarIcon.Builder(IconCompat.createWithResource(carContext, resId))
        if (color != null) {
            builder.setTint(color)
        }
        return builder.build()
    }

    private fun selectTab(tabId: String) {
        activeTabId = tabId
        surfaceState?.update { current ->
            current.copy(
                activeTabId = tabId,
                isTvVideoActive = if (tabId == TAB_TV) current.isTvVideoActive else false
            )
        }
        invalidateSafe()
    }

    private fun buildMapCockpitTemplate(): Template {
        val contentTemplate: Template = when (activeTabId) {
            TAB_WEATHER -> buildWeatherListTemplate(includeHeader = true, title = "Hava Durumu", headerAction = Action.APP_ICON)
            TAB_RADIO -> buildRadioCategoryGridTemplate(includeHeader = true, title = "Dünya Radyoları", headerAction = Action.APP_ICON)
            TAB_TV -> buildTvGridTemplate(includeHeader = true, title = "Canlı TV", headerAction = Action.APP_ICON)
            else -> buildSpeedPaneTemplate(includeHeader = true, title = "YolDostu • Km", headerAction = Action.APP_ICON)
        }

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Km")
                    .setIcon(tintedIcon(R.drawable.ic_car_speed, if (activeTabId == TAB_SPEED) CarColor.PRIMARY else null))
                    .setOnClickListener { selectTab(TAB_SPEED) }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Radyo")
                    .setIcon(tintedIcon(R.drawable.ic_car_radio, if (activeTabId == TAB_RADIO) CarColor.GREEN else null))
                    .setOnClickListener { selectTab(TAB_RADIO) }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Canlı TV")
                    .setIcon(tintedIcon(R.drawable.ic_car_tv, if (activeTabId == TAB_TV) CarColor.RED else null))
                    .setOnClickListener { selectTab(TAB_TV) }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Hava")
                    .setIcon(tintedIcon(R.drawable.ic_car_weather, if (activeTabId == TAB_WEATHER) CarColor.YELLOW else null))
                    .setOnClickListener { selectTab(TAB_WEATHER) }
                    .build()
            )
            .build()

        return MapWithContentTemplate.Builder()
            .setContentTemplate(contentTemplate)
            .setActionStrip(actionStrip)
            .build()
    }

    private fun buildTabTemplate(): Template {
        val embeddedTemplate = when (activeTabId) {
            TAB_WEATHER -> buildWeatherListTemplate(includeHeader = false)
            TAB_RADIO -> buildRadioCategoryGridTemplate(includeHeader = false)
            TAB_TV -> buildTvGridTemplate(includeHeader = false)
            else -> buildSpeedPaneTemplate(includeHeader = false)
        }

        return TabTemplate.Builder(object : TabTemplate.TabCallback {
            override fun onTabSelected(tabContentId: String) {
                selectTab(tabContentId)
            }
        })
            .setHeaderAction(Action.APP_ICON)
            .addTab(
                Tab.Builder()
                    .setTitle("Hız & Yol")
                    .setContentId(TAB_SPEED)
                    .setIcon(tintedIcon(R.drawable.ic_car_speed))
                    .build()
            )
            .addTab(
                Tab.Builder()
                    .setTitle("Hava")
                    .setContentId(TAB_WEATHER)
                    .setIcon(tintedIcon(R.drawable.ic_car_weather))
                    .build()
            )
            .addTab(
                Tab.Builder()
                    .setTitle("Radyo")
                    .setContentId(TAB_RADIO)
                    .setIcon(tintedIcon(R.drawable.ic_car_radio))
                    .build()
            )
            .addTab(
                Tab.Builder()
                    .setTitle("Canlı TV")
                    .setContentId(TAB_TV)
                    .setIcon(tintedIcon(R.drawable.ic_car_tv))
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
                    .setImage(tintedIcon(R.drawable.ic_car_speed, CarColor.PRIMARY), Row.IMAGE_TYPE_ICON)
                    .setTitle("Anlık: ${telemetry.currentSpeedKmh.roundToInt()} km/s • Ort: ${telemetry.avgSpeedKmh.roundToInt()} km/s")
                    .addText("Maks: ${telemetry.maxSpeedKmh.roundToInt()} km/s • Mesafe: ${formatDistance(telemetry.distanceMeters)}")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_SPEED))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_weather, CarColor.YELLOW), Row.IMAGE_TYPE_ICON)
                    .setTitle("Hava Durumu")
                    .addText(weatherSummaryLine())
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_WEATHER))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_radio, CarColor.GREEN), Row.IMAGE_TYPE_ICON)
                    .setTitle("Dünya Radyoları")
                    .addText("Kategorilere ayrılmış dünya radyoları")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_RADIO))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_tv, CarColor.BLUE), Row.IMAGE_TYPE_ICON)
                    .setTitle("Canlı TV (Ses Modu)")
                    .addText("Kanalları araçta canlı ses yayını olarak aç")
                    .setBrowsable(true)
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

    internal fun buildSpeedPaneTemplate(
        includeHeader: Boolean,
        title: String = "Hız & Yol Kaydı",
        headerAction: Action = Action.BACK
    ): PaneTemplate {
        val hasLocationPermission = ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                carContext,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val isOverLimit = telemetry.speedLimitKmh > 0 && telemetry.currentSpeedKmh > telemetry.speedLimitKmh
        val speedColor = when {
            isOverLimit || telemetry.currentSpeedKmh >= 120f -> CarColor.RED
            telemetry.currentSpeedKmh >= 80f -> CarColor.YELLOW
            else -> CarColor.PRIMARY
        }

        val statusLabel = when {
            !hasLocationPermission -> "Telefondan konum izni verin"
            isOverLimit -> "HIZ LİMİTİ (${telemetry.speedLimitKmh} km/s) AŞILDI!"
            telemetry.isTracking -> "Kayıt Aktif • ${telemetry.pointCount} nokta"
            else -> "Kayda Hazır • ${formatCompass(telemetry.bearingDegrees)}"
        }

        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_speed, speedColor), Row.IMAGE_TYPE_ICON)
                    .setTitle("${telemetry.currentSpeedKmh.roundToInt()} km/s  •  Ort ${telemetry.avgSpeedKmh.roundToInt()}")
                    .addText(statusLabel)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_route, CarColor.GREEN), Row.IMAGE_TYPE_ICON)
                    .setTitle("Maks ${telemetry.maxSpeedKmh.roundToInt()} km/s • ${formatDistance(telemetry.distanceMeters)}")
                    .addText("Süre: ${formatDuration(telemetry.elapsedSeconds)} • Rakım: ${telemetry.lastAltitudeMeters?.roundToInt()?.let { "$it m" } ?: "--"}")
                    .build()
            )

        val toggleAction = Action.Builder()
            .setTitle(if (telemetry.isTracking) "Kaydı Bitir" else "Kaydı Başlat")
            .setIcon(tintedIcon(if (telemetry.isTracking) R.drawable.ic_car_stop else R.drawable.ic_car_play))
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

        val limitLabel = if (telemetry.speedLimitKmh > 0) "Limit: ${telemetry.speedLimitKmh}" else "Limit: Kapalı"
        val limitAction = Action.Builder()
            .setTitle(limitLabel)
            .setOnClickListener {
                app.telemetryHolder.cycleSpeedLimit()
                val nextLimit = app.telemetryHolder.state.value.speedLimitKmh
                val msg = if (nextLimit > 0) "Hız limiti: $nextLimit km/s" else "Hız limiti uyarısı kapalı"
                CarToast.makeText(carContext, msg, CarToast.LENGTH_SHORT).show()
                invalidateSafe()
            }
            .build()

        paneBuilder.addAction(toggleAction).addAction(limitAction)

        val templateBuilder = PaneTemplate.Builder(paneBuilder.build())
        if (includeHeader) {
            templateBuilder.setTitle(title).setHeaderAction(headerAction)
        }
        return templateBuilder.build()
    }

    internal fun buildWeatherListTemplate(
        includeHeader: Boolean,
        title: String = "Hava Durumu",
        headerAction: Action = Action.BACK
    ): ListTemplate {
        val listBuilder = ItemList.Builder()
        when (val state = weatherState) {
            WeatherUiState.Loading -> {
                listBuilder.addItem(
                    Row.Builder()
                        .setImage(tintedIcon(R.drawable.ic_car_weather, CarColor.PRIMARY), Row.IMAGE_TYPE_ICON)
                        .setTitle("Hava durumu yükleniyor...")
                        .addText("Konuma göre tahmin alınıyor")
                        .build()
                )
            }
            is WeatherUiState.Error -> {
                listBuilder.addItem(
                    Row.Builder()
                        .setImage(tintedIcon(R.drawable.ic_car_weather, CarColor.RED), Row.IMAGE_TYPE_ICON)
                        .setTitle("Hava bilgisi alınamadı — Yenilemek için dokun")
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
                        .setImage(tintedIcon(R.drawable.ic_car_weather, CarColor.YELLOW), Row.IMAGE_TYPE_ICON)
                        .setTitle("${info.locationName}: ${info.temperatureC}°C • ${info.conditionText}")
                        .addText("Hissedilen ${info.feelsLikeC}°C • Rüzgar ${info.windSpeedKmh} km/s • Nem %${info.humidityPercent}")
                        .build()
                )
                listBuilder.addItem(
                    Row.Builder()
                        .setImage(tintedIcon(R.drawable.ic_car_route, CarColor.GREEN), Row.IMAGE_TYPE_ICON)
                        .setTitle("Sürüş Koşulu")
                        .addText(info.drivingAdvice)
                        .build()
                )
                info.hourly.take(4).forEach { hour ->
                    listBuilder.addItem(
                        Row.Builder()
                            .setImage(tintedIcon(R.drawable.ic_car_weather, CarColor.BLUE), Row.IMAGE_TYPE_ICON)
                            .setTitle("${hour.timeLabel} — ${hour.tempC}°C")
                            .addText("${hour.conditionText} • Yağış %${hour.precipChance}")
                            .build()
                    )
                }
            }
        }

        val builder = ListTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle(title).setHeaderAction(headerAction)
        }
        return builder.build()
    }

    internal fun buildRadioCategoryGridTemplate(
        includeHeader: Boolean,
        title: String = "Dünya Radyoları",
        headerAction: Action = Action.BACK
    ): GridTemplate {
        val grouped = radioStations.groupBy { it.category }
        val listBuilder = ItemList.Builder()
        val isPlaying = mediaController?.isPlaying == true
        val maxCategories = if (isPlaying) 5 else 6

        if (isPlaying) {
            listBuilder.addItem(
                GridItem.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_stop, CarColor.RED), GridItem.IMAGE_TYPE_ICON)
                    .setTitle("Yayını Durdur")
                    .setText(activeMediaName.orEmpty())
                    .setOnClickListener {
                        mediaController?.pause()
                        activeMediaName = null
                        invalidateSafe()
                    }
                    .build()
            )
        }

        grouped.entries.take(maxCategories).forEach { (category, stationsInCat) ->
            val (iconRes, tint) = radioCategoryVisual(category)
            listBuilder.addItem(
                GridItem.Builder()
                    .setImage(tintedIcon(iconRes, tint), GridItem.IMAGE_TYPE_ICON)
                    .setTitle(category)
                    .setText("${stationsInCat.size} radyo")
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

        val builder = GridTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle(title).setHeaderAction(headerAction)
        }
        return builder.build()
    }

    internal fun buildTvGridTemplate(
        includeHeader: Boolean,
        title: String = "Canlı TV",
        headerAction: Action = Action.BACK
    ): GridTemplate {
        val listBuilder = ItemList.Builder()
        val currentSurface = surfaceState?.value
        val hasSurfaceVideoSupport = surfaceState != null
        val isVideoActive = currentSurface?.isTvVideoActive == true
        val isAudioPlaying = mediaController?.isPlaying == true
        val isAnyPlaying = isVideoActive || isAudioPlaying
        val maxChannels = if (isAnyPlaying) 5 else 6

        if (isAnyPlaying) {
            listBuilder.addItem(
                GridItem.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_stop, CarColor.RED), GridItem.IMAGE_TYPE_ICON)
                    .setTitle(if (isVideoActive) "Videoyu Kapat" else "Sesi Durdur")
                    .setText(if (isVideoActive) currentSurface?.tvVideoChannel?.name.orEmpty() else activeMediaName.orEmpty())
                    .setOnClickListener {
                        surfaceState?.update { it.copy(isTvVideoActive = false) }
                        mediaController?.pause()
                        activeMediaName = null
                        invalidateSafe()
                    }
                    .build()
            )
        }

        channels.take(maxChannels).forEach { channel ->
            val isPlayingVideoThis = isVideoActive && currentSurface?.tvVideoChannel?.id == channel.id
            val isPlayingAudioThis = !isVideoActive && isAudioPlaying && activeMediaName == channel.name
            val isPlayingThis = isPlayingVideoThis || isPlayingAudioThis
            listBuilder.addItem(
                GridItem.Builder()
                    .setImage(
                        tintedIcon(
                            if (isPlayingThis) R.drawable.ic_car_play else R.drawable.ic_car_tv,
                            if (isPlayingThis) CarColor.GREEN else CarColor.PRIMARY
                        ),
                        GridItem.IMAGE_TYPE_ICON
                    )
                    .setTitle(channel.name)
                    .setText(
                        when {
                            isPlayingVideoThis -> "Görüntü Açık"
                            isPlayingAudioThis -> "Ses Açık"
                            hasSurfaceVideoSupport -> "${channel.category} • Görüntü"
                            else -> "${channel.category} • Ses"
                        }
                    )
                    .setOnClickListener {
                        if (hasSurfaceVideoSupport) {
                            mediaController?.pause()
                            surfaceState?.update {
                                it.copy(
                                    activeTabId = TAB_TV,
                                    tvVideoChannel = channel,
                                    isTvVideoActive = true
                                )
                            }
                            activeMediaName = channel.name
                            CarToast.makeText(carContext, "${channel.name} görüntü başlatılıyor", CarToast.LENGTH_SHORT).show()
                            invalidateSafe()
                        } else {
                            playAudioChannel(channel)
                        }
                    }
                    .build()
            )
        }

        val builder = GridTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle(title).setHeaderAction(headerAction)
        }
        return builder.build()
    }

    private fun radioCategoryVisual(category: String): Pair<Int, CarColor> = when (category) {
        RadioRepository.CAT_TURKEY -> R.drawable.ic_car_radio to CarColor.RED
        RadioRepository.CAT_NEWS -> R.drawable.ic_car_news to CarColor.BLUE
        RadioRepository.CAT_JAZZ -> R.drawable.ic_car_music to CarColor.YELLOW
        RadioRepository.CAT_CHILL -> R.drawable.ic_car_music to CarColor.GREEN
        RadioRepository.CAT_ROCK -> R.drawable.ic_car_radio to CarColor.PRIMARY
        RadioRepository.CAT_CLASSICAL -> R.drawable.ic_car_music to CarColor.SECONDARY
        else -> R.drawable.ic_car_news to CarColor.PRIMARY
    }

    private fun playAudioChannel(channel: TvChannel) {
        surfaceState?.update { it.copy(isTvVideoActive = false) }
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
        surfaceState?.update { it.copy(isTvVideoActive = false) }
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
            val icon = CarIcon.Builder(
                IconCompat.createWithResource(
                    carContext,
                    if (isSelected) R.drawable.ic_car_play else R.drawable.ic_car_radio
                )
            )
                .setTint(if (isSelected) CarColor.GREEN else CarColor.PRIMARY)
                .build()

            listBuilder.addItem(
                GridItem.Builder()
                    .setImage(icon, GridItem.IMAGE_TYPE_ICON)
                    .setTitle(station.name)
                    .setText(if (isSelected) "Çalıyor • ${station.country}" else station.country)
                    .setOnClickListener {
                        activeMediaName = station.name
                        onSelectStation(station)
                        invalidate()
                    }
                    .build()
            )
        }
        return GridTemplate.Builder()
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
            AutoDashboardScreen.TAB_RADIO -> helper.buildRadioCategoryGridTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_TV -> helper.buildTvGridTemplate(includeHeader = true)
            else -> helper.buildSpeedPaneTemplate(includeHeader = true)
        }
    }
}
