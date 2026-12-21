package nl.krokant.pickleos

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlin.random.Random

private class Snip(
    val x: Float, val y0: Float, val speed: Int,
    val w: Float, val h: Float, val rot: Float, val round: Boolean, val color: Color
)

/**
 * De pop-up als je gisteren minder dan een uur hebt gescrold:
 * vallende confetti en de augurk met een zonnebril.
 */
@Composable
fun CelebrateOverlay(minutes: Long, onThanks: () -> Unit) {
    val s = LocalScale.current
    val context = LocalContext.current
    val snips = remember {
        val r = Random(7)
        val colors = listOf(Pickle.Coral, Pickle.Green, Pickle.Cream, Color(0xFFF5C542), Pickle.Sage)
        List(46) { i ->
            val round = r.nextFloat() < 0.3f
            Snip(
                x = r.nextFloat(), y0 = r.nextFloat(), speed = if (r.nextFloat() < 0.5f) 1 else 2,
                w = if (round) 10f else 8f + r.nextFloat() * 8f,
                h = if (round) 10f else 14f + r.nextFloat() * 10f,
                rot = r.nextFloat() * 180f, round = round, color = colors[i % colors.size]
            )
        }
    }
    // "Beweging verminderen" aan? Dan staat de confetti stil.
    val calm = remember {
        try { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f } catch (e: Exception) { false }
    }
    val t by rememberInfiniteTransition(label = "confetti").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "val"
    )
    val noTap = remember { MutableInteractionSource() }

    Box(
        Modifier.fillMaxSize().background(Pickle.Dark).clickable(interactionSource = noTap, indication = null) { },
        contentAlignment = Alignment.Center
    ) {
        // Confetti
        Canvas(Modifier.fillMaxSize()) {
            val time = if (calm) 0f else t
            snips.forEach { p ->
                val y = ((p.y0 + time * p.speed) % 1.15f - 0.075f) * size.height
                val x = p.x * size.width
                val w = s.dp(p.w).toPx()
                val h = s.dp(p.h).toPx()
                rotate(p.rot + time * 360f * p.speed, Offset(x, y)) {
                    drawRoundRect(
                        color = p.color,
                        topLeft = Offset(x - w / 2, y - h / 2),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(if (p.round) w / 2 else 2f)
                    )
                }
            }
        }

        Column(
            Modifier.padding(s.dp(40f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(s.dp(14f))
        ) {
            Text("GISTEREN GESCROLD", fontFamily = Mono, fontSize = s.sp(15f), letterSpacing = s.sp(3f), color = Pickle.Sage)
            Text("$minutes MIN", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(88f), lineHeight = s.sp(84f), color = Pickle.Cream)

            // De augurk met zonnebril en glimlach
            Box(Modifier.size(s.dp(260f))) {
                Image(painterResource(R.drawable.pickle), contentDescription = "De augurk met een zonnebril", modifier = Modifier.fillMaxSize())
                Canvas(Modifier.fillMaxSize()) {
                    val k = size.width / 260f
                    fun o(x: Float, y: Float) = Offset(x * k, y * k)
                    val black = Color(0xFF101210)
                    drawLine(black, o(97f, 108f), o(191f, 108f), strokeWidth = 4f * k, cap = StrokeCap.Round)
                    drawRoundRect(black, o(101f, 108f), Size(37f * k, 28f * k), CornerRadius(11f * k))
                    drawRoundRect(black, o(151f, 108f), Size(37f * k, 28f * k), CornerRadius(11f * k))
                    drawLine(Color.White.copy(alpha = 0.75f), o(107f, 115f), o(114f, 115f), strokeWidth = 2.5f * k, cap = StrokeCap.Round)
                    drawLine(Color.White.copy(alpha = 0.75f), o(157f, 115f), o(164f, 115f), strokeWidth = 2.5f * k, cap = StrokeCap.Round)
                    val smile = Path().apply {
                        moveTo(129f * k, 149f * k)
                        quadraticTo(142f * k, 163f * k, 155f * k, 149f * k)
                    }
                    drawPath(smile, black, style = Stroke(width = 4f * k, cap = StrokeCap.Round))
                }
            }

            Text(
                "Onder het uur! De augurk is trots.",
                fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(28f), color = Pickle.Cream, textAlign = TextAlign.Center
            )
            val shape = RoundedCornerShape(50)
            Box(
                Modifier.height(s.dp(64f)).clip(shape).background(Pickle.Coral).border(s.dp(3f), Pickle.Cream, shape)
                    .clickable(onClick = onThanks).padding(horizontal = s.dp(40f)),
                contentAlignment = Alignment.Center
            ) {
                Text("Dankjewel", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(22f), color = Pickle.Dark)
            }
        }
    }
}
