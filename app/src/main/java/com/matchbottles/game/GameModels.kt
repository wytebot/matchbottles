package com.matchbottles.game

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import kotlin.random.Random

internal enum class Page { SPLASH, HOME, LEVELS, SETTINGS, HOWTO, GAME, ROOMS, CREATE, JOIN, LOBBY, RESULTS, SHELF }

internal enum class Difficulty(val label: String, val bottles: Int, val baseSeconds: Int, val hint: String) {
    EASY("Easy", 4, 100, "Right and wrong slots are highlighted"),
    MEDIUM("Medium", 6, 100, "Only right slots are highlighted"),
    HARD("Hard", 8, 90, "No highlights, just the match count")
}

internal const val MAX_LEVEL = 1000

/** Hints each racer gets for a whole race, Pro or not. */
internal const val RACE_HINTS = 3

internal data class LevelSpec(val count: Int, val seconds: Int, val carton: String, val backdrop: Color)

internal fun levelSpec(level: Int, difficulty: Difficulty): LevelSpec {
    // One extra bottle every 10 levels, at most two extra.
    val extra = ((level - 1) / 10).coerceAtMost(2)
    val count = difficulty.bottles + extra
    // After the bottle count tops out, the clock gets 5s tighter every 100 levels.
    val squeeze = ((level - 1) / 100) * 5
    return LevelSpec(count, difficulty.baseSeconds + extra * 15 - squeeze, listOf("CARDBOARD CRATE", "JUICE CARTON", "BOTTLE CASE", "PARTITIONED BOX")[(level - 1) % 4], listOf(Color(0xFFE9E1D4), Color(0xFFDCE9E5), Color(0xFFE8DFED), Color(0xFFE8E8D8))[(level - 1) % 4])
}

internal data class Score(val solved: Boolean, val correct: Int, val moves: Int, val time: Int)

internal fun winner(a: Score, b: Score): String {
    val order = compareBy<Score>({ it.solved }, { it.correct }, { -it.moves }, { -it.time })
    val result = order.compare(a, b)
    return if (result > 0) "Player 1 wins!" else if (result < 0) "Player 2 wins!" else "It's a tie!"
}

internal fun shuffledStart(target: List<Int>, seed: Long): List<Int> =
    target.shuffled(Random(seed)).let { if (it == target) it.reversed() else it }
