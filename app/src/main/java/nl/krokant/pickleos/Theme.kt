@file:OptIn(ExperimentalTextApi::class)

package nl.krokant.pickleos

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** De kleuren van Pickle OS, dezelfde als in het ontwerp. */
object Pickle {
    val Cream = Color(0xFFFDF1C4)
    val Light = Color(0xFFFFF9E3)
    val Dark = Color(0xFF16341F)
    val Green = Color(0xFF5A8F3E)
    val Moss = Color(0xFF3D6B2C)
    val Sage = Color(0xFFA9C98F)
    val Coral = Color(0xFFFF5A5A)
}

/** Lettertypes uit res/font (Google Fonts, OFL-licentie). */
val Doto = FontFamily(
    Font(R.font.doto, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900)))
)
val Grotesk = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))
)
val Mono = FontFamily(
    Font(R.font.space_mono_regular, FontWeight.Normal),
    Font(R.font.space_mono_bold, FontWeight.Bold)
)

/**
 * Het ontwerp is 720×720. Scale rekent die maten om naar jouw echte scherm,
 * zodat alles op elk scherm (vierkant of lang) netjes past.
 */
class Scale(private val unit: Float, private val density: Density) {
    fun dp(designPx: Float): Dp = (designPx * unit).dp
    fun sp(designPx: Float): TextUnit = with(density) { (designPx * unit).dp.toSp() }
}

val LocalScale = compositionLocalOf<Scale> { error("Geen Scale") }

/** Maakt een lijn-icoon van een SVG-pad (24×24), zoals in het ontwerp. */
fun strokeIcon(path: String): ImageVector =
    ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ).build()
