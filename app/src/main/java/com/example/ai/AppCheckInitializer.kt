package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

class FirebaseConfigMissingException(
    message: String,
    val diagnosticDetails: String
) : IllegalStateException(message)

data class FirebaseDiagnosticSnapshot(
    val packageName: String,
    val buildType: String,
    val hasGoogleAppId: Boolean,
    val hasGoogleApiKey: Boolean,
    val hasProjectId: Boolean,
    val hasGcmSenderId: Boolean,
    val hasStorageBucket: Boolean,
    val hasRecaptchaSiteKey: Boolean,
    val firebaseAppCount: Int,
    val fromResourceNonNull: Boolean,
    val initSource: String,
    val appCheckStatus: String,
    val lastError: String?
) {
    fun toDisplayText(): String = buildString {
        fun flag(ok: Boolean): String = if (ok) "Var" else "Eksik"
        append("Paket: ").append(packageName).append(" (").append(buildType).append(")\n")
        append("FirebaseApp sayısı: ").append(firebaseAppCount)
            .append(" • Kaynak: ").append(initSource).append("\n")
        append("fromResource: ").append(if (fromResourceNonNull) "OK" else "Boş").append("\n")
        append("google_app_id: ").append(flag(hasGoogleAppId))
            .append(" • google_api_key: ").append(flag(hasGoogleApiKey)).append("\n")
        append("project_id: ").append(flag(hasProjectId))
            .append(" • sender_id: ").append(flag(hasGcmSenderId)).append("\n")
        append("storage_bucket: ").append(flag(hasStorageBucket))
            .append(" • recaptcha_key: ").append(flag(hasRecaptchaSiteKey)).append("\n")
        append("App Check: ").append(appCheckStatus)
        if (!lastError.isNullOrBlank()) {
            append("\nSon hata: ").append(lastError)
        }
    }
}

object FirebaseInitTracker {
    @Volatile
    var initSource: String = "Henüz çalışmadı"

    @Volatile
    var appCheckStatus: String = "Kurulmadı"

    @Volatile
    var lastError: String? = null
}

private fun readStringResource(context: Context, name: String): String? {
    val resId = context.resources.getIdentifier(name, "string", context.packageName)
    if (resId == 0) return null
    return runCatching { context.getString(resId).trim() }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() }
}

/**
 * Ensures the default FirebaseApp is initialized without hardcoding any keys in source code.
 * 1) Reuses an existing FirebaseApp if already initialized.
 * 2) Tries standard FirebaseApp.initializeApp(context) backed by google-services resources.
 * 3) Falls back to reading the same generated string resources directly via FirebaseOptions.Builder
 *    in case Google Play Services' StringResourceValueReader package lookup returns null on a device.
 */
fun ensureDefaultFirebaseApp(context: Context): FirebaseApp? {
    val existing = FirebaseApp.getApps(context)
    if (existing.isNotEmpty()) {
        if (FirebaseInitTracker.initSource == "Henüz çalışmadı") {
            FirebaseInitTracker.initSource = "Mevcut örnek"
        }
        return runCatching { FirebaseApp.getInstance() }.getOrElse { existing.firstOrNull() }
    }

    val standard = runCatching { FirebaseApp.initializeApp(context) }
        .onFailure { error ->
            FirebaseInitTracker.lastError = "${error.javaClass.simpleName}: ${error.message}"
            Log.e(TAG, "Standard FirebaseApp.initializeApp failed", error)
        }
        .getOrNull()
    if (standard != null) {
        FirebaseInitTracker.initSource = "Standart"
        FirebaseInitTracker.lastError = null
        return standard
    }

    val appId = readStringResource(context, "google_app_id")
    val apiKey = readStringResource(context, "google_api_key")
    if (appId == null || apiKey == null) {
        FirebaseInitTracker.initSource = "Kaynak eksik"
        FirebaseInitTracker.lastError = "google_app_id/google_api_key bulunamadı"
        Log.e(
            TAG,
            "Firebase resource fallback skipped (hasGoogleAppId=${appId != null}, hasGoogleApiKey=${apiKey != null})"
        )
        return null
    }

    return runCatching {
        val builder = FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setApiKey(apiKey)
        readStringResource(context, "project_id")?.let { builder.setProjectId(it) }
        readStringResource(context, "gcm_defaultSenderId")?.let { builder.setGcmSenderId(it) }
        readStringResource(context, "google_storage_bucket")?.let { builder.setStorageBucket(it) }
        readStringResource(context, "firebase_database_url")?.let { builder.setDatabaseUrl(it) }
        readStringResource(context, "ga_trackingId")?.let { builder.setGaTrackingId(it) }

        val app = FirebaseApp.initializeApp(context, builder.build())
        FirebaseInitTracker.initSource = "Kaynak yedeği"
        FirebaseInitTracker.lastError = null
        Log.i(TAG, "FirebaseApp initialized via direct resource fallback.")
        app
    }.onFailure { error ->
        FirebaseInitTracker.initSource = "Yedek hata"
        FirebaseInitTracker.lastError = "${error.javaClass.simpleName}: ${error.message}"
        Log.e(TAG, "Resource fallback FirebaseApp.initializeApp failed", error)
    }.getOrNull()
}

fun buildFirebaseDiagnosticSnapshot(
    context: Context,
    lastErrorOverride: String? = null
): FirebaseDiagnosticSnapshot {
    val fromResourceNonNull = runCatching { FirebaseOptions.fromResource(context) != null }
        .getOrDefault(false)
    val appCount = runCatching { FirebaseApp.getApps(context).size }.getOrDefault(0)
    return FirebaseDiagnosticSnapshot(
        packageName = context.packageName,
        buildType = if (BuildConfig.DEBUG) "DEBUG" else "RELEASE",
        hasGoogleAppId = readStringResource(context, "google_app_id") != null,
        hasGoogleApiKey = readStringResource(context, "google_api_key") != null,
        hasProjectId = readStringResource(context, "project_id") != null,
        hasGcmSenderId = readStringResource(context, "gcm_defaultSenderId") != null,
        hasStorageBucket = readStringResource(context, "google_storage_bucket") != null,
        hasRecaptchaSiteKey = readStringResource(context, RECAPTCHA_SITE_KEY_RES) != null,
        firebaseAppCount = appCount,
        fromResourceNonNull = fromResourceNonNull,
        initSource = FirebaseInitTracker.initSource,
        appCheckStatus = FirebaseInitTracker.appCheckStatus,
        lastError = lastErrorOverride ?: FirebaseInitTracker.lastError
    )
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val firebaseApp = ensureDefaultFirebaseApp(context)
        if (firebaseApp == null) {
            FirebaseInitTracker.appCheckStatus = "FirebaseApp yok"
            Log.e(TAG, "FirebaseApp could not be initialized; skipping App Check setup.")
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                FirebaseInitTracker.appCheckStatus = "Debug token kaydedildi"
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                FirebaseInitTracker.appCheckStatus = "Debug (Intent token yok)"
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val siteKey = readStringResource(context, RECAPTCHA_SITE_KEY_RES)
            if (siteKey != null) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                FirebaseInitTracker.appCheckStatus = "reCAPTCHA kurulu"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                FirebaseInitTracker.appCheckStatus = "recaptcha_site_key eksik"
                Log.e(TAG, "recaptcha_site_key string resource not found or blank.")
            }
        }
    } catch (e: Exception) {
        FirebaseInitTracker.appCheckStatus = "Hata: ${e.javaClass.simpleName}"
        FirebaseInitTracker.lastError = e.message
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
