package com.matchbottles.game

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private data class Scene(val top: Long, val bottom: Long, val table: Long, val shade: Long, val glow: Long)
private val scenes = listOf(
    Scene(0xFF123A6B, 0xFFB8603A, 0xFF8A4B1F, 0xFF4A240E, 0xFFFFC36B), // Sunset pier
    Scene(0xFF07343A, 0xFF12706B, 0xFFB03A45, 0xFF5E1822, 0xFFFFE3B0), // Retro diner
    Scene(0xFF12062B, 0xFF3D1260, 0xFF3A2450, 0xFF170C28, 0xFFFF4FD8), // Night market
    Scene(0xFF061A33, 0xFF2A6F97, 0xFF8FC3DA, 0xFF2F5F7E, 0xFFBDF1FF)  // Ice vault
)

/** A new place every ten levels, with a soft spotlight and rising bubbles. */
@Composable
fun Backdrop(level: Int, modifier: Modifier = Modifier) {
    val kind = ((level - 1) / 10).mod(scenes.size)
    val scene = scenes[kind]
    val rise = if (LocalReduceMotion.current) 0f else rememberInfiniteTransition(label = "bubbles").animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "rise").value
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val top = h * 0.68f
        val glow = Color(scene.glow)
        drawRect(Brush.verticalGradient(listOf(Color(scene.top), Color(scene.bottom)), 0f, top))
        when (kind) {
            0 -> { // Low sun over water
                drawCircle(glow, w * 0.16f, Offset(w * 0.8f, top - w * 0.08f))
                repeat(5) { i -> drawRect(Color(0x55123A6B), Offset(0f, top - 60f + i * 13f), Size(w, 5f)) }
            }
            1 -> repeat(9) { i -> if (i % 2 == 0) drawRect(Color(0x14FFFFFF), Offset(w * i / 9f, 0f), Size(w / 9f, top)) }
            2 -> repeat(11) { i -> // String lights
                val x = w * i / 10f
                val y = h * 0.2f + 38f * kotlin.math.sin(i * 0.9f)
                val bulb = if (i % 2 == 0) glow else Color(0xFF4FE3FF)
                drawCircle(bulb.copy(alpha = 0.25f), 24f, Offset(x, y))
                drawCircle(bulb, 8f, Offset(x, y))
            }
            else -> repeat(12) { i -> // Icicles
                val x = w * i / 11f
                val length = 30f + (i * 37 % 60)
                drawLine(Color(0x88DDF6FF), Offset(x, 0f), Offset(x, length), 9f)
            }
        }
        drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.28f), Color.Transparent), Offset(w / 2, h * 0.55f), w * 0.8f), w * 0.8f, Offset(w / 2, h * 0.55f))
        drawRect(Brush.verticalGradient(listOf(Color(scene.table), Color(scene.shade)), top, h), Offset(0f, top), Size(w, h - top))
        drawRect(Color(0x55FFFFFF), Offset(0f, top), Size(w, 3f))
        repeat(7) { i ->
            val y = top + (h - top) * (i + 0.6f) / 7f
            drawLine(Color(0x26000000), Offset(0f, y), Offset(w, y + 7f), 3f)
        }
        repeat(16) { i ->
            val x = w * ((i * 0.618f) % 1f)
            val y = top * (1f - ((rise * (1 + i % 3) + i * 0.137f) % 1f))
            drawCircle(Color.White.copy(alpha = 0.13f), 4f + i % 4 * 3f, Offset(x, y))
        }
    }
}
