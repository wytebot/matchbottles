package com.matchbottles.game

/** Trick mechanics that appear as single-player levels rise. */
enum class Challenge(val title: String, val rule: String) {
    FROZEN("🧊 Frozen", "One bottle can't move for your first 3 swaps."),
    MOVE_LIMIT("🎯 Move limit", "Solve it before you run out of swaps."),
    MYSTERY("❓ Mystery", "Two bottles hide what they are."),
    SNEAKY("🌀 Sneaky", "Every 5th swap, two misplaced bottles trade places.")
}

const val FROZEN_SWAPS = 3
const val SNEAKY_EVERY = 5

// MOVE_LIMIT and SNEAKY are never combined: random swaps could make the limit unfair.
private val pairs = listOf(
    setOf(Challenge.FROZEN, Challenge.MOVE_LIMIT),
    setOf(Challenge.FROZEN, Challenge.MYSTERY),
    setOf(Challenge.MOVE_LIMIT, Challenge.MYSTERY),
    setOf(Challenge.FROZEN, Challenge.SNEAKY),
    setOf(Challenge.MYSTERY, Challenge.SNEAKY)
)
private val triples = listOf(
    setOf(Challenge.FROZEN, Challenge.MOVE_LIMIT, Challenge.MYSTERY),
    setOf(Challenge.FROZEN, Challenge.MYSTERY, Challenge.SNEAKY)
)

/** Levels 1-10 are classic. Each new trick then gets its own stretch before they mix. */
fun challengesFor(level: Int): Set<Challenge> = when {
    level <= 10 -> emptySet()
    level <= 30 -> setOf(Challenge.FROZEN)
    level <= 60 -> setOf(Challenge.MOVE_LIMIT)
    level <= 100 -> setOf(Challenge.MYSTERY)
    level <= 150 -> setOf(Challenge.SNEAKY)
    level <= 500 -> pairs[level % pairs.size]
    else -> triples[level % triples.size]
}

/** Enough swaps to solve by testing one slot at a time, even with no slot highlights. */
fun moveLimit(bottles: Int): Int = bottles * bottles + FROZEN_SWAPS

/** How many cartons must be cracked, one after another, to clear a level. */
fun cartonsFor(level: Int): Int = when {
    level <= 20 -> 1
    level <= 50 -> 2
    level <= 100 -> 3
    level <= 175 -> 4
    level <= 250 -> 5
    level <= 350 -> 6
    level <= 500 -> 7
    level <= 650 -> 8
    level <= 800 -> 9
    else -> 10
}
