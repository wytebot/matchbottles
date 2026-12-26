package com.matchbottles.game

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer

@Composable internal fun PauseToggle(label: String, icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(if (on) Orange else Color(0xFF0B2347)).border(2.dp, if (on) Yellow else Color(0xFF2F7F9E), CircleShape).toggleable(value = on, role = Role.Switch, onValueChange = { onClick() }), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = if (on) Ink else Color.White.copy(.6f))
        }
        Text("$label ${if (on) "on" else "off"}", fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable internal fun LevelPopup(label: String, onDismiss: () -> Unit) {
    // Covers the board so nothing can be moved before play begins. Tap to skip.
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(24.dp)
        Text(label, color = Orange, fontWeight = FontWeight.Black, fontSize = 36.sp, letterSpacing = 2.sp, modifier = Modifier.clip(shape).background(Panel).border(3.dp, Orange, shape).padding(horizontal = 40.dp, vertical = 28.dp))
    }
}

/** Moves and time count up together, then each star pops in on its own. */
@Composable internal fun LevelCompleteStats(moves: Int, seconds: Int, stars: Int) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val shownMoves by animateIntAsState(if (started) moves else 0, tween(900, easing = FastOutSlowInEasing), label = "moves")
    val shownSeconds by animateIntAsState(if (started) seconds else 0, tween(900, easing = FastOutSlowInEasing), label = "seconds")
    var earned by remember { mutableIntStateOf(0) }
    LaunchedEffect(stars) {
        delay(950)
        repeat(stars) { index ->
            earned = index + 1
            delay(420)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { index -> CompleteStar(on = index < earned, large = index == 1) }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            GameStat("MOVES", shownMoves.toString())
            GameStat("TIME", "%02d:%02d".format(shownSeconds / 60, shownSeconds % 60))
        }
    }
}

@Composable private fun CompleteStar(on: Boolean, large: Boolean) {
    val scale by animateFloatAsState(if (on) 1f else 0.6f, spring(dampingRatio = 0.4f, stiffness = 380f), label = "star")
    Star(on, if (large) 52.dp else 40.dp, Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
}
