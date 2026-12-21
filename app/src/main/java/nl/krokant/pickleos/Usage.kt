package nl.krokant.pickleos

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Process
import java.time.LocalDate
import java.time.ZoneId

/** Heeft Pickle OS toestemming om app-gebruik te zien? (Pickle-instellingen, stap 4) */
fun hasUsageAccess(context: Context): Boolean {
    val ops = context.getSystemService(AppOpsManager::class.java)
    return ops.unsafeCheckOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
    ) == AppOpsManager.MODE_ALLOWED
}

/**
 * Hoeveel minuten je vandaag in scroll-apps zat (dezelfde apps als de augurk-timer).
 * Geeft null als Pickle OS dat niet mag zien.
 */
fun scrollMinutesToday(context: Context): Long? {
    val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return scrollMinutesBetween(context, midnight, System.currentTimeMillis())
}

/** Hoeveel minuten je gisteren in scroll-apps zat (voor de confetti-pop-up). */
fun scrollMinutesYesterday(context: Context): Long? {
    val today = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val yesterday = LocalDate.now().minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return scrollMinutesBetween(context, yesterday, today)
}

/** Telt de minuten in scroll-apps tussen twee momenten. */
fun scrollMinutesBetween(context: Context, from: Long, until: Long): Long? {
    if (!hasUsageAccess(context)) return null
    val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
    val now = until
    val events = try { usm.queryEvents(from, until) } catch (e: Exception) { return null } ?: return null

    var total = 0L
    var openPkg: String? = null
    var openSince = 0L
    val e = UsageEvents.Event()

    fun close(at: Long) {
        if (openPkg != null) total += (at - openSince).coerceAtLeast(0)
        openPkg = null
    }

    while (events.hasNextEvent()) {
        events.getNextEvent(e)
        when (e.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED -> {
                if (e.packageName != openPkg) {
                    close(e.timeStamp)
                    if (isScrollApp(context, e.packageName)) {
                        openPkg = e.packageName
                        openSince = e.timeStamp
                    }
                }
            }
            UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                if (e.packageName == openPkg) close(e.timeStamp)
            }
            UsageEvents.Event.SCREEN_NON_INTERACTIVE -> close(e.timeStamp)
        }
    }
    close(now)
    return total / 60_000
}

/** Chat- en werk-apps die Android soms ook "sociaal" noemt, maar die geen scroll-apps zijn. */
private val NOT_SCROLL = setOf(
    "com.whatsapp", "com.whatsapp.w4b", "org.thoughtcrime.securesms", "org.telegram.messenger",
    "com.google.android.apps.messaging", "com.microsoft.teams", "com.microsoft.office.outlook",
    "com.google.android.gm",
    "com.spotify.music", "com.google.android.dialer", "com.android.contacts"
)

private val scrollCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

/**
 * Is dit een app om in te blijven hangen? Ja als hij in de vaste lijst staat,
 * of als de app zichzelf bij Android "sociaal" of "video" noemt.
 */
fun isScrollApp(context: Context, pkg: String): Boolean {
    if (pkg == context.packageName || pkg in NOT_SCROLL) return false
    if (pkg in LockService.SCROLL_APPS) return true
    return scrollCache.getOrPut(pkg) {
        try {
            val cat = context.packageManager.getApplicationInfo(pkg, 0).category
            cat == ApplicationInfo.CATEGORY_SOCIAL || cat == ApplicationInfo.CATEGORY_VIDEO
        } catch (e: Exception) { false }
    }
}

/** De naam van een scroll-app (of null als het er geen is). */
fun scrollAppName(context: Context, pkg: String): String? {
    if (!isScrollApp(context, pkg)) return null
    return LockService.SCROLL_APPS[pkg] ?: try {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }
}
