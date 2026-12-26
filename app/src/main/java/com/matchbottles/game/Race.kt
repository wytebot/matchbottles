package com.matchbottles.game

import org.json.JSONObject

/** One player's standing in a race. [level] is the level they have reached or are on. */
data class RaceEntry(val name: String, val level: Int, val ms: Long, val finished: Boolean) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("level", level).put("ms", ms).put("finished", finished)
}

fun JSONObject.toRaceEntry(): RaceEntry =
    RaceEntry(optString("name"), optInt("level"), optLong("ms"), optBoolean("finished"))

/** Finished players in arrival order first, then everyone still playing, furthest level first. */
fun orderBoard(entries: Map<String, RaceEntry>, finishOrder: List<String>): List<RaceEntry> {
    val done = finishOrder.mapNotNull { entries[it] }
    val playing = entries.values.filter { !it.finished }.sortedWith(compareBy<RaceEntry>({ -it.level }, { it.name }))
    return done + playing
}

/** Minutes, seconds and milliseconds, for example 02:14.387. */
fun formatRaceTime(ms: Long): String =
    "%02d:%02d.%03d".format(ms / 60_000, (ms / 1_000) % 60, ms % 1_000)
