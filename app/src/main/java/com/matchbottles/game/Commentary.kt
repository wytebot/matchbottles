package com.matchbottles.game

import kotlin.random.Random

internal val chapterNames = listOf("Sunset Pier", "Retro Diner", "Night Market", "Ice Vault")

/**
 * Spoken lines. Each moment has several wordings. The choice is seeded by level and carton,
 * so the same level sounds the same on replay but different levels get different wording.
 * {n} is replaced with the level number.
 */
internal object Commentary {
    private val starts = listOf(
        "Ready? Go!",
        "Level {n}. Find the hidden order. Go!",
        "Eyes on the bottles. Begin.",
        "Lineup time. Let's crack it.",
        "Level {n}, your move.",
        "Here's a fresh carton. Match the order.",
        "Study the row, then start swapping.",
        "New challenge on deck. Good luck."
    )
    private val cartonDones = listOf(
        "Great job, you cracked it! On to the next one.",
        "That carton's open. The next one is waiting.",
        "Nice work. Keep that momentum going.",
        "One carton down. Onto the next.",
        "Clean solve. Let's see the next carton.",
        "Carton cracked. Stay sharp."
    )
    private val levelDones = listOf(
        "Yes! You got every one. Brilliant!",
        "Level {n} cleared. Smooth work.",
        "Perfect order. Level {n} is complete.",
        "That's the one. Level {n} is yours.",
        "Level {n} done. Nicely played.",
        "Every bottle in place. Well done."
    )
    private val timeUps = listOf(
        "Oh no, time's up!",
        "The clock beat you this round.",
        "Out of time. Shake it off and try again.",
        "Time's up. Want another go?",
        "The timer wins this one. Try again."
    )
    private val outOfMoves = listOf(
        "Oh, you're out of moves.",
        "No swaps left. Reset and plan your next move.",
        "That's every swap. Try again, a little smarter.",
        "Out of moves. Reset and take a different route."
    )
    private val sneaky = listOf(
        "Careful, two bottles just swapped places.",
        "Sneaky! The carton shuffled two bottles.",
        "Something moved. Two bottles traded spots.",
        "Watch that. Two bottles just switched."
    )

    fun chapter(level: Int): String? =
        if ((level - 1) % 10 == 0) "Chapter ${(level - 1) / 10 + 1}: ${chapterNames[((level - 1) / 10) % chapterNames.size]}."
        else null

    fun start(level: Int): String = line(starts, level, 0)
    fun cartonDone(level: Int, carton: Int): String = line(cartonDones, level, 10 + carton)
    fun levelDone(level: Int): String = line(levelDones, level, 20)
    fun timeUp(level: Int): String = line(timeUps, level, 30)
    fun outOfMoves(level: Int): String = line(outOfMoves, level, 40)
    fun sneaky(level: Int, moves: Int): String = line(sneaky, level, 50 + moves)

    private fun line(pool: List<String>, level: Int, salt: Int): String {
        val index = Random(level * 1009 + salt * 7919).nextInt(pool.size)
        return pool[index].replace("{n}", level.toString())
    }
}
