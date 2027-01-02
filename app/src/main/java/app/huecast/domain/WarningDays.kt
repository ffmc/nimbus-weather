package app.huecast.domain

import kotlinx.serialization.Serializable

private const val DAY = 86400L

/** A null [start] means it is already in effect; a null [end] means none was given. */
@Serializable
data class LevelPeriod(val severity: Severity, val start: Long?, val end: Long?)

data class HazardDay(val hazard: Hazard, val periods: List<LevelPeriod>) {
    val severity: Severity get() = periods.maxBy { it.severity.ordinalRank() }.severity
}

data class WarningDay(val start: Long, val hazards: List<HazardDay>)

// US feeds can give only the message's expiry, which may come before the warning starts.
internal fun WeatherAlert.period() = LevelPeriod(severity, onset, expires?.takeIf { onset == null || it > onset })

private fun List<WeatherAlert>.byHazard(now: Long) = current(now).groupBy { it.hazardOrName() }

/** Unbroken stretches of one level, in time order. Where levels overlap, the most serious one counts. */
fun hazardPeriods(alerts: List<WeatherAlert>, now: Long): Map<Hazard, List<LevelPeriod>> =
    alerts.byHazard(now).mapValues { (_, group) -> levels(group.map { it.period() }) }

private fun levels(periods: List<LevelPeriod>): List<LevelPeriod> {
    val spans = periods.map { Triple(it.start ?: Long.MIN_VALUE, it.end ?: Long.MAX_VALUE, it.severity) }
    val joined = mutableListOf<LevelPeriod>()
    spans.flatMap { listOf(it.first, it.second) }.distinct().sorted().zipWithNext { from, to ->
        val level = spans.filter { it.first <= from && it.second >= to }.maxByOrNull { it.third.ordinalRank() }?.third ?: return@zipWithNext
        val end = to.takeIf { it != Long.MAX_VALUE }
        val last = joined.lastOrNull()
        if (last?.end == from && last.severity == level) joined[joined.lastIndex] = last.copy(end = end)
        else joined += LevelPeriod(level, from.takeIf { it != Long.MIN_VALUE }, end)
    }
    return joined
}

/** The days from today on that have a warning. Days run from midnight to midnight in the place's time zone. */
fun warningDays(alerts: List<WeatherAlert>, now: Long, time: TimeFormat): List<WarningDay> {
    val today = time.startOfDay(now)
    return alerts.byHazard(now).flatMap { (hazard, group) ->
        val periods = levels(group.map { it.period() })
        periods.flatMap { it.days(today, time) }.distinct().map { day ->
            day to HazardDay(hazard, periods.mapNotNull { it.on(day, today, time) })
        }
    }.groupBy({ it.first }, { it.second }).toSortedMap().map { (day, hazards) ->
        WarningDay(day, hazards.sortedWith(compareByDescending<HazardDay> { it.severity.ordinalRank() }.thenBy { it.periods.first().start ?: Long.MIN_VALUE }))
    }
}

/** The days on the timeline: a week from today, or more when a warning starts later. */
fun timelineDays(alerts: List<WeatherAlert>, now: Long, time: TimeFormat): List<Long> {
    val today = time.startOfDay(now)
    val last = alerts.current(now).maxOfOrNull { time.startOfDay(it.onset ?: now) } ?: today
    return (today until maxOf(today + 7 * DAY, last + DAY) step DAY).toList()
}

/** The unbroken stretches of a hazard from today on, each with its levels. One without an end fills the day it is listed on. */
fun warningBars(periods: List<LevelPeriod>, now: Long, time: TimeFormat): List<List<LevelPeriod>> {
    val today = time.startOfDay(now)
    return periods.filter { it.end == null || it.end > today }.map {
        val start = maxOf(it.start ?: today, today)
        LevelPeriod(it.severity, start, it.end ?: (time.startOfDay(start) + DAY))
    }.fold(emptyList()) { bars, p -> if (bars.lastOrNull()?.last()?.end == p.start) bars.dropLast(1).plusElement(bars.last() + p) else bars.plusElement(listOf(p)) }
}

private fun hiddenPrefix(placeId: String) = "warning|$placeId|"

/** What to remember when the warnings of a place are hidden: each stretch of a level, until it ends. */
fun hiddenWarnings(placeId: String, alerts: List<WeatherAlert>, now: Long): List<String> =
    hazardPeriods(alerts, now).flatMap { (hazard, periods) ->
        remaining(periods, now).map { "${hiddenPrefix(placeId)}${hazard.name}|${it.severity.ordinalRank()}|${it.end ?: (maxOf(it.start ?: now, now) + DAY)}" }
    }

/** False once there is a new hazard, a more serious level, or a stretch that starts after the hidden ones end. */
fun warningsAreHidden(placeId: String, alerts: List<WeatherAlert>, now: Long, remembered: Set<String>): Boolean {
    val hidden = remembered.filter { it.startsWith(hiddenPrefix(placeId)) }.map { it.removePrefix(hiddenPrefix(placeId)).split('|') }
    return hazardPeriods(alerts, now).all { (hazard, periods) ->
        remaining(periods, now).all { p -> hidden.any { (name, rank, end) -> name == hazard.name && rank.toInt() >= p.severity.ordinalRank() && (p.start ?: now) <= end.toLong() } }
    }
}

fun isHiddenWarning(placeId: String, key: String) = key.startsWith(hiddenPrefix(placeId))

private fun LevelPeriod.days(today: Long, time: TimeFormat): List<Long> {
    val first = maxOf(today, time.startOfDay(start ?: today))
    return if (end == null) listOf(first) else (first until end step DAY).toList()
}

private fun LevelPeriod.on(day: Long, today: Long, time: TimeFormat): LevelPeriod? = when {
    day !in days(today, time) -> null
    end == null -> this
    else -> copy(start = if (start == null && day == today) null else maxOf(start ?: day, day), end = minOf(end, day + DAY))
}
