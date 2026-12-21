package nl.krokant.pickleos

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.Color

/** Wat er gebeurt als je op een tegel tikt. */
sealed interface Action {
    /** Open een app via zijn pakketnaam. */
    data class App(val pkg: String, val label: String) : Action
    /** Open iets via een Android-intent (bellen, camera, ...). */
    data class Open(val label: String, val make: () -> Intent) : Action
    /** Open een keuzemenu (een groep die je zelf hebt gemaakt). */
    data class Menu(val title: String, val items: List<Tile>) : Action
    /** Open een eigen Pickle-scherm (bellen, contacten). */
    data class Screen(val label: String, val cls: Class<*>) : Action
}

data class Tile(
    val name: String,
    val key: Char,
    val bg: Color,
    val fg: Color,
    val icon: String,
    val action: Action,
    /** Optioneel: in plaats van icoon + naam een groot woord in dot-matrix-letters. */
    val wordmark: String? = null,
    /** Zelf toegevoegd: ingedrukt houden geeft opties (weghalen, groep maken). */
    val removable: Boolean = false,
    /** Als dit een zelfgemaakte groep is: het nummer van die groep. */
    val groupId: String? = null,
    /** Index in tileColors (voor de pictogram-kiezer). */
    val colorIndex: Int = 0
) {
    /** Sleutel waaronder een eigen pictogram/kleur wordt bewaard. */
    val lookKey: String? get() = groupId?.let { GROUP_PREFIX + it } ?: (action as? Action.App)?.pkg
}


private const val ICON_PHONE = "M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1 1 .4 1.9.7 2.8a2 2 0 0 1-.5 2.1L8 9.9a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.8.7a2 2 0 0 1 1.7 2z"
private const val ICON_CAMERA = "M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2zM12 17a4 4 0 1 0 0-8 4 4 0 0 0 0 8z"
private const val ICON_MESSAGE = "M4 4h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H8l-4 4V6a2 2 0 0 1 2-2z"
private const val ICON_PERSON = "M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21a8 8 0 0 1 16 0"

private const val ICON_SETTINGS = "M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6"

/**
 * De vaste tegels van Pickle OS universeel: alleen de basis.
 * De rest kiest iedereen zelf met een "+".
 */
val fixedTiles = listOf(
    Tile("Bellen", 'B', Pickle.Dark, Pickle.Cream, ICON_PHONE, Action.Screen("Bellen", DialerActivity::class.java)),
    Tile("Berichten", 'S', Pickle.Green, Pickle.Light, ICON_MESSAGE, Action.Open("Berichten") {
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
    }),
    Tile("Camera", 'C', Pickle.Coral, Pickle.Dark, ICON_CAMERA, Action.Open("Camera") { Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) }),
    Tile("Contacten", 'N', Pickle.Light, Pickle.Dark, ICON_PERSON, Action.Screen("Contacten", ContactsActivity::class.java)),
    Tile("Instellingen", 'I', Pickle.Dark, Pickle.Cream, ICON_SETTINGS, Action.Open("Instellingen") { Intent(Settings.ACTION_SETTINGS) }),
)

/** Alle pakketnamen die al een eigen tegel of menu-plek hebben. */
val knownPackages: Set<String> by lazy {
    fun collect(tiles: List<Tile>): List<String> = tiles.flatMap { t ->
        when (val a = t.action) {
            is Action.App -> listOf(a.pkg)
            is Action.Menu -> collect(a.items)
            else -> emptyList()
        }
    }
    collect(fixedTiles).toSet()
}

private val userColors = listOf(Pickle.Light to Pickle.Dark, Pickle.Green to Pickle.Light, Pickle.Coral to Pickle.Dark)

/** Alle apps met een icoon in je app-lijst: pakketnaam → naam, op alfabet. */
fun allLaunchableApps(context: Context): List<Pair<String, String>> {
    val pm = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(launcher, 0)
        .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
        .filter { it.first != context.packageName }
        .distinctBy { it.first }
        .sortedBy { it.second.lowercase() }
}

const val GROUP_PREFIX = "group:"
private const val ICON_FOLDER = "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM8 13h8"

/** Alle apps die al in een zelfgemaakte groep zitten. */
private fun appsInGroups(context: Context): Set<String> =
    PicklePrefs.pinned(context)
        .filter { it.startsWith(GROUP_PREFIX) }
        .flatMap { PicklePrefs.groupApps(context, it.removePrefix(GROUP_PREFIX)) }
        .toSet()

/**
 * De tegels die jij zelf toevoegt (losse apps en groepen), plus apps die je ná Pickle OS
 * hebt gedownload. Apps die er al stonden voordat je Pickle OS installeerde, blijven
 * onzichtbaar tot je ze zelf met een "+" toevoegt (ze staan nog gewoon op je telefoon).
 */
fun userTiles(context: Context): List<Tile> {
    val pm = context.packageManager
    val apps = allLaunchableApps(context)
    // Echte namen, behalve als je een app zelf hebt hernoemd
    val labels = apps.associate { (pkg, label) -> pkg to (PicklePrefs.customLabel(context, pkg) ?: label) }
    val pinned = PicklePrefs.pinned(context)
    val hidden = PicklePrefs.hidden(context)
    val grouped = appsInGroups(context)
    val pickleSince = try { pm.getPackageInfo(context.packageName, 0).firstInstallTime } catch (e: Exception) { 0L }
    fun downloadedAfterPickle(pkg: String) = try {
        val info = pm.getPackageInfo(pkg, 0)
        (info.applicationInfo!!.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && info.firstInstallTime > pickleSince
    } catch (e: Exception) { false }

    val entries = pinned.filter { it.startsWith(GROUP_PREFIX) || it in labels }
    val auto = apps.map { it.first }.filter {
        it !in pinned && it !in grouped && it !in hidden && it !in knownPackages && downloadedAfterPickle(it)
    }
    return (entries + auto).mapIndexed { i, entry ->
        val custom = PicklePrefs.customColor(context, entry)
        val colorIndex = if (custom in tileColors.indices) custom else listOf(0, 2, 1)[i % 3]
        val (bg, fg) = tileColors[colorIndex]
        val icon = PicklePrefs.customIcon(context, entry)
        if (entry.startsWith(GROUP_PREFIX)) {
            val id = entry.removePrefix(GROUP_PREFIX)
            val name = PicklePrefs.groupName(context, id)
            val items = PicklePrefs.groupApps(context, id).filter { it in labels }.take(9).mapIndexed { j, pkg ->
                val (b2, f2) = userColors[j % userColors.size]
                Tile(labels[pkg]!!, '1' + j, b2, f2, PicklePrefs.customIcon(context, pkg) ?: ICON_LETTER, Action.App(pkg, labels[pkg]!!))
            }
            Tile(name, ' ', bg, fg, icon ?: ICON_FOLDER, Action.Menu(name.uppercase(), items), removable = true, groupId = id, colorIndex = colorIndex)
        } else {
            val label = labels[entry] ?: entry
            Tile(label, ' ', bg, fg, icon ?: ICON_LETTER, Action.App(entry, label), removable = true, colorIndex = colorIndex)
        }
    }
}

/** Apps die je met een "+" nog kunt toevoegen (alles wat nog niet op je startscherm staat). */
fun addableApps(context: Context, shown: Set<String>): List<Pair<String, String>> {
    val grouped = appsInGroups(context)
    return allLaunchableApps(context).filter { it.first !in shown && it.first !in grouped && it.first !in knownPackages }
}

/** Apps die je in een groep kunt stoppen (ook apps die al los op je startscherm staan). */
fun groupCandidates(context: Context, exclude: Set<String>): List<Pair<String, String>> {
    val grouped = appsInGroups(context)
    return allLaunchableApps(context).filter { it.first !in exclude && it.first !in grouped && it.first !in knownPackages }
}

/** Zet een app op je startscherm. */
fun pinApp(context: Context, pkg: String) {
    PicklePrefs.setPinned(context, PicklePrefs.pinned(context) - pkg + pkg)
    PicklePrefs.setHidden(context, PicklePrefs.hidden(context) - pkg)
}

/** Haal een app van je startscherm (de app zelf blijft op je telefoon). */
fun removeApp(context: Context, pkg: String) {
    PicklePrefs.setPinned(context, PicklePrefs.pinned(context) - pkg)
    PicklePrefs.setHidden(context, PicklePrefs.hidden(context) + pkg)
}

/** Maak van twee apps een groep met een eigen naam, op de plek van de eerste app. */
fun makeGroup(context: Context, first: String, second: String, name: String) {
    val id = System.currentTimeMillis().toString()
    PicklePrefs.setGroup(context, id, name.ifBlank { "Groep" }, listOf(first, second))
    val pinned = PicklePrefs.pinned(context).toMutableList()
    pinned.remove(second)
    val at = pinned.indexOf(first)
    if (at >= 0) pinned[at] = GROUP_PREFIX + id else pinned += GROUP_PREFIX + id
    PicklePrefs.setPinned(context, pinned)
    PicklePrefs.setHidden(context, PicklePrefs.hidden(context) - first - second)
}

/** Stop nog een app in een bestaande groep. */
fun addToGroup(context: Context, id: String, pkg: String) {
    val apps = (PicklePrefs.groupApps(context, id) + pkg).distinct()
    PicklePrefs.setGroup(context, id, PicklePrefs.groupName(context, id), apps)
    PicklePrefs.setPinned(context, PicklePrefs.pinned(context) - pkg)
    PicklePrefs.setHidden(context, PicklePrefs.hidden(context) - pkg)
}

/** Geef een app een eigen naam (leeg = terug naar de echte naam). */
fun renameApp(context: Context, pkg: String, name: String) = PicklePrefs.setCustomLabel(context, pkg, name)

/** Geef een groep een nieuwe naam. */
fun renameGroup(context: Context, id: String, name: String) {
    if (name.isBlank()) return
    PicklePrefs.setGroup(context, id, name.trim(), PicklePrefs.groupApps(context, id))
}

/** Hef een groep op: de apps komen weer los op je startscherm. */
fun ungroup(context: Context, id: String) {
    val apps = PicklePrefs.groupApps(context, id)
    val pinned = PicklePrefs.pinned(context).toMutableList()
    val at = pinned.indexOf(GROUP_PREFIX + id)
    val loose = apps.filter { it !in pinned }
    if (at >= 0) {
        pinned.removeAt(at)
        pinned.addAll(at, loose)
    } else {
        pinned.addAll(loose)
    }
    PicklePrefs.setPinned(context, pinned)
    PicklePrefs.deleteGroup(context, id)
}

/**
 * Alle pagina's: eerst de vaste tegels, dan jouw eigen tegels, [perPage] per pagina
 * (6 op een vierkant scherm, 12 op een lang scherm). Er blijft altijd een "+" over.
 */
fun buildPages(user: List<Tile>, perPage: Int): List<List<Tile>> {
    val result = (fixedTiles + user).chunked(perPage).toMutableList()
    if (result.isEmpty() || result.last().size >= perPage) result += emptyList<Tile>()
    return result
}

/** Start de app of actie achter een tegel. */
fun launch(context: Context, action: Action) {
    val intent: Intent? = when (action) {
        is Action.App -> context.packageManager.getLaunchIntentForPackage(action.pkg)
        is Action.Open -> action.make()
        is Action.Screen -> Intent(context, action.cls)
        is Action.Menu -> return
    }
    val label = when (action) {
        is Action.App -> action.label
        is Action.Open -> action.label
        is Action.Screen -> action.label
        is Action.Menu -> action.title
    }
    if (intent == null) {
        Toast.makeText(context, "$label staat (nog) niet op deze telefoon", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Geen app gevonden voor $label", Toast.LENGTH_SHORT).show()
    }
}
