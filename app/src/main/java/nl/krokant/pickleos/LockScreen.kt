package nl.krokant.pickleos

import android.os.SystemClock
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.min
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val lockTime = DateTimeFormatter.ofPattern("HH:mm")
private val lockDate = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.forLanguageTag("nl"))

private const val ICON_FINGER = "M12 11v4M8.5 7.5A5 5 0 0 1 17 11v2M7 11a5 5 0 0 1 .4-2M7 15v-2M17 17v-1M12 19v-1M4 9a8 8 0 0 1 15.5-2.5M20 12v3"
private const val ICON_PREV = "M19 20 9 12l10-8zM5 19V5"
private const val ICON_NEXT = "m5 4 10 8-10 8zM19 5v14"
private const val ICON_PAUSE = "M8 5v14M16 5v14"
private const val ICON_PLAY = "M7 4l13 8-13 8z"

@Composable
fun LockRoot(onOpen: () -> Unit, onPickle: () -> Unit, onAndroid: () -> Unit) {
    val count by PickleState.notificationCount.collectAsState()
    val media by PickleState.media.collectAsState()
    val lastApp by PickleState.lastNotificationApp.collectAsState()
    val dismissed by PickleState.playerDismissed.collectAsState()
    val now by produceState(LocalDateTime.now()) {
        while (true) { value = LocalDateTime.now(); delay(1_000) }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Pickle.Dark)
            .systemBarsPadding()
    ) {
        val density = LocalDensity.current
        val scale = remember(maxWidth, maxHeight, density) { Scale(min(maxWidth, maxHeight).value / 720f, density) }
        CompositionLocalProvider(LocalScale provides scale) {
            val m = media
            if (m != null && !dismissed) PlayerScreen(m, now.format(lockTime), onOpen, onClose = { PickleState.playerDismissed.value = true })
            else LockScreen(now.format(lockTime), now.format(lockDate).uppercase(), count, lastApp, onOpen, onPickle, onAndroid)
        }
    }
}

@Composable
private fun LockScreen(
    time: String,
    date: String,
    count: Int,
    lastApp: String,
    onOpen: () -> Unit,
    onPickle: () -> Unit,
    onAndroid: () -> Unit
) {
    val s = LocalScale.current
    Box(Modifier.fillMaxSize().padding(s.dp(40f))) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(s.dp(24f)))
            Text(time, fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(96f), lineHeight = s.sp(90f), color = Pickle.Cream)
            Text(date, fontFamily = Mono, fontSize = s.sp(16f), letterSpacing = s.sp(3f), color = Pickle.Sage)
            Spacer(Modifier.weight(3f)) // veel ruimte boven: de augurk staat laag

            // De augurk: tik erop om te ontgrendelen (vingerafdruk of pincode)
            Column(
                Modifier.clip(RoundedCornerShape(s.dp(32f))).clickable(onClick = onPickle).padding(s.dp(12f)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(painterResource(R.drawable.pickle), contentDescription = "Ontgrendelen", modifier = Modifier.size(s.dp(170f)))
                Spacer(Modifier.height(s.dp(8f)))
                Text("tik op de augurk om te openen", fontFamily = Mono, fontSize = s.sp(16f), color = Pickle.Sage)
            }
            Spacer(Modifier.weight(0.4f))
        }

        // Meldingen-rondje linksboven
        if (count > 0) {
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = -s.dp(28f), y = -s.dp(8f)) // 32 px van de rand, zoals in het ontwerp
                    .width(s.dp(96f)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(s.dp(6f))
            ) {
            Box(
                Modifier
                    .size(s.dp(56f))
                    .clip(CircleShape)
                    .background(Pickle.Coral)
                    .border(s.dp(3f), Pickle.Cream, CircleShape)
                    .clickable(onClick = onOpen),
                contentAlignment = Alignment.Center
            ) {
                Text(if (count > 99) "99" else count.toString(), fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(30f), color = Pickle.Dark)
            }
            // Van welke app je laatste melding komt
            if (lastApp.isNotEmpty()) {
                Text(
                    lastApp, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(13f), color = Pickle.Sage,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                )
            }
            }
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    bg: Color,
    fg: Color,
    filled: Boolean,
    width: Float,
    height: Float,
    size: Float,
    dot: Boolean,
    onClick: () -> Unit
) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .width(s.dp(width))
            .height(s.dp(height))
            .clip(shape)
            .background(if (filled) bg else Color.Transparent)
            .border(s.dp(2.5f), Pickle.Cream, shape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot) {
            Box(Modifier.size(s.dp(12f)).clip(CircleShape).background(fg))
            Spacer(Modifier.width(s.dp(12f)))
        }
        Text(label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(size), color = fg)
    }
}

@Composable
private fun PlayerScreen(media: MediaInfo, time: String, onOpen: () -> Unit, onClose: () -> Unit) {
    val s = LocalScale.current
    val controls = PickleState.controller?.transportControls

    // Positie in het nummer, elke halve seconde bijgewerkt
    val tick by produceState(SystemClock.elapsedRealtime()) {
        while (true) { value = SystemClock.elapsedRealtime(); delay(500) }
    }
    val pos = if (media.playing) media.position + ((tick - media.positionTime) * media.speed).toLong() else media.position
    val duration = media.duration.coerceAtLeast(1L)
    val filled = ((pos.coerceIn(0L, duration).toFloat() / duration) * 26).toInt()

    Column(
        Modifier.fillMaxSize().padding(s.dp(40f)),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Kop
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.pickle), contentDescription = null, modifier = Modifier.size(s.dp(64f)))
            Spacer(Modifier.width(s.dp(14f)))
            Text("PICKLE PLAYER", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(30f), color = Pickle.Coral, modifier = Modifier.weight(1f))
            Text(time, fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(40f), color = Pickle.Cream)
            Spacer(Modifier.width(s.dp(16f)))
            // Kruisje: terug naar het gewone vergrendelscherm, muziek speelt door
            Box(
                Modifier.size(s.dp(44f)).clip(CircleShape).border(s.dp(2.5f), Pickle.Sage, CircleShape).clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(remember { strokeIcon("M6 6l12 12M18 6 6 18") }, contentDescription = "Pickle Player sluiten", tint = Pickle.Sage, modifier = Modifier.size(s.dp(18f)))
            }
        }

        // Hoes + info
        Row(verticalAlignment = Alignment.CenterVertically) {
            val artShape = RoundedCornerShape(s.dp(28f))
            Box(
                Modifier.size(s.dp(300f)).clip(artShape).background(Color(0xFF24492D)).border(s.dp(3f), Pickle.Cream, artShape),
                contentAlignment = Alignment.Center
            ) {
                val art = media.art
                if (art != null) {
                    Image(art.asImageBitmap(), contentDescription = "Albumhoes", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Image(painterResource(R.drawable.pickle), contentDescription = null, modifier = Modifier.size(s.dp(160f)))
                }
            }
            Spacer(Modifier.width(s.dp(32f)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(s.dp(14f))) {
                Text("NU AAN HET LUISTEREN", fontFamily = Mono, fontSize = s.sp(14f), letterSpacing = s.sp(2f), color = Pickle.Sage)
                Text(media.title, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(36f), lineHeight = s.sp(40f), color = Pickle.Cream, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(media.artist, fontFamily = Grotesk, fontWeight = FontWeight.Medium, fontSize = s.sp(22f), color = Pickle.Sage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = s.dp(12f)), horizontalArrangement = Arrangement.spacedBy(s.dp(4f))) {
                    repeat(26) { i ->
                        Box(Modifier.size(s.dp(7f)).clip(CircleShape).background(if (i < filled) Pickle.Coral else Pickle.Moss))
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    Text(mmss(pos), fontFamily = Mono, fontSize = s.sp(14f), color = Pickle.Sage, modifier = Modifier.weight(1f))
                    Text(mmss(media.duration), fontFamily = Mono, fontSize = s.sp(14f), color = Pickle.Sage)
                }
                Text(
                    if (media.pkg == "com.spotify.music") "VIA SPOTIFY" else "MUZIEK",
                    fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(13f), letterSpacing = s.sp(1f), color = Pickle.Sage,
                    modifier = Modifier.border(s.dp(2f), Pickle.Green, RoundedCornerShape(50)).padding(horizontal = s.dp(12f), vertical = s.dp(6f))
                )
            }
        }

        // Knoppen
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(s.dp(150f)), verticalArrangement = Arrangement.spacedBy(s.dp(8f))) {
                KeyHint("SPATIE", "pauze")
                KeyHint("← →", "wissel")
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                RoundButton(ICON_PREV, 72f, Color.Transparent, Pickle.Cream, "Vorige") { controls?.skipToPrevious() }
                Spacer(Modifier.width(s.dp(28f)))
                RoundButton(if (media.playing) ICON_PAUSE else ICON_PLAY, 112f, Pickle.Coral, Pickle.Dark, if (media.playing) "Pauze" else "Afspelen") {
                    if (media.playing) controls?.pause() else controls?.play()
                }
                Spacer(Modifier.width(s.dp(28f)))
                RoundButton(ICON_NEXT, 72f, Color.Transparent, Pickle.Cream, "Volgende") { controls?.skipToNext() }
            }
            Column(
                Modifier.width(s.dp(150f)).clip(RoundedCornerShape(s.dp(16f))).clickable(onClick = onOpen),
                horizontalAlignment = Alignment.End
            ) {
                Icon(remember { strokeIcon(ICON_FINGER) }, contentDescription = "Ontgrendelen", tint = Pickle.Sage, modifier = Modifier.size(s.dp(44f)))
                Text("openen", fontFamily = Mono, fontSize = s.sp(13f), color = Pickle.Sage)
            }
        }
    }
}

@Composable
private fun KeyHint(key: String, label: String) {
    val s = LocalScale.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            key, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(13f), color = Pickle.Sage,
            modifier = Modifier.border(s.dp(2f), Pickle.Sage, RoundedCornerShape(s.dp(6f))).padding(horizontal = s.dp(7f), vertical = s.dp(3f))
        )
        Spacer(Modifier.width(s.dp(8f)))
        Text(label, fontFamily = Mono, fontSize = s.sp(13f), color = Pickle.Sage)
    }
}

@Composable
private fun RoundButton(icon: String, size: Float, bg: Color, fg: Color, label: String, onClick: () -> Unit) {
    val s = LocalScale.current
    Box(
        Modifier
            .size(s.dp(size))
            .clip(CircleShape)
            .background(bg)
            .border(s.dp(2.5f), Pickle.Cream, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(remember(icon) { strokeIcon(icon) }, contentDescription = label, tint = fg, modifier = Modifier.size(s.dp(size * 0.36f)))
    }
}

private fun mmss(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
