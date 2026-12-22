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
                t >= mids.last().first -> if (t <= mids.last().first + 450) mids.last().second else 0.0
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

    /** The next hour in a few words, for the chip that stands in for a closed card. */
    fun nextHourShort(bundle: WeatherBundle, now: Long): String {
        val start = minuteSeries(bundle.minutely, now).indexOfFirst { it >= Intensity.LIGHT }
        val noun = precipNoun(
            bundle.hourly.firstOrNull { it.condition.isPrecip }?.condition ?: bundle.current.condition,
        ).replaceFirstChar { it.uppercase() }
        return if (start <= 0) "$noun now" else "$noun in ${roundMinutes(start)} min"
    }

    private fun roundMinutes(m: Int): Int = ((m / 5.0).roundToInt() * 5).coerceAtLeast(5)
}
