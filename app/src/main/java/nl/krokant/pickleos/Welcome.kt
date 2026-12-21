package nl.krokant.pickleos

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

private const val ICON_SETTINGS_W = "M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6"

private data class TourStep(val title: String, val text: String, val bg: Color, val fg: Color, val icon: String?, val label: String)

private val tourSteps = listOf(
    TourStep(
        "APPS TOEVOEGEN",
        "Pickle OS begint bijna leeg. Tik op een + en kies zelf welke apps een plekje op je startscherm verdienen.",
        Pickle.Cream, Pickle.Dark, null, ""
    ),
    TourStep(
        "HOUD INGEDRUKT",
        "Houd een tegel even vast om hem te hernoemen, een ander pictogram te kiezen, of er een groep van te maken.",
        Pickle.Coral, Pickle.Dark, ICON_PICKLE_COOL, "Muziek"
    ),
    TourStep(
        "MINDER SCROLLEN",
        "De augurk-timer telt hoe lang je op social media scrolt. Elk kwartier krijg je een seintje. Blijf je onder het uur? Dan wacht er de volgende dag confetti.",
        Pickle.Green, Pickle.Light, ICON_PICKLE, "Augurk-timer"
    ),
    TourStep(
        "INSTELLEN",
        "Geef Pickle OS een paar toestemmingen voor het vergrendelscherm, het meldingen-rondje en de timer. Zet daar ook de Pickle-achtergrond aan.",
        Pickle.Dark, Pickle.Cream, ICON_SETTINGS_W, "Instellingen"
    ),
)

/**
 * Eerste keer opstarten: welkom (met het logo dat binnen "plopt") en daarna
 * een rondleiding van vier stappen. [onDone] krijgt true als je naar de instellingen wilt.
 */
@Composable
fun WelcomeFlow(onDone: (openSetup: Boolean) -> Unit) {
    var step by remember { mutableIntStateOf(-1) } // -1 = welkom, 0..3 = rondleiding
    BackHandler { if (step >= 0) step-- }
    val noRipple = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize()
            .background(if (step < 0) Pickle.Cream else Pickle.Dark)
            .clickable(interactionSource = noRipple, indication = null) { }
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) },
            label = "welkom"
        ) { current ->
            if (current < 0) WelcomeScreen(onStart = { step = 0 }, onSkip = { onDone(false) })
            else TourScreen(
                index = current,
                onNext = { if (current < tourSteps.lastIndex) step = current + 1 else onDone(true) },
                onSkip = { onDone(false) }
            )
        }
    }
}

@Composable
private fun WelcomeScreen(onStart: () -> Unit, onSkip: () -> Unit) {
    val s = LocalScale.current
    val pop = remember { Animatable(0f) }
    val tilt = remember { Animatable(-25f) }
    val textIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(250)
        coroutineScope {
            launch { pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)) }
            launch { tilt.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)) }
            launch { delay(450); textIn.animateTo(1f, tween(500)) }
        }
    }
    Column(
        Modifier.fillMaxSize().padding(s.dp(48f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painterResource(R.drawable.pickle_logo), contentDescription = "Pickle OS",
            modifier = Modifier.size(s.dp(300f)).scale(pop.value).rotate(tilt.value).clip(CircleShape)
        )
        Spacer(Modifier.height(s.dp(40f)))
        Column(Modifier.alpha(textIn.value), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("WELKOM", fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(76f), color = Pickle.Dark)
            Spacer(Modifier.height(s.dp(8f)))
            Text(
                "Je telefoon, maar dan zonder eindeloos scrollen.",
                fontFamily = Mono, fontSize = s.sp(20f), lineHeight = s.sp(28f), color = Pickle.Moss, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(s.dp(44f)))
            BigButton("Laten we beginnen", Pickle.Coral, Pickle.Dark, onStart)
            Spacer(Modifier.height(s.dp(18f)))
            Text(
                "rondleiding overslaan", fontFamily = Mono, fontSize = s.sp(16f), color = Pickle.Moss,
                modifier = Modifier.clip(RoundedCornerShape(s.dp(10f))).clickable(onClick = onSkip).padding(s.dp(10f))
            )
        }
    }
}

@Composable
private fun TourScreen(index: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    val s = LocalScale.current
    val step = tourSteps[index]
    val wiggle = remember { Animatable(0.85f) }
    LaunchedEffect(index) { wiggle.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow)) }
    Column(Modifier.fillMaxSize().padding(s.dp(44f))) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "RONDLEIDING · ${index + 1} / ${tourSteps.size}", fontFamily = Mono, fontWeight = FontWeight.Bold,
                fontSize = s.sp(16f), letterSpacing = s.sp(2f), color = Pickle.Sage, modifier = Modifier.weight(1f)
            )
            Text(
                "overslaan", fontFamily = Mono, fontSize = s.sp(16f), color = Pickle.Sage,
                modifier = Modifier.clip(RoundedCornerShape(s.dp(10f))).clickable(onClick = onSkip).padding(s.dp(10f))
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Voorbeeldtegel
            val shape = RoundedCornerShape(s.dp(36f))
            Box(
                Modifier.size(s.dp(260f)).scale(wiggle.value).clip(shape)
                    .then(if (step.icon == null) Modifier.border(s.dp(4f), Pickle.Sage, shape) else Modifier.background(step.bg).border(s.dp(3f), Pickle.Cream, shape))
                    .padding(s.dp(26f))
            ) {
                if (step.icon == null) {
                    Text("+", fontFamily = Grotesk, fontSize = s.sp(120f), color = Pickle.Sage, modifier = Modifier.align(Alignment.Center))
                } else {
                    TileIcon(step.icon, step.label, step.fg, 64f, Modifier.align(Alignment.TopStart))
                    Text(step.label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(34f), color = step.fg,
                        modifier = Modifier.align(Alignment.BottomStart))
                }
            }
        }
        Text(step.title, fontFamily = Doto, fontWeight = FontWeight.Black, fontSize = s.sp(52f), lineHeight = s.sp(54f), color = Pickle.Cream)
        Spacer(Modifier.height(s.dp(14f)))
        Text(step.text, fontFamily = Mono, fontSize = s.sp(19f), lineHeight = s.sp(28f), color = Pickle.Light)
        Spacer(Modifier.height(s.dp(30f)))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Stipjes
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(s.dp(8f))) {
                tourSteps.indices.forEach { i ->
                    Box(
                        Modifier.size(width = if (i == index) s.dp(30f) else s.dp(12f), height = s.dp(12f))
                            .clip(RoundedCornerShape(50))
                            .background(if (i == index) Pickle.Coral else Pickle.Sage.copy(alpha = 0.4f))
                    )
                }
            }
            BigButton(if (index == tourSteps.lastIndex) "Naar instellingen" else "Volgende", Pickle.Coral, Pickle.Dark, onNext)
        }
    }
}

@Composable
private fun BigButton(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(22f))
    Text(
        label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = s.sp(24f), color = fg,
        modifier = Modifier.clip(shape).background(bg).border(s.dp(3f), Pickle.Dark, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = s.dp(30f), vertical = s.dp(18f))
    )
}
