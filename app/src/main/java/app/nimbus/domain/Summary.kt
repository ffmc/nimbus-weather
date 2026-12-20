package app.nimbus.domain

import kotlin.math.roundToInt

/** Natural-language summaries in the spirit of Dark Sky ("Light rain starting in 20 min."). */
object Summary {

    private fun precipNoun(condition: Condition): String = when (condition) {
        Condition.Snow, Condition.HeavySnow -> "snow"
        Condition.Sleet, Condition.FreezingRain -> "sleet"
        Condition.Drizzle -> "drizzle"
        else -> "rain"
    }

    /** Smooth 15-minute precipitation into a per-minute intensity series (mm/h) for the next [minutes]. */
    fun minuteSeries(minutely: List<MinutePoint>, now: Long, minutes: Int = 60): List<Double> {
        if (minutely.isEmpty()) return List(minutes + 1) { 0.0 }
        // Each slot's value is centred on its midpoint; interpolate linearly between midpoints.
        val mids = minutely.map { (it.time + 450) to it.intensity }
        return List(minutes + 1) { m ->
            val t = now + m * 60L
            when {
                t <= mids.first().first -> mids.first().second
                t >= mids.last().first -> mids.last().second
                else -> {
                    val i = mids.indexOfLast { it.first <= t }
                    val (t0, v0) = mids[i]
                    val (t1, v1) = mids[i + 1]
                    v0 + (v1 - v0) * (t - t0).toDouble() / (t1 - t0)
                }
            }.coerceAtLeast(0.0)
        }
    }

    /** True if any meaningful precipitation is expected in the next hour. */
    fun hasNextHourPrecip(bundle: WeatherBundle, now: Long): Boolean =
        minuteSeries(bundle.minutely, now).any { it >= Intensity.LIGHT }

    /** The headline line: what is happening in the next hour, or the current condition. */
    fun nextHour(bundle: WeatherBundle, now: Long): String {
        val series = minuteSeries(bundle.minutely, now)
        val noun = precipNoun(
            bundle.hourly.firstOrNull { it.condition.isPrecip }?.condition ?: bundle.current.condition,
        )
        val raining = series.first() >= Intensity.LIGHT
        return if (raining) {
            val stop = series.indexOfFirst { it < Intensity.LIGHT }
            val intensity = Intensity.of(series.take(if (stop > 0) stop else series.size).max())
            val lead = "${intensity.label} $noun"
            if (stop < 0) "$lead for the hour." else "$lead stopping in ${roundMinutes(stop)} min."
        } else {
            val start = series.indexOfFirst { it >= Intensity.LIGHT }
            if (start < 0) {
                "${bundle.current.condition.label}."
            } else {
                val peak = series.drop(start).max()
                "${Intensity.of(peak).label} $noun starting in ${roundMinutes(start)} min."
            }
        }
    }

    private fun roundMinutes(m: Int): Int = ((m / 5.0).roundToInt() * 5).coerceAtLeast(5)

    /** One sentence for the next ~24 hours. */
    fun day(bundle: WeatherBundle, time: TimeFormat): String {
        val hours = bundle.hourly.take(24)
        if (hours.isEmpty()) return ""
        val wet = hours.map { it.precipProbability >= 40 && it.precipitation >= 0.1 }
        val firstWet = wet.indexOf(true)
        if (firstWet >= 0) {
            val lastWet = wet.lastIndexOf(true)
            val wetHours = hours.subList(firstWet, lastWet + 1)
            val noun = precipNoun(wetHours.firstOrNull { it.condition.isPrecip }?.condition ?: Condition.Rain)
            val intensity = Intensity.of(wetHours.maxOf { it.precipitation }).label.ifEmpty { "Light" }
            val span = lastWet - firstWet + 1
            return when {
                firstWet == 0 && span >= 20 -> "$intensity $noun throughout the day."
                firstWet == 0 -> "$intensity $noun until ${time.hour(hours[lastWet].time + 3600)}."
                span >= 20 - firstWet -> "$intensity $noun starting around ${time.hour(hours[firstWet].time)}."
                else -> "$intensity $noun from ${time.hour(hours[firstWet].time)} to ${time.hour(hours[lastWet].time + 3600)}."
            }
        }
        // No precipitation: describe the dominant sky and any change.
        val sky = hours.map { skyGroup(it.condition) }
        val first = sky.first()
        val change = sky.indexOfFirst { it != first }
        val windy = hours.maxOf { it.windSpeed } >= 40
        val base = if (change < 0 || change >= 18) {
            "${first.replaceFirstChar { it.uppercase() }} throughout the day"
        } else {
            val after = sky[change]
            "${first.replaceFirstChar { it.uppercase() }} until ${time.hour(hours[change].time)}, then $after"
        }
        return if (windy) "$base, and windy." else "$base."
    }

    private fun skyGroup(c: Condition): String = when (c) {
        Condition.Clear -> "clear"
        Condition.MostlyClear -> "mostly clear"
        Condition.PartlyCloudy -> "partly cloudy"
        Condition.Fog -> "foggy"
        else -> "overcast"
    }

    /** One sentence for the week ("Rain on Tuesday and Wednesday, with highs peaking at 24° on Saturday."). */
    fun week(bundle: WeatherBundle, units: UnitFormatter, time: TimeFormat): String {
        val days = bundle.daily.take(7)
        if (days.isEmpty()) return ""
        val wetDays = days.filter { it.precipProbability >= 50 && it.precipSum >= 1.0 }
        val noun = if (wetDays.any { it.condition == Condition.Snow || it.condition == Condition.HeavySnow }) "Snow" else "Rain"
        val first = when {
            wetDays.isEmpty() -> "No precipitation this week"
            wetDays.size >= 5 -> "$noun most of the week"
            wetDays.size == 1 -> "$noun on ${time.weekday(wetDays[0].date, short = false)}"
            else -> {
                val names = wetDays.map { time.weekday(it.date, short = false) }
                "$noun on ${names.dropLast(1).joinToString(", ")} and ${names.last()}"
            }
        }
        val hot = days.maxBy { it.tempMax }
        val cold = days.minBy { it.tempMax }
        val trendUp = days.last().tempMax - days.first().tempMax
        val second = when {
            trendUp >= 4 -> "with highs rising to ${units.temp(hot.tempMax)} on ${time.weekday(hot.date, false)}"
            trendUp <= -4 -> "with highs falling to ${units.temp(cold.tempMax)} on ${time.weekday(cold.date, false)}"
            else -> "with highs peaking at ${units.temp(hot.tempMax)} on ${time.weekday(hot.date, false)}"
        }
        return "$first, $second."
    }
}
