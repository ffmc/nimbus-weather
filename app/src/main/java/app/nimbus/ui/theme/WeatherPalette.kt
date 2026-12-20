package app.nimbus.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.nimbus.domain.Condition
import app.nimbus.domain.Severity

/** Colours that carry weather meaning. Shared by the app UI and the widget bitmaps. */
object WeatherPalette {

    /** Timeline band colour for a condition (Dark Sky's grey-to-blue strip). */
    fun band(c: Condition, dark: Boolean): Color = when (c) {
        Condition.Clear -> if (dark) Color(0xFF262A31) else Color(0xFFECEAE5)
        Condition.MostlyClear -> if (dark) Color(0xFF30353D) else Color(0xFFE1E3E6)
        Condition.PartlyCloudy -> if (dark) Color(0xFF3D434C) else Color(0xFFCDD2D9)
        Condition.Cloudy -> if (dark) Color(0xFF545B66) else Color(0xFFAFB6C0)
        Condition.Fog -> if (dark) Color(0xFF5A5650) else Color(0xFFC6BFB3)
        Condition.Drizzle -> if (dark) Color(0xFF3B6A9A) else Color(0xFFA6C8EA)
        Condition.Rain -> if (dark) Color(0xFF4682CB) else Color(0xFF6AA3DF)
        Condition.HeavyRain -> if (dark) Color(0xFF6BA7F2) else Color(0xFF2F6CB8)
        Condition.FreezingRain, Condition.Sleet -> if (dark) Color(0xFF6E8FB8) else Color(0xFF8FAACC)
        Condition.Snow -> if (dark) Color(0xFF9DAEDB) else Color(0xFFBCCBEE)
        Condition.HeavySnow -> if (dark) Color(0xFFB9C7F0) else Color(0xFF93A8DE)
        Condition.Thunderstorm -> if (dark) Color(0xFF9A7EE8) else Color(0xFF8768D2)
    }

    /** Top-of-screen tint behind the header; fades into the page background. */
    fun sky(c: Condition, isDay: Boolean, dark: Boolean): Color {
        if (dark) return when {
            c == Condition.Thunderstorm -> Color(0xFF221A36)
            c.isPrecip -> Color(0xFF13233A)
            c == Condition.Cloudy || c == Condition.Fog -> Color(0xFF1C1F25)
            !isDay -> Color(0xFF111A2E)
            c == Condition.PartlyCloudy -> Color(0xFF1B2638)
            else -> Color(0xFF1E2A40)
        }
        return when {
            c == Condition.Thunderstorm -> Color(0xFFE4DDF4)
            c == Condition.Snow || c == Condition.HeavySnow -> Color(0xFFE8EEFA)
            c.isPrecip -> Color(0xFFD9E6F4)
            c == Condition.Cloudy || c == Condition.Fog -> Color(0xFFE6E7EA)
            !isDay -> Color(0xFFDCE3F0)
            c == Condition.PartlyCloudy -> Color(0xFFFBEBD2)
            else -> Color(0xFFFFE6BD)
        }
    }

    private val tempStops = listOf(
        -15.0 to Color(0xFF8E7CF0),
        -5.0 to Color(0xFF5A8DF0),
        5.0 to Color(0xFF4FB6E8),
        13.0 to Color(0xFF5DCBA5),
        20.0 to Color(0xFFC9D157),
        26.0 to Color(0xFFF5B240),
        33.0 to Color(0xFFF2763C),
        40.0 to Color(0xFFE0443A),
    )

    /** Colour for a temperature in °C, used for range bars. */
    fun temperature(celsius: Double): Color {
        if (celsius <= tempStops.first().first) return tempStops.first().second
        if (celsius >= tempStops.last().first) return tempStops.last().second
        val i = tempStops.indexOfLast { it.first <= celsius }
        val (t0, c0) = tempStops[i]
        val (t1, c1) = tempStops[i + 1]
        return lerp(c0, c1, ((celsius - t0) / (t1 - t0)).toFloat())
    }

    fun severity(s: Severity): Color = when (s) {
        Severity.Extreme -> Color(0xFFE5484D)
        Severity.Severe -> Color(0xFFF28C28)
        Severity.Moderate -> Color(0xFFE8B931)
        Severity.Minor -> Color(0xFF5DB075)
        Severity.Unknown -> Color(0xFF8B929C)
    }

    fun uv(uv: Double): Color = when {
        uv < 3 -> Color(0xFF5DB075)
        uv < 6 -> Color(0xFFE8B931)
        uv < 8 -> Color(0xFFF28C28)
        uv < 11 -> Color(0xFFE5484D)
        else -> Color(0xFF9B59D0)
    }

    fun aqi(aqi: Int): Color = when {
        aqi <= 20 -> Color(0xFF50C3A0)
        aqi <= 40 -> Color(0xFF7FC65A)
        aqi <= 60 -> Color(0xFFE8B931)
        aqi <= 80 -> Color(0xFFF28C28)
        aqi <= 100 -> Color(0xFFE5484D)
        else -> Color(0xFF8E3FB5)
    }
}
