package com.matchbottles.game

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Springy shrink while pressed. Pass the same source to the clickable or button. */
fun Modifier.pressScale(source: MutableInteractionSource): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Scales and fades content in, after an optional delay. */
fun Modifier.popIn(delayMillis: Int = 0): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(320, delayMillis, FastOutSlowInEasing)) }
    graphicsLayer {
        alpha = progress.value
        scaleX = 0.6f + 0.4f * progress.value
        scaleY = scaleX
    }
}

/** Side-to-side shake each time [active] turns on. */
fun Modifier.shake(active: Boolean): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(active) {
        progress.snapTo(0f)
        if (active) progress.animateTo(1f, tween(450, easing = LinearEasing))
    }
    graphicsLayer { translationX = sin(progress.value * 6 * PI).toFloat() * 24f * (1f - progress.value) }
}

@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val reduce = LocalReduceMotion.current
    val pieces = remember(reduce) { List(if (reduce) 20 else 70) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat()) } }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(1800, easing = LinearEasing)) }
    val colors = listOf(Color(0xFFFFA342), Color(0xFF32C786), Color(0xFFF5F0E7), Color(0xFFEF6964))
    Canvas(modifier) {
        val t = progress.value
        if (t < 1f) pieces.forEachIndexed { i, (x, speed, drift) ->
            val position = Offset(
                x * size.width + (drift - 0.5f) * 220f * t,
                -40f + t * size.height * (0.6f + speed * 0.7f)
            )
            drawRect(colors[i % colors.size].copy(alpha = 1f - t * t), position, Size(14f, 22f))
        }
    }
}

/** The hint button: it breathes and gives a little wiggle every few seconds to catch the eye. */
@Composable
fun HintButton(text: String, onClick: () -> Unit, enabled: Boolean) {
    val loop = if (enabled && !LocalReduceMotion.current) rememberInfiniteTransition(label = "hint").animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "hint") else null
    GameButton(text, onClick, Modifier.fillMaxWidth().padding(bottom = 6.dp).graphicsLayer {
        val t = loop?.value ?: return@graphicsLayer
        val scale = 1f + 0.03f * sin(t * 4 * PI).toFloat()
        scaleX = scale; scaleY = scale
        if (t < 0.25f) rotationZ = 2f * sin(t * 24 * PI).toFloat()
    }, color = Color(0xFFFFE27A), enabled = enabled, icon = Icons.Default.Lightbulb)
}
