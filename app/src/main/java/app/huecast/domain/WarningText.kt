package app.huecast.domain

private const val DAY = 86400L

val Severity.label: String get() = if (this == Severity.Unknown) "Advisory" else name

/** "Today", "Thu", or "5 Jan" from a week ahead. */
fun timelineDay(day: Long, now: Long, time: TimeFormat): String = when (val ahead = daysAhead(day, now, time)) {
    0L -> "Today"
    else -> if (ahead < 7) time.weekday(day) else time.date(day)
}

fun daySpoken(day: Long, hazards: List<HazardDay>, now: Long, time: TimeFormat): String {
    val name = time.relativeDay(day, now, short = false) + if (daysAhead(day, now, time) < 7) "" else " ${time.date(day)}"
    return "$name: " + hazardsSpoken(hazards.map { it.hazard to it.severity }).ifEmpty { "no warnings" }
}

fun hazardsSpoken(hazards: List<Pair<Hazard, Severity>>) = hazards.joinToString("; ") { (hazard, level) -> "${hazard.label}, ${level.label}".lowercase() }

/** When the most serious level of [day] holds: "Severe, 09:00 to Fri 06:00". [periods] are the whole warning, not cut at midnight. */
fun dayText(severity: Severity, periods: List<LevelPeriod>, day: Long, now: Long, time: TimeFormat): String {
    val next = day + DAY
    val parts = periods.filter { it.severity == severity && (it.start ?: day) < next && (it.end == null || it.end > day) }.map { p ->
        val before = p.start == null || p.start < day
        when {
            p.end == null -> if (before) "no end time given" else "from ${time.clock(p.start!!)}, no end time given"
            before -> if (p.end < next) "until ${time.clock(p.end)}" else "all day"
            p.end == next -> "from ${time.clock(p.start!!)}"
            else -> "${time.clock(p.start!!)} to ${if (p.end < next) time.clock(p.end) else dated(p.end, now, time)}"
        }
    }
    return "${severity.label}, ${parts.joinToString(" and ")}"
}

private fun daysAhead(day: Long, now: Long, time: TimeFormat) = (day - time.startOfDay(now)) / DAY

/** "Thu 03:00", or "5 Jan 03:00" from a week ahead. */
private fun dated(epoch: Long, now: Long, time: TimeFormat, short: Boolean = true) =
    "${if (daysAhead(epoch, now, time) < 7) time.weekday(epoch, short) else time.date(epoch)} ${time.clock(epoch)}"

/** The time beside a step. It is empty when no end was given. */
fun stepTime(step: WarningStep, now: Long, time: TimeFormat, short: Boolean = true): String = when {
    step.at != null -> dated(step.at, now, time, short)
    step.level != null -> "Now"
    else -> ""
}

fun sameAsText(step: WarningStep, now: Long, time: TimeFormat): String =
    "Same as " + if (step.at == null) "now" else stepTime(step, now, time)

/** What is left of [periods]: those that are over are dropped, and those already in effect lose their start. */
fun remaining(periods: List<LevelPeriod>, now: Long): List<LevelPeriod> =
    periods.filter { it.end == null || it.end > now }.map { if (it.start != null && it.start <= now) it.copy(start = null) else it }

/**
 * The current or next unbroken stretch, such as "Thu 03:00 – Fri 18:00, severe from Thu 09:00",
 * and the start of a more serious one after it.
 */
fun warningSummary(periods: List<LevelPeriod>, now: Long, time: TimeFormat): String {
    fun dated(epoch: Long) = "${time.weekday(epoch)} ${time.clock(epoch)}"
    val left = remaining(periods, now)
    val run = left.take(1 + left.zipWithNext().takeWhile { (a, b) -> a.end != null && a.end == b.start }.size)
    val start = run.first().start
    val end = run.last().end
    val span = when {
        end == null -> if (start == null) "In effect" else "From ${dated(start)}"
        start == null -> "Until ${dated(end)}"
        time.startOfDay(start) == time.startOfDay(end) -> "${dated(start)} – ${time.clock(end)}"
        else -> "${dated(start)} – ${dated(end)}"
    }
    val worst = run.maxBy { it.severity.ordinalRank() }
    val level = worst.severity.label.lowercase()
    val change = when {
        run.size == 1 -> ""
        worst == run.first() -> " until ${dated(worst.end!!)}"
        else -> " from ${dated(worst.start!!)}"
    }
    val later = left.drop(run.size).maxByOrNull { it.severity.ordinalRank() }?.takeIf { it.severity.ordinalRank() > worst.severity.ordinalRank() }
    return "$span, $level$change" + later?.let { "; ${it.severity.label.lowercase()} from ${dated(it.start!!)}" }.orEmpty()
}
