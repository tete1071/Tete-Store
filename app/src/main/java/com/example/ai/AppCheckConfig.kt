package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.tasks.await

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
var activeAppCheckProvider: String = "uninitialized"
    private set

data class AppCheckDiagnosis(
    val provider: String,
    val tokenAcquired: Boolean,
    val errorMessage: String? = null,
    val debugSecret: String? = null
)

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appCheck = FirebaseAppCheck.getInstance()

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() is required so the secret exists before the provider reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured from Intent extra.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra; using SDK debug secret.")
            }

            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
            activeAppCheckProvider = "debug"
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            return
        }

        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        if (resId != 0) {
            val siteKey = context.getString(resId)
            if (siteKey.isNotBlank() && siteKey != "recaptcha-site-key-pending-publish") {
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                activeAppCheckProvider = "recaptcha"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                activeAppCheckProvider = "missing_site_key"
                Log.e(TAG, "recaptcha_site_key resource string is blank or pending publish.")
            }
        } else {
            activeAppCheckProvider = "missing_site_key"
            Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        }
    } catch (e: Exception) {
        activeAppCheckProvider = "init_error"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun getLocalAppCheckDebugToken(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    return runCatching {
        if (FirebaseApp.getApps(context).isEmpty()) return null
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        prefs.getString(DEBUG_SECRET_KEY, null)?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

suspend fun diagnoseAppCheck(context: Context): AppCheckDiagnosis {
    val provider = activeAppCheckProvider
    return try {
        val result = FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
        AppCheckDiagnosis(
            provider = provider,
            tokenAcquired = result.token.isNotBlank(),
            debugSecret = getLocalAppCheckDebugToken(context)
        )
    } catch (e: Exception) {
        Log.w(TAG, "App Check token diagnosis failed (provider=$provider): ${e.message}", e)
        AppCheckDiagnosis(
            provider = provider,
            tokenAcquired = false,
            errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
            debugSecret = getLocalAppCheckDebugToken(context)
        )
    }
}
