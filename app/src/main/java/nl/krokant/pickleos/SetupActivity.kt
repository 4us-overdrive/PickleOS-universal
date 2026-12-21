package nl.krokant.pickleos

import android.Manifest
import android.app.AppOpsManager
import android.content.ContentValues
import android.media.MediaPlayer
import android.os.Environment
import android.os.Process
import android.provider.MediaStore
import android.widget.Toast
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.min
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Pickle-instellingen: toestemmingen geven en het vergrendelscherm aanzetten. Open via het logo. */
class SetupActivity : ComponentActivity() {

    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent { SetupScreen(resumes) { finish() } }
    }

    override fun onResume() {
        super.onResume()
        resumes++ // status opnieuw controleren als je terugkomt uit Android-instellingen
    }
}

private fun canPostNotifications(c: Context) =
    Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun canReadNotifications(c: Context) =
    NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)

private fun canSeeUsage(c: Context): Boolean {
    val ops = c.getSystemService(AppOpsManager::class.java)
    return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
}

private fun playPickleSound(c: Context) {
    MediaPlayer.create(c, R.raw.augurk)?.apply {
        setOnCompletionListener { it.release() }
        start()
    }
}

/** Zet het augurk-geluid bij je meldingsgeluiden, zodat je het in Android kunt kiezen. */
private fun savePickleSound(c: Context) {
    try {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "Augurk.wav")
            put(MediaStore.Audio.Media.TITLE, "Augurk")
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/x-wav")
            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_NOTIFICATIONS)
            put(MediaStore.Audio.Media.IS_NOTIFICATION, 1)
        }
        val uri = c.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("geen plek")
        c.contentResolver.openOutputStream(uri)?.use { out ->
            c.resources.openRawResource(R.raw.augurk).use { it.copyTo(out) }
        }
        Toast.makeText(c, "Opgeslagen! Kies nu 'Augurk' als standaard meldingsgeluid.", Toast.LENGTH_LONG).show()
        try { c.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) } catch (e: Exception) { }
    } catch (e: Exception) {
        Toast.makeText(c, "Opslaan lukte niet: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

private fun canFullScreen(c: Context) =
    Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

@Composable
private fun SetupScreen(resumes: Int, onDone: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val key = resumes + refresh // lees opnieuw bij terugkomen

    val askPost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    val post = remember(key) { canPostNotifications(context) }
    val read = remember(key) { canReadNotifications(context) }
    val full = remember(key) { canFullScreen(context) }
    val lockOn = remember(key) { PicklePrefs.lockEnabled(context) }
    val timerOn = remember(key) { PicklePrefs.timerEnabled(context) }
    val battery = remember(key) { context.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName) }
    val usage = remember(key) { canSeeUsage(context) }
    val wallpaperOn = remember(key) { PicklePrefs.wallpaperEnabled(context) }

    fun open(intent: Intent) {
        try { context.startActivity(intent) } catch (e: Exception) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Pickle.Cream).systemBarsPadding()) {
        val density = LocalDensity.current
        val scale = remember(maxWidth, maxHeight, density) { Scale(min(maxWidth, maxHeight).value / 720f, density) }
        CompositionLocalProvider(LocalScale provides scale) {
            val s = LocalScale.current
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(s.dp(40f)),
                verticalArrangement = Arrangement.spacedBy(s.dp(14f))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("INSTELLINGEN", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(40f), color = Pickle.Dark, modifier = Modifier.weight(1f))
                    SmallButton("Klaar", Pickle.Dark, Pickle.Cream, onDone)
                }
                Text(
                    "Geef Pickle OS deze toestemmingen voor het vergrendelscherm, het meldingen-rondje en de Pickle Player.",
                    fontFamily = Mono, fontSize = s.sp(15f), lineHeight = s.sp(22f), color = Pickle.Moss
                )

                StepRow("1", "Meldingen sturen", "Nodig om het vergrendelscherm te tonen.", post) {
                    if (Build.VERSION.SDK_INT >= 33) askPost.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                StepRow(
                    "2", "Meldingen lezen",
                    "Voor het meldingen-rondje en de Pickle Player. Lukt aanzetten niet? Tik op 'Beperkte instellingen' hieronder.",
                    read
                ) { open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                StepRow("3", "Volledig scherm", "Zodat Pickle OS over het vergrendelscherm mag.", full) {
                    if (Build.VERSION.SDK_INT >= 34) {
                        open(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")))
                    }
                }

                SmallButton("Beperkte instellingen toestaan", Pickle.Light, Pickle.Dark) {
                    open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                }

                StepRow("4", "Gebruik bijhouden", "Voor de augurk-timer: zien hoe lang je in een app zit.", usage) {
                    open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
                StepRow("5", "Batterij: niet beperken", "Zodat Android de augurk-timer niet stopzet.", battery) {
                    open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
                }

                Spacer(Modifier.size(s.dp(6f)))
                ToggleRow("Pickle-vergrendelscherm", lockOn) {
                    PicklePrefs.setLockEnabled(context, !lockOn)
                    PicklePrefs.syncService(context)
                    refresh++
                }
                ToggleRow("Augurk-timer (15 min)", timerOn) {
                    PicklePrefs.setTimerEnabled(context, !timerOn)
                    PicklePrefs.syncService(context)
                    refresh++
                }
                ToggleRow("Pickle-achtergrond", wallpaperOn) {
                    val on = !wallpaperOn
                    PicklePrefs.setWallpaperEnabled(context, on)
                    if (on) {
                        Toast.makeText(context, "Achtergrond wordt gemaakt…", Toast.LENGTH_SHORT).show()
                        val app = context.applicationContext
                        Thread {
                            val ok = PickleWallpaper.apply(app)
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                Toast.makeText(app, if (ok) "Pickle-achtergrond staat erop!" else "Achtergrond zetten lukte niet", Toast.LENGTH_SHORT).show()
                            }
                        }.start()
                    } else {
                        PicklePrefs.setWallpaperVersion(context, "")
                    }
                    refresh++
                }

                // Het augurk-geluid
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.dp(10f))) {
                    SmallButton("Luister", Pickle.Light, Pickle.Dark) { playPickleSound(context) }
                    SmallButton("Augurk-geluid als meldingsgeluid", Pickle.Green, Pickle.Light) { savePickleSound(context) }
                }
            }
        }
    }
}

@Composable
private fun StepRow(nr: String, title: String, info: String, done: Boolean, onClick: () -> Unit) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(22f))
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Pickle.Light)
            .border(s.dp(2.5f), Pickle.Dark, shape)
            .clickable(enabled = !done, onClick = onClick)
            .padding(s.dp(16f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(s.dp(44f)).clip(CircleShape).background(if (done) Pickle.Green else Pickle.Coral),
            contentAlignment = Alignment.Center
        ) {
            Text(if (done) "✓" else nr, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(20f), color = if (done) Pickle.Light else Pickle.Dark)
        }
        Spacer(Modifier.width(s.dp(14f)))
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(20f), color = Pickle.Dark)
            Text(info, fontFamily = Mono, fontSize = s.sp(13f), lineHeight = s.sp(18f), color = Pickle.Moss)
        }
        Spacer(Modifier.width(s.dp(10f)))
        Text(if (done) "OK" else "Toestaan", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(14f), color = if (done) Pickle.Green else Pickle.Dark)
    }
}

@Composable
private fun SmallButton(label: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(14f))
    Text(
        label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(16f), color = fg,
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(s.dp(2f), Pickle.Dark, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = s.dp(16f), vertical = s.dp(12f))
    )
}

@Composable
private fun ToggleRow(label: String, on: Boolean, onClick: () -> Unit) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(24f))
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (on) Pickle.Coral else Pickle.Light)
            .border(s.dp(2.5f), Pickle.Dark, shape)
            .clickable(onClick = onClick)
            .padding(s.dp(20f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(22f), color = Pickle.Dark, modifier = Modifier.weight(1f))
        Text(if (on) "AAN" else "UIT", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(30f), color = Pickle.Dark)
    }
}
