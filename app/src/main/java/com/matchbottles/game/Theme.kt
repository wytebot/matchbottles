package com.matchbottles.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Accent = Color(0xFFFFA342)
private val Night = Color(0xFF101E29)

fun Modifier.gameBackground(): Modifier =
    background(Brush.verticalGradient(listOf(Color(0xFF1C3A4E), Night, Color(0xFF0A141B))))

/** Raised arcade button: the face sinks onto its base while pressed. */
@Composable
fun GameButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Accent, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val drop by animateDpAsState(if (pressed) 5.dp else 0.dp, label = "drop")
    val face = if (enabled) color else Color(0xFF536875)
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.height(56.dp).clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(50.dp).offset(y = 6.dp).background(lerp(face, Color.Black, 0.4f), shape))
        Box(
            Modifier.fillMaxWidth().height(50.dp).offset(y = drop).background(Brush.verticalGradient(listOf(lerp(face, Color.White, 0.22f), face)), shape),
            contentAlignment = Alignment.Center
        ) { Text(text, color = Night, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 1.sp, maxLines = 1) }
    }
}

@Composable
fun GameCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(shape).background(Color.White.copy(alpha = 0.05f)).border(1.dp, Color.White.copy(alpha = 0.10f), shape).padding(12.dp)) {
        Text(title, color = Accent, fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}

/** Remaining time, turning from green to orange to red. */
@Composable
fun TimeBar(fraction: Float) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(900, easing = LinearEasing), label = "time")
    val color by animateColorAsState(if (fraction > 0.5f) Color(0xFF32C786) else if (fraction > 0.2f) Accent else Color(0xFFEF6964), label = "timeColor")
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.10f))) {
        Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(color))
    }
}

/** One marker per carton: cracked, current or waiting. */
@Composable
fun CartonProgress(current: Int, total: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(total) { i ->
            val color = if (i < current) Color(0xFF32C786) else if (i == current) Accent else Color.White.copy(alpha = 0.14f)
            Box(Modifier.weight(1f).height(5.dp).background(color, RoundedCornerShape(3.dp)))
        }
    }
}

@Composable
fun ClosedCrate() {
    Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val wood = Color(0xFFB98252)
            val dark = Color(0xFF7A4F2E)
            val slat = size.height / 4f
            repeat(4) { i -> drawRoundRect(wood, Offset(0f, i * slat + 2f), Size(size.width, slat - 4f), CornerRadius(8f, 8f)) }
            listOf(0.08f, 0.88f).forEach { x -> drawRect(dark, Offset(size.width * x, 0f), Size(size.width * 0.04f, size.height)) }
            drawLine(dark.copy(alpha = 0.6f), Offset(size.width * 0.12f, size.height), Offset(size.width * 0.88f, 0f), strokeWidth = 14f)
        }
        Box(Modifier.size(58.dp).background(Night, RoundedCornerShape(29.dp)).border(3.dp, Accent, RoundedCornerShape(29.dp)), contentAlignment = Alignment.Center) {
            Text("?", color = Accent, fontWeight = FontWeight.Black, fontSize = 30.sp)
        }
    }
}
