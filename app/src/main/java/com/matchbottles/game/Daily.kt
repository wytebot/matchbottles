package com.matchbottles.game

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/** Today's date on this phone, as a day number that goes up by one at local midnight. */
internal fun epochDay(now: Calendar = Calendar.getInstance()): Int {
    val date = GregorianCalendar(TimeZone.getTimeZone("UTC"))
    date.clear()
    date.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
    return (date.timeInMillis / 86_400_000L).toInt()
}

/** The streak once today's puzzle is solved. [last] is the day of the previous solve. */
internal fun streakAfterSolve(last: Int, streak: Int, today: Int): Int = when (last) {
    today -> streak
    today - 1 -> streak + 1
    else -> 1
}

/** The streak to show: it lapses once a whole day has been missed. */
internal fun liveStreak(last: Int, streak: Int, today: Int): Int = if (last >= today - 1) streak else 0
