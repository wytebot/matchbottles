package com.matchbottles.game

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow

@Composable internal fun GameScreen(title: String, spec: LevelSpec, type: BottleType, difficulty: Difficulty, multiplayer: Boolean, arrangement: List<Int>, target: List<Int>, selected: Int, started: Boolean, finished: Boolean, timedOut: Boolean, time: Int, timeLeft: Float, moves: Int, correct: Int, feedback: String, onBack: () -> Unit, onPick: (Int) -> Unit, onSwap: (Int, Int) -> Unit, haptics: Boolean, challenges: Set<Challenge>, frozenSlot: Int, hidden: Set<Int>, limit: Int, palette: List<Int>, carton: Int, cartons: Int, advancing: Boolean, cracked: List<List<Int>>, slide: () -> Float, sneaky: Pair<Int, Int>?, sneakyTick: Int, rival: String?, racers: List<Pair<String, Int>>, raceTarget: Int, combo: Int, sparks: Pair<Int, Int>?, sparkTick: Int, hintLabel: String, onHint: () -> Unit, hintAvailable: Boolean, waitingForResults: Boolean, canUndo: Boolean, onUndo: () -> Unit, onReset: () -> Unit, onPause: () -> Unit, onNext: () -> Unit, onHome: () -> Unit, daily: Boolean, streak: Int, pins: Set<Int>, onPin: (Int) -> Unit, tutorialStep: Int, onTutorialClose: () -> Unit) {
    // Which cracked carton is being looked at; -1 is the one in play.
    var viewing by remember(carton, cracked.size) { mutableIntStateOf(-1) }
    val shown = if (viewing in cracked.indices) viewing else carton
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
    ScreenFrame(title, onBack, scene = title.removePrefix("LEVEL ").toIntOrNull() ?: 1) {
      // Nothing scrolls: the carton takes whatever height the HUD, badges and buttons leave.
      BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val slidePx = with(density) { maxWidth.toPx() }
        Column(Modifier.fillMaxSize().offset { IntOffset((slide() * slidePx).roundToInt(), 0) }) {
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            GameStat("TIME", "%02d:%02d".format(time / 60, time % 60))
            GameStat("MATCHED", "$correct/${spec.count}")
            if (limit > 0) GameStat("LEFT", (limit - moves).toString()) else GameStat("MOVES", moves.toString())
            IconButton(onClick = onPause, enabled = started, modifier = Modifier.size(46.dp).clip(CircleShape).background(Orange)) { Icon(Icons.Default.Pause, "Pause", tint = Ink, modifier = Modifier.size(28.dp)) }
          }
          if (timeLeft >= 0f) { Spacer(Modifier.height(8.dp)); TimeBar(timeLeft) }
          if (racers.isNotEmpty()) { Spacer(Modifier.height(8.dp)); RaceStrip(racers, raceTarget) }
          if (cartons > 1) { Spacer(Modifier.height(8.dp)); CartonProgress(if (finished) cartons else carton, cartons) }
          if (challenges.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            challenges.forEach {
                val label = when (it) {
                    Challenge.SNEAKY -> "Swap in ${SNEAKY_EVERY - moves % SNEAKY_EVERY}"
                    Challenge.MIRROR -> "Mirror in ${MIRROR_EVERY - moves % MIRROR_EVERY}"
                    Challenge.FROZEN -> if (moves < FROZEN_SWAPS) "${FROZEN_SWAPS - moves}" else "Thawed"
                    Challenge.MOVE_LIMIT -> "${limit - moves}"
                    else -> it.title
                }
                TrickPill(it, label, "${it.title}: ${it.rule}")
            }
          }
          if (cartons > 1) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewing = shown - 1 }, enabled = shown > 0 && !advancing) { Icon(Icons.Default.ArrowBack, "Previous carton", tint = if (shown > 0 && !advancing) Orange else Color.Gray) }
            Text("CARTON ${shown + 1} OF $cartons", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
            IconButton(onClick = { viewing = if (shown + 1 < carton) shown + 1 else -1 }, enabled = shown < carton) { Icon(Icons.Default.ArrowForward, "Next carton", tint = if (shown < carton) Orange else Color.Gray) }
          }
          // Fixed-height slot: the board never resizes during play, so bottles never jump mid-swap.
          Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
            if (title == "LEVEL 1" && moves == 0 && !finished) Note("Tap two bottles to swap them")
          }
          Box(Modifier.weight(1f).fillMaxWidth()) {
          AnimatedContent(targetState = shown, label = "carton", modifier = Modifier.fillMaxSize(), transitionSpec = { val direction = if (targetState > initialState) 1 else -1; slideInHorizontally(tween(260)) { direction * it } togetherWith slideOutHorizontally(tween(260)) { -direction * it } }) { index ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
              if (index < carton && index in cracked.indices) {
                BottleGrid(cracked[index], -1, false, false, borderFor = { Color.Transparent }, onPick = {}, onSwap = { _, _ -> }) { Bottle(it, type) }
              } else {
                key(carton) {
                  Box(Modifier.shake(timedOut)) {
                    BottleGrid(arrangement, selected, started && !advancing, haptics,
                        borderFor = { index ->
                            val right = arrangement.getOrNull(index) == target.getOrNull(index)
                            when {
                                selected == index -> PadPicked
                                started && right && difficulty != Difficulty.HARD -> PadRight
                                started && !right && difficulty == Difficulty.EASY -> PadWrong
                                else -> Color.Transparent
                            }
                        },
                        onPick = onPick, onSwap = onSwap, frozenSlot = if (started) frozenSlot else -1,
                        rattle = started && correct >= arrangement.size - 2, open = finished, swaps = moves,
                        swirl = sneaky, swirlTick = sneakyTick, sparks = sparks, sparkTick = sparkTick,
                        pins = pins, onPin = if (difficulty == Difficulty.EASY) null else onPin) {
                            if (it in hidden && !finished) MysteryMark() else Bottle(palette[it], type)
                        }
                  }
                }
              }
            }
          }
          MatchCallout(sparkTick, combo, Modifier.align(Alignment.TopCenter))
          if (tutorialStep > 0) TutorialTip(tutorialStep, difficulty, spec.count, onTutorialClose, Modifier.align(Alignment.TopCenter))
          }
          if (rival != null) Text(rival, color = Color(0xFFA9DCFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
          Text(if (finished) "CARTON OPENED" else feedback, color = if (finished) Green else Color.LightGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
          if (!finished && !daily) HintButton(hintLabel, onHint, hintAvailable && started && !advancing && shown == carton)
          if (!multiplayer) {
            if (finished && daily) {
                Text("Daily solved! Streak: $streak", color = Yellow, fontWeight = FontWeight.Black, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                GameButton("BACK TO HOME", onHome, Modifier.fillMaxWidth(), color = Green)
            } else if (finished) {
                if (waitingForResults) Text("WAITING FOR RESULTS", color = Yellow, fontWeight = FontWeight.Black, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel2).padding(vertical = 14.dp))
                else GameButton("NEXT LEVEL  →", onNext, Modifier.fillMaxWidth(), color = Green)
                TextButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) { Text("BACK TO HOME", color = Color.White) }
            } else {
              Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GameButton(if (timedOut) "TRY AGAIN" else "RESET", onReset, Modifier.weight(1f), color = Cream, enabled = (started && shown == carton) || timedOut)
                GameButton("UNDO SWAP", onUndo, Modifier.weight(1.3f), enabled = canUndo && started && !advancing && shown == carton)
              }
            }
          }
        }
      }
    }
    if (finished) Confetti(Modifier.fillMaxSize())
    }
}

/** Explains the pads after the first swap and the counter after the second. */
@Composable private fun TutorialTip(step: Int, difficulty: Difficulty, count: Int, onClose: () -> Unit, modifier: Modifier) {
    val text = if (step == 2) "MATCHED counts the bottles in their right slots. Get it to $count/$count to open the crate." else when (difficulty) {
        Difficulty.EASY -> "Green pad with a tick: right slot. Red pad with a cross: wrong slot."
        Difficulty.MEDIUM -> "A green pad with a tick means that bottle is in the right slot."
        Difficulty.HARD -> "Hard mode has no right or wrong pads. Watch the MATCHED counter."
    }
    Column(modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xF20B2347)).border(2.dp, Yellow, RoundedCornerShape(16.dp)).padding(start = 14.dp, end = 14.dp, top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center)
        TextButton(onClick = onClose) { Text("GOT IT", color = Orange, fontWeight = FontWeight.Black) }
    }
}

/** "MATCH!" or "COMBO x2!" floating up over the crate. */
@Composable private fun MatchCallout(tick: Int, combo: Int, modifier: Modifier) {
    val progress = remember { Animatable(1f) }
    val still = LocalReduceMotion.current
    LaunchedEffect(tick) { if (tick > 0) { progress.snapTo(0f); progress.animateTo(1f, tween(900, easing = LinearEasing)) } else progress.snapTo(1f) }
    // A miss right after a match takes the callout away at once.
    if (tick > 0 && combo > 0) Text(if (combo > 1) "COMBO x$combo!" else "MATCH!", color = Yellow, fontWeight = FontWeight.Black, fontSize = if (combo > 1) 30.sp else 26.sp,
        style = LocalTextStyle.current.copy(shadow = Shadow(Color(0xFF0B2347), Offset(0f, 4f), 6f)),
        modifier = modifier.graphicsLayer {
            val t = progress.value
            alpha = if (t >= 1f) 0f else if (t > 0.6f) (1f - t) / 0.4f else 1f
            translationY = if (still) 0f else -48.dp.toPx() * t
        })
}

/** Every racer's name and how far along they are, three to a row. */
@Composable private fun RaceStrip(racers: List<Pair<String, Int>>, target: Int) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        racers.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (name, reached) ->
                    Column(Modifier.weight(1f)) {
                        Text("$name · $reached", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(.15f))) {
                            Box(Modifier.fillMaxWidth((reached.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)).fillMaxHeight().background(Green))
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable internal fun GameStat(label: String, value: String) { Column(Modifier.widthIn(min = 82.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(.07f)).border(1.dp, Color.White.copy(.12f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(label, color = Color.LightGray, fontSize = 8.sp, fontWeight = FontWeight.Bold); Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black) } }
