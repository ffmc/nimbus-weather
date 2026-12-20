package app.nimbus.domain

import kotlin.math.roundToInt

enum class UnitSystem { Metric, Imperial }

/** Formats metric source values for display in the chosen unit system. */
class UnitFormatter(val system: UnitSystem) {
    private val imperial get() = system == UnitSystem.Imperial

    fun tempValue(celsius: Double): Int =
        (if (imperial) celsius * 9 / 5 + 32 else celsius).roundToInt()

    fun temp(celsius: Double): String = "${tempValue(celsius)}°"

    fun sinceYesterday(now: Double, yesterday: Double): String {
        val d = tempValue(now) - tempValue(yesterday)
        return when {
            d == 0 -> "Same as yesterday"
            d > 0 -> "$d° warmer than yesterday"
            else -> "${-d}° colder than yesterday"
        }
    }

    fun windValue(kmh: Double): Int = (if (imperial) kmh * 0.621371 else kmh).roundToInt()
    val windUnit: String get() = if (imperial) "mph" else "km/h"
    fun wind(kmh: Double): String = "${windValue(kmh)} $windUnit"

    fun precip(mm: Double): String = if (imperial) {
        val inches = mm / 25.4
        if (inches < 0.01 && mm > 0) "<0.01 in" else "%.2f in".format(inches)
    } else {
        if (mm < 0.1 && mm > 0) "<0.1 mm" else "%.1f mm".format(mm)
    }

    fun precipCompact(mm: Double): String = if (imperial) {
        val inches = mm / 25.4
        if (inches < 0.01 && mm > 0) "<0.01in" else "%.2fin".format(inches)
    } else {
        if (mm < 0.1 && mm > 0) "<0.1mm" else if (mm >= 10) "%.0fmm".format(mm) else "%.1fmm".format(mm)
    }

    fun pressure(hpa: Double): String =
        if (imperial) "%.2f inHg".format(hpa * 0.0295300) else "${hpa.roundToInt()} hPa"

    fun visibility(metres: Double): String = if (imperial) {
        val miles = metres / 1609.34
        if (miles >= 10) "10+ mi" else "%.1f mi".format(miles)
    } else {
        val km = metres / 1000
        if (km >= 20) "20+ km" else if (km >= 10) "${km.roundToInt()} km" else "%.1f km".format(km)
    }

    companion object {
        private val compass = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        fun direction(degrees: Int): String = compass[(((degrees % 360) + 360) % 360 + 22) / 45 % 8]
        private val arrows = listOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
        fun arrow(degrees: Int): String = arrows[((((degrees + 180) % 360) + 360) % 360 + 22) / 45 % 8]
    }
}

fun uvLabel(uv: Double): String = when {
    uv < 3 -> "Low"
    uv < 6 -> "Moderate"
    uv < 8 -> "High"
    uv < 11 -> "Very high"
    else -> "Extreme"
}

fun europeanAqiLabel(aqi: Int): String = when {
    aqi <= 20 -> "Good"
    aqi <= 40 -> "Fair"
    aqi <= 60 -> "Moderate"
    aqi <= 80 -> "Poor"
    aqi <= 100 -> "Very poor"
    else -> "Extremely poor"
}
