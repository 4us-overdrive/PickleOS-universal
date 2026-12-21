package nl.krokant.pickleos

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.min
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// ───────────────────────── Gegevens ─────────────────────────

data class NoteItem(val text: String, val done: Boolean)

data class Note(
    val id: Long,
    val title: String = "",
    val text: String = "",
    val items: List<NoteItem> = emptyList(),
    val isList: Boolean = false,
    val color: Int = 0,
    val pinned: Boolean = false,
    val updated: Long = System.currentTimeMillis()
) {
    fun isEmpty() = title.isBlank() && text.isBlank() && items.all { it.text.isBlank() }
}

/** Kleuren voor notities: achtergrond en tekst. */
private val noteColors = listOf(
    Pickle.Light to Pickle.Dark,
    Pickle.Coral to Pickle.Dark,
    Pickle.Green to Pickle.Light,
    Pickle.Dark to Pickle.Cream
)

/** Bewaart je notities in een bestand op je telefoon (niet in de cloud). */
object NotesStore {
    private fun file(c: Context) = File(c.filesDir, "notes.json")

    fun load(c: Context): List<Note> = try {
        val arr = JSONArray(file(c).readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            Note(
                id = o.getLong("id"),
                title = o.optString("title"),
                text = o.optString("text"),
                items = (0 until itemsArr.length()).map { j ->
                    val it = itemsArr.getJSONObject(j)
                    NoteItem(it.optString("text"), it.optBoolean("done"))
                },
                isList = o.optBoolean("isList"),
                color = o.optInt("color"),
                pinned = o.optBoolean("pinned"),
                updated = o.optLong("updated")
            )
        }
    } catch (e: Exception) { emptyList() }

    fun save(c: Context, notes: List<Note>) {
        val arr = JSONArray()
        notes.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("title", n.title)
                put("text", n.text)
                put("items", JSONArray().apply {
                    n.items.forEach { put(JSONObject().put("text", it.text).put("done", it.done)) }
                })
                put("isList", n.isList)
                put("color", n.color)
                put("pinned", n.pinned)
                put("updated", n.updated)
            })
        }
        try { file(c).writeText(arr.toString()) } catch (e: Exception) { }
    }
}

// ───────────────────────── Scherm ─────────────────────────

private const val ICON_CLIPBOARD = "M9 4H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2h-2M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V3a1 1 0 0 1 1-1zM9 12h6M9 16h4"
private const val ICON_SEARCH = "M10.5 18a7.5 7.5 0 1 0 0-15 7.5 7.5 0 0 0 0 15zM21 21l-5.2-5.2"
private const val ICON_PLUS = "M12 5v14M5 12h14"
private const val ICON_BACK = "M15 18l-6-6 6-6"
private const val ICON_PIN = "M12 17v5M9 3h6l-1 6 3 3v2H7v-2l3-3z"
private const val ICON_TRASH = "M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14M10 10v7M14 10v7"
private const val ICON_CHECK = "M5 12l5 5 9-10"
private const val ICON_X = "M6 6l12 12M18 6 6 18"

class NotesActivity : ComponentActivity() {
    private var notes by mutableStateOf<List<Note>>(emptyList())
    private var editing by mutableStateOf<Note?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        notes = NotesStore.load(this)
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize().background(Pickle.Cream).systemBarsPadding()) {
                val density = LocalDensity.current
                val scale = remember(maxWidth, maxHeight, density) { Scale(min(maxWidth, maxHeight).value / 720f, density) }
                CompositionLocalProvider(LocalScale provides scale) {
                    val note = editing
                    if (note == null) {
                        NotesList(
                            notes = notes,
                            onNew = { editing = Note(id = System.currentTimeMillis()) },
                            onOpen = { editing = it }
                        )
                    } else {
                        BackHandler { close(note) }
                        NoteEditor(
                            note = note,
                            onChange = { editing = it },
                            onBack = { close(it) },
                            onDelete = {
                                notes = notes.filter { n -> n.id != it.id }
                                NotesStore.save(this@NotesActivity, notes)
                                editing = null
                            }
                        )
                    }
                }
            }
        }
    }

    /** Notitie sluiten: bewaren, of weggooien als hij leeg is. */
    private fun close(note: Note) {
        val others = notes.filter { it.id != note.id }
        notes = if (note.isEmpty()) others else listOf(note.copy(updated = System.currentTimeMillis())) + others
        NotesStore.save(this, notes)
        editing = null
    }

    override fun onPause() {
        super.onPause()
        editing?.let { if (!it.isEmpty()) NotesStore.save(this, listOf(it) + notes.filter { n -> n.id != it.id }) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotesList(notes: List<Note>, onNew: () -> Unit, onOpen: (Note) -> Unit) {
    val s = LocalScale.current
    var query by remember { mutableStateOf("") }
    val shown = remember(notes, query) {
        val q = query.trim()
        notes
            .filter { q.isEmpty() || it.title.contains(q, true) || it.text.contains(q, true) || it.items.any { i -> i.text.contains(q, true) } }
            .sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.updated })
    }

    Column(Modifier.fillMaxSize().padding(s.dp(40f)), verticalArrangement = Arrangement.spacedBy(s.dp(18f))) {
        // Kop
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(remember { strokeIcon(ICON_CLIPBOARD) }, null, tint = Pickle.Dark, modifier = Modifier.size(s.dp(26f)))
            Spacer(Modifier.width(s.dp(10f)))
            Text("MIJN NOTITIES", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(34f), color = Pickle.Dark, modifier = Modifier.weight(1f))
            Row(
                Modifier.height(s.dp(48f)).clip(RoundedCornerShape(s.dp(12f))).background(Pickle.Coral)
                    .border(s.dp(2.5f), Pickle.Dark, RoundedCornerShape(s.dp(12f))).clickable(onClick = onNew).padding(horizontal = s.dp(16f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(remember { strokeIcon(ICON_PLUS) }, null, tint = Pickle.Dark, modifier = Modifier.size(s.dp(18f)))
                Spacer(Modifier.width(s.dp(8f)))
                Text("Nieuw", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(16f), color = Pickle.Dark)
            }
        }

        // Zoeken
        Row(
            Modifier.fillMaxWidth().height(s.dp(54f)).clip(RoundedCornerShape(s.dp(18f))).background(Pickle.Light)
                .border(s.dp(2.5f), Pickle.Dark, RoundedCornerShape(s.dp(18f))).padding(horizontal = s.dp(16f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(remember { strokeIcon(ICON_SEARCH) }, null, tint = Pickle.Dark, modifier = Modifier.size(s.dp(20f)))
            Spacer(Modifier.width(s.dp(12f)))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Zoek in je notities…", fontFamily = Mono, fontSize = s.sp(16f), color = Pickle.Moss)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(fontFamily = Mono, fontSize = s.sp(16f), color = Pickle.Dark),
                    cursorBrush = SolidColor(Pickle.Coral), modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (notes.isEmpty()) {
            Text(
                "Nog geen notities. Tik op Nieuw om te beginnen.",
                fontFamily = Mono, fontSize = s.sp(16f), color = Pickle.Moss, modifier = Modifier.padding(top = s.dp(20f))
            )
        }

        // Kaartjes in drie kolommen, zoals Google Keep
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(s.dp(14f)),
            verticalItemSpacing = s.dp(14f),
            modifier = Modifier.fillMaxSize()
        ) {
            items(shown, key = { it.id }) { note -> NoteCard(note) { onOpen(note) } }
        }
    }
}

@Composable
private fun NoteCard(note: Note, onClick: () -> Unit) {
    val s = LocalScale.current
    val (bg, fg) = noteColors[note.color.coerceIn(0, noteColors.lastIndex)]
    val shape = RoundedCornerShape(s.dp(22f))
    Column(
        Modifier.fillMaxWidth().clip(shape).background(bg).border(s.dp(2.5f), Pickle.Dark, shape)
            .clickable(onClick = onClick).padding(horizontal = s.dp(16f), vertical = s.dp(14f)),
        verticalArrangement = Arrangement.spacedBy(s.dp(8f))
    ) {
        if (note.title.isNotBlank() || note.pinned) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(note.title, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(18f), color = fg,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (note.pinned) Icon(remember { strokeIcon(ICON_PIN) }, "Vastgezet", tint = fg, modifier = Modifier.size(s.dp(16f)))
            }
        }
        if (note.isList) {
            note.items.filter { it.text.isNotBlank() }.sortedBy { it.done }.take(6).forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CheckBox(item.done, fg, 16f) { }
                    Spacer(Modifier.width(s.dp(8f)))
                    Text(item.text, fontFamily = Grotesk, fontSize = s.sp(15f), color = fg.copy(alpha = if (item.done) 0.6f else 1f),
                        textDecoration = if (item.done) TextDecoration.LineThrough else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else if (note.text.isNotBlank()) {
            Text(note.text, fontFamily = Grotesk, fontSize = s.sp(15f), lineHeight = s.sp(21f), color = fg, maxLines = 8, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CheckBox(done: Boolean, color: Color, size: Float, onClick: () -> Unit) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(size * 0.3f))
    Box(
        Modifier.size(s.dp(size)).clip(shape).background(if (done) color else Color.Transparent)
            .border(s.dp(2f), color, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (done) Icon(remember { strokeIcon(ICON_CHECK) }, null, tint = if (color == Pickle.Dark) Pickle.Cream else Pickle.Dark, modifier = Modifier.size(s.dp(size * 0.7f)))
    }
}

@Composable
private fun RoundIcon(icon: String, label: String, filled: Boolean = false, onClick: () -> Unit) {
    val s = LocalScale.current
    Box(
        Modifier.size(s.dp(48f)).clip(CircleShape).background(if (filled) Pickle.Dark else Color.Transparent)
            .border(s.dp(2.5f), Pickle.Dark, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(remember(icon) { strokeIcon(icon) }, label, tint = if (filled) Pickle.Cream else Pickle.Dark, modifier = Modifier.size(s.dp(20f)))
    }
}

@Composable
private fun NoteEditor(note: Note, onChange: (Note) -> Unit, onBack: (Note) -> Unit, onDelete: (Note) -> Unit) {
    val s = LocalScale.current
    val (bg, fg) = noteColors[note.color.coerceIn(0, noteColors.lastIndex)]

    Column(Modifier.fillMaxSize().padding(s.dp(40f)), verticalArrangement = Arrangement.spacedBy(s.dp(18f))) {
        // Bovenbalk
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.dp(10f))) {
            RoundIcon(ICON_BACK, "Terug") { onBack(note) }
            Text("MIJN NOTITIES", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(13f), letterSpacing = s.sp(2f),
                color = Pickle.Moss, modifier = Modifier.weight(1f))
            RoundIcon(ICON_PIN, if (note.pinned) "Losmaken" else "Vastzetten", filled = note.pinned) { onChange(note.copy(pinned = !note.pinned)) }
            RoundIcon(ICON_TRASH, "Verwijderen") { onDelete(note) }
        }

        // De notitie zelf
        val shape = RoundedCornerShape(s.dp(28f))
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(shape).background(bg).border(s.dp(2.5f), Pickle.Dark, shape)
                .verticalScroll(rememberScrollState()).padding(horizontal = s.dp(26f), vertical = s.dp(24f)),
            verticalArrangement = Arrangement.spacedBy(s.dp(12f))
        ) {
            Box {
                if (note.title.isEmpty()) Text("Titel", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(30f), color = fg.copy(alpha = 0.5f))
                BasicTextField(
                    value = note.title, onValueChange = { onChange(note.copy(title = it)) },
                    textStyle = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(30f), color = fg),
                    cursorBrush = SolidColor(fg), modifier = Modifier.fillMaxWidth()
                )
            }

            if (!note.isList) {
                Box {
                    if (note.text.isEmpty()) Text("Typ je notitie…", fontFamily = Grotesk, fontSize = s.sp(20f), color = fg.copy(alpha = 0.5f))
                    BasicTextField(
                        value = note.text, onValueChange = { onChange(note.copy(text = it)) },
                        textStyle = TextStyle(fontFamily = Grotesk, fontSize = s.sp(20f), lineHeight = s.sp(28f), color = fg),
                        cursorBrush = SolidColor(fg), modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                val open = note.items.withIndex().filter { !it.value.done }
                val done = note.items.withIndex().filter { it.value.done }
                fun setItem(i: Int, item: NoteItem) = onChange(note.copy(items = note.items.toMutableList().also { it[i] = item }))
                fun removeItem(i: Int) = onChange(note.copy(items = note.items.toMutableList().also { it.removeAt(i) }))

                open.forEach { (i, item) -> ItemRow(item, fg, { setItem(i, it) }, { removeItem(i) }) }
                Row(
                    Modifier.clip(RoundedCornerShape(s.dp(12f))).clickable { onChange(note.copy(items = note.items + NoteItem("", false))) }
                        .padding(vertical = s.dp(6f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(remember { strokeIcon(ICON_PLUS) }, null, tint = fg, modifier = Modifier.size(s.dp(26f)))
                    Spacer(Modifier.width(s.dp(14f)))
                    Text("Item toevoegen", fontFamily = Grotesk, fontSize = s.sp(20f), color = fg.copy(alpha = 0.75f))
                }
                if (done.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().height(s.dp(2f)).background(fg.copy(alpha = 0.25f)))
                    Text("${done.size} AFGEVINKT", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(14f), color = fg)
                    done.forEach { (i, item) -> ItemRow(item, fg, { setItem(i, it) }, { removeItem(i) }) }
                }
            }
        }

        // Onderbalk: kleur en lijstje/tekst
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.dp(8f))) {
            noteColors.forEachIndexed { i, (c, _) ->
                val selected = i == note.color
                Box(
                    Modifier.size(s.dp(40f)).clip(CircleShape).background(c)
                        .border(s.dp(if (selected) 4f else 2.5f), Pickle.Dark, CircleShape)
                        .clickable { onChange(note.copy(color = i)) }
                )
            }
            Spacer(Modifier.weight(1f))
            val toggleShape = RoundedCornerShape(50)
            Row(Modifier.clip(toggleShape).border(s.dp(2.5f), Pickle.Dark, toggleShape)) {
                listOf(true to "Lijstje", false to "Tekst").forEach { (list, label) ->
                    val active = note.isList == list
                    Text(
                        label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(15f),
                        color = if (active) Pickle.Cream else Pickle.Dark,
                        modifier = Modifier.background(if (active) Pickle.Dark else Color.Transparent)
                            .clickable { onChange(convert(note, list)) }
                            .padding(horizontal = s.dp(16f), vertical = s.dp(10f))
                    )
                }
            }
        }
    }
}

/** Wissel tussen tekst en lijstje: elke regel tekst wordt een vinkje, en andersom. */
private fun convert(note: Note, toList: Boolean): Note = when {
    toList == note.isList -> note
    toList -> note.copy(isList = true, items = note.text.lines().filter { it.isNotBlank() }.map { NoteItem(it.trim(), false) }.ifEmpty { listOf(NoteItem("", false)) }, text = "")
    else -> note.copy(isList = false, text = note.items.filter { it.text.isNotBlank() }.joinToString("\n") { it.text }, items = emptyList())
}

@Composable
private fun ItemRow(item: NoteItem, fg: Color, onChange: (NoteItem) -> Unit, onRemove: () -> Unit) {
    val s = LocalScale.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        CheckBox(item.done, fg, 26f) { onChange(item.copy(done = !item.done)) }
        Spacer(Modifier.width(s.dp(14f)))
        Box(Modifier.weight(1f)) {
            BasicTextField(
                value = item.text, onValueChange = { onChange(item.copy(text = it)) }, singleLine = true,
                textStyle = TextStyle(
                    fontFamily = Grotesk, fontSize = s.sp(20f), color = fg.copy(alpha = if (item.done) 0.6f else 1f),
                    textDecoration = if (item.done) TextDecoration.LineThrough else null
                ),
                cursorBrush = SolidColor(fg), modifier = Modifier.fillMaxWidth()
            )
        }
        Box(
            Modifier.size(s.dp(36f)).clip(CircleShape).clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(remember { strokeIcon(ICON_X) }, "Weghalen", tint = fg.copy(alpha = 0.6f), modifier = Modifier.size(s.dp(16f)))
        }
    }
}
