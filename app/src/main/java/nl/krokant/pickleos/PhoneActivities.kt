package nl.krokant.pickleos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.min
import androidx.core.content.ContextCompat

private const val ICON_PHONE = "M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1 1 .4 1.9.7 2.8a2 2 0 0 1-.5 2.1L8 9.9a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.8.7a2 2 0 0 1 1.7 2z"
private const val ICON_CHAT = "M21 11.5a8.4 8.4 0 0 1-12.3 7.5L3 21l2-5.6A8.4 8.4 0 1 1 21 11.5z"
private const val ICON_PERSON = "M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21a8 8 0 0 1 16 0"
private const val ICON_BACKSPACE = "M21 4H8l-7 8 7 8h13a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2zM18 9l-6 6M12 9l6 6"
private const val ICON_SEARCH = "M10.5 18a7.5 7.5 0 1 0 0-15 7.5 7.5 0 0 0 0 15zM21 21l-5.2-5.2"
private const val ICON_PLUS = "M12 5v14M5 12h14"

/** Gedeeld: bellen met toestemming, en anders via de gewone kiezer. */
abstract class CallingActivity : ComponentActivity() {
    private var pendingNumber: String? = null

    private val askCall = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val n = pendingNumber ?: return@registerForActivityResult
        pendingNumber = null
        if (granted) callNow(n) else dial(n)
    }

    fun call(number: String) {
        if (number.isBlank()) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            callNow(number)
        } else {
            pendingNumber = number
            askCall.launch(Manifest.permission.CALL_PHONE)
        }
    }

    private fun callNow(number: String) {
        try { startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number)))) } catch (e: Exception) { dial(number) }
    }

    private fun dial(number: String) {
        try { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))) } catch (e: Exception) { }
    }

    /** Open je berichten-app met een nieuw bericht aan deze persoon. */
    fun message(number: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)))
        try { startActivity(intent) } catch (e: Exception) { }
    }

    fun setupBars() {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
    }
}

/** Zelfde schaal-trucje als het startscherm: ontwerp 720×720 → jouw scherm. */
@Composable
private fun Scaled(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Pickle.Cream).systemBarsPadding()) {
        val density = LocalDensity.current
        val scale = remember(maxWidth, maxHeight, density) { Scale(min(maxWidth, maxHeight).value / 720f, density) }
        CompositionLocalProvider(LocalScale provides scale) { content() }
    }
}

// ───────────────────────── BELLEN ─────────────────────────

class DialerActivity : CallingActivity() {
    private var number by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupBars()
        setContent {
            Scaled {
                DialerScreen(
                    number = number,
                    onKey = { number += it },
                    onBackspace = { number = number.dropLast(1) },
                    onCall = { call(number) }
                )
            }
        }
    }

    /** Fysiek toetsenbord: cijfers typen, Del wissen, Enter bellen, letters = contact zoeken. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DEL -> { number = number.dropLast(1); return true }
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_CALL -> { call(number); return true }
        }
        val ch = event.unicodeChar.toChar()
        if (ch in "0123456789*#+") { number += ch; return true }
        if (ch.isLetter()) {
            startActivity(Intent(this, ContactsActivity::class.java).putExtra("q", ch.toString()))
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
private fun DialerScreen(number: String, onKey: (String) -> Unit, onBackspace: () -> Unit, onCall: () -> Unit) {
    val s = LocalScale.current
    val keys = listOf(
        "1" to "", "2" to "ABC", "3" to "DEF",
        "4" to "GHI", "5" to "JKL", "6" to "MNO",
        "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
        "*" to "", "0" to "+", "#" to ""
    )
    Row(Modifier.fillMaxSize().padding(s.dp(40f)), horizontalArrangement = Arrangement.spacedBy(s.dp(36f))) {
        // Links: nummer en belknop
        Column(Modifier.width(s.dp(280f)).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(s.dp(20f))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(remember { strokeIcon(ICON_PHONE) }, null, tint = Pickle.Dark, modifier = Modifier.size(s.dp(26f)))
                    Spacer(Modifier.width(s.dp(10f)))
                    Text("BELLEN", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(34f), color = Pickle.Dark)
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(s.dp(24f))).background(Pickle.Light)
                        .border(s.dp(2.5f), Pickle.Dark, RoundedCornerShape(s.dp(24f))).padding(s.dp(20f)),
                    verticalArrangement = Arrangement.spacedBy(s.dp(10f))
                ) {
                    Text(
                        number.ifEmpty { " " },
                        fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(40f), lineHeight = s.sp(44f), color = Pickle.Dark
                    )
                    Box(Modifier.width(s.dp(24f)).height(s.dp(3f)).background(Pickle.Coral))
                }
                Text(
                    "Typ gewoon op je toetsenbord: cijfers bellen, letters zoeken een contact.",
                    fontFamily = Mono, fontSize = s.sp(14f), lineHeight = s.sp(21f), color = Pickle.Moss
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.dp(14f))) {
                Row(
                    Modifier.weight(1f).height(s.dp(96f)).clip(RoundedCornerShape(50)).background(Pickle.Green)
                        .border(s.dp(3f), Pickle.Dark, RoundedCornerShape(50)).clickable(onClick = onCall),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(remember { strokeIcon(ICON_PHONE) }, null, tint = Pickle.Light, modifier = Modifier.size(s.dp(30f)))
                    Spacer(Modifier.width(s.dp(12f)))
                    Text("Bel", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(24f), color = Pickle.Light)
                }
                Box(
                    Modifier.size(s.dp(72f)).clip(CircleShape).border(s.dp(2.5f), Pickle.Dark, CircleShape).clickable(onClick = onBackspace),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(remember { strokeIcon(ICON_BACKSPACE) }, "Wissen", tint = Pickle.Dark, modifier = Modifier.size(s.dp(28f)))
                }
            }
        }
        // Rechts: toetsenblok
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(s.dp(12f))) {
            keys.chunked(3).forEach { row ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(s.dp(12f))) {
                    row.forEach { (digit, letters) ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(s.dp(24f))).background(Pickle.Light)
                                .border(s.dp(2.5f), Pickle.Dark, RoundedCornerShape(s.dp(24f))).clickable { onKey(digit) },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                        ) {
                            Text(digit, fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(44f), lineHeight = s.sp(46f), color = Pickle.Dark)
                            Text(letters, fontFamily = Mono, fontSize = s.sp(12f), letterSpacing = s.sp(2f), color = Pickle.Dark)
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── CONTACTEN ─────────────────────────

data class Person(val id: Long, val name: String, val number: String)

class ContactsActivity : CallingActivity() {
    private var people by mutableStateOf<List<Person>>(emptyList())
    private var allowed by mutableStateOf(false)
    private var askedOnce = false

    private val askContacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        if (granted) load() else Toast.makeText(this, "Zonder toestemming kan Pickle OS je contacten niet tonen", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupBars()
        val start = intent.getStringExtra("q") ?: ""
        setContent {
            Scaled {
                ContactsScreen(
                    people = people,
                    allowed = allowed,
                    startQuery = start,
                    onAsk = { askContacts.launch(Manifest.permission.READ_CONTACTS) },
                    onCall = { call(it.number) },
                    onChat = { message(it.number) },
                    onNew = {
                        try { startActivity(Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)) } catch (e: Exception) { }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        allowed = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (allowed) load()
        else if (!askedOnce) {
            askedOnce = true // maar één keer vanzelf vragen
            askContacts.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun load() {
        val result = LinkedHashMap<Long, Person>()
        val cols = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI, cols, null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY + " COLLATE NOCASE ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    if (id !in result) result[id] = Person(id, c.getString(1) ?: "?", c.getString(2) ?: "")
                }
            }
        } catch (e: SecurityException) { }
        people = result.values.toList()
    }
}

@Composable
private fun ContactsScreen(
    people: List<Person>,
    allowed: Boolean,
    startQuery: String,
    onAsk: () -> Unit,
    onCall: (Person) -> Unit,
    onChat: (Person) -> Unit,
    onNew: () -> Unit
) {
    val s = LocalScale.current
    var query by remember { mutableStateOf(startQuery) }
    val focus = remember { FocusRequester() }
    val shown = remember(people, query) {
        if (query.isBlank()) people else people.filter { it.name.contains(query.trim(), ignoreCase = true) || it.number.contains(query.trim()) }
    }
    val avatarColors = listOf(Pickle.Coral to Pickle.Dark, Pickle.Green to Pickle.Light, Pickle.Dark to Pickle.Light)

    Column(Modifier.fillMaxSize().padding(s.dp(40f)), verticalArrangement = Arrangement.spacedBy(s.dp(20f))) {
        // Kop
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(remember { strokeIcon(ICON_PERSON) }, null, tint = Pickle.Dark, modifier = Modifier.size(s.dp(26f)))
            Spacer(Modifier.width(s.dp(10f)))
            Text("CONTACTEN", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(34f), color = Pickle.Dark, modifier = Modifier.weight(1f))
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

        // Zoekveld (je toetsenbord typt hier meteen in)
        Row(
            Modifier.fillMaxWidth().height(s.dp(60f)).clip(RoundedCornerShape(s.dp(20f))).background(Pickle.Light)
                .border(s.dp(2.5f), Pickle.Dark, RoundedCornerShape(s.dp(20f))).padding(horizontal = s.dp(18f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(remember { strokeIcon(ICON_SEARCH) }, null, tint = Pickle.Dark, modifier = Modifier.size(s.dp(22f)))
            Spacer(Modifier.width(s.dp(12f)))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Typ om te zoeken…", fontFamily = Mono, fontSize = s.sp(17f), color = Pickle.Moss)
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

        if (!allowed) {
            Text(
                "Tik hier om Pickle OS toegang te geven tot je contacten.",
                fontFamily = Mono, fontSize = s.sp(16f), color = Pickle.Dark,
                modifier = Modifier.clip(RoundedCornerShape(s.dp(16f))).clickable(onClick = onAsk).padding(s.dp(12f))
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(s.dp(10f))) {
            itemsIndexed(shown, key = { _, p -> p.id }) { i, p ->
                val (bg, fg) = avatarColors[i % avatarColors.size]
                Row(
                    Modifier.fillMaxWidth().height(s.dp(72f)).clip(RoundedCornerShape(s.dp(22f))).background(Pickle.Light)
                        .border(s.dp(2.5f), Pickle.Dark, RoundedCornerShape(s.dp(22f))).padding(horizontal = s.dp(12f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.dp(14f))
                ) {
                    Box(Modifier.size(s.dp(46f)).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                        Text(p.name.take(1).uppercase(), fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(26f), color = fg)
                    }
                    Text(p.name, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(21f), color = Pickle.Dark,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    CircleAction(ICON_PHONE, Pickle.Dark, Pickle.Cream, "Bel ${p.name}") { onCall(p) }
                    CircleAction(ICON_CHAT, Pickle.Green, Pickle.Light, "Bericht aan ${p.name}") { onChat(p) }
                }
            }
        }
    }

    LaunchedEffect(Unit) { try { focus.requestFocus() } catch (e: Exception) { } }
}

@Composable
private fun CircleAction(icon: String, bg: Color, fg: Color, label: String, onClick: () -> Unit) {
    val s = LocalScale.current
    Box(
        Modifier.size(s.dp(48f)).clip(CircleShape).background(bg).border(s.dp(2.5f), Pickle.Dark, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(remember(icon) { strokeIcon(icon) }, label, tint = fg, modifier = Modifier.size(s.dp(20f)))
    }
}
