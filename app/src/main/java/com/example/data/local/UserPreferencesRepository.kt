package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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

data class UserPreferences(
    val vehicleProfile: VehicleProfile = VehicleProfile(),
    val voiceAlertsEnabled: Boolean = true,
    val mapTileStyle: MapTileStyle = MapTileStyle.DARK,
    val mapFollowHeading: Boolean = true,
    val parkedCar: ParkedCarLocation? = null
)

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
    }

    val preferences: Flow<UserPreferences> = context.userPrefsDataStore.data.map { prefs ->
        val fuel = runCatching {
            FuelType.valueOf(prefs[Keys.fuelType] ?: FuelType.GASOLINE.name)
        }.getOrDefault(FuelType.GASOLINE)
        val consumption = prefs[Keys.consumption] ?: fuel.defaultConsumption
        val price = prefs[Keys.pricePerUnit] ?: fuel.defaultPricePerUnit
        val style = runCatching {
            MapTileStyle.valueOf(prefs[Keys.mapStyle] ?: MapTileStyle.DARK.name)
        }.getOrDefault(MapTileStyle.DARK)

        val pLat = prefs[Keys.parkedLat]
        val pLon = prefs[Keys.parkedLon]
        val parked = if (pLat != null && pLon != null) {
            ParkedCarLocation(
                latitude = pLat,
                longitude = pLon,
                address = prefs[Keys.parkedAddress],
                savedAtMillis = prefs[Keys.parkedTime] ?: System.currentTimeMillis()
            )
        } else {
            null
        }

        UserPreferences(
            vehicleProfile = VehicleProfile(
                fuelType = fuel,
                consumptionPer100Km = consumption,
                pricePerUnit = price
            ),
            voiceAlertsEnabled = prefs[Keys.voiceAlerts] ?: true,
            mapTileStyle = style,
            mapFollowHeading = prefs[Keys.mapHeading] ?: true,
            parkedCar = parked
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
}
