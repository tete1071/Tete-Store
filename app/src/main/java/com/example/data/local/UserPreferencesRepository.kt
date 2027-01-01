package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.userPrefsDataStore by preferencesDataStore(name = "yoldostu_user_prefs")

enum class FuelType(
    val label: String,
    val unitLabel: String,
    val defaultConsumption: Double,
    val defaultPricePerUnit: Double
) {
    GASOLINE("Benzin", "L", 7.2, 46.5),
    DIESEL("Dizel", "L", 5.8, 46.0),
    LPG("LPG", "L", 9.0, 26.5),
    ELECTRIC("Elektrik", "kWh", 16.5, 9.5)
}

enum class MapTileStyle(val label: String) {
    DARK("Koyu Harita"),
    STANDARD("Standart Harita"),
    RADAR("Radar Izgara")
}

enum class CockpitThemePreset(val label: String) {
    BRONZE_LUXE("Bronz Lüks"),
    NEON_CYBER("Neon Siber"),
    SPORT_RED("Spor Kırmızı"),
    ECO_GREEN("Eco Yeşil"),
    OCEAN_BLUE("Okyanus Mavi"),
    AMBER_GOLD("Amber Altın"),
    CLASSIC_WHITE("Klasik Beyaz")
}

enum class EqualizerPreset(val label: String) {
    NORMAL("Normal"),
    VOICE("Konuşma / Haber"),
    BASS_BOOST("Bas Güçlü"),
    NIGHT("Gece Modu")
}

enum class AutoWallpaperStyle(val label: String) {
    BRONZE_AURA("Bronz Işık"),
    NONE("Klasik Koyu"),
    CARBON_CYAN("Karbon Neon"),
    SPORT_CRIMSON("Spor Kırmızı"),
    NIGHT_AURORA("Gece Aurora")
}

enum class AutoRightPanelMode(val label: String, val description: String) {
    AUTO_MEDIA("Otomatik (YT/Müzik)", "YouTube veya YT Music açıldığında harita yerine sağ panelde oynatır"),
    MAP("Sadece Harita", "Sağ panelde varsayılan olarak canlı harita görünür"),
    YOUTUBE("YouTube", "Android Auto açıldığında sağ panelde YouTube oynatır"),
    YT_MUSIC("YT Music", "Android Auto açıldığında sağ panelde YT Music oynatır")
}

enum class AutoHomeLayout(val label: String, val description: String) {
    CLASSIC_SPLIT("Klasik Kokpit", "Sol kadran, sağda bilgi kartları ve harita/medya"),
    MEDIA_FIRST("Multimedya Odaklı", "Geniş YouTube / YT Music / Radyo sahnesi ve yan hız paneli"),
    TILE_LAUNCHER("Kartlı Ana Ekran", "Hız, harita, medya ve TV için büyük renkli kart menüsü"),
    MINIMAL_CLUSTER("Sade Gösterge", "Ortada büyük kadran, yanlarda özet bilgiler ve alt medya çubuğu"),
    MAP_OVERLAY("Harita + Medya", "Tam ekran harita, sol üst Nereye?, solda çalan şarkı ve sağ altta hız göstergesi")
}

enum class SpeedometerStyle(val label: String, val description: String) {
    CLASSIC("Klasik", "Analog yay, kademeli çizgiler ve hassas ibre"),
    DIGITAL("Dijital", "Büyük dijital hız rakamı ve segmentli renk çubuğu"),
    SPORT("Spor", "Yarış tipi çift yaylı ve kırmızı bölgeli kadran"),
    MINIMAL("Sade HUD", "Göz yormayan ince halka ve net hız göstergesi")
}

enum class ObdConnectionMode(val label: String) {
    BLUETOOTH("Bluetooth (ELM327)"),
    WIFI("Wi-Fi (TCP)")
}

enum class ObdShiftMode(val label: String) {
    ECO("Eko"),
    SPORT("Spor")
}

enum class CarBrandBadge(val label: String, val monogram: String) {
    YOLDOSTU("YolDostu", "YD"),
    MAZDA("Mazda", "MZ"),
    TOGG("Togg", "T"),
    VOLKSWAGEN("Volkswagen", "VW"),
    BMW("BMW", "B"),
    MERCEDES("Mercedes", "M"),
    AUDI("Audi", "A"),
    RENAULT("Renault", "R"),
    FIAT("Fiat", "F"),
    FORD("Ford", "FD"),
    TOYOTA("Toyota", "TY"),
    HONDA("Honda", "HD"),
    HYUNDAI("Hyundai", "H"),
    KIA("Kia", "K"),
    NISSAN("Nissan", "N"),
    OPEL("Opel", "O"),
    PEUGEOT("Peugeot", "P"),
    CITROEN("Citroën", "C"),
    SKODA("Skoda", "SK"),
    SEAT("Seat", "S"),
    DACIA("Dacia", "D"),
    VOLVO("Volvo", "V")
}

data class VehicleProfile(
    val fuelType: FuelType = FuelType.GASOLINE,
    val consumptionPer100Km: Double = FuelType.GASOLINE.defaultConsumption,
    val pricePerUnit: Double = FuelType.GASOLINE.defaultPricePerUnit
) {
    fun estimateUnits(distanceMeters: Double): Double {
        return (distanceMeters / 1000.0) * (consumptionPer100Km / 100.0)
    }

    fun estimateCost(distanceMeters: Double): Double {
        return estimateUnits(distanceMeters) * pricePerUnit
    }
}

data class ParkedCarLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val savedAtMillis: Long = System.currentTimeMillis()
)

data class SavedPlace(
    val latitude: Double,
    val longitude: Double,
    val address: String? = null
)

data class UserPreferences(
    val vehicleProfile: VehicleProfile = VehicleProfile(),
    val voiceAlertsEnabled: Boolean = true,
    val mapTileStyle: MapTileStyle = MapTileStyle.DARK,
    val mapFollowHeading: Boolean = true,
    val parkedCar: ParkedCarLocation? = null,
    val homePlace: SavedPlace? = null,
    val workPlace: SavedPlace? = null,
    val odometerKm: Double = 0.0,
    val themePreset: CockpitThemePreset = CockpitThemePreset.BRONZE_LUXE,
    val equalizerPreset: EqualizerPreset = EqualizerPreset.NORMAL,
    val lastRadioStationId: String? = null,
    val autoResumeRadio: Boolean = true,
    val breakReminderMinutes: Int = 120,
    val autoWallpaperStyle: AutoWallpaperStyle = AutoWallpaperStyle.BRONZE_AURA,
    val carBrandBadge: CarBrandBadge = CarBrandBadge.MAZDA,
    val carModelLabel: String = "2011 Mazda 3 Sedan • Beyaz",
    val licensePlate: String = "06 DZH 788",
    val cinemaNightMode: Boolean = false,
    val bestZeroToHundredSec: Float? = null,
    val ambientEdgeGlowEnabled: Boolean = true,
    val githubUpdateRepo: String = DEFAULT_GITHUB_UPDATE_REPO,
    val driverName: String = "",
    val welcomeMessage: String = "",
    val speedLimitAlertEnabled: Boolean = true,
    val speedLimitKmh: Int = 90,
    val wittyVoiceEnabled: Boolean = true,
    val autoRightPanelMode: AutoRightPanelMode = AutoRightPanelMode.AUTO_MEDIA,
    val autoHomeLayout: AutoHomeLayout = AutoHomeLayout.TILE_LAUNCHER,
    val speedometerStyle: SpeedometerStyle = SpeedometerStyle.CLASSIC,
    val autoHideCockpitChrome: Boolean = true,
    val tomtomApiKey: String = "",
    val trafficLayerEnabled: Boolean = true,
    val obdConnectionMode: ObdConnectionMode = ObdConnectionMode.BLUETOOTH,
    val obdBluetoothAddress: String = "",
    val obdBluetoothName: String = "",
    val obdWifiHost: String = "192.168.0.10",
    val obdWifiPort: Int = 35000,
    val obdAutoConnect: Boolean = false,
    val obdShiftMode: ObdShiftMode = ObdShiftMode.ECO,
    val obdShiftRpmEco: Int = 2600,
    val obdShiftRpmSport: Int = 5200,
    val obdCoolantAlertC: Int = 103,
    val obdLowVoltageAlert: Double = 11.8,
    val obdFuelLowAlertPct: Int = 15,
    val obdTotalEngineHours: Double = 0.0
)

const val DEFAULT_GITHUB_UPDATE_REPO = "tete1071/Tete-Store"

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val fuelType = stringPreferencesKey("fuel_type")
        val consumption = doublePreferencesKey("fuel_consumption_100km")
        val pricePerUnit = doublePreferencesKey("fuel_price_per_unit")
        val voiceAlerts = booleanPreferencesKey("voice_alerts_enabled")
        val mapStyle = stringPreferencesKey("map_tile_style")
        val mapHeading = booleanPreferencesKey("map_follow_heading")
        val parkedLat = doublePreferencesKey("parked_car_lat")
        val parkedLon = doublePreferencesKey("parked_car_lon")
        val parkedAddress = stringPreferencesKey("parked_car_address")
        val parkedTime = longPreferencesKey("parked_car_time")
        val homeLat = doublePreferencesKey("home_lat")
        val homeLon = doublePreferencesKey("home_lon")
        val homeAddress = stringPreferencesKey("home_address")
        val workLat = doublePreferencesKey("work_lat")
        val workLon = doublePreferencesKey("work_lon")
        val workAddress = stringPreferencesKey("work_address")
        val odometerKm = doublePreferencesKey("vehicle_odometer_km")
        val themePreset = stringPreferencesKey("cockpit_theme_preset")
        val eqPreset = stringPreferencesKey("equalizer_preset")
        val lastRadioId = stringPreferencesKey("last_radio_station_id")
        val autoResumeRadio = booleanPreferencesKey("auto_resume_radio")
        val breakMinutes = intPreferencesKey("break_reminder_minutes")
        val wallpaperStyle = stringPreferencesKey("auto_wallpaper_style")
        val carBrand = stringPreferencesKey("car_brand_badge")
        val carModel = stringPreferencesKey("car_model_label")
        val licensePlate = stringPreferencesKey("car_license_plate")
        val cinemaNight = booleanPreferencesKey("cinema_night_mode")
        val bestZeroHundred = doublePreferencesKey("best_zero_to_hundred_sec")
        val ambientEdgeGlow = booleanPreferencesKey("ambient_edge_glow_enabled")
        val githubRepo = stringPreferencesKey("github_update_repo")
        val driverName = stringPreferencesKey("driver_name")
        val welcomeMessage = stringPreferencesKey("welcome_message")
        val speedLimitAlertEnabled = booleanPreferencesKey("speed_limit_alert_enabled")
        val speedLimitKmh = intPreferencesKey("speed_limit_kmh")
        val wittyVoiceEnabled = booleanPreferencesKey("witty_voice_enabled")
        val autoRightPanelMode = stringPreferencesKey("auto_right_panel_mode")
        val autoHomeLayout = stringPreferencesKey("auto_home_layout")
        val speedometerStyle = stringPreferencesKey("speedometer_style")
        val autoHideCockpitChrome = booleanPreferencesKey("auto_hide_cockpit_chrome")
        val tomtomApiKey = stringPreferencesKey("tomtom_api_key")
        val trafficLayerEnabled = booleanPreferencesKey("traffic_layer_enabled")
        val obdConnectionMode = stringPreferencesKey("obd_connection_mode")
        val obdBluetoothAddress = stringPreferencesKey("obd_bluetooth_address")
        val obdBluetoothName = stringPreferencesKey("obd_bluetooth_name")
        val obdWifiHost = stringPreferencesKey("obd_wifi_host")
        val obdWifiPort = intPreferencesKey("obd_wifi_port")
        val obdAutoConnect = booleanPreferencesKey("obd_auto_connect")
        val obdShiftMode = stringPreferencesKey("obd_shift_mode")
        val obdShiftRpmEco = intPreferencesKey("obd_shift_rpm_eco")
        val obdShiftRpmSport = intPreferencesKey("obd_shift_rpm_sport")
        val obdCoolantAlertC = intPreferencesKey("obd_coolant_alert_c")
        val obdLowVoltageAlert = doublePreferencesKey("obd_low_voltage_alert")
        val obdFuelLowAlertPct = intPreferencesKey("obd_fuel_low_alert_pct")
        val obdTotalEngineHours = doublePreferencesKey("obd_total_engine_hours")
        val migratedBronzeLuxeV1 = booleanPreferencesKey("migrated_bronze_luxe_v1")
        val migratedBronzeLuxeV2 = booleanPreferencesKey("migrated_bronze_luxe_v2")
    }

    suspend fun ensureBronzeLuxeMigration() {
        context.userPrefsDataStore.edit { prefs ->
            if (prefs[Keys.migratedBronzeLuxeV2] != true) {
                prefs[Keys.themePreset] = CockpitThemePreset.BRONZE_LUXE.name
                prefs[Keys.wallpaperStyle] = AutoWallpaperStyle.BRONZE_AURA.name
                prefs[Keys.autoHomeLayout] = AutoHomeLayout.TILE_LAUNCHER.name
                prefs[Keys.migratedBronzeLuxeV1] = true
                prefs[Keys.migratedBronzeLuxeV2] = true
            }
        }
    }

    val preferences: Flow<UserPreferences> = context.userPrefsDataStore.data.map { prefs ->
        val isBronzeMigrated = prefs[Keys.migratedBronzeLuxeV2] == true
        val fuel = runCatching {
            FuelType.valueOf(prefs[Keys.fuelType] ?: FuelType.GASOLINE.name)
        }.getOrDefault(FuelType.GASOLINE)
        val consumption = prefs[Keys.consumption] ?: fuel.defaultConsumption
        val price = prefs[Keys.pricePerUnit] ?: fuel.defaultPricePerUnit
        val style = runCatching {
            MapTileStyle.valueOf(prefs[Keys.mapStyle] ?: MapTileStyle.DARK.name)
        }.getOrDefault(MapTileStyle.DARK)
        val theme = if (!isBronzeMigrated) {
            CockpitThemePreset.BRONZE_LUXE
        } else {
            runCatching {
                CockpitThemePreset.valueOf(prefs[Keys.themePreset] ?: CockpitThemePreset.BRONZE_LUXE.name)
            }.getOrDefault(CockpitThemePreset.BRONZE_LUXE)
        }
        val eq = runCatching {
            EqualizerPreset.valueOf(prefs[Keys.eqPreset] ?: EqualizerPreset.NORMAL.name)
        }.getOrDefault(EqualizerPreset.NORMAL)
        val wallpaper = if (!isBronzeMigrated) {
            AutoWallpaperStyle.BRONZE_AURA
        } else {
            runCatching {
                AutoWallpaperStyle.valueOf(prefs[Keys.wallpaperStyle] ?: AutoWallpaperStyle.BRONZE_AURA.name)
            }.getOrDefault(AutoWallpaperStyle.BRONZE_AURA)
        }
        val brand = runCatching {
            CarBrandBadge.valueOf(prefs[Keys.carBrand] ?: CarBrandBadge.MAZDA.name)
        }.getOrDefault(CarBrandBadge.MAZDA)
        val rightPanelMode = runCatching {
            AutoRightPanelMode.valueOf(prefs[Keys.autoRightPanelMode] ?: AutoRightPanelMode.AUTO_MEDIA.name)
        }.getOrDefault(AutoRightPanelMode.AUTO_MEDIA)
        val homeLayout = if (!isBronzeMigrated) {
            AutoHomeLayout.TILE_LAUNCHER
        } else {
            runCatching {
                AutoHomeLayout.valueOf(prefs[Keys.autoHomeLayout] ?: AutoHomeLayout.TILE_LAUNCHER.name)
            }.getOrDefault(AutoHomeLayout.TILE_LAUNCHER)
        }
        val gaugeStyle = runCatching {
            SpeedometerStyle.valueOf(prefs[Keys.speedometerStyle] ?: SpeedometerStyle.CLASSIC.name)
        }.getOrDefault(SpeedometerStyle.CLASSIC)
        val obdMode = runCatching {
            ObdConnectionMode.valueOf(prefs[Keys.obdConnectionMode] ?: ObdConnectionMode.BLUETOOTH.name)
        }.getOrDefault(ObdConnectionMode.BLUETOOTH)
        val obdShift = runCatching {
            ObdShiftMode.valueOf(prefs[Keys.obdShiftMode] ?: ObdShiftMode.ECO.name)
        }.getOrDefault(ObdShiftMode.ECO)

        val pLat = prefs[Keys.parkedLat]
        val pLon = prefs[Keys.parkedLon]
        val parked = if (pLat != null && pLon != null) {
            ParkedCarLocation(
                latitude = pLat,
                longitude = pLon,
                address = prefs[Keys.parkedAddress],
                savedAtMillis = prefs[Keys.parkedTime] ?: System.currentTimeMillis()
            )
        } else null

        val hLat = prefs[Keys.homeLat]
        val hLon = prefs[Keys.homeLon]
        val home = if (hLat != null && hLon != null) {
            SavedPlace(hLat, hLon, prefs[Keys.homeAddress])
        } else null

        val wLat = prefs[Keys.workLat]
        val wLon = prefs[Keys.workLon]
        val work = if (wLat != null && wLon != null) {
            SavedPlace(wLat, wLon, prefs[Keys.workAddress])
        } else null

        UserPreferences(
            vehicleProfile = VehicleProfile(
                fuelType = fuel,
                consumptionPer100Km = consumption,
                pricePerUnit = price
            ),
            voiceAlertsEnabled = prefs[Keys.voiceAlerts] ?: true,
            mapTileStyle = style,
            mapFollowHeading = prefs[Keys.mapHeading] ?: true,
            parkedCar = parked,
            homePlace = home,
            workPlace = work,
            odometerKm = prefs[Keys.odometerKm] ?: 0.0,
            themePreset = theme,
            equalizerPreset = eq,
            lastRadioStationId = prefs[Keys.lastRadioId],
            autoResumeRadio = prefs[Keys.autoResumeRadio] ?: true,
            breakReminderMinutes = prefs[Keys.breakMinutes] ?: 120,
            autoWallpaperStyle = wallpaper,
            carBrandBadge = brand,
            carModelLabel = prefs[Keys.carModel] ?: "2011 Mazda 3 Sedan • Beyaz",
            licensePlate = prefs[Keys.licensePlate] ?: "06 DZH 788",
            cinemaNightMode = prefs[Keys.cinemaNight] ?: false,
            bestZeroToHundredSec = prefs[Keys.bestZeroHundred]?.toFloat(),
            ambientEdgeGlowEnabled = prefs[Keys.ambientEdgeGlow] ?: true,
            githubUpdateRepo = prefs[Keys.githubRepo]?.takeIf { it.isNotBlank() } ?: DEFAULT_GITHUB_UPDATE_REPO,
            driverName = prefs[Keys.driverName].orEmpty(),
            welcomeMessage = prefs[Keys.welcomeMessage].orEmpty(),
            speedLimitAlertEnabled = prefs[Keys.speedLimitAlertEnabled] ?: true,
            speedLimitKmh = prefs[Keys.speedLimitKmh] ?: 90,
            wittyVoiceEnabled = prefs[Keys.wittyVoiceEnabled] ?: true,
            autoRightPanelMode = rightPanelMode,
            autoHomeLayout = homeLayout,
            speedometerStyle = gaugeStyle,
            autoHideCockpitChrome = prefs[Keys.autoHideCockpitChrome] ?: true,
            tomtomApiKey = prefs[Keys.tomtomApiKey].orEmpty(),
            trafficLayerEnabled = prefs[Keys.trafficLayerEnabled] ?: true,
            obdConnectionMode = obdMode,
            obdBluetoothAddress = prefs[Keys.obdBluetoothAddress].orEmpty(),
            obdBluetoothName = prefs[Keys.obdBluetoothName].orEmpty(),
            obdWifiHost = prefs[Keys.obdWifiHost]?.takeIf { it.isNotBlank() } ?: "192.168.0.10",
            obdWifiPort = prefs[Keys.obdWifiPort] ?: 35000,
            obdAutoConnect = prefs[Keys.obdAutoConnect] ?: false,
            obdShiftMode = obdShift,
            obdShiftRpmEco = prefs[Keys.obdShiftRpmEco] ?: 2600,
            obdShiftRpmSport = prefs[Keys.obdShiftRpmSport] ?: 5200,
            obdCoolantAlertC = prefs[Keys.obdCoolantAlertC] ?: 103,
            obdLowVoltageAlert = prefs[Keys.obdLowVoltageAlert] ?: 11.8,
            obdFuelLowAlertPct = prefs[Keys.obdFuelLowAlertPct] ?: 15,
            obdTotalEngineHours = prefs[Keys.obdTotalEngineHours] ?: 0.0
        )
    }

    suspend fun updateVehicleProfile(fuelType: FuelType, consumptionPer100Km: Double, pricePerUnit: Double) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.fuelType] = fuelType.name
            prefs[Keys.consumption] = consumptionPer100Km.coerceIn(0.5, 60.0)
            prefs[Keys.pricePerUnit] = pricePerUnit.coerceIn(0.1, 500.0)
        }
    }

    suspend fun setVoiceAlertsEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.voiceAlerts] = enabled
        }
    }

    suspend fun setMapTileStyle(style: MapTileStyle) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.mapStyle] = style.name
        }
    }

    suspend fun setMapFollowHeading(followHeading: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.mapHeading] = followHeading
        }
    }

    suspend fun setTomTomApiKey(apiKey: String) {
        context.userPrefsDataStore.edit { prefs ->
            val clean = apiKey.trim().take(128)
            if (clean.isEmpty()) prefs.remove(Keys.tomtomApiKey) else prefs[Keys.tomtomApiKey] = clean
        }
    }

    suspend fun setTrafficLayerEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.trafficLayerEnabled] = enabled
        }
    }

    suspend fun setObdConnectionMode(mode: ObdConnectionMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.obdConnectionMode] = mode.name
        }
    }

    suspend fun setObdBluetoothDevice(address: String, name: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.obdBluetoothAddress] = address.trim().take(32)
            prefs[Keys.obdBluetoothName] = name.trim().take(64)
        }
    }

    suspend fun setObdWifiEndpoint(host: String, port: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.obdWifiHost] = host.trim().ifBlank { "192.168.0.10" }.take(64)
            prefs[Keys.obdWifiPort] = port.coerceIn(1, 65535)
        }
    }

    suspend fun setObdAutoConnect(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.obdAutoConnect] = enabled
        }
    }

    suspend fun setObdShiftMode(mode: ObdShiftMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.obdShiftMode] = mode.name
        }
    }

    suspend fun setObdShiftThresholds(ecoRpm: Int, sportRpm: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.obdShiftRpmEco] = ecoRpm.coerceIn(1600, 4500)
            prefs[Keys.obdShiftRpmSport] = sportRpm.coerceIn(3000, 7500)
        }
    }

    suspend fun setObdAlertThresholds(coolantC: Int, lowVoltage: Double, fuelLowPct: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.obdCoolantAlertC] = coolantC.coerceIn(85, 120)
            prefs[Keys.obdLowVoltageAlert] = lowVoltage.coerceIn(10.5, 13.0)
            prefs[Keys.obdFuelLowAlertPct] = fuelLowPct.coerceIn(5, 40)
        }
    }

    suspend fun addObdEngineHours(deltaHours: Double) {
        if (!deltaHours.isFinite() || deltaHours <= 0.0) return
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.obdTotalEngineHours] ?: 0.0
            prefs[Keys.obdTotalEngineHours] = current + deltaHours
        }
    }

    suspend fun setThemePreset(preset: CockpitThemePreset) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.themePreset] = preset.name
            prefs[Keys.migratedBronzeLuxeV2] = true
        }
    }

    suspend fun setEqualizerPreset(preset: EqualizerPreset) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.eqPreset] = preset.name
        }
    }

    suspend fun setLastRadioStationId(stationId: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.lastRadioId] = stationId
        }
    }

    suspend fun setAutoResumeRadio(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.autoResumeRadio] = enabled
        }
    }

    suspend fun setBreakReminderMinutes(minutes: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.breakMinutes] = minutes.coerceIn(30, 240)
        }
    }

    suspend fun setAutoWallpaperStyle(style: AutoWallpaperStyle) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.wallpaperStyle] = style.name
            prefs[Keys.migratedBronzeLuxeV2] = true
        }
    }

    suspend fun setCarBrandBadge(badge: CarBrandBadge) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.carBrand] = badge.name
        }
    }

    suspend fun setCarModelLabel(label: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.carModel] = label.trim().take(36)
        }
    }

    suspend fun setLicensePlate(plate: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.licensePlate] = plate.trim().uppercase(java.util.Locale.forLanguageTag("tr-TR")).take(16)
        }
    }

    suspend fun setCinemaNightMode(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.cinemaNight] = enabled
        }
    }

    suspend fun setAmbientEdgeGlowEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.ambientEdgeGlow] = enabled
        }
    }

    suspend fun setAutoRightPanelMode(mode: AutoRightPanelMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.autoRightPanelMode] = mode.name
        }
    }

    suspend fun setAutoHomeLayout(layout: AutoHomeLayout) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.autoHomeLayout] = layout.name
            prefs[Keys.migratedBronzeLuxeV2] = true
        }
    }

    suspend fun setSpeedometerStyle(style: SpeedometerStyle) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.speedometerStyle] = style.name
        }
    }

    suspend fun setAutoHideCockpitChrome(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.autoHideCockpitChrome] = enabled
        }
    }

    suspend fun setGithubUpdateRepo(repo: String) {
        val cleaned = repo.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix("/")
            .removeSuffix(".git")
            .take(80)
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.githubRepo] = cleaned
        }
    }

    suspend fun setDriverName(name: String) {
        val cleaned = name.trim().take(30)
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.driverName] = cleaned
        }
    }

    suspend fun setWelcomeMessage(message: String) {
        val cleaned = message.trim().take(120)
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.welcomeMessage] = cleaned
        }
    }

    suspend fun setSpeedLimitAlertEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.speedLimitAlertEnabled] = enabled
        }
    }

    suspend fun setSpeedLimitKmh(limitKmh: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.speedLimitKmh] = limitKmh.coerceIn(0, 200)
        }
    }

    suspend fun setWittyVoiceEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.wittyVoiceEnabled] = enabled
        }
    }

    suspend fun saveBestZeroToHundredSec(seconds: Float) {
        if (seconds <= 0f) return
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.bestZeroHundred]
            if (current == null || seconds < current) {
                prefs[Keys.bestZeroHundred] = seconds.toDouble()
            }
        }
    }

    suspend fun setOdometerKm(km: Double) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.odometerKm] = km.coerceAtLeast(0.0)
        }
    }

    suspend fun incrementOdometerMeters(distanceMeters: Double) {
        if (distanceMeters <= 0.0) return
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.odometerKm] ?: 0.0
            if (current > 0.0) {
                prefs[Keys.odometerKm] = current + (distanceMeters / 1000.0)
            }
        }
    }

    suspend fun saveHomePlace(latitude: Double, longitude: Double, address: String?) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.homeLat] = latitude
            prefs[Keys.homeLon] = longitude
            if (!address.isNullOrBlank()) prefs[Keys.homeAddress] = address else prefs.remove(Keys.homeAddress)
        }
    }

    suspend fun saveWorkPlace(latitude: Double, longitude: Double, address: String?) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.workLat] = latitude
            prefs[Keys.workLon] = longitude
            if (!address.isNullOrBlank()) prefs[Keys.workAddress] = address else prefs.remove(Keys.workAddress)
        }
    }

    suspend fun clearHomePlace() {
        context.userPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.homeLat)
            prefs.remove(Keys.homeLon)
            prefs.remove(Keys.homeAddress)
        }
    }

    suspend fun clearWorkPlace() {
        context.userPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.workLat)
            prefs.remove(Keys.workLon)
            prefs.remove(Keys.workAddress)
        }
    }

    suspend fun saveParkedCar(latitude: Double, longitude: Double, address: String? = null) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.parkedLat] = latitude
            prefs[Keys.parkedLon] = longitude
            if (!address.isNullOrBlank()) {
                prefs[Keys.parkedAddress] = address
            } else {
                prefs.remove(Keys.parkedAddress)
            }
            prefs[Keys.parkedTime] = System.currentTimeMillis()
        }
    }

    suspend fun clearParkedCar() {
        context.userPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.parkedLat)
            prefs.remove(Keys.parkedLon)
            prefs.remove(Keys.parkedAddress)
            prefs.remove(Keys.parkedTime)
        }
    }

    suspend fun exportBackupJson(): JSONObject {
        val p = preferences.first()
        return JSONObject().apply {
            put("fuelType", p.vehicleProfile.fuelType.name)
            put("consumptionPer100Km", p.vehicleProfile.consumptionPer100Km)
            put("pricePerUnit", p.vehicleProfile.pricePerUnit)
            put("voiceAlertsEnabled", p.voiceAlertsEnabled)
            put("mapTileStyle", p.mapTileStyle.name)
            put("mapFollowHeading", p.mapFollowHeading)
            put("odometerKm", p.odometerKm)
            put("themePreset", p.themePreset.name)
            put("equalizerPreset", p.equalizerPreset.name)
            p.lastRadioStationId?.let { put("lastRadioStationId", it) }
            put("autoResumeRadio", p.autoResumeRadio)
            put("breakReminderMinutes", p.breakReminderMinutes)
            put("autoWallpaperStyle", p.autoWallpaperStyle.name)
            put("carBrandBadge", p.carBrandBadge.name)
            put("carModelLabel", p.carModelLabel)
            put("licensePlate", p.licensePlate)
            put("cinemaNightMode", p.cinemaNightMode)
            p.bestZeroToHundredSec?.let { put("bestZeroToHundredSec", it.toDouble()) }
            put("ambientEdgeGlowEnabled", p.ambientEdgeGlowEnabled)
            put("githubUpdateRepo", p.githubUpdateRepo)
            put("driverName", p.driverName)
            put("welcomeMessage", p.welcomeMessage)
            put("speedLimitAlertEnabled", p.speedLimitAlertEnabled)
            put("speedLimitKmh", p.speedLimitKmh)
            put("wittyVoiceEnabled", p.wittyVoiceEnabled)
            put("autoRightPanelMode", p.autoRightPanelMode.name)
            put("autoHomeLayout", p.autoHomeLayout.name)
            put("speedometerStyle", p.speedometerStyle.name)
            put("autoHideCockpitChrome", p.autoHideCockpitChrome)
            put("trafficLayerEnabled", p.trafficLayerEnabled)
            p.homePlace?.let { h ->
                put("homePlace", JSONObject().apply {
                    put("lat", h.latitude)
                    put("lon", h.longitude)
                    h.address?.let { put("address", it) }
                })
            }
            p.workPlace?.let { w ->
                put("workPlace", JSONObject().apply {
                    put("lat", w.latitude)
                    put("lon", w.longitude)
                    w.address?.let { put("address", it) }
                })
            }
            p.parkedCar?.let { pc ->
                put("parkedCar", JSONObject().apply {
                    put("lat", pc.latitude)
                    put("lon", pc.longitude)
                    pc.address?.let { put("address", it) }
                    put("savedAtMillis", pc.savedAtMillis)
                })
            }
        }
    }

    suspend fun restoreBackupJson(obj: JSONObject) {
        context.userPrefsDataStore.edit { prefs ->
            obj.optString("fuelType").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { FuelType.valueOf(raw) }.getOrNull()?.let { prefs[Keys.fuelType] = it.name }
            }
            if (obj.has("consumptionPer100Km")) {
                prefs[Keys.consumption] = obj.optDouble("consumptionPer100Km", FuelType.GASOLINE.defaultConsumption).coerceIn(0.5, 60.0)
            }
            if (obj.has("pricePerUnit")) {
                prefs[Keys.pricePerUnit] = obj.optDouble("pricePerUnit", FuelType.GASOLINE.defaultPricePerUnit).coerceIn(0.1, 500.0)
            }
            if (obj.has("voiceAlertsEnabled")) prefs[Keys.voiceAlerts] = obj.optBoolean("voiceAlertsEnabled", true)
            obj.optString("mapTileStyle").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { MapTileStyle.valueOf(raw) }.getOrNull()?.let { prefs[Keys.mapStyle] = it.name }
            }
            if (obj.has("mapFollowHeading")) prefs[Keys.mapHeading] = obj.optBoolean("mapFollowHeading", true)
            if (obj.has("odometerKm")) prefs[Keys.odometerKm] = obj.optDouble("odometerKm", 0.0).coerceAtLeast(0.0)
            obj.optString("themePreset").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { CockpitThemePreset.valueOf(raw) }.getOrNull()?.let { prefs[Keys.themePreset] = it.name }
            }
            obj.optString("equalizerPreset").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { EqualizerPreset.valueOf(raw) }.getOrNull()?.let { prefs[Keys.eqPreset] = it.name }
            }
            obj.optString("lastRadioStationId").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.lastRadioId] = it
            }
            if (obj.has("autoResumeRadio")) prefs[Keys.autoResumeRadio] = obj.optBoolean("autoResumeRadio", true)
            if (obj.has("breakReminderMinutes")) prefs[Keys.breakMinutes] = obj.optInt("breakReminderMinutes", 120).coerceIn(30, 240)
            obj.optString("autoWallpaperStyle").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { AutoWallpaperStyle.valueOf(raw) }.getOrNull()?.let { prefs[Keys.wallpaperStyle] = it.name }
            }
            obj.optString("carBrandBadge").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { CarBrandBadge.valueOf(raw) }.getOrNull()?.let { prefs[Keys.carBrand] = it.name }
            }
            if (obj.has("carModelLabel")) prefs[Keys.carModel] = obj.optString("carModelLabel").trim().take(36)
            if (obj.has("licensePlate")) {
                prefs[Keys.licensePlate] = obj.optString("licensePlate").trim().uppercase(java.util.Locale.forLanguageTag("tr-TR")).take(16)
            }
            if (obj.has("cinemaNightMode")) prefs[Keys.cinemaNight] = obj.optBoolean("cinemaNightMode", false)
            if (obj.has("bestZeroToHundredSec")) {
                val best = obj.optDouble("bestZeroToHundredSec", 0.0)
                if (best > 0.0) prefs[Keys.bestZeroHundred] = best
            }
            if (obj.has("ambientEdgeGlowEnabled")) prefs[Keys.ambientEdgeGlow] = obj.optBoolean("ambientEdgeGlowEnabled", true)
            if (obj.has("githubUpdateRepo")) prefs[Keys.githubRepo] = obj.optString("githubUpdateRepo").trim().take(80)
            if (obj.has("driverName")) prefs[Keys.driverName] = obj.optString("driverName").trim().take(30)
            if (obj.has("welcomeMessage")) prefs[Keys.welcomeMessage] = obj.optString("welcomeMessage").trim().take(120)
            if (obj.has("speedLimitAlertEnabled")) prefs[Keys.speedLimitAlertEnabled] = obj.optBoolean("speedLimitAlertEnabled", true)
            if (obj.has("speedLimitKmh")) prefs[Keys.speedLimitKmh] = obj.optInt("speedLimitKmh", 90).coerceIn(0, 200)
            if (obj.has("wittyVoiceEnabled")) prefs[Keys.wittyVoiceEnabled] = obj.optBoolean("wittyVoiceEnabled", true)
            obj.optString("autoRightPanelMode").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { AutoRightPanelMode.valueOf(raw) }.getOrNull()?.let { prefs[Keys.autoRightPanelMode] = it.name }
            }
            obj.optString("autoHomeLayout").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { AutoHomeLayout.valueOf(raw) }.getOrNull()?.let { prefs[Keys.autoHomeLayout] = it.name }
            }
            obj.optString("speedometerStyle").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { SpeedometerStyle.valueOf(raw) }.getOrNull()?.let { prefs[Keys.speedometerStyle] = it.name }
            }
            if (obj.has("autoHideCockpitChrome")) {
                prefs[Keys.autoHideCockpitChrome] = obj.optBoolean("autoHideCockpitChrome", true)
            }
            if (obj.has("trafficLayerEnabled")) prefs[Keys.trafficLayerEnabled] = obj.optBoolean("trafficLayerEnabled", true)

            obj.optJSONObject("homePlace")?.let { h ->
                prefs[Keys.homeLat] = h.optDouble("lat")
                prefs[Keys.homeLon] = h.optDouble("lon")
                val addr = h.optString("address")
                if (addr.isNotBlank()) prefs[Keys.homeAddress] = addr else prefs.remove(Keys.homeAddress)
            }
            obj.optJSONObject("workPlace")?.let { w ->
                prefs[Keys.workLat] = w.optDouble("lat")
                prefs[Keys.workLon] = w.optDouble("lon")
                val addr = w.optString("address")
                if (addr.isNotBlank()) prefs[Keys.workAddress] = addr else prefs.remove(Keys.workAddress)
            }
            obj.optJSONObject("parkedCar")?.let { pc ->
                prefs[Keys.parkedLat] = pc.optDouble("lat")
                prefs[Keys.parkedLon] = pc.optDouble("lon")
                val addr = pc.optString("address")
                if (addr.isNotBlank()) prefs[Keys.parkedAddress] = addr else prefs.remove(Keys.parkedAddress)
                prefs[Keys.parkedTime] = pc.optLong("savedAtMillis", System.currentTimeMillis())
            }
        }
    }
}
