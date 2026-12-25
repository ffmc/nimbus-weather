package app.nimbus.domain

enum class Signal(val label: String) {
    Warning("Severe weather warnings"), Gusts("Strong gusts"), Rain("Rain and snow"), Heat("High temperature"), Drop("Temperature drop"), Calm("");

    companion object {
        /** The ones that can be switched off. */
        val alerts = entries - Calm
    }
}

/** The chart on a large Nimbus Glance widget. */
enum class GlanceChart(val label: String) { Auto("Automatic"), Rain("Rain and wind"), Temperature("Temperature") }

/** [lead] and [rest] read as one line; [short] replaces [lead] where space is tight. */
data class OutlookLine(val signal: Signal, val lead: String, val rest: String = "", val short: String = lead)

/** Rain and gusts between [start] and [end]. */
data class OutlookHour(val start: Long, val end: Long, val rain: Double, val chance: Int, val gust: Double, val condition: Condition)

/** A severe warning in force that is not in the headline. */
data class WarningMark(val until: String?)

/** What is worth knowing about the next 12 hours, most important first. */
class Outlook(
    val lines: List<OutlookLine>,
    val warning: WarningMark?,
    val hours: List<OutlookHour>,
    /** Null when the forecast model gives no chance of rain. */
    val rainChance: Int?,
    val rainAmount: Double,
    /** When a temperature drop ends, and how low it goes, even if it is not in [lines]. */
    val drop: Pair<Long, Double>?,
    /** Temperatures from now on, by time. */
    val temps: List<Pair<Long, Double>>,
    /** Rain or strong gusts are coming, whether or not their alerts are shown. */
    val rough: Boolean,
    /** The next moment the text would change without new data. */
    val changesAt: Long?,
) {
    val signal: Signal get() = lines.first().signal

    companion object {
        const val GUST = 50.0
        const val STRONG_GUST = 70.0
        const val HEAT = 32.0
        const val DROP = 6.0
        const val CHANCE = 50
        private const val HOUR = 3600L

        /** MeteoAlarm names a warning by its level colour, which clashes with the red background. */
        private val levelColour = Regex("^(orange|red)\\b", RegexOption.IGNORE_CASE)
        private const val WINDOW = 12 * HOUR

        private class Span(val start: Long, val end: Long, val hit: Boolean)

        fun of(bundle: WeatherBundle, now: Long, units: UnitFormatter, time: TimeFormat, hidden: Set<Signal> = emptySet()): Outlook {
            fun at(t: Long) = if ((t + bundle.utcOffsetSeconds) % HOUR == 0L) time.hour(t) else time.clock(t)
            fun dated(t: Long) = if (t - now > WINDOW) "${time.weekday(t)} ${at(t)}" else at(t)

            // Open-Meteo's hourly rain, gusts and rain codes describe the hour before the timestamp.
            val hours = bundle.hourly.filter { it.time > now && it.time <= now + WINDOW + HOUR }.take(12).map {
                OutlookHour(it.time - HOUR, it.time, it.precipitation, it.precipProbability, it.windGust, it.condition)
            }
            val hasChance = bundle.hourly.any { it.precipProbability > 0 } || bundle.hourly.none { it.precipitation > 0 }
            val end = hours.lastOrNull()?.end ?: now
            val changes = mutableListOf<Long>()

            /** "from 14:00" before it starts, "until 18:00" once it has. */
            fun period(start: Long, stop: Long, before: String = "from"): String {
                changes += if (start > now) start else stop
                return if (start > now) "$before ${at(start)}" else if (stop >= end) "past ${at(stop)}" else "until ${at(stop)}"
            }

            val severe = bundle.alerts.filter { Signal.Warning !in hidden && it.severity >= Severity.Severe && it.severity != Severity.Unknown && (it.expires == null || it.expires > now) }
            val headline = severe.filter { it.onset != null && it.expires != null && now >= it.onset - 3 * HOUR && now < it.onset + HOUR }
                .maxByOrNull { it.severity }
            val mark = severe.firstOrNull { it !== headline && (it.onset == null || it.onset <= now) }
            severe.forEach { a ->
                a.expires?.let { changes += it }
                a.onset?.let { changes += listOf(it - 3 * HOUR, it, it + HOUR) }
            }
            val warning = headline?.let {
                OutlookLine(Signal.Warning, it.event.replace(levelColour, it.severity.name), if (it.onset!! > now) "from ${at(it.onset)}" else "until ${dated(it.expires!!)}")
            }

            val wet = rain(bundle, hours, hasChance, now)
            val rain = wet?.takeIf { Signal.Rain !in hidden }?.let { (start, stop, noun) -> OutlookLine(Signal.Rain, noun, period(start, stop, "at")) }

            val gusty = hours.filter { it.gust >= GUST }
            val peak = gusty.maxOfOrNull { it.gust } ?: 0.0
            val gusts = if (gusty.isEmpty() || Signal.Gusts in hidden) null else {
                OutlookLine(Signal.Gusts, "Gusts to ${units.wind(peak)}", period(gusty.first().start, gusty.last().end), "Gusts ${units.wind(peak)}")
            }

            val current = if (now - bundle.fetchedAt > 90 * 60) bundle.hourly.lastOrNull { it.time <= now && it.time + HOUR > now }?.temperature else bundle.current.temperature
            val temps = listOfNotNull(current).map { now to it } + bundle.hourly.filter { it.time > now && it.time <= now + WINDOW }.map { it.time to it.temperature }
            val hot = temps.filter { it.second >= HEAT }
            val heat = if (hot.isEmpty() || Signal.Heat in hidden) null else {
                OutlookLine(Signal.Heat, "Up to ${units.temp(hot.maxOf { it.second })}", period(hot.first().first, hot.last().first))
            }

            val fall = temps.flatMap { a -> temps.filter { it.first > a.first && it.first - a.first <= 3 * HOUR }.map { a to it } }
                .maxByOrNull { (a, b) -> a.second - b.second }
                ?.takeIf { (a, b) -> Signal.Drop !in hidden && a.second - b.second >= DROP }?.second
            val drop = fall?.let {
                changes += it.first
                OutlookLine(Signal.Drop, "Dropping to ${units.temp(it.second)}", "by ${at(it.first)}")
            }

            val dry = if (wet != null || hours.isEmpty()) null else OutlookLine(
                Signal.Calm, "Dry",
                when (time.hourOfDay(end)) {
                    in 18..23 -> "until tonight"
                    in 0..5 -> "until tomorrow"
                    else -> "until ${at(end)}"
                },
            )
            val range = if (temps.isEmpty()) null else {
                val low = units.temp(temps.minOf { it.second })
                val high = units.temp(temps.maxOf { it.second })
                if (low == high) OutlookLine(Signal.Calm, "Steady at $low") else OutlookLine(Signal.Calm, "Between $low", "and $high")
            }
            val strong = peak >= STRONG_GUST
            val lines = listOfNotNull(warning, gusts.takeIf { strong }, rain, gusts.takeIf { !strong }, heat, drop, dry, range).take(2)

            return Outlook(
                lines = lines.ifEmpty { listOf(OutlookLine(Signal.Calm, "No forecast", "yet")) },
                warning = mark?.let { WarningMark(it.expires?.let(::dated)) },
                hours = hours,
                rainChance = if (hasChance) hours.maxOfOrNull { it.chance } else null,
                rainAmount = hours.sumOf { it.rain },
                drop = fall,
                temps = temps,
                rough = wet != null || gusty.isNotEmpty(),
                changesAt = changes.filter { it > now }.minOrNull(),
            )
        }

        /** Start, end and name of the first wet spell; dry gaps under an hour do not end it. */
        private fun rain(bundle: WeatherBundle, hours: List<OutlookHour>, hasChance: Boolean, now: Long): Triple<Long, Long, String>? {
            val quarters = bundle.minutely.map { Span(it.time - 900, it.time, it.intensity >= Intensity.LIGHT) }.filter { it.end > now }
            val fine = quarters.lastOrNull()?.end ?: now
            val spans = quarters + hours.filter { it.end > fine }.map {
                Span(maxOf(it.start, fine), it.end, if (hasChance) it.chance >= CHANCE else it.rain >= Intensity.LIGHT)
            }
            val wet = spans.filter { it.hit }
            val first = wet.firstOrNull() ?: return null
            var stop = first.end
            for (s in wet) if (s.start - stop < HOUR) stop = maxOf(stop, s.end) else break
            val condition = hours.firstOrNull { it.end > first.start && it.start < stop && it.condition.isPrecip }?.condition
            val noun = Summary.precipNoun(condition ?: Condition.Rain).replaceFirstChar { it.uppercase() }
            return Triple(first.start, stop, noun)
        }
    }
}
