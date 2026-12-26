package com.matchbottles.game

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Frost over a frozen bottle, with one more crack for each swap made. */
@Composable
fun IceBlock(cracks: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(w * .2f, w * .2f)
        drawRoundRect(Color(0x669FE3FF), cornerRadius = corner)
        drawRoundRect(Color(0x55FFFFFF), size = size.copy(height = h * .18f), cornerRadius = corner)
        val lines = listOf(listOf(.1f to .2f, .45f to .38f, .35f to .55f, .7f to .66f), listOf(.95f to .5f, .55f to .62f, .62f to .8f, .25f to .95f))
        lines.take(cracks).forEach { points ->
            points.zipWithNext { a, b -> drawLine(Color.White, Offset(w * a.first, h * a.second), Offset(w * b.first, h * b.second), 3f) }
        }
    }
}

/** A short ring of sparks each time [trigger] goes up. */
@Composable
fun Burst(trigger: Int, color: Color, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) { if (trigger > 0) { progress.snapTo(0f); progress.animateTo(1f, tween(450)) } else progress.snapTo(1f) }
    Canvas(modifier) {
        val t = progress.value
        if (t < 1f) repeat(10) { i ->
            val angle = i * 0.628f
            val reach = size.width * (0.2f + 0.6f * t)
            drawCircle(color.copy(alpha = 1f - t), 7f * (1f - t) + 2f, center + Offset(cos(angle) * reach, sin(angle) * reach))
        }
    }
}

/** Compact trick label. Tap it to read the rule in a popup, so the layout never changes. */
@Composable
internal fun TrickPill(trick: Challenge, label: String, rule: String) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val belowPill = with(LocalDensity.current) { 34.dp.roundToPx() }
    Box {
        Row(Modifier.background(Color(0xCC0B2347), shape).border(1.dp, Color(0xFFFFB02E), shape).clickable { open = !open }.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            TrickBadge(trick)
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 5.dp))
        }
        if (open) Popup(alignment = Alignment.TopCenter, offset = IntOffset(0, belowPill), onDismissRequest = { open = false }) {
            Text(rule, color = Color.White, fontSize = 11.sp,
                modifier = Modifier.widthIn(max = 240.dp).background(Color(0xEE0B2347), RoundedCornerShape(10.dp)).padding(8.dp))
        }
    }
}

/**
 * A short swirling arc drawn between two bottles when a sneaky swap moves them on its own.
 * [from] and [to] are in this canvas's pixel space. It plays again each time [trigger] goes up.
 */
@Composable
fun SneakyArc(from: Offset, to: Offset, trigger: Int, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
    }
    Canvas(modifier) {
        val t = progress.value
        if (t < 1f) {
            val delta = to - from
            val length = delta.getDistance().coerceAtLeast(1f)
            // Perpendicular to the chord, used to make the path wind from side to side.
            val normal = Offset(-delta.y / length, delta.x / length)
            // Quadratic curve that bows upward, so the arc reads as a flick.
            val control = Offset((from.x + to.x) / 2f, (from.y + to.y) / 2f - length * 0.55f)
            fun pointAt(s: Float): Offset {
                val a = (1f - s) * (1f - s)
                val b = 2f * (1f - s) * s
                val c = s * s
                val wobble = sin(s * PI.toFloat() * 4f) * 12f * (1f - s * 0.5f)
                return Offset(
                    a * from.x + b * control.x + c * to.x + normal.x * wobble,
                    a * from.y + b * control.y + c * to.y + normal.y * wobble
                )
            }
            val steps = 28
            val drawn = (steps * t).toInt().coerceAtLeast(1)
            val alpha = (1f - t * 0.6f).coerceIn(0.2f, 1f)
            val color = Color(0xFFFFE27A).copy(alpha = alpha)
            for (i in 0 until drawn) {
                drawLine(
                    color,
                    pointAt(i.toFloat() / steps),
                    pointAt((i + 1).toFloat() / steps),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(color, 7f, pointAt(drawn.toFloat() / steps))
        }
    }
}
