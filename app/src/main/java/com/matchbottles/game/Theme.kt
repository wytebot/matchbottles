package com.matchbottles.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    background(Brush.verticalGradient(listOf(Color(0xFF07182F), Color(0xFF0B2745), Color(0xFF0C3550), Color(0xFF10605F))))

/** Raised arcade button: the face sinks onto its base while pressed. */
@Composable
fun GameButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Accent, enabled: Boolean = true, icon: ImageVector? = null) {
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
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Icon(icon, null, tint = Night, modifier = Modifier.padding(end = 6.dp).size(20.dp))
                Text(text, color = Night, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 1.sp, maxLines = 1)
            }
        }
    }
}

/** Navy glass panel with gold trim, shared by the menu and room screens. */
@Composable
fun GameCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(shape).background(Color(0xCC0E3050)).border(1.5.dp, Color(0xB3FFB02E), shape).padding(12.dp)) {
        if (title != null) Text(title, color = Color(0xFFFFB02E), fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 8.dp))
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
