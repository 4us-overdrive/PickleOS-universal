package nl.krokant.pickleos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Draait op de achtergrond. Zodra je scherm uitgaat, zet hij het
 * Pickle-vergrendelscherm klaar, zodat je het ziet als je de telefoon pakt.
 */
class LockService : Service() {

    companion object {
        const val CH_SERVICE = "pickle_service"
        const val CH_LOCK = "pickle_lock"
        const val ID_SERVICE = 1
        const val ID_LOCK = 2
        const val CH_TIMER = "pickle_timer"
        const val ID_TIMER = 3

        /** Na zoveel minuten scrollen komt de augurk-melding. */
        const val LIMIT_MINUTES = 15L

        /** Apps waar je makkelijk in blijft hangen (aangevuld met Android-categorieën, zie Usage.kt). */
        val SCROLL_APPS = mapOf(
            "com.duckduckgo.mobile.android" to "DuckDuckGo",
            "com.snapchat.android" to "Snapchat",
            "com.discord" to "Discord",
            "com.google.android.youtube" to "YouTube",
            "com.instagram.android" to "Instagram",
            "com.instagram.barcelona" to "Threads",
            "com.zhiliaoapp.musically" to "TikTok",
            "com.ss.android.ugc.trill" to "TikTok",
            "com.facebook.katana" to "Facebook",
            "com.facebook.lite" to "Facebook Lite",
            "com.twitter.android" to "X",
            "com.reddit.frontpage" to "Reddit",
            "com.pinterest" to "Pinterest",
            "com.bereal.ft" to "BeReal",
            "tv.twitch.android.app" to "Twitch",
            "com.tumblr" to "Tumblr",
            "com.linkedin.android" to "LinkedIn",
            "com.vkontakte.android" to "VK",
            "org.joinmastodon.android" to "Mastodon",
            "xyz.blueskyweb.app" to "Bluesky",
            "com.lemon8.android" to "Lemon8",
            "com.google.android.apps.youtube.kids" to "YouTube Kids",
        )

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, LockService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockService::class.java))
        }
    }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF && PicklePrefs.lockEnabled(context)) showLock()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "Pickle OS op de achtergrond", NotificationManager.IMPORTANCE_MIN)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_LOCK, "Pickle-vergrendelscherm", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
            }
        )

        // De augurk-timer: met het eigen augurk-geluid
        val sound = Uri.parse("android.resource://$packageName/${R.raw.augurk}")
        nm.createNotificationChannel(
            NotificationChannel(CH_TIMER, "Augurk-timer", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    sound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
        )

        val ongoing = Notification.Builder(this, CH_SERVICE)
            .setSmallIcon(R.drawable.ic_pickle_small)
            .setContentTitle("Pickle OS houdt je in de gaten")
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID_SERVICE, ongoing, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID_SERVICE, ongoing)
        }

        ContextCompat.registerReceiver(
            this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        handler.post(timerTick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(timerTick)
        unregisterReceiver(screenOff)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showLock() {
        val open = Intent(this, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(
            this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // Een "volledig scherm"-melding is de officiële manier om bij een uit/vergrendeld scherm
        // een eigen scherm te tonen (zoals een wekker). Het scherm gaat hier niet van aan.
        val n = Notification.Builder(this, CH_LOCK)
            .setSmallIcon(R.drawable.ic_pickle_small)
            .setContentTitle("Pickle OS")
            .setCategory(Notification.CATEGORY_ALARM)
            .setFullScreenIntent(pi, true)
            .setAutoCancel(true)
            .build()
        try {
            getSystemService(NotificationManager::class.java).notify(ID_LOCK, n)
        } catch (e: SecurityException) { /* geen meldingen-toestemming */ }
        // Probeer het ook direct; lukt dat niet, dan doet de melding het werk.
        try { startActivity(open) } catch (e: Exception) { }
    }

    // ───────────── Augurk-timer ─────────────

    private val handler = Handler(Looper.getMainLooper())
    private val timerTick = object : Runnable {
        override fun run() {
            if (PicklePrefs.timerEnabled(this@LockService)) checkUsage()
            handler.postDelayed(this, 30_000)
        }
    }

    private var warnedSession = 0L
    private var warnedLevel = 0L

    /**
     * Kijkt (met jouw toestemming) hoe lang je al aan één stuk in scroll-apps zit.
     * Wisselen tussen scroll-apps (Instagram → TikTok) telt als één sessie; de sessie stopt
     * als je scherm uitgaat of je langer dan een minuut iets anders doet.
     * Wordt elke keer opnieuw berekend, dus het werkt ook als Android de dienst even stopte.
     */
    private fun checkUsage() {
        val usm = getSystemService(UsageStatsManager::class.java) ?: return
        val now = System.currentTimeMillis()
        val events = try { usm.queryEvents(now - 3 * 60 * 60 * 1000, now) } catch (e: Exception) { return } ?: return
        var sessionStart: Long? = null
        var breakSince: Long? = null
        var lastApp: String? = null
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (isScrollApp(this, e.packageName)) {
                        val gap = breakSince
                        if (sessionStart == null || (gap != null && e.timeStamp - gap > 60_000)) sessionStart = e.timeStamp
                        breakSince = null
                        lastApp = e.packageName
                    } else if (sessionStart != null && breakSince == null) {
                        breakSince = e.timeStamp
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> { sessionStart = null; breakSince = null }
            }
        }
        val start = sessionStart ?: return
        if (breakSince != null) return // nu even niet aan het scrollen
        val minutes = (now - start) / 60_000
        val level = minutes / LIMIT_MINUTES
        if (start != warnedSession) { warnedSession = start; warnedLevel = 0 }
        if (level >= 1 && level > warnedLevel) {
            warnedLevel = level
            warn(lastApp?.let { scrollAppName(this, it) } ?: "je telefoon", minutes)
        }
    }

    private fun warn(app: String, minutes: Long) {
        val home = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(this, CH_TIMER)
            .setSmallIcon(R.drawable.ic_pickle_small)
            .setContentTitle("Tijd voor een augurk?")
            .setContentText("Je zit al $minutes minuten op $app. Even pauze?")
            .setContentIntent(home)
            .setAutoCancel(true)
            .build()
        try {
            getSystemService(NotificationManager::class.java).notify(ID_TIMER, n)
        } catch (e: SecurityException) { }
    }
}
