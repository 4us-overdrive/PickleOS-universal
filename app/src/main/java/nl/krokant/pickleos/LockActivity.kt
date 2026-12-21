package nl.krokant.pickleos

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.media.session.PlaybackState
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** Het Pickle-vergrendelscherm. Ligt bovenop de echte (veilige) Android-vergrendeling. */
class LockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // Terug-knop doet niks: je komt alleen verder door te ontgrendelen.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
        setContent {
            LockRoot(
                onOpen = { unlock(null) },
                onPickle = { unlock(Intent(this, MainActivity::class.java)) },
                onAndroid = { unlock(Intent("android.settings.USER_SETTINGS")) }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        getSystemService(NotificationManager::class.java).cancel(LockService.ID_LOCK)
    }

    /** Vraagt Android om te ontgrendelen (vingerafdruk/pincode) en opent daarna eventueel iets. */
    private fun unlock(then: Intent?) {
        val done = {
            then?.let {
                try { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
            }
            finish()
        }
        val km = getSystemService(KeyguardManager::class.java)
        if (km.isKeyguardLocked) {
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = done()
            })
        } else {
            done()
        }
    }

    /** Toetsenbord op het muziekscherm: spatie = pauze, pijltjes = vorige/volgende. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val controls = PickleState.controller?.transportControls ?: return super.onKeyDown(keyCode, event)
        return when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> {
                if (PickleState.controller?.playbackState?.state == PlaybackState.STATE_PLAYING) controls.pause()
                else controls.play()
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> { controls.skipToPrevious(); true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { controls.skipToNext(); true }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}
