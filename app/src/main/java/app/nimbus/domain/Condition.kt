package app.nimbus.domain

/** Simplified weather condition derived from WMO weather codes, as used by Open-Meteo. */
enum class Condition(val label: String, val isPrecip: Boolean = false) {
    Clear("Clear"),
    MostlyClear("Mostly clear"),
    PartlyCloudy("Partly cloudy"),
    Cloudy("Overcast"),
    Fog("Foggy"),
    Drizzle("Drizzle", true),
    Rain("Rain", true),
    HeavyRain("Heavy rain", true),
    FreezingRain("Freezing rain", true),
    Sleet("Sleet", true),
    Snow("Snow", true),
    HeavySnow("Heavy snow", true),
    Thunderstorm("Thunderstorm", true);

    /** Label for "Light rain"-style summaries, lower-cased for mid-sentence use. */
    val noun: String get() = label.lowercase()

    companion object {
        fun fromWmo(code: Int): Condition = when (code) {
            0 -> Clear
            1 -> MostlyClear
            2 -> PartlyCloudy
            3 -> Cloudy
            45, 48 -> Fog
            51, 53, 55 -> Drizzle
            56, 57, 66, 67 -> FreezingRain
            61, 63, 80, 81 -> Rain
            65, 82 -> HeavyRain
            71, 73, 77, 85 -> Snow
            75, 86 -> HeavySnow
            95, 96, 99 -> Thunderstorm
            else -> if (code in 68..69) Sleet else Cloudy
        }
    }
}

/** Precipitation intensity bands (mm/h), loosely following Dark Sky's light / moderate / heavy. */
enum class Intensity(val label: String) {
    None(""), Light("Light"), Moderate("Moderate"), Heavy("Heavy");

    companion object {
        const val LIGHT = 0.1
        const val MODERATE = 2.5
        const val HEAVY = 7.6

        fun of(mmPerHour: Double): Intensity = when {
            mmPerHour >= HEAVY -> Heavy
            mmPerHour >= MODERATE -> Moderate
            mmPerHour >= LIGHT -> Light
            else -> None
        }
    }
}
