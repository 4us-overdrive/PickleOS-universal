package nl.krokant.pickleos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Waarvoor de app-lijst open is. */
/** Waarvoor je een naam typt. */
private const val ICON_NOTES = "M9 4H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2h-2M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V3a1 1 0 0 1 1-1zM9 12h6M9 16h4"

private sealed interface Naming {
    data class NewGroup(val first: String, val second: String) : Naming
    data class RenameApp(val pkg: String, val current: String) : Naming
    data class RenameGroup(val id: String, val current: String) : Naming
}

private sealed interface Pick {
    data object Add : Pick
    data class Group(val first: String) : Pick
    data class AddTo(val id: String, val members: List<String>) : Pick
}

/** Heeft deze telefoon een echt toetsenbord? Dan tonen we de sneltoetsen op de tegels. */
private val LocalHasKeyboard = compositionLocalOf { false }

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.forLanguageTag("nl"))

@Composable
fun PickleHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Jouw eigen tegels (met "+" toegevoegd of nieuw gedownload) komen achteraan.
    val user = remember { mutableStateOf(userTiles(context)) }
    fun refresh() { user.value = userTiles(context) }
    // Vierkant scherm: 2 rijen tegels. Lang scherm (gewone telefoon): 4 rijen.
    val config = LocalConfiguration.current
    val rows = if (config.screenHeightDp.toFloat() / config.screenWidthDp.coerceAtLeast(1) > 1.4f) 4 else 2
    val perPage = rows * 3
    val hasKeyboard = config.keyboard == Configuration.KEYBOARD_QWERTY
    val pages = buildPages(user.value, perPage)
    val pagerState = rememberPagerState(pageCount = { buildPages(user.value, perPage).size })
    // Eerste keer? Welkom + rondleiding.
    var welcome by remember { mutableStateOf(!PicklePrefs.welcomed(context)) }
    var picker by remember { mutableStateOf<Pick?>(null) }      // app-lijst open?
    var options by remember { mutableStateOf<Tile?>(null) }     // opties na ingedrukt houden
    var iconFor by remember { mutableStateOf<Tile?>(null) }     // pictogram kiezen
    var naming by remember { mutableStateOf<Naming?>(null) }   // naam typen (groep maken of hernoemen)
    // Confetti! Gisteren onder het uur gescrold? Dan één keer per dag de pop-up.
    var celebrate by remember { mutableStateOf<Long?>(null) }
    val resumes by PickleState.homeResumed.collectAsState()
    LaunchedEffect(resumes) {
        val today = LocalDate.now().toString()
        if (PicklePrefs.lastCelebrated(context) != today) {
            val yesterday = withContext(Dispatchers.IO) { scrollMinutesYesterday(context) }
            if (yesterday != null && yesterday < 60 && !welcome) celebrate = yesterday
        }
    }
    val overlayOpen = picker != null || options != null || naming != null || celebrate != null || iconFor != null || welcome

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                refresh()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    // Hoeveel minuten je vandaag hebt gescrold (elke minuut bijgewerkt)
    val scrollMinutes by produceState<Long?>(null) {
        while (true) {
            value = withContext(Dispatchers.IO) { scrollMinutesToday(context) }
            delay(60_000)
        }
    }
    var menu by remember { mutableStateOf<Action.Menu?>(null) }
    val focus = remember { FocusRequester() }

    // De klok: elke seconde bijwerken.
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1_000)
        }
    }

    // Een launcher mag niet "terug" naar niks: terug sluit alleen het menu of gaat naar pagina 1.
    BackHandler {
        if (iconFor != null) iconFor = null
        else if (celebrate != null) { PicklePrefs.setLastCelebrated(context, LocalDate.now().toString()); celebrate = null }
        else if (naming != null) naming = null
        else if (picker != null) picker = null
        else if (options != null) options = null
        else if (menu != null) menu = null
        else scope.launch { pagerState.animateScrollToPage(0) }
    }

    fun open(tile: Tile) {
        val action = tile.action
        if (action is Action.Menu) menu = action
        else {
            menu = null
            launch(context, action)
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Pickle.Cream)
            .systemBarsPadding()
            .focusRequester(focus)
            .focusable()
            // Een fysiek toetsenbord (zoals op een Unihertz): letter = app openen.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || overlayOpen) return@onPreviewKeyEvent false
                when {
                    event.key == Key.Escape && menu != null -> { menu = null; true }
                    event.key == Key.DirectionRight -> {
                        scope.launch { pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(pages.lastIndex)) }; true
                    }
                    event.key == Key.DirectionLeft -> {
                        scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) }; true
                    }
                    else -> {
                        val ch = event.nativeKeyEvent.unicodeChar.toChar().uppercaseChar()
                        val list = menu?.items ?: pages.flatten()
                        val tile = list.firstOrNull { it.key != ' ' && it.key == ch }
                        if (tile != null) { open(tile); true } else false
                    }
                }
            }
    ) {
        val density = LocalDensity.current
        val scale = remember(maxWidth, maxHeight, density) {
            Scale(min(maxWidth, maxHeight).value / 720f, density)
        }
        CompositionLocalProvider(LocalScale provides scale, LocalHasKeyboard provides hasKeyboard) {
            HomeContent(
                time = now.format(timeFormat),
                date = now.format(dateFormat).uppercase(),
                scrollMinutes = scrollMinutes,
                pageCount = pages.size,
                rows = rows,
                currentPage = pagerState.currentPage,
                pager = {
                    HorizontalPager(state = pagerState) { page ->
                        TileGrid(
                            pages.getOrElse(page) { emptyList() },
                            perPage = perPage,
                            onOpen = ::open,
                            onAdd = { picker = Pick.Add },
                            onLongPress = { tile -> options = tile }
                        )
                    }
                }
            )
            menu?.let { m -> ChooserMenu(m.title, m.items, onPick = ::open, onClose = { menu = null }) }
            // Opties na ingedrukt houden
            options?.let { tile ->
                val app = (tile.action as? Action.App)?.pkg
                val group = tile.groupId
                if (group != null) {
                    TileOptions(
                        title = tile.name,
                        choices = listOf(
                            "App toevoegen aan groep" to {
                                options = null
                                picker = Pick.AddTo(group, PicklePrefs.groupApps(context, group))
                            },
                            "Hernoemen" to {
                                options = null
                                naming = Naming.RenameGroup(group, tile.name)
                            },
                            "Pictogram" to {
                                options = null
                                iconFor = tile
                            },
                            "Groep opheffen" to {
                                options = null
                                ungroup(context, group)
                                refresh()
                            }
                        ),
                        onClose = { options = null }
                    )
                } else if (app != null) {
                    TileOptions(
                        title = tile.name,
                        choices = listOf(
                            "Weghalen" to {
                                options = null
                                removeApp(context, app)
                                refresh()
                                Toast.makeText(context, "${tile.name} staat niet meer op je startscherm", Toast.LENGTH_SHORT).show()
                            },
                            "Groep maken" to {
                                options = null
                                picker = Pick.Group(app)
                            },
                            "Hernoemen" to {
                                options = null
                                naming = Naming.RenameApp(app, tile.name)
                            },
                            "Pictogram" to {
                                options = null
                                iconFor = tile
                            }
                        ),
                        onClose = { options = null }
                    )
                }
            }

            // Pictogram en kleur kiezen
            iconFor?.let { tile ->
                IconPicker(
                    tile = tile,
                    startIcon = tile.icon,
                    startColor = tile.colorIndex,
                    onDone = { icon, color ->
                        tile.lookKey?.let { PicklePrefs.setCustomLook(context, it, icon, color) }
                        iconFor = null
                        refresh()
                    },
                    onCancel = { iconFor = null }
                )
            }

            // App-lijst: toevoegen, groep maken of aan groep toevoegen
            picker?.let { mode ->
                val shown = user.value.mapNotNull { (it.action as? Action.App)?.pkg }.toSet()
                val (title, apps) = when (mode) {
                    Pick.Add -> "APP TOEVOEGEN" to remember(mode, shown) { addableApps(context, shown) }
                    is Pick.Group -> "KIES 2E APP" to remember(mode) { groupCandidates(context, setOf(mode.first)) }
                    is Pick.AddTo -> "AAN GROEP" to remember(mode) { groupCandidates(context, mode.members.toSet()) }
                }
                AppPicker(
                    title = title,
                    apps = apps,
                    onPick = { pkg ->
                        picker = null
                        when (mode) {
                            Pick.Add -> { pinApp(context, pkg); refresh() }
                            is Pick.Group -> naming = Naming.NewGroup(mode.first, pkg)
                            is Pick.AddTo -> { addToGroup(context, mode.id, pkg); refresh() }
                        }
                    },
                    onClose = { picker = null }
                )
            }

            // De confetti-pop-up
            celebrate?.let { minutes ->
                CelebrateOverlay(minutes) {
                    PicklePrefs.setLastCelebrated(context, LocalDate.now().toString())
                    celebrate = null
                }
            }

            // Eerste keer: welkom en rondleiding
            if (welcome) {
                WelcomeFlow { openSetup ->
                    PicklePrefs.setWelcomed(context)
                    welcome = false
                    if (openSetup) context.startActivity(Intent(context, SetupActivity::class.java))
                }
            }

            // Naam typen: nieuwe groep of hernoemen
            naming?.let { target ->
                val (title, start, button) = when (target) {
                    is Naming.NewGroup -> Triple("NAAM VAN DE GROEP", "", "Maak groep")
                    is Naming.RenameApp -> Triple("HERNOEMEN", target.current, "Opslaan")
                    is Naming.RenameGroup -> Triple("HERNOEMEN", target.current, "Opslaan")
                }
                NameDialog(
                    title = title,
                    initial = start,
                    button = button,
                    onDone = { name ->
                        naming = null
                        when (target) {
                            is Naming.NewGroup -> makeGroup(context, target.first, target.second, name)
                            is Naming.RenameApp -> renameApp(context, target.pkg, name)
                            is Naming.RenameGroup -> renameGroup(context, target.id, name)
                        }
                        refresh()
                    },
                    onCancel = { naming = null }
                )
            }
        }
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun HomeContent(
    time: String,
    date: String,
    scrollMinutes: Long?,
    pageCount: Int,
    rows: Int,
    currentPage: Int,
    pager: @Composable () -> Unit
) {
    val s = LocalScale.current
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(s.dp(40f)),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Klok, datum en logo
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(time, fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(112f), lineHeight = s.sp(104f), color = Pickle.Dark)
                Text(date, fontFamily = Mono, fontSize = s.sp(18f), letterSpacing = s.sp(3f), color = Pickle.Moss)
            }
            Image(
                painter = painterResource(R.drawable.pickle_logo),
                contentDescription = "Pickle OS",
                modifier = Modifier
                    .size(s.dp(124f))
                    .offset(x = s.dp(22f), y = -s.dp(22f))
                    .clip(CircleShape)
                    // Tik op het logo = Pickle-instellingen
                    .clickable { context.startActivity(Intent(context, SetupActivity::class.java)) }
            )
        }

        // De tegels (veeg voor pagina 2)
        Box(Modifier.fillMaxWidth().height(s.dp(156f * rows + 14f * (rows - 1)))) { pager() }

        // Onderbalk
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Linksonder: Mijn notities
            Box(Modifier.weight(1f)) {
                val shape = RoundedCornerShape(s.dp(14f))
                Row(
                    Modifier.height(s.dp(48f)).clip(shape).background(Pickle.Light).border(s.dp(2.5f), Pickle.Dark, shape)
                        .clickable { context.startActivity(Intent(context, NotesActivity::class.java)) }
                        .padding(horizontal = s.dp(16f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(remember { strokeIcon(ICON_NOTES) }, null, tint = Pickle.Dark, modifier = Modifier.size(s.dp(20f)))
                    Spacer(Modifier.width(s.dp(8f)))
                    Text("Mijn notities", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(17f), color = Pickle.Dark)
                }
            }
            PageDots(pageCount, currentPage)
            // Rechts: hoeveel je vandaag hebt gescrold (rood vanaf een uur)
            val over = (scrollMinutes ?: 0) >= 60
            Text(
                scrollMinutes?.let { "$it min gescrold vandaag" } ?: "",
                fontFamily = Mono, fontSize = s.sp(14f),
                fontWeight = if (over) FontWeight.Bold else FontWeight.Normal,
                color = if (over) Color(0xFFC62828) else Pickle.Moss,
                textAlign = TextAlign.End, modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    val s = LocalScale.current
    Row(horizontalArrangement = Arrangement.spacedBy(s.dp(6f))) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(width = if (i == current) s.dp(28f) else s.dp(10f), height = s.dp(10f))
                    .clip(RoundedCornerShape(50))
                    .background(if (i == current) Pickle.Coral else Pickle.Dark.copy(alpha = 0.25f))
            )
        }
    }
}

@Composable
private fun TileGrid(tiles: List<Tile>, perPage: Int, onOpen: (Tile) -> Unit, onAdd: () -> Unit, onLongPress: (Tile) -> Unit) {
    val s = LocalScale.current
    val slots: List<Tile?> = tiles + List((perPage - tiles.size).coerceAtLeast(0)) { null }
    Column(verticalArrangement = Arrangement.spacedBy(s.dp(14f))) {
        slots.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(s.dp(14f))) {
                row.forEach { tile ->
                    val mod = Modifier.weight(1f).height(s.dp(156f))
                    if (tile == null) EmptySlot(mod, onAdd)
                    else AppTile(tile, mod, onLongClick = if (tile.removable) ({ onLongPress(tile) }) else null) { onOpen(tile) }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun AppTile(tile: Tile, modifier: Modifier, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(28f))
    Box(
        modifier
            .clip(shape)
            .background(tile.bg)
            .border(s.dp(2.5f), Pickle.Dark, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(s.dp(16f))
    ) {
        if (tile.key != ' ' && LocalHasKeyboard.current) KeyBadge(tile.key, tile.fg, Modifier.align(Alignment.TopEnd))
        val word = tile.wordmark
        if (word != null) {
            // Groot woord in dot-matrix-letters
            Text(
                word,
                fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(30f), lineHeight = s.sp(30f),
                color = tile.fg, maxLines = 1,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        } else {
            // Lijn-icoon, eerste letter in dot-matrix, of jouw augurk
            TileIcon(tile.icon, tile.name, tile.fg, 30f, Modifier.align(Alignment.TopStart))
            Text(
                tile.name,
                fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(21f), lineHeight = s.sp(24f),
                color = tile.fg, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}

@Composable
private fun EmptySlot(modifier: Modifier, onAdd: () -> Unit) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(28f))
    Box(
        modifier.clip(shape).clickable(onClick = onAdd).border(s.dp(2.5f), Pickle.Moss.copy(alpha = 0.4f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text("+", fontFamily = Grotesk, fontSize = s.sp(36f), color = Pickle.Moss.copy(alpha = 0.6f))
    }
}

@Composable
private fun KeyBadge(key: Char, color: Color, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    Box(
        modifier
            .size(s.dp(30f))
            .border(s.dp(2f), color, RoundedCornerShape(s.dp(8f))),
        contentAlignment = Alignment.Center
    ) {
        Text(key.toString(), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(15f), color = color)
    }
}

@Composable
private fun ChooserMenu(title: String, items: List<Tile>, onPick: (Tile) -> Unit, onClose: () -> Unit) {
    val s = LocalScale.current
    val noRipple = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Pickle.Dark.copy(alpha = 0.94f))
            .clickable(interactionSource = noRipple, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .width(s.dp(580f))
                .clip(RoundedCornerShape(s.dp(36f)))
                .background(Pickle.Cream)
                .clickable(interactionSource = noRipple, indication = null) { /* klik op de kaart sluit niet */ }
                .padding(s.dp(28f)),
            verticalArrangement = Arrangement.spacedBy(s.dp(10f))
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = s.dp(8f)), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(36f), color = Pickle.Dark, modifier = Modifier.weight(1f))
                Text(
                    if (LocalHasKeyboard.current) "ESC sluiten" else "sluiten",
                    fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(14f), color = Pickle.Dark,
                    modifier = Modifier
                        .clip(RoundedCornerShape(s.dp(12f)))
                        .border(s.dp(2f), Pickle.Dark, RoundedCornerShape(s.dp(12f)))
                        .clickable(onClick = onClose)
                        .padding(horizontal = s.dp(14f), vertical = s.dp(10f))
                )
            }
            items.forEach { app ->
                val shape = RoundedCornerShape(s.dp(20f))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(s.dp(64f))
                        .clip(shape)
                        .background(Pickle.Light)
                        .border(s.dp(2.5f), Pickle.Dark, shape)
                        .clickable { onPick(app) }
                        .padding(start = s.dp(10f), end = s.dp(16f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.dp(14f))
                ) {
                    Box(
                        Modifier.size(s.dp(42f)).clip(CircleShape).background(app.bg),
                        contentAlignment = Alignment.Center
                    ) {
                        TileIcon(app.icon, app.name, app.fg, 22f)
                    }
                    Text(app.name, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(22f), color = Pickle.Dark, modifier = Modifier.weight(1f))
                    if (LocalHasKeyboard.current) KeyBadge(app.key, Pickle.Dark)
                }
            }
        }
    }
}

/** Kies een app om op je startscherm te zetten (geopend met een "+"). */
@Composable
private fun AppPicker(title: String, apps: List<Pair<String, String>>, onPick: (String) -> Unit, onClose: () -> Unit) {
    val s = LocalScale.current
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val shown = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.second.contains(query.trim(), ignoreCase = true) }
    }
    val noRipple = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Pickle.Dark.copy(alpha = 0.94f))
            .clickable(interactionSource = noRipple, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .width(s.dp(600f))
                .height(s.dp(620f))
                .clip(RoundedCornerShape(s.dp(36f)))
                .background(Pickle.Cream)
                .clickable(interactionSource = noRipple, indication = null) { }
                .padding(s.dp(24f)),
            verticalArrangement = Arrangement.spacedBy(s.dp(12f))
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(32f), color = Pickle.Dark, modifier = Modifier.weight(1f))
                Text(
                    "sluiten",
                    fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(14f), color = Pickle.Dark,
                    modifier = Modifier
                        .clip(RoundedCornerShape(s.dp(12f)))
                        .border(s.dp(2f), Pickle.Dark, RoundedCornerShape(s.dp(12f)))
                        .clickable(onClick = onClose)
                        .padding(horizontal = s.dp(14f), vertical = s.dp(10f))
                )
            }
            // Zoekveld: je toetsenbord typt hier meteen in
            Row(
                Modifier.fillMaxWidth().height(s.dp(56f)).clip(RoundedCornerShape(s.dp(18f))).background(Pickle.Light)
                    .border(s.dp(2.5f), Pickle.Dark, RoundedCornerShape(s.dp(18f))).padding(horizontal = s.dp(16f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Zoek een app…", fontFamily = Mono, fontSize = s.sp(17f), color = Pickle.Moss)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = Mono, fontSize = s.sp(17f), color = Pickle.Dark),
                        cursorBrush = SolidColor(Pickle.Coral),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus)
                    )
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(s.dp(8f))) {
                items(shown, key = { it.first }) { (pkg, label) ->
                    Row(
                        Modifier.fillMaxWidth().height(s.dp(60f)).clip(RoundedCornerShape(s.dp(18f))).background(Pickle.Light)
                            .border(s.dp(2f), Pickle.Dark, RoundedCornerShape(s.dp(18f)))
                            .clickable { onPick(pkg) }
                            .padding(horizontal = s.dp(12f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(s.dp(14f))
                    ) {
                        Box(Modifier.size(s.dp(40f)).clip(CircleShape).background(Pickle.Green), contentAlignment = Alignment.Center) {
                            Text(label.take(1).uppercase(), fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(22f), color = Pickle.Light)
                        }
                        Text(label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(19f), color = Pickle.Dark,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("+", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(26f), color = Pickle.Coral)
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { try { focus.requestFocus() } catch (e: Exception) { } }
}

/** Keuzevenster na ingedrukt houden van een tegel. */
@Composable
private fun TileOptions(
    title: String,
    choices: List<Pair<String, () -> Unit>>,
    onClose: () -> Unit
) {
    val s = LocalScale.current
    val noRipple = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(Pickle.Dark.copy(alpha = 0.94f))
            .clickable(interactionSource = noRipple, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.width(s.dp(500f)).clip(RoundedCornerShape(s.dp(36f))).background(Pickle.Cream)
                .clickable(interactionSource = noRipple, indication = null) { }
                .padding(s.dp(28f)),
            verticalArrangement = Arrangement.spacedBy(s.dp(12f))
        ) {
            Text(title.uppercase(), fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(32f), color = Pickle.Dark,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            choices.forEachIndexed { i, (label, action) ->
                val shape = RoundedCornerShape(s.dp(20f))
                Row(
                    Modifier.fillMaxWidth().height(s.dp(64f)).clip(shape)
                        .background(if (i == choices.lastIndex) Pickle.Coral else Pickle.Light)
                        .border(s.dp(2.5f), Pickle.Dark, shape)
                        .clickable(onClick = action)
                        .padding(horizontal = s.dp(18f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(22f), color = Pickle.Dark, modifier = Modifier.weight(1f))
                    Text("${i + 1}", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(16f), color = Pickle.Dark)
                }
            }
        }
    }
}

/** Typ een naam voor je nieuwe groep. */
@Composable
private fun NameDialog(title: String, initial: String, button: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    val s = LocalScale.current
    var name by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    val noRipple = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(Pickle.Dark.copy(alpha = 0.94f))
            .clickable(interactionSource = noRipple, indication = null, onClick = onCancel),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.width(s.dp(500f)).clip(RoundedCornerShape(s.dp(36f))).background(Pickle.Cream)
                .clickable(interactionSource = noRipple, indication = null) { }
                .padding(s.dp(28f)),
            verticalArrangement = Arrangement.spacedBy(s.dp(14f))
        ) {
            Text(title, fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(30f), color = Pickle.Dark)
            Box(
                Modifier.fillMaxWidth().height(s.dp(60f)).clip(RoundedCornerShape(s.dp(18f))).background(Pickle.Light)
                    .border(s.dp(2.5f), Pickle.Dark, RoundedCornerShape(s.dp(18f))).padding(horizontal = s.dp(16f)),
                contentAlignment = Alignment.CenterStart
            ) {
                if (name.isEmpty()) Text(if (initial.isEmpty()) "bijv. Muziek of Games" else "leeg = echte naam", fontFamily = Mono, fontSize = s.sp(18f), color = Pickle.Moss)
                BasicTextField(
                    value = name,
                    onValueChange = { if (it.length <= 16) name = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(22f), color = Pickle.Dark),
                    cursorBrush = SolidColor(Pickle.Coral),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onDone(name.trim()) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(s.dp(12f))) {
                val shape = RoundedCornerShape(s.dp(18f))
                Text(
                    "Annuleren", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(18f), color = Pickle.Dark,
                    modifier = Modifier.clip(shape).border(s.dp(2.5f), Pickle.Dark, shape).clickable(onClick = onCancel)
                        .padding(horizontal = s.dp(18f), vertical = s.dp(14f))
                )
                Text(
                    button, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(18f), color = Pickle.Dark,
                    modifier = Modifier.clip(shape).background(Pickle.Coral).border(s.dp(2.5f), Pickle.Dark, shape)
                        .clickable { onDone(name.trim()) }
                        .padding(horizontal = s.dp(18f), vertical = s.dp(14f))
                )
            }
        }
    }
    LaunchedEffect(Unit) { try { focus.requestFocus() } catch (e: Exception) { } }
}
