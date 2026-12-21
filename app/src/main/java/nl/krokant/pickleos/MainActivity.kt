package nl.krokant.pickleos

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Donkere statusbalk-icoontjes op de crème achtergrond
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent { PickleHome() }
    }

    override fun onResume() {
        super.onResume()
        PickleState.homeResumed.value++ // laat het startscherm o.a. de confetti opnieuw checken
        // Vergrendelscherm of augurk-timer aan? Zorg dat de achtergronddienst draait.
        if (PicklePrefs.serviceNeeded(this)) LockService.start(this)
        // Pickle-achtergrond aan? Na een update krijgt hij het nieuwe versienummer.
        PickleWallpaper.refreshIfNeeded(this)
    }
}
