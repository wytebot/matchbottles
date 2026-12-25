package com.matchbottles.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val COLUMNS = 4

/** Bottles slide between slots. Drag one onto another to swap, or tap two. */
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
    bottle: @Composable (Int) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 8.dp
        val width = (maxWidth - gap * (COLUMNS - 1)) / COLUMNS
        val height = 76.dp
        val rows = (arrangement.size + COLUMNS - 1) / COLUMNS
        val density = LocalDensity.current
        val stepX = with(density) { (width + gap).toPx() }
        val stepY = with(density) { (height + gap).toPx() }
        Box(Modifier.fillMaxWidth().height((height + gap) * rows)) {
            // A stable order keeps each bottle's animation state while it changes slots.
            arrangement.sorted().forEach { id ->
                key(id) {
                    val slot = arrangement.indexOf(id)
                    val frozen = slot == frozenSlot
                    val home = Offset((slot % COLUMNS) * stepX, (slot / COLUMNS) * stepY)
                    val position = remember(stepX) { Animatable(home, Offset.VectorConverter) }
                    var dragging by remember { mutableStateOf(false) }
                    val scope = rememberCoroutineScope()
                    val haptic = LocalHapticFeedback.current
                    val currentSlot by rememberUpdatedState(slot)
                    val currentSize by rememberUpdatedState(arrangement.size)
                    val swap by rememberUpdatedState(onSwap)
                    LaunchedEffect(home, dragging) {
                        if (!dragging) position.animateTo(home, spring(dampingRatio = 0.7f, stiffness = 380f))
                    }
                    val lift by animateFloatAsState(if (dragging) 1.15f else if (selected == slot) 1.07f else 1f, label = "lift")
                    val border by animateColorAsState(borderFor(slot), label = "border")
                    Box(
                        Modifier
                            .offset { IntOffset(position.value.x.roundToInt(), position.value.y.roundToInt()) }
                            .zIndex(if (dragging) 1f else 0f)
                            .size(width, height)
                            .popIn(slot * 35)
                            .graphicsLayer { scaleX = lift; scaleY = lift; shadowElevation = if (dragging) 24f else 0f }
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (frozen) Color(0xFF3B7C99) else Color(0xFF263D4A))
                            .border(2.dp, border, RoundedCornerShape(13.dp))
                            .pointerInput(enabled, frozen, stepX) {
                                if (enabled && !frozen) detectDragGestures(
                                    onDragStart = {
                                        dragging = true
                                        if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        scope.launch { position.snapTo(position.value + amount) }
                                    },
                                    onDragEnd = {
                                        val column = floor((position.value.x + stepX / 2) / stepX).toInt()
                                        val row = floor((position.value.y + stepY / 2) / stepY).toInt()
                                        val destination = row * COLUMNS + column
                                        dragging = false
                                        if (column in 0 until COLUMNS && destination in 0 until currentSize && destination != currentSlot) swap(currentSlot, destination)
                                    },
                                    onDragCancel = { dragging = false }
                                )
                            }
                            .clickable(enabled = enabled && !frozen) { onPick(slot) },
                        contentAlignment = Alignment.Center
                    ) {
                        bottle(id)
                        if (frozen) Text("🧊", modifier = Modifier.align(Alignment.TopEnd).padding(3.dp))
                    }
                }
            }
        }
    }
}
