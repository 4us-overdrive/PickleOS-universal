package nl.krokant.pickleos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

/** Pictogrammen die je zelf kunt kiezen. "" = eerste letter, "@…" = getekend plaatje. */
const val ICON_LETTER = ""
const val ICON_PICKLE = "@augurk"
const val ICON_PICKLE_COOL = "@augurk_cool"

val pickableIcons: List<String> = listOf(
    ICON_LETTER, ICON_PICKLE, ICON_PICKLE_COOL,
    // bellen, chat, camera, berichten, kaart, cassette, muziek
    "M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1 1 .4 1.9.7 2.8a2 2 0 0 1-.5 2.1L8 9.9a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.8.7a2 2 0 0 1 1.7 2z",
    "M21 11.5a8.4 8.4 0 0 1-12.3 7.5L3 21l2-5.6A8.4 8.4 0 1 1 21 11.5z",
    "M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2zM12 17a4 4 0 1 0 0-8 4 4 0 0 0 0 8z",
    "M4 4h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H8l-4 4V6a2 2 0 0 1 2-2z",
    "M12 22s7-6.2 7-12a7 7 0 0 0-14 0c0 5.8 7 12 7 12zM12 12.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z",
    "M3 5h18a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM8 12.5a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zM16 12.5a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zM9.5 11h5M6 19l2-3.5h8l2 3.5",
    "M9 18V5l12-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM21 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z",
    // mail, school, werk, kalender, ei
    "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM22 6l-10 7L2 6",
    "M22 10 12 5 2 10l10 5 10-5zM6 12v5c3 3 9 3 12 0v-5",
    "M3 7h18a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1zM8 7V5a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2M2 13h20",
    "M4 5h16a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM3 10h18M8 3v4M16 3v4",
    "M12 22c-4 0-7-3-7-7.5S8 2 12 2s7 8 7 12.5S16 22 12 22z",
    // terminal, zoeken, wereld, persoon, winkel, instellingen
    "M4 17l6-5-6-5M12 19h8",
    "M10.5 18a7.5 7.5 0 1 0 0-15 7.5 7.5 0 0 0 0 15zM21 21l-5.2-5.2",
    "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM2 12h20M12 2a15 15 0 0 1 0 20M12 2a15 15 0 0 0 0 20",
    "M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21a8 8 0 0 1 16 0",
    "M6 2 3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4zM3 6h18M16 10a4 4 0 0 1-8 0",
    "M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6",
    // notities, map, schild, gamepad
    "M9 4H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2h-2M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V3a1 1 0 0 1 1-1zM9 12h6M9 16h4",
    "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM8 13h8",
    "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z",
    "M6 11h4M8 9v4M15 12h.01M18 10h.01M17.3 5H6.7a4 4 0 0 0-4 3.6L2 15a3 3 0 0 0 5.4 2l1-1.5h7.2l1 1.5A3 3 0 0 0 22 15l-.7-6.4A4 4 0 0 0 17.3 5z",
)

/** Kleuren die je voor een tegel kunt kiezen: achtergrond en tekst. */
val tileColors = listOf(
    Pickle.Light to Pickle.Dark,
    Pickle.Coral to Pickle.Dark,
    Pickle.Green to Pickle.Light,
    Pickle.Dark to Pickle.Cream
)

/** Tekent een pictogram: lijn-icoon, eerste letter, of jouw augurk-tekening. size = maat in het 720-ontwerp. */
@Composable
fun TileIcon(icon: String, name: String, tint: Color, size: Float, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    when (icon) {
        ICON_LETTER -> Text(
            name.take(1).uppercase(), fontFamily = Doto, fontWeight = FontWeight.Black,
            fontSize = s.sp(size * 1.33f), lineHeight = s.sp(size * 1.33f), color = tint, modifier = modifier
        )
        ICON_PICKLE -> Icon(painterResource(R.drawable.icon_augurk), null, tint = tint, modifier = modifier.size(s.dp(size * 1.2f)))
        ICON_PICKLE_COOL -> Icon(painterResource(R.drawable.icon_augurk_cool), null, tint = tint, modifier = modifier.size(s.dp(size * 1.2f)))
        else -> Icon(remember(icon) { strokeIcon(icon) }, null, tint = tint, modifier = modifier.size(s.dp(size)))
    }
}

/** Kies een pictogram en kleur voor een tegel (na ingedrukt houden → Pictogram). */
@Composable
fun IconPicker(tile: Tile, startIcon: String, startColor: Int, onDone: (String, Int) -> Unit, onCancel: () -> Unit) {
    val s = LocalScale.current
    var icon by remember { mutableStateOf(startIcon) }
    var color by remember { mutableIntStateOf(startColor.coerceIn(0, tileColors.lastIndex)) }
    val (bg, fg) = tileColors[color]
    val noRipple = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(Pickle.Dark.copy(alpha = 0.94f))
            .clickable(interactionSource = noRipple, indication = null, onClick = onCancel),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.width(s.dp(620f)).clip(RoundedCornerShape(s.dp(36f))).background(Pickle.Cream)
                .clickable(interactionSource = noRipple, indication = null) { }
                .padding(s.dp(26f)),
            verticalArrangement = Arrangement.spacedBy(s.dp(16f))
        ) {
            // Voorbeeld + Klaar
            Row(verticalAlignment = Alignment.CenterVertically) {
                val shape = RoundedCornerShape(s.dp(22f))
                Box(
                    Modifier.size(s.dp(96f)).clip(shape).background(bg).border(s.dp(2.5f), Pickle.Dark, shape).padding(s.dp(12f))
                ) {
                    TileIcon(icon, tile.name, fg, 26f, Modifier.align(Alignment.TopStart))
                    Text(tile.name, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(14f), color = fg,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart))
                }
                Spacer(Modifier.width(s.dp(16f)))
                Column(Modifier.weight(1f)) {
                    Text("PICTOGRAM", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(30f), color = Pickle.Dark)
                    Text("Tik op een pictogram voor ${tile.name}", fontFamily = Mono, fontSize = s.sp(13f), color = Pickle.Moss,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val shape2 = RoundedCornerShape(s.dp(14f))
                Text(
                    "Klaar", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(16f), color = Pickle.Dark,
                    modifier = Modifier.clip(shape2).background(Pickle.Coral).border(s.dp(2.5f), Pickle.Dark, shape2)
                        .clickable { onDone(icon, color) }.padding(horizontal = s.dp(16f), vertical = s.dp(12f))
                )
            }

            // Raster met pictogrammen
            Column(verticalArrangement = Arrangement.spacedBy(s.dp(10f))) {
                pickableIcons.chunked(7).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(s.dp(10f))) {
                        row.forEach { option ->
                            val on = option == icon
                            val shape = RoundedCornerShape(s.dp(18f))
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(shape)
                                    .background(if (on) Pickle.Dark else Pickle.Light)
                                    .border(s.dp(2.5f), Pickle.Dark, shape)
                                    .clickable { icon = option },
                                contentAlignment = Alignment.Center
                            ) {
                                TileIcon(option, tile.name, if (on) Pickle.Cream else Pickle.Dark, 26f)
                            }
                        }
                        repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            // Kleur
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.dp(10f))) {
                Text("KLEUR", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = s.sp(13f), color = Pickle.Moss)
                tileColors.forEachIndexed { i, (c, _) ->
                    Box(
                        Modifier.size(s.dp(36f)).clip(CircleShape).background(c)
                            .border(s.dp(if (i == color) 4f else 2.5f), Pickle.Dark, CircleShape)
                            .clickable { color = i }
                    )
                }
            }
        }
    }
}
