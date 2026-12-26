package com.matchbottles.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Gold = Color(0xFFFFB02E)
private val HomeOrange = Color(0xFFFF8A16)
private val Lime = Color(0xFF6CCB2F)
private val Navy = Color(0xFF0B2347)
private val Glass = Color(0xCC0E3050)
private val Edge = Color(0xFF2F7F9E)
private val Sky = Color(0xFFA9DCFF)

private fun Modifier.setupBackground() = background(
    Brush.verticalGradient(listOf(Color(0xFF07182F), Color(0xFF0B2745), Color(0xFF0C3550), Color(0xFF10605F)))
)

@Composable
internal fun HomeScreen(unlocked: Int, bestMoves: Int, pro: Boolean, difficulty: Difficulty, bottleType: BottleType, multiplayer: Boolean, onDifficulty: (Difficulty) -> Unit, onBottles: (BottleType) -> Unit, onMultiplayer: (Boolean) -> Unit, onStart: () -> Unit, onLevels: () -> Unit, onSettings: () -> Unit, streak: Int, dailyDone: Boolean, onDaily: () -> Unit, onShelf: () -> Unit) {
    Box(Modifier.fillMaxSize().setupBackground()) {
        // One loop drives all the water: swells sway, bubbles rise and fade in and out.
        val water = rememberLoop(11000)
        Canvas(Modifier.fillMaxSize()) {
            val drift = water.value
            val w = size.width
            val h = size.height
            val phase = drift * 2f * PI.toFloat()
            // Soft water swells behind the controls, swaying gently side to side.
            listOf(Triple(0.0f, 0.93f, 0.28f), Triple(1.0f, 0.95f, 0.30f), Triple(0.5f, 1.08f, 0.42f)).forEachIndexed { i, (x, y, r) ->
                drawCircle(Color(0x3348D6B0), w * r, Offset(w * (x + 0.03f * sin(phase + i * 2.1f)), h * y))
            }
            // Small bubbles rise, loop from the bottom again, and fade at both ends of their path.
            listOf(0.04f to 0.55f, 0.96f to 0.37f, 0.93f to 0.62f, 0.07f to 0.73f, 0.97f to 0.80f, 0.03f to 0.30f).forEachIndexed { i, (x, y) ->
                val frac = ((y - drift) % 1f + 1f) % 1f
                val fade = sin(frac * PI.toFloat())
                val sway = 0.012f * sin(phase * 2f + i)
                drawCircle(Color(0x7FD8FF).copy(alpha = 0.45f * fade), (4 + i % 3 * 3).dp.toPx(), Offset(w * (x + sway), h * frac))
            }
        }
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp)) {
          Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Header(unlocked, bestMoves, onSettings)
            Section("PLAYERS", Icons.Default.Person, 60) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Option("Single player", Icons.Default.Person, !multiplayer, HomeOrange) { onMultiplayer(false) }
                    Option("Friends", Icons.Default.Groups, multiplayer, HomeOrange) { onMultiplayer(true) }
                }
                if (multiplayer) Text("Race a friend over Wi-Fi or a hotspot", color = Sky, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Section("DIFFICULTY", Icons.Default.BarChart, 140) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Difficulty.values().forEach { d ->
                        val mark = when (d) { Difficulty.EASY -> Icons.Default.SentimentSatisfied; Difficulty.MEDIUM -> Icons.Default.Bolt; Difficulty.HARD -> Icons.Default.LocalFireDepartment }
                        Option(d.label, mark, d == difficulty, Lime) { onDifficulty(d) }
                    }
                }
                Text(difficulty.hint, color = Sky, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Section("BOTTLES", Icons.Default.LocalDrink, 220) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BottleType.values().forEach { t ->
                        Option(t.label, if (t == BottleType.DRINKS) Icons.Default.Public else Icons.Default.Palette, t == bottleType, HomeOrange) { onBottles(t) }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).height(44.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    remember(bottleType) { pickPalette(bottleType, 5) }.forEach { id ->
                        Box(Modifier.wrapContentSize(unbounded = true).graphicsLayer { scaleX = 0.72f; scaleY = 0.72f }) { Bottle(id, bottleType) }
                    }
                }
            }
          }
            PlayButton(if (multiplayer) "RACE A FRIEND" else "PLAY LEVEL $unlocked", onStart)
            Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NavTile("LEVELS", Icons.Default.Layers, onLevels)
                NavTile(if (streak > 0) "DAILY · $streak" else "DAILY", if (dailyDone) Icons.Default.CheckCircle else Icons.Default.Today, onDaily)
                NavTile("SHELF", Icons.Default.LocalDrink, onShelf)
            }
            Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp).clip(CircleShape).background(Color(0xCC081A33)).clickable(onClick = onSettings).padding(horizontal = 16.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.WorkspacePremium, null, tint = Gold, modifier = Modifier.size(20.dp))
                Text(if (pro) "PRO MEMBER · AD FREE" else "MATCH BOTTLES PRO · $3 / MONTH", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun RowScope.NavTile(label: String, icon: ImageVector, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.weight(1f).height(44.dp).clip(shape).background(Navy).border(2.dp, Color(0xFF35C8F0), shape).clickable(role = Role.Button, onClick = onClick), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Sky, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 5.dp))
    }
}

@Composable
private fun Header(level: Int, bestMoves: Int, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.home_title), "Match Bottles", contentScale = ContentScale.Fit, modifier = Modifier.weight(1f).heightIn(max = 76.dp))
        Box(Modifier.padding(start = 6.dp).size(42.dp).clip(CircleShape).background(Navy).border(2.dp, Edge, CircleShape).clickable(role = Role.Button, onClick = onSettings), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Settings, "Settings and sound", tint = Gold, modifier = Modifier.size(26.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        Stat("CURRENT LEVEL", level.toString(), Icons.Default.Star, Gold, Modifier.weight(1f))
        Stat("BEST MOVES", if (bestMoves == 0) "—" else bestMoves.toString(), Icons.Default.EmojiEvents, Color.White, Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: String, value: String, icon: ImageVector, valueColor: Color, modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).background(Glass).border(1.5.dp, Edge, shape).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(14.dp))
            Text(label, color = Sky, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(start = 4.dp))
        }
        Text(value, color = valueColor, fontWeight = FontWeight.Black, fontSize = 22.sp)
    }
}

@Composable
private fun Section(title: String, icon: ImageVector, delay: Int, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().popIn(delay).padding(bottom = 7.dp).clip(shape).background(Glass).border(1.5.dp, Edge, shape).padding(9.dp)) {
        Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(18.dp))
            Text(title, color = Gold, fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.padding(start = 7.dp))
        }
        content()
    }
}

/** A glossy choice tile: raised and coloured when selected, flat navy otherwise. */
@Composable
private fun RowScope.Option(label: String, icon: ImageVector, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)
    val face by animateColorAsState(if (selected) accent else Navy, label = "option")
    val ink = if (selected && accent == Lime) Navy else Color.White
    Row(
        Modifier.weight(1f).height(44.dp).pressScale(source).clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(face, Color.White, if (selected) 0.25f else 0.03f), face)))
            .border(1.5.dp, if (selected) lerp(accent, Color.White, 0.5f) else Color(0xFF1D4A73), shape)
            .clickable(interactionSource = source, indication = LocalIndication.current, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(18.dp))
        Text(label, color = ink, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun PlayButton(text: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    val height: Dp = 60.dp
    val pulse = rememberLoop(1400)
    val shine = rememberLoop(2600)
    Box(Modifier.fillMaxWidth().height(height + 5.dp).graphicsLayer {
        val scale = 1f + 0.025f * wave(pulse.value)
        scaleX = scale; scaleY = scale
    }.pressScale(source).clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(height).offset(y = 5.dp).background(Color(0xFFB94F08), shape))
        Row(Modifier.fillMaxWidth().height(height).clip(shape).background(Brush.verticalGradient(listOf(Color(0xFFFFCC45), HomeOrange))).drawWithContent {
            drawContent()
            // The streak crosses, then waits out the rest of the loop off screen. At rest it sits off screen too.
            val x = -size.width * 0.3f + shine.value * size.width * 2.2f
            val band = size.width * 0.18f
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x80FFFFFF), Color.Transparent), Offset(x - band, 0f), Offset(x + band, size.height)))
        }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).background(Navy, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayArrow, null, tint = Color.White) }
            Text(text, color = Navy, fontWeight = FontWeight.Black, fontSize = 22.sp, maxLines = 1, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

/** A value that runs from 0 to 1 again and again. It stays at -1 when reduced motion is on. */
@Composable
private fun rememberLoop(millis: Int): State<Float> =
    if (LocalReduceMotion.current) remember { mutableFloatStateOf(-1f) }
    else rememberInfiniteTransition(label = "setup").animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "loop")

/** A smooth swing between -1 and 1 for a loop position. */
private fun wave(t: Float, shift: Float = 0f): Float = if (t < 0f) 0f else sin((t + shift) * 2f * PI.toFloat())
