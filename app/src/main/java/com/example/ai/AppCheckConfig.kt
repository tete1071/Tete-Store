package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

// Distinguishes a registered harness debug token from an unregistered UUID generated on a user phone.
private const val HARNESS_PREFS = "yoldostu_appcheck_meta"
private const val HARNESS_TOKEN_FLAG = "has_harness_debug_token"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appCheck = FirebaseAppCheck.getInstance()

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val metaPrefs = context.getSharedPreferences(HARNESS_PREFS, Context.MODE_PRIVATE)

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
                metaPrefs.edit()
                    .putBoolean(HARNESS_TOKEN_FLAG, true)
                    .commit()
                Log.d(TAG, "App Check debug secret configured from Intent extra.")
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                return
            }

            if (metaPrefs.getBoolean(HARNESS_TOKEN_FLAG, false)) {
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                Log.d(TAG, "Reusing previously registered harness debug App Check token.")
                return
            }

            // Debug APKs installed directly on user devices (e.g., via GitHub Actions) do not receive
            // FIREBASE_APPCHECK_DEBUG_TOKEN; fall back to reCAPTCHA Enterprise instead of an unregistered UUID.
            Log.w(TAG, "No harness debug token found; falling back to reCAPTCHA Enterprise provider.")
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
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                Log.e(TAG, "recaptcha_site_key resource string is blank or pending publish.")
            }
        } else {
            Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
