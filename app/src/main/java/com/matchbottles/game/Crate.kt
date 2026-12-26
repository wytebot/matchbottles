package com.matchbottles.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Pad colours. [BottleGrid] callers pass one of these, or transparent for an unlit socket. */
internal val PadRight = Color(0xFF32C786)
internal val PadWrong = Color(0xFFEF6964)
internal val PadPicked = Color(0xFFFFA342)

private val WoodLight = Color(0xFFD99A52)
private val WoodDark = Color(0xFFA8682F)
private val Seam = Color(0xFF5E3615)
private val Metal = Color(0xFF3C4A5C)
private val Rivet = Color(0xFFC9D4E0)

/** One plank: a warm gradient, a few wavy grain lines and a knot. */
private fun DrawScope.plank(at: Offset, plank: Size, seed: Int) {
    val corner = CornerRadius(5.dp.toPx())
    drawRoundRect(Brush.verticalGradient(listOf(WoodLight, WoodDark), at.y, at.y + plank.height), at, plank, corner)
    repeat(3) { i ->
        val y = at.y + plank.height * (0.25f + 0.25f * i)
        val bend = plank.height * 0.12f * if ((seed + i) % 2 == 0) 1f else -1f
        val grain = Path().apply {
            moveTo(at.x + 4f, y)
            cubicTo(at.x + plank.width * 0.3f, y + bend, at.x + plank.width * 0.65f, y - bend, at.x + plank.width - 4f, y + bend * 0.5f)
        }
        drawPath(grain, Seam.copy(alpha = 0.28f), style = Stroke(1.dp.toPx()))
    }
    drawOval(Seam.copy(alpha = 0.45f), Offset(at.x + plank.width * (((seed * 37) % 70 + 15) / 100f), at.y + plank.height * 0.4f), Size(7.dp.toPx(), 3.dp.toPx()))
    drawRoundRect(Seam.copy(alpha = 0.7f), at, plank, corner, style = Stroke(1.dp.toPx()))
}

/** An L-shaped metal corner with two rivets. [dx] and [dy] point into the crate. */
private fun DrawScope.bracket(corner: Offset, dx: Float, dy: Float) {
    val long = 20.dp.toPx()
    val thick = 6.dp.toPx()
    fun bar(w: Float, h: Float) = drawRect(Metal, Offset(if (dx > 0) corner.x else corner.x - w, if (dy > 0) corner.y else corner.y - h), Size(w, h))
    bar(long, thick); bar(thick, long)
    drawCircle(Rivet, thick * 0.22f, corner + Offset(dx * thick * 0.5f, dy * thick * 0.5f))
    drawCircle(Rivet, thick * 0.22f, corner + Offset(dx * (long - thick * 0.5f), dy * thick * 0.5f))
}

/**
 * The crate face: a tray of slot pads along the top, then slats, brackets and the emblem.
 * [pads] holds one light per slot; slot centres start at [edge] and are [slotWidth] apart.
 */
@Composable
internal fun CrateBody(pads: List<Color>, slotWidth: Dp, edge: Dp, open: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val tray = h * 0.2f
        drawRoundRect(Color(0xFF3B220E), size = Size(w, tray + 4f), cornerRadius = CornerRadius(7.dp.toPx()))
        pads.forEachIndexed { i, light ->
            val center = Offset((edge + slotWidth * (i + 0.5f)).toPx(), tray * 0.52f)
            val pad = Size((slotWidth.toPx() - 8.dp.toPx()).coerceAtLeast(8f), tray * 0.56f)
            val corner = CornerRadius(pad.height / 2)
            val topLeft = center - Offset(pad.width / 2, pad.height / 2)
            drawRoundRect(Color(0xFF1C0F05), topLeft, pad, corner)
            if (light.alpha > 0.02f) {
                val halo = slotWidth.toPx() * 0.7f
                drawCircle(Brush.radialGradient(listOf(light.copy(alpha = 0.75f * light.alpha), Color.Transparent), center, halo), halo, center)
                drawRoundRect(light, topLeft, pad, corner)
                drawRoundRect(Color.White.copy(alpha = 0.45f * light.alpha), topLeft + Offset(pad.width * 0.15f, pad.height * 0.12f), Size(pad.width * 0.7f, pad.height * 0.22f), corner)
                // A shape as well as a colour, for players who can't tell red from green.
                val mark = pad.height * 0.75f
                val ink = Color(0xFF10222E).copy(alpha = light.alpha)
                if (light.green > light.red) drawTick(center, mark, ink)
                else if (light.green < 0.5f) {
                    val d = mark * 0.32f
                    drawLine(ink, center - Offset(d, d), center + Offset(d, d), 2.dp.toPx())
                    drawLine(ink, center + Offset(-d, d), center + Offset(d, -d), 2.dp.toPx())
                }
            }
        }
        val slat = (h - tray) / 3f
        repeat(3) { i -> plank(Offset(0f, tray + slat * i + 1f), Size(w, slat - 2f), i + pads.size) }
        bracket(Offset(0f, tray), 1f, 1f)
        bracket(Offset(w, tray), -1f, 1f)
        bracket(Offset(0f, h), 1f, -1f)
        bracket(Offset(w, h), -1f, -1f)
        val middle = Offset(w / 2, tray + (h - tray) / 2)
        val r = ((h - tray) * 0.36f).coerceAtMost(31.dp.toPx())
        drawCircle(Color(0xFF0B2347), r, middle)
        drawCircle(Color(0xFFFFB02E), r - 2.dp.toPx(), middle, style = Stroke(3.5.dp.toPx()))
        if (open) drawTick(middle, r, Color(0xFFFFB02E)) else drawQuestion(middle, r * 1.15f, Color(0xFFFFB02E))
    }
}

/** Half of the lid, hinged at the outer end. [swing] runs from 0 (shut) to 1 (open). */
@Composable
internal fun CrateLid(right: Boolean, swing: () -> Float, modifier: Modifier) {
    Canvas(modifier.graphicsLayer {
        transformOrigin = TransformOrigin(if (right) 1f else 0f, 1f)
        rotationZ = (if (right) 118f else -118f) * swing()
    }) {
        plank(Offset.Zero, size, if (right) 3 else 8)
        val hinge = if (right) size.width - 9.dp.toPx() else 9.dp.toPx()
        drawRect(Metal, Offset(hinge - 6.dp.toPx(), 0f), Size(12.dp.toPx(), size.height))
        drawCircle(Rivet, 2.dp.toPx(), Offset(hinge, size.height / 2))
    }
}
