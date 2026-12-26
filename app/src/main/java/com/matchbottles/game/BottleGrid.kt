package com.matchbottles.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Remembers which bottle the player is moving, so only that one is carried through the air. */
private class SwapMemory(var arrangement: List<Int>) {
    var held = -1
    var lifter = -1
}

/** Bottles stand in one row on a carton. Drag one onto another to swap, or tap two. */
@Composable
fun BottleGrid(
    arrangement: List<Int>,
    selected: Int,
    enabled: Boolean,
    haptics: Boolean,
    borderFor: (Int) -> Color,
    onPick: (Int) -> Unit,
    onSwap: (Int, Int) -> Unit,
    frozenSlot: Int = -1,
    rattle: Boolean = false,
    open: Boolean = false,
    swaps: Int = 0,
    swirl: Pair<Int, Int>? = null,
    swirlTick: Int = 0,
    modifier: Modifier = Modifier.fillMaxWidth(),
    bottle: @Composable (Int) -> Unit
) {
    BoxWithConstraints(modifier) {
        val count = arrangement.size
        // Everything below is drawn at this scale, so the carton shrinks to fit the space it is given.
        val unit = (maxHeight / 256.dp).coerceIn(0.5f, 1f)
        // One carton, as long as the row of bottles. Once it fills the screen, the bottles get narrower.
        val edge = 12.dp
        val width = minOf((maxWidth - edge * 2) / maxOf(count, 1), 64.dp)
        val length = width * count + edge * 2
        val start = (maxWidth - length) / 2 + edge
        val height = 104.dp * unit
        val cartonHeight = 116.dp * unit
        val density = LocalDensity.current
        // Empty space above the row so a lifted bottle is never cut off.
        val headroom = 36.dp * unit
        val raisePx = with(density) { (34.dp * unit).toPx() }
        val spots = with(density) { List(count) { Offset((start + width * it).toPx(), headroom.toPx()) } }
        val reach = with(density) { width.toPx() }
        val latestSpots by rememberUpdatedState(spots)
        var hover by remember { mutableIntStateOf(-1) }
        // Only one bottle can be dragged at a time, even with two fingers on the screen.
        var dragId by remember { mutableIntStateOf(-1) }
        val memory = remember { SwapMemory(arrangement) }
        if (memory.arrangement != arrangement) {
            val moved = arrangement.filter { it in memory.arrangement && memory.arrangement.indexOf(it) != arrangement.indexOf(it) }
            // The player's bottle goes over. When a trick moves bottles by itself, the first one heading right does.
            memory.lifter = if (memory.held in moved) memory.held else moved.firstOrNull { arrangement.indexOf(it) > memory.arrangement.indexOf(it) } ?: -1
            memory.held = -1
            memory.arrangement = arrangement
        }
        if (selected in arrangement.indices) memory.held = arrangement[selected]
        val flap by animateFloatAsState(if (open) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 120f), label = "flap")
        val wobble = remember { Animatable(0f) }
        LaunchedEffect(rattle) {
            wobble.snapTo(0f)
            // Three quick knocks, then a pause, for as long as the player is close.
            while (rattle) {
                repeat(3) {
                    wobble.animateTo(1.8f, tween(55))
                    wobble.animateTo(-1.8f, tween(55))
                }
                wobble.animateTo(0f, tween(55))
                kotlinx.coroutines.delay(1400)
            }
        }
        Box(Modifier.fillMaxWidth().height(headroom + height + cartonHeight)) {
            // The lid flaps swing open and light spills out when the puzzle is solved.
            if (flap > 0.01f) {
                Box(Modifier.offset(x = start - edge, y = headroom + height - 60.dp * unit).size(length, 70.dp * unit).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFFFE27A))), alpha = flap.coerceIn(0f, 1f)))
                listOf(false, true).forEach { right ->
                    Box(Modifier.offset(x = if (right) start - edge + length / 2 else start - edge, y = headroom + height - 14.dp * unit).size(length / 2, 14.dp * unit)
                        .graphicsLayer { transformOrigin = TransformOrigin(if (right) 1f else 0f, 1f); rotationZ = (if (right) 118f else -118f) * flap }
                        .background(Color(0xFFC9813D)).border(1.dp, Color(0xFF7A4A20)))
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).size(length, cartonHeight + 3.dp * unit).graphicsLayer { rotationZ = wobble.value }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.game_carton), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                Box(Modifier.size(62.dp * unit).background(Color(0xFF0B2347), CircleShape).border(4.dp, Color(0xFFFFB02E), CircleShape), contentAlignment = Alignment.Center) {
                    Text(if (open) "✓" else "?", color = Color(0xFFFFB02E), fontSize = 32.sp, fontWeight = FontWeight.Black)
                }
            }
            // Slot lights on the front lip of the carton.
            spots.forEachIndexed { slot, spot ->
                val light by animateColorAsState(borderFor(slot), label = "light")
                if (light != Color.Transparent) Box(Modifier.offset { IntOffset(spot.x.roundToInt(), spot.y.roundToInt()) }.offset(y = height + 6.dp * unit).width(width).padding(horizontal = 6.dp).height(7.dp).background(light, CircleShape))
            }
            // Pulsing ring on the slot under a dragged bottle.
            if (hover in spots.indices) {
                val pulse by rememberInfiniteTransition(label = "target").animateFloat(0.35f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "pulse")
                Box(Modifier.offset { IntOffset(spots[hover].x.roundToInt(), spots[hover].y.roundToInt()) }.size(width, height).border(3.dp, Color(0xFFFFE27A).copy(alpha = pulse), RoundedCornerShape(13.dp)))
            }
            // A stable order keeps each bottle's animation state while it changes slots.
            arrangement.sorted().forEach { id ->
                key(id) {
                    val slot = arrangement.indexOf(id)
                    val frozen = slot == frozenSlot
                    val home = spots[slot]
                    val position = remember { Animatable(home, Offset.VectorConverter) }
                    var dragging by remember { mutableStateOf(false) }
                    val scope = rememberCoroutineScope()
                    val haptic = LocalHapticFeedback.current
                    val currentSlot by rememberUpdatedState(slot)
                    val swap by rememberUpdatedState(onSwap)
                    val pickNow by rememberUpdatedState(onPick)
                    // 0 is standing on the carton, 1 is lifted.
                    val raise = remember { Animatable(0f) }
                    val picked = selected == slot && dragId == -1
                    // A drag that is cut off (time up, ice, carton change) never reports an end, so put the bottle back here.
                    LaunchedEffect(enabled, frozen) { if (dragging) { dragging = false; dragId = -1; hover = -1 } }
                    var landed by remember { mutableIntStateOf(0) }
                    val squash = remember { Animatable(0f) }
                    var tilt by remember { mutableFloatStateOf(0f) }
                    val lean by animateFloatAsState(if (dragging) tilt else 0f, spring(dampingRatio = 0.4f), label = "lean")
                    var wasFrozen by remember { mutableStateOf(frozen) }
                    var thawed by remember { mutableIntStateOf(0) }
                    LaunchedEffect(frozen) { if (wasFrozen && !frozen) thawed++; wasFrozen = frozen }
                    // Squash on touchdown, then spring back.
                    LaunchedEffect(landed) {
                        if (landed > 0) {
                            squash.animateTo(1f, tween(70))
                            squash.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 500f))
                        }
                    }
                    // A victory hop that travels along the row.
                    LaunchedEffect(open) {
                        if (open) {
                            kotlinx.coroutines.delay(150L + slot * 90L)
                            raise.animateTo(1f, tween(180))
                            raise.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 400f))
                        }
                    }
                    var passing by remember { mutableStateOf(false) }
                    LaunchedEffect(home, picked, dragging) {
                        passing = false
                        if (dragging) return@LaunchedEffect
                        if (abs(position.value.x - home.x) > reach / 2) {
                            // Only one bottle is carried over. The other slides along the carton.
                            val carried = memory.lifter == id
                            passing = carried
                            raise.animateTo(if (carried) 1f else 0f, tween(130))
                            if (!carried) kotlinx.coroutines.delay(130)
                            position.animateTo(home, tween(300, easing = FastOutSlowInEasing))
                            raise.animateTo(0f, tween(120))
                            passing = false
                            landed++
                        } else {
                            position.animateTo(home, spring(dampingRatio = 0.7f, stiffness = 380f))
                            raise.animateTo(if (picked) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 500f))
                        }
                    }
                    val lift by animateFloatAsState(if (dragging) 1.15f else if (picked) 1.07f else 1f, label = "lift")
                    Box(
                        Modifier
                            .offset { IntOffset(position.value.x.roundToInt(), (position.value.y - raise.value * raisePx).roundToInt()) }
                            .zIndex(if (dragging) 3f else if (passing) 2f else if (picked) 1f else 0f)
                            .size(width, height)
                            .popIn(slot * 35)
                            .graphicsLayer { rotationZ = lean; scaleX = lift * (1f + 0.12f * squash.value); scaleY = lift * (1f - 0.12f * squash.value); shadowElevation = if (dragging) 24f else 0f }
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (frozen) Color(0x993B7C99) else Color.Transparent)
                            .pointerInput(enabled, frozen, reach) {
                                // A finger that wobbles past the touch slop starts a drag and cancels the tap.
                                // Movement below this distance is still a tap.
                                var travel = 0f
                                val tapDistance = 16.dp.toPx()
                                if (enabled && !frozen) detectDragGestures(
                                    onDragStart = start@{
                                        travel = 0f
                                        if (dragId != -1) return@start
                                        dragId = id
                                        dragging = true
                                        // Keep a lifted bottle under the finger instead of letting it drop.
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            position.snapTo(position.value - Offset(0f, raise.value * raisePx))
                                            raise.snapTo(0f)
                                        }
                                        if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = drag@{ change, amount ->
                                        change.consume()
                                        if (!dragging) return@drag
                                        travel += amount.getDistance()
                                        tilt = (amount.x * 1.2f).coerceIn(-18f, 18f)
                                        hover = latestSpots.indices.minByOrNull { (latestSpots[it] - position.value).getDistance() } ?: -1
                                        // Applied at once, so a late update cannot cancel the return animation. The bottle stays over the carton.
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            val next = position.value + amount
                                            val row = latestSpots.first().y
                                            position.snapTo(Offset(next.x.coerceIn(latestSpots.first().x, latestSpots.last().x), next.y.coerceIn(row - raisePx, row)))
                                        }
                                    },
                                    onDragEnd = end@{
                                        if (!dragging) return@end
                                        dragId = -1
                                        val here = position.value
                                        val destination = latestSpots.indices.minByOrNull { (latestSpots[it] - here).getDistance() } ?: currentSlot
                                        dragging = false
                                        hover = -1
                                        landed++
                                        if (travel < tapDistance) {
                                            // It was a tap all along: the bottle springs back and gets selected.
                                            pickNow(currentSlot)
                                        } else if (destination != currentSlot && abs(latestSpots[destination].x - here.x) < reach) {
                                            memory.held = id
                                            swap(currentSlot, destination)
                                        }
                                    },
                                    onDragCancel = { if (dragging) { dragging = false; dragId = -1; hover = -1 } }
                                )
                            }
                            .clickable(enabled = enabled && !frozen) { if (dragId == -1) onPick(slot) },
                        contentAlignment = Alignment.Center
                    ) {
                        // A can is about 34dp wide at its normal size.
                        val grow = (width / 34.dp).coerceAtMost(1.65f) * unit
                        Box(Modifier.wrapContentSize(unbounded = true).graphicsLayer { scaleX = grow; scaleY = grow }) { bottle(id) }
                        if (frozen) IceBlock(swaps, Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 6.dp))
                        Burst(landed, Color(0xFFFFE27A), Modifier.fillMaxSize())
                        Burst(thawed, Color(0xFFBDF1FF), Modifier.fillMaxSize())
                    }
                }
            }
            // The sneaky swap's arc, between the two bottles that traded places.
            val pair = swirl
            if (pair != null && pair.first in spots.indices && pair.second in spots.indices) {
                val half = with(density) { Offset((width / 2).toPx(), (height / 2).toPx()) }
                SneakyArc(spots[pair.first] + half, spots[pair.second] + half, swirlTick, Modifier.fillMaxSize())
            }
        }
    }
}
