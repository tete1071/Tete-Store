package com.example.auto.mirror

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.example.YolDostuApplication

class MirrorPermissionActivity : ComponentActivity() {

    private var requestInFlight = false

    // Runtime resolves androidx.fragment:fragment:1.5.7 (>= 1.3.0) and this extends ComponentActivity.
    @SuppressLint("InvalidFragmentVersionForActivityResult")
    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        requestInFlight = false
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenMirrorService.start(this, result.resultCode, data)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val alreadyMirroring = (application as? YolDostuApplication)
            ?.screenMirrorHolder
            ?.state
            ?.value
            ?.isMirroring == true
        if (alreadyMirroring) {
            finish()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            }
        }

        if (requestInFlight) return
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (manager == null) {
            finish()
            return
        }
        requestInFlight = true
        runCatching {
            captureLauncher.launch(manager.createScreenCaptureIntent())
        }.onFailure {
            requestInFlight = false
            finish()
        }
    }

    companion object {
        fun launch(context: Context) {
            val alreadyMirroring = (context.applicationContext as? YolDostuApplication)
                ?.screenMirrorHolder
                ?.state
                ?.value
                ?.isMirroring == true
            if (alreadyMirroring) return

            runCatching {
                context.startActivity(
                    Intent(context, MirrorPermissionActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
            }
        }
    }
}
