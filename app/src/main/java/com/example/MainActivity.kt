package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.car.app.connection.CarConnection
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.auto.mirror.MirrorPermissionActivity
import com.example.auto.mirror.ScreenMirrorService
import com.example.data.cloud.GoogleAuthManager
import com.example.data.poi.PoiUiState
import com.example.ui.MainViewModel
import com.google.firebase.FirebaseApp
import com.example.ui.screens.DriveDashboardScreen
import com.example.ui.screens.EmergencyCardScreen
import com.example.ui.screens.FullscreenMapScreen
import com.example.ui.screens.GarageAndFuelScreen
import com.example.ui.screens.HudMirrorScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.NearbyPoiScreen
import com.example.ui.screens.PerformanceAndSensorsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TripDetailScreen
import com.example.ui.screens.TripsScreen
import com.example.ui.screens.WeatherScreen
import com.example.ui.screens.WorldRadioScreen
import com.example.ui.screens.YouTubeMediaScreen
import com.example.ui.theme.YolDostuTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before setContent, ViewModels, or any Firebase operation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val app = application as YolDostuApplication
        if (YolDostuApplication.hasCarConnectionProvider(this)) {
            runCatching {
                CarConnection(this).type.observe(this) { connectionType ->
                    app.telemetryHolder.updateAutoConnection(
                        connectionType == CarConnection.CONNECTION_TYPE_PROJECTION
                    )
                }
            }
        }

        setContent {
            val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
            YolDostuTheme(darkTheme = true, themePreset = prefs.themePreset) {
                YolDostuApp(viewModel = viewModel)
            }
        }
    }
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private const val ROUTE_DRIVE = "drive"
private const val ROUTE_ROUTES = "routes"
private const val ROUTE_WEATHER = "weather"
private const val ROUTE_RADIO = "radio"
private const val ROUTE_TV = "tv"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_TRIP_DETAIL = "trip_detail/{tripId}"
private const val ROUTE_GARAGE = "garage"
private const val ROUTE_PERFORMANCE = "performance"
private const val ROUTE_HUD = "hud"
private const val ROUTE_EMERGENCY = "emergency"
private const val ROUTE_POIS = "pois"
private const val ROUTE_FULLSCREEN_MAP = "fullscreen_map"
private const val ROUTE_YOUTUBE_MEDIA = "youtube_media"

private val SECONDARY_ROUTES = setOf(
    ROUTE_TRIP_DETAIL,
    ROUTE_GARAGE,
    ROUTE_PERFORMANCE,
    ROUTE_HUD,
    ROUTE_EMERGENCY,
    ROUTE_POIS,
    ROUTE_FULLSCREEN_MAP,
    ROUTE_YOUTUBE_MEDIA
)

@Composable
private fun YolDostuApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val view = LocalView.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var isAppFullscreen by rememberSaveable { mutableStateOf(false) }

    val hideChrome = isAppFullscreen || currentRoute in SECONDARY_ROUTES

    LaunchedEffect(isAppFullscreen, currentRoute) {
        val activity = context as? ComponentActivity ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isAppFullscreen || currentRoute == ROUTE_HUD || currentRoute == ROUTE_FULLSCREEN_MAP) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    if (isAppFullscreen) {
        BackHandler { isAppFullscreen = false }
    }

    val telemetry by viewModel.telemetryState.collectAsStateWithLifecycle()
    val userPreferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val fuelLogs by viewModel.fuelLogs.collectAsStateWithLifecycle()
    val allPins by viewModel.allPins.collectAsStateWithLifecycle()
    val poiState by viewModel.poiState.collectAsStateWithLifecycle()
    val motionTelemetry by viewModel.motionTelemetry.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val citySearchError by viewModel.citySearchError.collectAsStateWithLifecycle()
    val tvChannels by viewModel.tvChannels.collectAsStateWithLifecycle()
    val selectedChannelId by viewModel.selectedChannelId.collectAsStateWithLifecycle()
    val radioStations by viewModel.radioStations.collectAsStateWithLifecycle()
    val radioCountries by viewModel.radioCountries.collectAsStateWithLifecycle()
    val isLoadingRadioCountries by viewModel.isLoadingRadioCountries.collectAsStateWithLifecycle()
    val radioCountriesError by viewModel.radioCountriesError.collectAsStateWithLifecycle()
    val selectedRadioCountry by viewModel.selectedRadioCountry.collectAsStateWithLifecycle()
    val directoryRadioStations by viewModel.directoryRadioStations.collectAsStateWithLifecycle()
    val isLoadingDirectoryStations by viewModel.isLoadingDirectoryStations.collectAsStateWithLifecycle()
    val hasMoreDirectoryStations by viewModel.hasMoreDirectoryStations.collectAsStateWithLifecycle()
    val directoryStationsError by viewModel.directoryStationsError.collectAsStateWithLifecycle()
    val selectedRadioId by viewModel.selectedRadioId.collectAsStateWithLifecycle()
    val isRadioPlaying by viewModel.isRadioPlaying.collectAsStateWithLifecycle()
    val isRadioBuffering by viewModel.isRadioBuffering.collectAsStateWithLifecycle()
    val radioError by viewModel.radioError.collectAsStateWithLifecycle()
    val sleepTimerRemainingSec by viewModel.sleepTimerRemainingSec.collectAsStateWithLifecycle()
    val passengerConfirmed by viewModel.passengerConfirmed.collectAsStateWithLifecycle()
    val m3uImportState by viewModel.m3uImportState.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()
    val updateBannerDismissed by viewModel.updateBannerDismissed.collectAsStateWithLifecycle()
    val backupUiState by viewModel.backupUiState.collectAsStateWithLifecycle()
    val googleUser by viewModel.googleUser.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val lastWittyRemark by viewModel.lastWittyRemark.collectAsStateWithLifecycle()
    val geminiState by viewModel.geminiState.collectAsStateWithLifecycle()
    val ttsStatus by viewModel.ttsStatus.collectAsStateWithLifecycle()
    val app = remember(context) { context.applicationContext as YolDostuApplication }
    val mirrorState by app.screenMirrorHolder.state.collectAsStateWithLifecycle()
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    val poiItems = (poiState as? PoiUiState.Success)?.items.orEmpty()
    val overdueCount = remember(reminders, userPreferences.odometerKm) {
        val now = System.currentTimeMillis()
        reminders.count {
            !it.isCompleted && (
                (it.dueDateMillis != null && it.dueDateMillis < now) ||
                    (it.dueOdometerKm != null && userPreferences.odometerKm > 0 && userPreferences.odometerKm >= it.dueOdometerKm)
                )
        }
    }

    var hasLocationPermission by remember {
        mutableStateOf(checkLocationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (result[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        hasLocationPermission = granted || checkLocationPermission(context)
        if (hasLocationPermission) {
            viewModel.startForegroundLocationUpdates()
        }
    }

    fun requestPermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("yoldostu_onboarding", Context.MODE_PRIVATE)
        val alreadyRequested = prefs.getBoolean("has_requested_initial_permissions", false)
        val missingNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        if (!alreadyRequested && (!hasLocationPermission || missingNotifications)) {
            prefs.edit().putBoolean("has_requested_initial_permissions", true).apply()
            requestPermissions()
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            viewModel.startForegroundLocationUpdates()
            viewModel.ensureAutoTripStarted()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopForegroundLocationUpdates()
        }
    }

    val tabs = remember {
        listOf(
            NavTab(ROUTE_DRIVE, R.string.nav_drive, Icons.Rounded.Speed, Icons.Outlined.Speed),
            NavTab(ROUTE_ROUTES, R.string.nav_routes, Icons.Rounded.Route, Icons.Outlined.Route),
            NavTab(ROUTE_WEATHER, R.string.nav_weather, Icons.Rounded.Cloud, Icons.Outlined.Cloud),
            NavTab(ROUTE_RADIO, R.string.nav_radio, Icons.Rounded.Radio, Icons.Outlined.Radio),
            NavTab(ROUTE_TV, R.string.nav_tv, Icons.Rounded.LiveTv, Icons.Outlined.LiveTv),
            NavTab(ROUTE_SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
        )
    }

    fun navigateTab(route: String) {
        isAppFullscreen = false
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = if (isAppFullscreen || currentRoute == ROUTE_HUD || currentRoute == ROUTE_FULLSCREEN_MAP) {
                WindowInsets(0, 0, 0, 0)
            } else {
                WindowInsets.safeDrawing
            },
            bottomBar = {
                if (!hideChrome && !useRail) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!hideChrome && useRail) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DRIVE,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DRIVE) {
                        val activeRadio = radioStations.firstOrNull { it.id == selectedRadioId }
                            ?: radioStations.firstOrNull()
                        DriveDashboardScreen(
                            telemetry = telemetry,
                            weatherState = weatherState,
                            userPreferences = userPreferences,
                            hasLocationPermission = hasLocationPermission,
                            activeRadioStation = activeRadio,
                            isRadioPlaying = isRadioPlaying,
                            pois = poiItems,
                            pins = allPins,
                            overdueReminderCount = overdueCount,
                            isFullscreen = isAppFullscreen,
                            onToggleFullscreen = { isAppFullscreen = !isAppFullscreen },
                            onToggleVoiceAlerts = { viewModel.toggleVoiceAlerts() },
                            onSaveVehicleProfile = { fuel, cons, price ->
                                viewModel.updateVehicleProfile(fuel, cons, price)
                            },
                            onSetMapStyle = { viewModel.setMapTileStyle(it) },
                            onToggleMapFollowHeading = { viewModel.toggleMapFollowHeading() },
                            onOpenFullscreenMap = { navController.navigate(ROUTE_FULLSCREEN_MAP) },
                            onDropPin = { cat, lbl -> viewModel.dropRoutePin(cat, lbl) },
                            onAcknowledgeBreak = { viewModel.acknowledgeBreakReminder() },
                            onOpenGarage = { navController.navigate(ROUTE_GARAGE) },
                            onOpenSettings = { navigateTab(ROUTE_SETTINGS) },
                            onOpenPerformance = { navController.navigate(ROUTE_PERFORMANCE) },
                            onOpenPois = { navController.navigate(ROUTE_POIS) },
                            onOpenHud = { navController.navigate(ROUTE_HUD) },
                            onOpenEmergency = { navController.navigate(ROUTE_EMERGENCY) },
                            onOpenYouTubeMedia = { navController.navigate(ROUTE_YOUTUBE_MEDIA) },
                            onSaveParkedCar = { viewModel.saveManualParkedCar() },
                            onClearParkedCar = { viewModel.clearParkedCar() },
                            onRequestLocationPermission = { requestPermissions() },
                            onToggleTrip = { viewModel.toggleTripRecording() },
                            onResetMetrics = { viewModel.resetTripMetrics() },
                            onSelectSpeedLimit = { limit -> viewModel.setSpeedLimit(limit) },
                            onOpenWeather = { navigateTab(ROUTE_WEATHER) },
                            onToggleRadioPlayPause = { viewModel.toggleRadioPlayPause() },
                            onNextRadio = { viewModel.playAdjacentRadio(radioStations, step = 1) },
                            onOpenRadio = { navigateTab(ROUTE_RADIO) },
                            updateUiState = updateUiState,
                            updateBannerDismissed = updateBannerDismissed,
                            onDismissUpdateBanner = { viewModel.dismissUpdateBanner() },
                            googleUser = googleUser,
                            onAuthError = { viewModel.onGoogleSignInError(it) }
                        )
                    }

                    composable(ROUTE_ROUTES) {
                        TripsScreen(
                            trips = trips,
                            userPreferences = userPreferences,
                            observeTripPoints = { tripId -> viewModel.observeTripPoints(tripId) },
                            onOpenTrip = { tripId ->
                                navController.navigate("trip_detail/$tripId")
                            },
                            onDeleteTrip = { tripId -> viewModel.deleteTrip(tripId) }
                        )
                    }

                    composable(
                        route = ROUTE_TRIP_DETAIL,
                        arguments = listOf(navArgument("tripId") { type = NavType.LongType })
                    ) { entry ->
                        val tripId = entry.arguments?.getLong("tripId") ?: 0L
                        val trip by viewModel.observeTrip(tripId).collectAsStateWithLifecycle(initialValue = null)
                        val points by viewModel.observeTripPoints(tripId).collectAsStateWithLifecycle(initialValue = emptyList())
                        val tripPins by viewModel.observeTripPins(tripId).collectAsStateWithLifecycle(initialValue = emptyList())
                        TripDetailScreen(
                            trip = trip,
                            points = points,
                            pins = tripPins,
                            allTrips = trips,
                            speedLimitKmh = telemetry.speedLimitKmh,
                            userPreferences = userPreferences,
                            observeTripPoints = { id -> viewModel.observeTripPoints(id) },
                            onSetMapStyle = { viewModel.setMapTileStyle(it) },
                            onBackfillAddresses = { t, pts -> viewModel.backfillTripAddresses(t, pts) },
                            onBack = { navController.popBackStack() },
                            onDeleteTrip = { id -> viewModel.deleteTrip(id) }
                        )
                    }

                    composable(ROUTE_GARAGE) {
                        GarageAndFuelScreen(
                            reminders = reminders,
                            fuelLogs = fuelLogs,
                            userPreferences = userPreferences,
                            telemetry = telemetry,
                            onAddReminder = { title, cat, days, km -> viewModel.addMaintenanceReminder(title, cat, days, km) },
                            onToggleReminder = { viewModel.toggleMaintenanceReminder(it) },
                            onDeleteReminder = { viewModel.deleteMaintenanceReminder(it) },
                            onAddFuelLog = { liters, cost, odo, st -> viewModel.addFuelLog(liters, cost, odo, st) },
                            onDeleteFuelLog = { viewModel.deleteFuelLog(it) },
                            onUpdateOdometerKm = { viewModel.setOdometerKm(it) },
                            onSaveHomeHere = { viewModel.saveHomeHere() },
                            onClearHome = { viewModel.clearHome() },
                            onSaveWorkHere = { viewModel.saveWorkHere() },
                            onClearWork = { viewModel.clearWork() },
                            onSelectThemePreset = { viewModel.setThemePreset(it) },
                            onSelectWallpaperStyle = { viewModel.setAutoWallpaperStyle(it) },
                            onSelectCarBrandBadge = { viewModel.setCarBrandBadge(it) },
                            onSaveCarIdentity = { model, plate ->
                                viewModel.setCarModelLabel(model)
                                viewModel.setLicensePlate(plate)
                            },
                            onToggleCinemaNightMode = { viewModel.setCinemaNightMode(it) },
                            onToggleAmbientEdgeGlow = { viewModel.setAmbientEdgeGlowEnabled(it) },
                            updateUiState = updateUiState,
                            onCheckForUpdate = { viewModel.checkForAppUpdate(it) },
                            onSaveUpdateRepo = { viewModel.setGithubUpdateRepo(it) },
                            backupUiState = backupUiState,
                            onExportBackup = { viewModel.exportSettingsBackup(it) },
                            onImportBackup = { viewModel.importSettingsBackup(it) },
                            onToggleAutoResumeRadio = { viewModel.setAutoResumeRadio(it) },
                            onSelectBreakMinutes = { viewModel.setBreakReminderMinutes(it) },
                            onSaveDriverName = { viewModel.setDriverName(it) },
                            onTestWelcomeVoice = { viewModel.testWelcomeGreeting(it) },
                            onToggleSpeedLimitAlert = { viewModel.setSpeedLimitAlertEnabled(it) },
                            onSelectSpeedLimit = { viewModel.setSpeedLimit(it) },
                            onToggleWittyVoice = { viewModel.setWittyVoiceEnabled(it) },
                            onTestWittyVoice = { viewModel.testWittyRoadRemark() },
                            lastWittyRemark = lastWittyRemark,
                            googleUser = googleUser,
                            cloudSyncState = cloudSyncState,
                            authError = authError,
                            onAuthError = { viewModel.onGoogleSignInError(it) },
                            onClearAuthError = { viewModel.clearAuthError() },
                            onCloudSyncNow = { viewModel.syncAllToCloudNow() },
                            onCloudRestoreNow = { viewModel.restoreAllFromCloudNow() },
                            onGoogleSignOut = { viewModel.signOutGoogle(context) },
                            isMirroring = mirrorState.isMirroring,
                            onRequestRuntimePermissions = { requestPermissions() },
                            onStartMirrorFromPhone = { MirrorPermissionActivity.launch(context) },
                            onStopMirrorFromPhone = { ScreenMirrorService.stop(context) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_PERFORMANCE) {
                        PerformanceAndSensorsScreen(
                            telemetry = telemetry,
                            motion = motionTelemetry,
                            onStartSensors = { viewModel.startMotionSensors() },
                            onStopSensors = { viewModel.stopMotionSensors() },
                            onResetPeakG = { viewModel.resetPeakG() },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_HUD) {
                        HudMirrorScreen(
                            telemetry = telemetry,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_EMERGENCY) {
                        EmergencyCardScreen(
                            telemetry = telemetry,
                            poiState = poiState,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_POIS) {
                        NearbyPoiScreen(
                            poiState = poiState,
                            hasLocation = telemetry.lastLatitude != null,
                            onRefreshPois = { viewModel.refreshNearbyPois(force = true) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_FULLSCREEN_MAP) {
                        FullscreenMapScreen(
                            telemetry = telemetry,
                            userPreferences = userPreferences,
                            pois = poiItems,
                            pins = allPins,
                            onToggleHeadingUp = { viewModel.toggleMapFollowHeading() },
                            onDropPin = { cat, lbl -> viewModel.dropRoutePin(cat, lbl) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_YOUTUBE_MEDIA) {
                        YouTubeMediaScreen(
                            telemetry = telemetry,
                            passengerConfirmed = passengerConfirmed,
                            isFullscreen = isAppFullscreen,
                            onFullscreenChange = { isAppFullscreen = it },
                            onConfirmPassenger = { viewModel.confirmPassengerOverride() },
                            onBack = {
                                isAppFullscreen = false
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(ROUTE_WEATHER) {
                        WeatherScreen(
                            weatherState = weatherState,
                            citySearchError = citySearchError,
                            isFullscreen = isAppFullscreen,
                            onToggleFullscreen = { isAppFullscreen = !isAppFullscreen },
                            onSearchCity = { viewModel.searchCity(it) },
                            onClearSearchError = { viewModel.clearCitySearchError() },
                            onRefreshGpsWeather = { viewModel.refreshWeather(useGpsIfAvailable = true) }
                        )
                    }

                    composable(ROUTE_RADIO) {
                        WorldRadioScreen(
                            stations = radioStations,
                            selectedStationId = selectedRadioId,
                            isPlaying = isRadioPlaying,
                            isBuffering = isRadioBuffering,
                            playbackError = radioError,
                            equalizerPreset = userPreferences.equalizerPreset,
                            sleepTimerRemainingSec = sleepTimerRemainingSec,
                            isFullscreen = isAppFullscreen,
                            m3uImportState = m3uImportState,
                            countries = radioCountries,
                            isLoadingCountries = isLoadingRadioCountries,
                            countriesError = radioCountriesError,
                            selectedCountry = selectedRadioCountry,
                            directoryStations = directoryRadioStations,
                            isLoadingDirectoryStations = isLoadingDirectoryStations,
                            hasMoreDirectoryStations = hasMoreDirectoryStations,
                            directoryStationsError = directoryStationsError,
                            onLoadCountries = { force -> viewModel.loadRadioCountries(force) },
                            onSelectCountry = { country -> viewModel.selectRadioCountry(country) },
                            onBackToCountries = { viewModel.backToRadioCountries() },
                            onLoadMoreStations = { viewModel.loadMoreRadioStations() },
                            onSearchDirectory = { query, code -> viewModel.searchRadioDirectory(query, code) },
                            onFullscreenChange = { isAppFullscreen = it },
                            onSelectEqualizer = { viewModel.setEqualizerPreset(it) },
                            onSelectSleepTimer = { viewModel.setSleepTimer(it) },
                            onConnectController = { viewModel.connectRadioControllerIfNeeded() },
                            onSelectStation = { viewModel.playRadioStation(it) },
                            onSelectStationWithQueue = { st, queue -> viewModel.playRadioStationWithQueue(st, queue) },
                            onTogglePlayPause = { viewModel.toggleRadioPlayPause() },
                            onNextStation = { list -> viewModel.playAdjacentRadio(list, step = 1) },
                            onPrevStation = { list -> viewModel.playAdjacentRadio(list, step = -1) },
                            onToggleFavorite = { viewModel.toggleRadioFavorite(it) },
                            onToggleFavoriteStation = { viewModel.toggleRadioFavoriteStation(it) },
                            onAddCustomStation = { name, cat, country, url ->
                                viewModel.addCustomRadio(name, cat, country, url)
                            },
                            onRemoveCustomStation = { viewModel.removeCustomRadio(it) },
                            onImportM3uUrl = { url, mode -> viewModel.importM3uFromUrl(url, mode) },
                            onImportM3uContent = { content, mode -> viewModel.importM3uFromContent(content, mode) },
                            onClearCustomStations = { viewModel.clearCustomRadioStations() },
                            onClearM3uState = { viewModel.clearM3uImportState() }
                        )
                    }

                    composable(ROUTE_TV) {
                        LiveTvScreen(
                            channels = tvChannels,
                            selectedChannelId = selectedChannelId,
                            telemetry = telemetry,
                            passengerConfirmed = passengerConfirmed,
                            equalizerPreset = userPreferences.equalizerPreset,
                            sleepTimerRemainingSec = sleepTimerRemainingSec,
                            isFullscreen = isAppFullscreen,
                            m3uImportState = m3uImportState,
                            onFullscreenChange = { isAppFullscreen = it },
                            onSelectEqualizer = { viewModel.setEqualizerPreset(it) },
                            onSelectSleepTimer = { viewModel.setSleepTimer(it) },
                            onSelectChannel = { viewModel.selectChannel(it) },
                            onToggleFavorite = { viewModel.toggleTvFavorite(it) },
                            onAddCustomChannel = { name, cat, url ->
                                viewModel.addCustomChannel(name, cat, url)
                            },
                            onRemoveCustomChannel = { viewModel.removeCustomChannel(it) },
                            onImportM3uUrl = { url, mode -> viewModel.importM3uFromUrl(url, mode) },
                            onImportM3uContent = { content, mode -> viewModel.importM3uFromContent(content, mode) },
                            onClearCustomChannels = { viewModel.clearCustomTvChannels() },
                            onClearM3uState = { viewModel.clearM3uImportState() },
                            onConfirmPassenger = { viewModel.confirmPassengerOverride() }
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            userPreferences = userPreferences,
                            updateUiState = updateUiState,
                            onSaveUpdateRepo = { viewModel.setGithubUpdateRepo(it) },
                            onCheckForUpdate = { viewModel.checkForAppUpdate(it) },
                            backupUiState = backupUiState,
                            onExportBackup = { viewModel.exportSettingsBackup(it) },
                            onImportBackup = { viewModel.importSettingsBackup(it) },
                            geminiState = geminiState,
                            ttsStatus = ttsStatus,
                            onRequestGeminiRemark = { viewModel.requestGeminiRoadRemark() },
                            onRequestGeminiBriefing = { viewModel.requestGeminiBriefing() },
                            onAskGeminiQuestion = { viewModel.askGeminiRoadAssistant(it) },
                            onClearGeminiState = { viewModel.clearGeminiState() },
                            lastWittyRemark = lastWittyRemark,
                            onSaveDriverName = { viewModel.setDriverName(it) },
                            onTestWelcomeVoice = { viewModel.testWelcomeGreeting(it) },
                            onToggleSpeedLimitAlert = { viewModel.setSpeedLimitAlertEnabled(it) },
                            onSelectSpeedLimit = { viewModel.setSpeedLimit(it) },
                            onToggleWittyVoice = { viewModel.setWittyVoiceEnabled(it) },
                            onTestWittyVoice = { viewModel.testWittyRoadRemark() },
                            isMirroring = mirrorState.isMirroring,
                            onRequestRuntimePermissions = { requestPermissions() },
                            onStartMirrorFromPhone = { MirrorPermissionActivity.launch(context) },
                            onStopMirrorFromPhone = { ScreenMirrorService.stop(context) },
                            onSelectAutoHomeLayout = { viewModel.setAutoHomeLayout(it) },
                            onSelectAutoRightPanelMode = { viewModel.setAutoRightPanelMode(it) },
                            onSelectSpeedometerStyle = { viewModel.setSpeedometerStyle(it) },
                            onToggleAutoHideCockpitChrome = { viewModel.setAutoHideCockpitChrome(it) },
                            onSelectThemePreset = { viewModel.setThemePreset(it) },
                            onSelectWallpaperStyle = { viewModel.setAutoWallpaperStyle(it) },
                            onSelectCarBrandBadge = { viewModel.setCarBrandBadge(it) },
                            onToggleCinemaNightMode = { viewModel.setCinemaNightMode(it) },
                            onToggleAmbientEdgeGlow = { viewModel.setAmbientEdgeGlowEnabled(it) },
                            onToggleAutoResumeRadio = { viewModel.setAutoResumeRadio(it) },
                            onSelectBreakMinutes = { viewModel.setBreakReminderMinutes(it) },
                            onToggleTrafficLayer = { viewModel.setTrafficLayerEnabled(it) },
                            onSaveTomTomApiKey = { viewModel.setTomTomApiKey(it) },
                            onOpenGarage = { navController.navigate(ROUTE_GARAGE) }
                        )
                    }
                }
            }
        }
    }
}

private fun checkLocationPermission(context: android.content.Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
}
