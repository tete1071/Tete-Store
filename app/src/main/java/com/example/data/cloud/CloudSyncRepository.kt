package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.local.FuelLogEntity
import com.example.data.local.GarageRepository
import com.example.data.local.MaintenanceReminderEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.radio.RadioRepository
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.example.data.tv.TvChannelRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

sealed interface CloudSyncUiState {
    data object Idle : CloudSyncUiState
    data class Syncing(val message: String) : CloudSyncUiState
    data class Success(val message: String, val syncedAtMillis: Long = System.currentTimeMillis()) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Bulut eşitleme için önce Google ile giriş yapılmalıdır.")
    }

    private fun formatCloudError(prefix: String, step: String, e: Exception): IllegalStateException {
        val codeSuffix = (generateSequence(e as Throwable) { it.cause }
            .firstOrNull { it is FirebaseFirestoreException } as? FirebaseFirestoreException)
            ?.code
            ?.name
            ?.let { " [$it]" }
            .orEmpty()
        val raw = e.localizedMessage ?: "Erişim reddedildi."
        return IllegalStateException("$prefix ($step)$codeSuffix: $raw", e)
    }

    suspend fun syncOnSignIn(
        prefsRepo: UserPreferencesRepository,
        tvRepo: TvChannelRepository,
        radioRepo: RadioRepository,
        garageRepo: GarageRepository
    ): Result<String> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        var currentStep = "ayarlar okuma"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()
            if (snapshot.exists()) {
                val restoredCount = restoreInternal(uid, snapshot, prefsRepo, tvRepo, radioRepo, garageRepo) { step ->
                    currentStep = step
                }
                Result.success("Bulut yedeği geri yüklendi ($restoredCount kayıt eşlendi).")
            } else {
                val uploadedCount = uploadAllInternal(uid, prefsRepo, tvRepo, radioRepo, garageRepo) { step ->
                    currentStep = step
                }
                Result.success("İlk bulut yedeği oluşturuldu ($uploadedCount kayıt saklandı).")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$docPath [$currentStep]")
            Result.failure(formatCloudError("Bulut eşitleme", currentStep, e))
        }
    }

    suspend fun uploadSettingsOnly(
        prefs: UserPreferences,
        favoriteTvIds: List<String>,
        favoriteRadioIds: List<String>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Oturum açık değil."))
        val docPath = "users/$uid"
        var currentStep = "ayarlar okuma"
        return try {
            val userRef = db.collection("users").document(uid)
            val exists = userRef.get().await().exists()
            currentStep = if (exists) "ayarlar güncelleme" else "ayarlar oluşturma"
            val payload = buildUserSettingsMap(uid, prefs, favoriteTvIds, favoriteRadioIds, isCreate = !exists)
            if (exists) {
                userRef.update(payload).await()
            } else {
                userRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$docPath [$currentStep]")
            Result.failure(formatCloudError("Ayar eşitleme", currentStep, e))
        }
    }

    suspend fun uploadAllToCloud(
        prefsRepo: UserPreferencesRepository,
        tvRepo: TvChannelRepository,
        radioRepo: RadioRepository,
        garageRepo: GarageRepository
    ): Result<Int> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        var currentStep = "ayarlar"
        return try {
            val uid = requireUserId()
            val count = uploadAllInternal(uid, prefsRepo, tvRepo, radioRepo, garageRepo) { step ->
                currentStep = step
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$docPath [$currentStep]")
            Result.failure(formatCloudError("Bulut yedek", currentStep, e))
        }
    }

    suspend fun restoreAllFromCloud(
        prefsRepo: UserPreferencesRepository,
        tvRepo: TvChannelRepository,
        radioRepo: RadioRepository,
        garageRepo: GarageRepository
    ): Result<Int> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        var currentStep = "ayarlar okuma"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalStateException("Bu Google hesabında henüz kayıtlı bir yedek bulunamadı."))
            }
            val count = restoreInternal(uid, snapshot, prefsRepo, tvRepo, radioRepo, garageRepo) { step ->
                currentStep = step
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "$docPath [$currentStep]")
            Result.failure(formatCloudError("Geri yükleme", currentStep, e))
        }
    }

    private suspend fun uploadAllInternal(
        uid: String,
        prefsRepo: UserPreferencesRepository,
        tvRepo: TvChannelRepository,
        radioRepo: RadioRepository,
        garageRepo: GarageRepository,
        onStep: (String) -> Unit = {}
    ): Int {
        onStep("ayarlar okuma")
        val prefsJson = prefsRepo.exportBackupJson()
        val favTv = tvRepo.getFavoriteIdsOnce().take(200)
        val favRadio = radioRepo.getFavoriteIdsOnce().take(200)
        val userRef = db.collection("users").document(uid)
        val exists = userRef.get().await().exists()
        onStep(if (exists) "ayarlar güncelleme" else "ayarlar oluşturma")
        val userPayload = buildUserSettingsMapFromJson(uid, prefsJson, favTv, favRadio, isCreate = !exists)
        if (exists) {
            userRef.update(userPayload).await()
        } else {
            userRef.set(userPayload).await()
        }

        var syncedCount = 1

        // Sync fuel logs (bounded to latest 150 entries)
        onStep("yakıt kayıtları")
        val fuelLogs = garageRepo.getFuelLogsOnce().take(150)
        val fuelCol = userRef.collection("fuel_logs")
        val existingFuelIds = fuelCol.get().await().documents.map { it.id }.toSet()
        fuelLogs.forEach { log ->
            val docId = sanitizeDocId("fuel_${log.timestampMillis}_${log.totalCost.toLong()}")
            val docRef = fuelCol.document(docId)
            val map = mutableMapOf<String, Any?>(
                "timestampMillis" to log.timestampMillis.coerceAtLeast(0L),
                "fuelType" to log.fuelType.ifBlank { "GASOLINE" }.take(32),
                "litersOrKwh" to log.litersOrKwh.coerceIn(0.01, 1000.0),
                "totalCost" to log.totalCost.coerceIn(0.0, 500000.0),
                "odometerKm" to log.odometerKm?.coerceIn(0, 10_000_000),
                "stationName" to log.stationName.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (docId in existingFuelIds) {
                @Suppress("UNCHECKED_CAST")
                docRef.update(map.filterValues { it != null } as Map<String, Any>).await()
            } else {
                map["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                docRef.set(map.filterValues { it != null } as Map<String, Any>).await()
            }
            syncedCount++
        }

        // Sync maintenance reminders (bounded to 100 entries)
        onStep("bakım hatırlatıcıları")
        val reminders = garageRepo.getRemindersOnce().take(100)
        val remCol = userRef.collection("reminders")
        val existingRemIds = remCol.get().await().documents.map { it.id }.toSet()
        reminders.forEach { rem ->
            val docId = sanitizeDocId("rem_${rem.createdAtMillis}")
            val docRef = remCol.document(docId)
            val map = mutableMapOf<String, Any?>(
                "title" to rem.title.trim().ifBlank { "Bakım" }.take(120),
                "category" to rem.category.trim().ifBlank { "Bakım" }.take(40),
                "dueDateMillis" to rem.dueDateMillis?.coerceIn(0L, 9_999_999_999_999L),
                "dueOdometerKm" to rem.dueOdometerKm?.coerceIn(0, 10_000_000),
                "notes" to rem.notes.take(300),
                "completed" to rem.isCompleted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (docId in existingRemIds) {
                @Suppress("UNCHECKED_CAST")
                docRef.update(map.filterValues { it != null } as Map<String, Any>).await()
            } else {
                map["createdAtMillis"] = rem.createdAtMillis.coerceAtLeast(0L)
                map["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                docRef.set(map.filterValues { it != null } as Map<String, Any>).await()
            }
            syncedCount++
        }

        // Sync custom TV & radio channels (bounded to 150 each)
        onStep("özel kanallar")
        val customCol = userRef.collection("custom_channels")
        val existingChannelIds = customCol.get().await().documents.map { it.id }.toSet()
        val tvChannels = tvRepo.getCustomChannelsOnce().take(150)
        val radioStations = radioRepo.getCustomStationsOnce().take(150)

        tvChannels.forEach { ch ->
            if (ch.streamUrl.length < 4 || ch.name.isBlank()) return@forEach
            val docId = sanitizeDocId("tv_${ch.id}")
            val docRef = customCol.document(docId)
            val map = mutableMapOf<String, Any?>(
                "kind" to "TV",
                "name" to ch.name.take(120),
                "category" to ch.category.take(60),
                "streamUrl" to ch.streamUrl.take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (docId in existingChannelIds) {
                @Suppress("UNCHECKED_CAST")
                docRef.update(map.filterValues { it != null } as Map<String, Any>).await()
            } else {
                map["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                docRef.set(map.filterValues { it != null } as Map<String, Any>).await()
            }
            syncedCount++
        }

        radioStations.forEach { st ->
            if (st.streamUrl.length < 4 || st.name.isBlank()) return@forEach
            val docId = sanitizeDocId("rad_${st.id}")
            val docRef = customCol.document(docId)
            val map = mutableMapOf<String, Any?>(
                "kind" to "RADIO",
                "name" to st.name.take(120),
                "category" to st.category.take(60),
                "country" to st.country.take(60),
                "genre" to st.genre.take(60),
                "streamUrl" to st.streamUrl.take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (docId in existingChannelIds) {
                @Suppress("UNCHECKED_CAST")
                docRef.update(map.filterValues { it != null } as Map<String, Any>).await()
            } else {
                map["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                docRef.set(map.filterValues { it != null } as Map<String, Any>).await()
            }
            syncedCount++
        }

        return syncedCount
    }

    private suspend fun restoreInternal(
        uid: String,
        userDoc: DocumentSnapshot,
        prefsRepo: UserPreferencesRepository,
        tvRepo: TvChannelRepository,
        radioRepo: RadioRepository,
        garageRepo: GarageRepository,
        onStep: (String) -> Unit = {}
    ): Int {
        onStep("ayarlar uygulama")
        val data = userDoc.data ?: return 0
        val prefsJson = JSONObject()
        val cloudHasBronzeV2 = (data["bronzeLuxeMigratedV2"] as? Boolean) == true
        val allowedAlwaysKeys = mutableListOf(
            "fuelType", "mapTileStyle", "equalizerPreset",
            "lastRadioStationId", "carBrandBadge",
            "carModelLabel", "licensePlate", "githubUpdateRepo", "driverName"
        )
        if (cloudHasBronzeV2) {
            allowedAlwaysKeys.add("themePreset")
            allowedAlwaysKeys.add("autoWallpaperStyle")
            allowedAlwaysKeys.add("autoHomeLayout")
        }
        allowedAlwaysKeys.forEach { key ->
            (data[key] as? String)?.let { prefsJson.put(key, it) }
        }
        listOf(
            "consumptionPer100Km", "pricePerUnit", "odometerKm", "bestZeroToHundredSec"
        ).forEach { key ->
            (data[key] as? Number)?.toDouble()?.let { prefsJson.put(key, it) }
        }
        listOf(
            "voiceAlertsEnabled", "wittyVoiceEnabled", "mapFollowHeading",
            "autoResumeRadio", "cinemaNightMode", "ambientEdgeGlowEnabled",
            "speedLimitAlertEnabled"
        ).forEach { key ->
            (data[key] as? Boolean)?.let { prefsJson.put(key, it) }
        }
        listOf("breakReminderMinutes", "speedLimitKmh").forEach { key ->
            (data[key] as? Number)?.toInt()?.let { prefsJson.put(key, it) }
        }
        (data["homePlace"] as? Map<*, *>)?.let { m ->
            val lat = (m["lat"] as? Number)?.toDouble()
            val lon = (m["lon"] as? Number)?.toDouble()
            if (lat != null && lon != null) {
                prefsJson.put("homePlace", JSONObject().apply {
                    put("lat", lat)
                    put("lon", lon)
                    (m["address"] as? String)?.let { put("address", it) }
                })
            }
        }
        (data["workPlace"] as? Map<*, *>)?.let { m ->
            val lat = (m["lat"] as? Number)?.toDouble()
            val lon = (m["lon"] as? Number)?.toDouble()
            if (lat != null && lon != null) {
                prefsJson.put("workPlace", JSONObject().apply {
                    put("lat", lat)
                    put("lon", lon)
                    (m["address"] as? String)?.let { put("address", it) }
                })
            }
        }
        (data["parkedCar"] as? Map<*, *>)?.let { m ->
            val lat = (m["lat"] as? Number)?.toDouble()
            val lon = (m["lon"] as? Number)?.toDouble()
            if (lat != null && lon != null) {
                prefsJson.put("parkedCar", JSONObject().apply {
                    put("lat", lat)
                    put("lon", lon)
                    put("savedAtMillis", (m["savedAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis())
                    (m["address"] as? String)?.let { put("address", it) }
                })
            }
        }
        prefsRepo.restoreBackupJson(prefsJson)

        val favTv = (data["favoriteTvIds"] as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty()
        val favRadio = (data["favoriteRadioIds"] as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty()

        val userRef = db.collection("users").document(uid)
        var restored = 1

        // Restore custom channels & merge with favorites
        onStep("özel kanallar okuma")
        val channelDocs = userRef.collection("custom_channels").get().await().documents
        val cloudTv = mutableListOf<TvChannel>()
        val cloudRadio = mutableListOf<RadioStation>()
        channelDocs.forEach { doc ->
            val m = doc.data ?: return@forEach
            val kind = m["kind"] as? String ?: return@forEach
            val name = m["name"] as? String ?: return@forEach
            val category = m["category"] as? String ?: "Özel"
            val streamUrl = m["streamUrl"] as? String ?: return@forEach
            if (kind == "TV") {
                cloudTv.add(
                    TvChannel(
                        id = doc.id.removePrefix("tv_"),
                        name = name,
                        category = category,
                        streamUrl = streamUrl,
                        isCustom = true
                    )
                )
            } else if (kind == "RADIO") {
                cloudRadio.add(
                    RadioStation(
                        id = doc.id.removePrefix("rad_"),
                        name = name,
                        category = category,
                        country = (m["country"] as? String).orEmpty().ifBlank { "Özel" },
                        genre = (m["genre"] as? String).orEmpty().ifBlank { "Özel Radyo" },
                        streamUrl = streamUrl,
                        isCustom = true
                    )
                )
            }
            restored++
        }
        if (cloudTv.isNotEmpty() || favTv.isNotEmpty()) {
            val mergedTv = (tvRepo.getCustomChannelsOnce() + cloudTv).distinctBy { it.streamUrl }
            val mergedFavTv = tvRepo.getFavoriteIdsOnce().toSet() + favTv
            tvRepo.replaceCustomAndFavorites(mergedTv, mergedFavTv)
        }
        if (cloudRadio.isNotEmpty() || favRadio.isNotEmpty()) {
            val mergedRadio = (radioRepo.getCustomStationsOnce() + cloudRadio).distinctBy { it.streamUrl }
            val mergedFavRadio = radioRepo.getFavoriteIdsOnce().toSet() + favRadio
            radioRepo.replaceCustomAndFavorites(mergedRadio, mergedFavRadio)
        }

        // Restore fuel logs (deduplicated)
        onStep("yakıt kayıtları okuma")
        val fuelDocs = userRef.collection("fuel_logs").get().await().documents
        val cloudFuel = fuelDocs.mapNotNull { doc ->
            val m = doc.data ?: return@mapNotNull null
            FuelLogEntity(
                timestampMillis = (m["timestampMillis"] as? Number)?.toLong() ?: return@mapNotNull null,
                fuelType = m["fuelType"] as? String ?: "GASOLINE",
                litersOrKwh = (m["litersOrKwh"] as? Number)?.toDouble() ?: return@mapNotNull null,
                totalCost = (m["totalCost"] as? Number)?.toDouble() ?: return@mapNotNull null,
                odometerKm = (m["odometerKm"] as? Number)?.toInt(),
                stationName = m["stationName"] as? String ?: ""
            )
        }
        if (cloudFuel.isNotEmpty()) {
            garageRepo.mergeFuelLogsFromCloud(cloudFuel)
            restored += cloudFuel.size
        }

        // Restore maintenance reminders (deduplicated)
        onStep("bakım hatırlatıcıları okuma")
        val remDocs = userRef.collection("reminders").get().await().documents
        val cloudReminders = remDocs.mapNotNull { doc ->
            val m = doc.data ?: return@mapNotNull null
            MaintenanceReminderEntity(
                title = m["title"] as? String ?: return@mapNotNull null,
                category = m["category"] as? String ?: "Bakım",
                dueDateMillis = (m["dueDateMillis"] as? Number)?.toLong(),
                dueOdometerKm = (m["dueOdometerKm"] as? Number)?.toInt(),
                notes = m["notes"] as? String ?: "",
                isCompleted = m["completed"] as? Boolean ?: false,
                createdAtMillis = (m["createdAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }
        if (cloudReminders.isNotEmpty()) {
            garageRepo.mergeRemindersFromCloud(cloudReminders)
            restored += cloudReminders.size
        }

        return restored
    }

    private fun buildUserSettingsMap(
        uid: String,
        p: UserPreferences,
        favoriteTvIds: List<String>,
        favoriteRadioIds: List<String>,
        isCreate: Boolean
    ): Map<String, Any> {
        val currentUser = auth.currentUser
        val map = mutableMapOf<String, Any?>(
            "displayName" to currentUser?.displayName?.take(100),
            "email" to currentUser?.email?.take(200),
            "photoUrl" to currentUser?.photoUrl?.toString()?.take(500),
            "fuelType" to p.vehicleProfile.fuelType.name,
            "consumptionPer100Km" to p.vehicleProfile.consumptionPer100Km.coerceIn(0.5, 60.0),
            "pricePerUnit" to p.vehicleProfile.pricePerUnit.coerceIn(0.1, 500.0),
            "voiceAlertsEnabled" to p.voiceAlertsEnabled,
            "wittyVoiceEnabled" to p.wittyVoiceEnabled,
            "mapTileStyle" to p.mapTileStyle.name,
            "mapFollowHeading" to p.mapFollowHeading,
            "odometerKm" to p.odometerKm.coerceIn(0.0, 10_000_000.0),
            "themePreset" to p.themePreset.name.takeIf { it in LEGACY_RULE_THEMES },
            "equalizerPreset" to p.equalizerPreset.name,
            "lastRadioStationId" to p.lastRadioStationId?.take(128),
            "autoResumeRadio" to p.autoResumeRadio,
            "breakReminderMinutes" to p.breakReminderMinutes.coerceIn(15, 240),
            "autoWallpaperStyle" to p.autoWallpaperStyle.name.takeIf { it in LEGACY_RULE_WALLPAPERS },
            "carBrandBadge" to p.carBrandBadge.name.take(32),
            "carModelLabel" to p.carModelLabel.take(60),
            "licensePlate" to p.licensePlate.take(24),
            "cinemaNightMode" to p.cinemaNightMode,
            "bestZeroToHundredSec" to p.bestZeroToHundredSec?.toDouble()?.takeIf { it in 0.1..120.0 },
            "ambientEdgeGlowEnabled" to p.ambientEdgeGlowEnabled,
            "githubUpdateRepo" to p.githubUpdateRepo.take(100),
            "driverName" to p.driverName.take(40),
            "speedLimitAlertEnabled" to p.speedLimitAlertEnabled,
            "speedLimitKmh" to p.speedLimitKmh.coerceIn(0, 200),
            "homePlace" to p.homePlace?.let { h ->
                mutableMapOf<String, Any?>(
                    "lat" to h.latitude.coerceIn(-90.0, 90.0),
                    "lon" to h.longitude.coerceIn(-180.0, 180.0),
                    "address" to h.address?.take(240)
                ).filterValues { it != null }
            },
            "workPlace" to p.workPlace?.let { w ->
                mutableMapOf<String, Any?>(
                    "lat" to w.latitude.coerceIn(-90.0, 90.0),
                    "lon" to w.longitude.coerceIn(-180.0, 180.0),
                    "address" to w.address?.take(240)
                ).filterValues { it != null }
            },
            "parkedCar" to p.parkedCar?.let { pc ->
                mutableMapOf<String, Any?>(
                    "lat" to pc.latitude.coerceIn(-90.0, 90.0),
                    "lon" to pc.longitude.coerceIn(-180.0, 180.0),
                    "savedAtMillis" to pc.savedAtMillis.coerceAtLeast(0L),
                    "address" to pc.address?.take(240)
                ).filterValues { it != null }
            },
            "favoriteTvIds" to favoriteTvIds.take(200),
            "favoriteRadioIds" to favoriteRadioIds.take(200),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["userId"] = uid
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun buildUserSettingsMapFromJson(
        uid: String,
        obj: JSONObject,
        favoriteTvIds: List<String>,
        favoriteRadioIds: List<String>,
        isCreate: Boolean
    ): Map<String, Any> {
        val currentUser = auth.currentUser
        val map = mutableMapOf<String, Any?>(
            "displayName" to currentUser?.displayName?.take(100),
            "email" to currentUser?.email?.take(200),
            "photoUrl" to currentUser?.photoUrl?.toString()?.take(500),
            "fuelType" to obj.optString("fuelType", "GASOLINE").takeIf { it in listOf("GASOLINE", "DIESEL", "LPG", "ELECTRIC") },
            "consumptionPer100Km" to obj.optDouble("consumptionPer100Km", 7.2).coerceIn(0.5, 60.0),
            "pricePerUnit" to obj.optDouble("pricePerUnit", 46.5).coerceIn(0.1, 500.0),
            "voiceAlertsEnabled" to obj.optBoolean("voiceAlertsEnabled", true),
            "wittyVoiceEnabled" to obj.optBoolean("wittyVoiceEnabled", true),
            "mapTileStyle" to obj.optString("mapTileStyle", "DARK").takeIf { it in listOf("DARK", "STANDARD", "RADAR") },
            "mapFollowHeading" to obj.optBoolean("mapFollowHeading", true),
            "odometerKm" to obj.optDouble("odometerKm", 0.0).coerceIn(0.0, 10_000_000.0),
            "themePreset" to obj.optString("themePreset").takeIf { it in LEGACY_RULE_THEMES },
            "equalizerPreset" to obj.optString("equalizerPreset", "NORMAL").takeIf { it in listOf("NORMAL", "VOICE", "BASS_BOOST", "NIGHT") },
            "lastRadioStationId" to obj.optString("lastRadioStationId").takeIf { it.isNotBlank() }?.take(128),
            "autoResumeRadio" to obj.optBoolean("autoResumeRadio", true),
            "breakReminderMinutes" to obj.optInt("breakReminderMinutes", 120).coerceIn(15, 240),
            "autoWallpaperStyle" to obj.optString("autoWallpaperStyle").takeIf { it in LEGACY_RULE_WALLPAPERS },
            "carBrandBadge" to obj.optString("carBrandBadge", "MAZDA").take(32),
            "carModelLabel" to obj.optString("carModelLabel", "").take(60),
            "licensePlate" to obj.optString("licensePlate", "").take(24),
            "cinemaNightMode" to obj.optBoolean("cinemaNightMode", false),
            "bestZeroToHundredSec" to if (obj.has("bestZeroToHundredSec")) {
                obj.optDouble("bestZeroToHundredSec", 0.0).takeIf { it in 0.1..120.0 }
            } else null,
            "ambientEdgeGlowEnabled" to obj.optBoolean("ambientEdgeGlowEnabled", true),
            "githubUpdateRepo" to obj.optString("githubUpdateRepo", "").take(100),
            "driverName" to obj.optString("driverName", "").take(40),
            "speedLimitAlertEnabled" to obj.optBoolean("speedLimitAlertEnabled", true),
            "speedLimitKmh" to obj.optInt("speedLimitKmh", 90).coerceIn(0, 200),
            "homePlace" to obj.optJSONObject("homePlace")?.let { h ->
                val lat = h.optDouble("lat").takeIf { it.isFinite() }?.coerceIn(-90.0, 90.0)
                val lon = h.optDouble("lon").takeIf { it.isFinite() }?.coerceIn(-180.0, 180.0)
                if (lat != null && lon != null) {
                    mutableMapOf<String, Any?>(
                        "lat" to lat,
                        "lon" to lon,
                        "address" to h.optString("address").takeIf { it.isNotBlank() }?.take(240)
                    ).filterValues { it != null }
                } else null
            },
            "workPlace" to obj.optJSONObject("workPlace")?.let { w ->
                val lat = w.optDouble("lat").takeIf { it.isFinite() }?.coerceIn(-90.0, 90.0)
                val lon = w.optDouble("lon").takeIf { it.isFinite() }?.coerceIn(-180.0, 180.0)
                if (lat != null && lon != null) {
                    mutableMapOf<String, Any?>(
                        "lat" to lat,
                        "lon" to lon,
                        "address" to w.optString("address").takeIf { it.isNotBlank() }?.take(240)
                    ).filterValues { it != null }
                } else null
            },
            "parkedCar" to obj.optJSONObject("parkedCar")?.let { pc ->
                val lat = pc.optDouble("lat").takeIf { it.isFinite() }?.coerceIn(-90.0, 90.0)
                val lon = pc.optDouble("lon").takeIf { it.isFinite() }?.coerceIn(-180.0, 180.0)
                if (lat != null && lon != null) {
                    mutableMapOf<String, Any?>(
                        "lat" to lat,
                        "lon" to lon,
                        "savedAtMillis" to pc.optLong("savedAtMillis", System.currentTimeMillis()).coerceAtLeast(0L),
                        "address" to pc.optString("address").takeIf { it.isNotBlank() }?.take(240)
                    ).filterValues { it != null }
                } else null
            },
            "favoriteTvIds" to favoriteTvIds.take(200),
            "favoriteRadioIds" to favoriteRadioIds.take(200),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["userId"] = uid
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        return cleaned.ifBlank { "doc_${System.currentTimeMillis()}" }
    }

    companion object {
        // Matches the currently deployed firestore.rules enum allowlists so saving other
        // user settings (fuel, car info, home/work, parked car) never fails with PERMISSION_DENIED.
        private val LEGACY_RULE_THEMES = setOf(
            "NEON_CYBER", "SPORT_RED", "ECO_GREEN", "CLASSIC_WHITE"
        )
        private val LEGACY_RULE_WALLPAPERS = setOf(
            "NONE", "CARBON_CYAN", "SPORT_CRIMSON", "NIGHT_AURORA"
        )
    }
}
