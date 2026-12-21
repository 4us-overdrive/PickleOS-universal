package nl.krokant.pickleos

import android.content.Context
import android.graphics.Bitmap
import android.media.session.MediaController
import kotlinx.coroutines.flow.MutableStateFlow

/** Wat er nu speelt (Spotify of een andere muziek-app). */
data class MediaInfo(
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val position: Long,       // ms
    val positionTime: Long,   // SystemClock.elapsedRealtime() van die positie
    val speed: Float,
    val duration: Long,       // ms
    val pkg: String
)

/** Gedeelde toestand: meldingen en muziek, gevuld door PickleListener. */
object PickleState {
    val notificationCount = MutableStateFlow(0)
    val media = MutableStateFlow<MediaInfo?>(null)
    var controller: MediaController? = null
    /** Naam van de app waar je laatste melding vandaan komt. */
    val lastNotificationApp = MutableStateFlow("")
    /** Pickle Player weggeklikt met het kruisje: blijft weg tot de muziek stopt. */
    val playerDismissed = MutableStateFlow(false)
    /** Telt elke keer dat het startscherm weer in beeld komt. */
    val homeResumed = MutableStateFlow(0)
}

/** Simpele opslag van instellingen. */
object PicklePrefs {
    private const val FILE = "pickle"
    private const val LOCK = "lock_enabled"

    fun lockEnabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(LOCK, false)

    fun setLockEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(LOCK, on).apply()
    }

    private const val TIMER = "timer_enabled"

    fun timerEnabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(TIMER, false)

    fun setTimerEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(TIMER, on).apply()
    }

    private const val PINNED = "pinned"
    private const val HIDDEN = "hidden"

    /** Apps die je zelf met een "+" op je startscherm hebt gezet, in volgorde. */
    fun pinned(context: Context): List<String> =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(PINNED, "")!!
            .split("\n").filter { it.isNotBlank() }

    fun setPinned(context: Context, list: List<String>) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(PINNED, list.joinToString("\n")).apply()
    }

    /** Gedownloade apps die je van je startscherm hebt weggehaald. */
    fun hidden(context: Context): Set<String> =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getStringSet(HIDDEN, emptySet())!!.toSet()

    fun setHidden(context: Context, set: Set<String>) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putStringSet(HIDDEN, set).apply()
    }

    /** Een groep die je zelf hebt gemaakt (zoals Berichten of Werk): naam + apps. */
    fun groupName(context: Context, id: String): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("group_${id}_name", "Groep")!!

    fun groupApps(context: Context, id: String): List<String> =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("group_${id}_apps", "")!!
            .split("\n").filter { it.isNotBlank() }

    fun setGroup(context: Context, id: String, name: String, apps: List<String>) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("group_${id}_name", name)
            .putString("group_${id}_apps", apps.joinToString("\n"))
            .apply()
    }

    fun deleteGroup(context: Context, id: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .remove("group_${id}_name").remove("group_${id}_apps").apply()
    }

    /** Een eigen naam voor een app op je startscherm (leeg = de echte naam). */
    fun customLabel(context: Context, pkg: String): String? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("label_$pkg", null)

    fun setCustomLabel(context: Context, pkg: String, name: String) {
        val edit = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        if (name.isBlank()) edit.remove("label_$pkg") else edit.putString("label_$pkg", name.trim())
        edit.apply()
    }

    /** Pickle-achtergrond automatisch zetten (en na elke update vernieuwen). */
    fun wallpaperEnabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("wallpaper_on", false)

    fun setWallpaperEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("wallpaper_on", on).apply()
    }

    /** Met welke versie de achtergrond voor het laatst is gemaakt. */
    fun wallpaperVersion(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("wallpaper_version", "")!!

    fun setWallpaperVersion(context: Context, v: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("wallpaper_version", v).apply()
    }

    /** Welkom + rondleiding al gezien? */
    fun welcomed(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("welcomed", false)

    fun setWelcomed(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("welcomed", true).apply()
    }

    /** Op welke dag de confetti-pop-up voor het laatst kwam (bijv. "2026-12-21"). */
    fun lastCelebrated(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("last_celebrated", "")!!

    fun setLastCelebrated(context: Context, day: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("last_celebrated", day).apply()
    }

    /** Zelf gekozen pictogram en kleur voor een tegel (sleutel = app-pakket of "group:…"). */
    fun customIcon(context: Context, key: String): String? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("icon_$key", null)

    fun customColor(context: Context, key: String): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt("color_$key", -1)

    fun setCustomLook(context: Context, key: String, icon: String, color: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("icon_$key", icon).putInt("color_$key", color).apply()
    }

    /** De achtergronddienst is nodig voor het vergrendelscherm en/of de augurk-timer. */
    fun serviceNeeded(context: Context) = lockEnabled(context) || timerEnabled(context)

    /** Start of stop de achtergronddienst, afhankelijk van wat er aan staat. */
    fun syncService(context: Context) {
        if (serviceNeeded(context)) LockService.start(context) else LockService.stop(context)
    }
}
