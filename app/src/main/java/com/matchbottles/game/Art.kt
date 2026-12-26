package com.matchbottles.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Hand-drawn art, so nothing depends on the phone's emoji font.

private fun starPath(center: Offset, radius: Float): Path = Path().apply {
    repeat(10) { i ->
        val r = if (i % 2 == 0) radius else radius * 0.46f
        val angle = -PI / 2 + i * PI / 5
        val x = center.x + r * cos(angle).toFloat()
        val y = center.y + r * sin(angle).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
internal fun Star(on: Boolean, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val path = starPath(center + Offset(0f, this.size.height * 0.04f), this.size.minDimension * 0.5f)
        drawPath(path, if (on) Color(0xFFFFD43B) else Color(0x2EFFFFFF))
        drawPath(path, if (on) Color(0xFFB97A00) else Color(0x40FFFFFF), style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
    }
}

/** A question mark centred on [at], [height] tall. */
internal fun DrawScope.drawQuestion(at: Offset, height: Float, color: Color) {
    val h = height
    val path = Path().apply {
        moveTo(at.x - h * 0.24f, at.y - h * 0.24f)
        cubicTo(at.x - h * 0.22f, at.y - h * 0.58f, at.x + h * 0.30f, at.y - h * 0.56f, at.x + h * 0.26f, at.y - h * 0.22f)
        cubicTo(at.x + h * 0.23f, at.y - h * 0.02f, at.x, at.y - h * 0.02f, at.x, at.y + h * 0.18f)
    }
    drawPath(path, color, style = Stroke(h * 0.16f, cap = StrokeCap.Round))
    drawCircle(color, h * 0.1f, Offset(at.x, at.y + h * 0.42f))
}

internal fun DrawScope.drawTick(at: Offset, width: Float, color: Color) {
    val path = Path().apply {
        moveTo(at.x - width * 0.5f, at.y)
        lineTo(at.x - width * 0.14f, at.y + width * 0.34f)
        lineTo(at.x + width * 0.5f, at.y - width * 0.34f)
    }
    drawPath(path, color, style = Stroke(width * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Stands in for a bottle the player can't see yet. */
@Composable
internal fun MysteryMark() {
    Canvas(Modifier.size(40.dp).semantics { contentDescription = "Hidden bottle" }) {
        drawCircle(Color(0xFF0B2347), size.minDimension * 0.48f)
        drawCircle(Color(0xFFFFB02E), size.minDimension * 0.46f, style = Stroke(2.dp.toPx()))
        drawQuestion(center, size.height * 0.56f, Color(0xFFFFB02E))
    }
}

/** A small drawn icon for each trick. */
@Composable
internal fun TrickBadge(trick: Challenge, size: Dp = 14.dp) {
    Canvas(Modifier.size(size).semantics { contentDescription = trick.title }) {
        val s = this.size.minDimension
        val line = s * 0.12f
        fun p(x: Float, y: Float) = Offset(s * x, s * y)
        fun stroke(color: Color, points: List<Offset>) = points.zipWithNext { a, b -> drawLine(color, a, b, line, StrokeCap.Round) }
        fun arc(color: Color, start: Float, sweep: Float) = drawArc(color, start, sweep, false, p(0.14f, 0.14f), Size(s * 0.72f, s * 0.72f), style = Stroke(line, cap = StrokeCap.Round))
        when (trick) {
            Challenge.FROZEN -> repeat(3) { i ->
                val a = i * PI.toFloat() / 3f
                val d = Offset(cos(a), sin(a)) * (s * 0.45f)
                drawLine(Color(0xFFBDF1FF), center - d, center + d, line, StrokeCap.Round)
            }
            Challenge.MOVE_LIMIT -> {
                drawCircle(Color(0xFFEF6964), s * 0.42f, style = Stroke(line))
                drawCircle(Color(0xFFEF6964), s * 0.16f)
            }
            Challenge.MYSTERY -> drawQuestion(center, s * 0.82f, Color(0xFFFFB02E))
            Challenge.SNEAKY -> {
                val c = Color(0xFFC79BFF)
                arc(c, 200f, 140f); arc(c, 20f, 140f)
                stroke(c, listOf(p(0.86f, 0.16f), p(0.84f, 0.40f), p(0.60f, 0.38f)))
                stroke(c, listOf(p(0.14f, 0.84f), p(0.16f, 0.60f), p(0.40f, 0.62f)))
            }
            Challenge.FOG -> listOf(0.28f, 0.52f, 0.76f).forEachIndexed { i, y ->
                val shift = if (i == 1) 0.14f else 0f
                stroke(Color(0xFFD6E4EE), listOf(p(0.08f + shift, y), p(0.78f + shift, y)))
            }
            Challenge.MIRROR -> {
                val c = Color(0xFFA9DCFF)
                stroke(c, listOf(p(0.5f, 0.08f), p(0.5f, 0.92f)))
                stroke(c, listOf(p(0.34f, 0.26f), p(0.08f, 0.5f), p(0.34f, 0.74f), p(0.34f, 0.26f)))
                stroke(c, listOf(p(0.66f, 0.26f), p(0.92f, 0.5f), p(0.66f, 0.74f), p(0.66f, 0.26f)))
            }
            Challenge.ECHO -> {
                val c = Color(0xFF8CE0B0)
                arc(c, 180f, 260f)
                stroke(c, listOf(p(0.02f, 0.34f), p(0.14f, 0.52f), p(0.34f, 0.40f)))
            }
            Challenge.DOUBLE -> {
                val c = Color(0xFFFFD43B)
                stroke(c, listOf(p(0.04f, 0.40f), p(0.34f, 0.72f)))
                stroke(c, listOf(p(0.34f, 0.40f), p(0.04f, 0.72f)))
                stroke(c, listOf(p(0.56f, 0.30f), p(0.76f, 0.22f), p(0.94f, 0.34f), p(0.56f, 0.80f), p(0.96f, 0.80f)))
            }
            Challenge.TREMOR -> drawPath(Path().apply {
                moveTo(s * 0.58f, 0f); lineTo(s * 0.18f, s * 0.58f); lineTo(s * 0.46f, s * 0.58f)
                lineTo(s * 0.38f, s); lineTo(s * 0.84f, s * 0.38f); lineTo(s * 0.54f, s * 0.38f); close()
            }, Color(0xFFFFD43B))
        }
    }
}

/** A medal for a racer's place: gold, silver and bronze, then plain navy. */
@Composable
internal fun RankBadge(place: Int) {
    val metal = when (place) { 1 -> Color(0xFFFFC93C); 2 -> Color(0xFFCBD6E2); 3 -> Color(0xFFD9925B); else -> Color(0xFF2F7F9E) }
    Box(Modifier.size(34.dp, 40.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val r = w * 0.44f
            drawLine(Color(0xFFEF6964), Offset(w * 0.22f, 0f), Offset(w * 0.46f, size.height - r), w * 0.18f)
            drawLine(Color(0xFF3D8BFF), Offset(w * 0.78f, 0f), Offset(w * 0.54f, size.height - r), w * 0.18f)
            drawCircle(metal, r, Offset(w / 2, size.height - r))
            drawCircle(Color.White.copy(alpha = 0.55f), r * 0.76f, Offset(w / 2, size.height - r), style = Stroke(1.5.dp.toPx()))
        }
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { Text("$place", color = Color(0xFF0B2347), fontSize = 14.sp, fontWeight = FontWeight.Black) }
    }
}
