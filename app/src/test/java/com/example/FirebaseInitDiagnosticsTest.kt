package com.example

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.ai.FirebaseInitTracker
import com.example.ai.buildFirebaseDiagnosticSnapshot
import com.example.ai.configureAppCheck
import com.example.ai.ensureDefaultFirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseInitDiagnosticsTest {

    @Test
    fun `firebase resources initialize default FirebaseApp and diagnostics hide secret values`() {
        val app = ApplicationProvider.getApplicationContext<YolDostuApplication>()
        val options = FirebaseOptions.fromResource(app)
        assertNotNull("Expected google-services resources to produce FirebaseOptions", options)

        val firebaseApp = ensureDefaultFirebaseApp(app)
        assertNotNull("Expected ensureDefaultFirebaseApp to initialize default FirebaseApp", firebaseApp)

        val fakeIntent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "test-debug-token-value")
        configureAppCheck(app, fakeIntent)

        val snapshot = buildFirebaseDiagnosticSnapshot(app)
        assertTrue(snapshot.hasGoogleAppId)
        assertTrue(snapshot.hasGoogleApiKey)
        assertTrue(snapshot.hasProjectId)
        assertTrue(snapshot.hasGcmSenderId)
        assertTrue(snapshot.hasStorageBucket)
        assertTrue(snapshot.hasRecaptchaSiteKey)
        assertTrue(snapshot.firebaseAppCount >= 1)
        assertTrue(FirebaseInitTracker.appCheckStatus.isNotBlank())

        val displayText = snapshot.toDisplayText()
        assertTrue(displayText.contains("google_app_id: Var"))
        assertTrue(displayText.contains("google_api_key: Var"))
        assertTrue(displayText.contains("recaptcha_key: Var"))

        // Ensure raw credential values never leak into UI diagnostics text
        assertFalse(displayText.contains(options!!.apiKey))
        assertFalse(displayText.contains(options.applicationId))
        val recaptchaResId = app.resources.getIdentifier("recaptcha_site_key", "string", app.packageName)
        if (recaptchaResId != 0) {
            assertFalse(displayText.contains(app.getString(recaptchaResId)))
        }
    }
}
