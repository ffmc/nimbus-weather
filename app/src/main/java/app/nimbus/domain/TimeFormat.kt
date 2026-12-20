package app.nimbus.domain

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Formats epoch seconds in the forecast location's own time zone. */
class TimeFormat(utcOffsetSeconds: Int, private val is24h: Boolean, private val locale: Locale = Locale.getDefault()) {
    private val zone = ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
    private val clock = DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", locale)
    private val hour = DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h a", locale)

    private fun at(epoch: Long) = Instant.ofEpochSecond(epoch).atOffset(zone)

    /** "14:05" or "2:05 PM". */
    fun clock(epoch: Long): String = clock.format(at(epoch))

    /** "14:00" or "2 PM". */
    fun hour(epoch: Long): String = hour.format(at(epoch))

    fun weekday(epoch: Long, short: Boolean = true): String =
        at(epoch).dayOfWeek.getDisplayName(if (short) TextStyle.SHORT else TextStyle.FULL, locale)

    fun dayOfMonth(epoch: Long): Int = at(epoch).dayOfMonth

    fun dayOfYear(epoch: Long): Int = at(epoch).dayOfYear

    fun hourOfDay(epoch: Long): Int = at(epoch).hour

    /** "Today", "Tomorrow" or the weekday name, relative to [now]. */
    fun relativeDay(epoch: Long, now: Long, short: Boolean = true): String {
        val d = at(epoch).toLocalDate()
        val today = at(now).toLocalDate()
        return when (d) {
            today -> "Today"
            today.plusDays(1) -> if (short) weekday(epoch, true) else "Tomorrow"
            else -> weekday(epoch, short)
        }
    }
}
