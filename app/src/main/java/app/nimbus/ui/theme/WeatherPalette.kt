package app.nimbus.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.nimbus.domain.Condition
import app.nimbus.domain.Severity
import app.nimbus.domain.TempPalette

val LocalTempPalette = compositionLocalOf { TempPalette.Current }

/** Colours that carry weather meaning. Shared by the app UI and the widget bitmaps. */
object WeatherPalette {

    /** Sky colour for a condition by day or night, used by the hourly band in the app and the widget. */
    fun band(c: Condition, day: Boolean): Color = if (day) when (c) {
        Condition.Clear -> Color(0xFFFFC83D)
        Condition.MostlyClear -> Color(0xFFF7E08A)
        Condition.PartlyCloudy -> Color(0xFFCDC7A0)
        Condition.Cloudy -> Color(0xFFA3ACB8)
        Condition.Fog -> Color(0xFFD8D0C2)
        Condition.Drizzle -> Color(0xFF9CC7F0)
        Condition.Rain -> Color(0xFF4F8FE0)
        Condition.HeavyRain -> Color(0xFF1F4FA8)
        Condition.FreezingRain, Condition.Sleet -> Color(0xFF1A9E8C)
        Condition.Snow -> Color(0xFFFFFFFF)
        Condition.HeavySnow -> Color(0xFF6C75B8)
        Condition.Thunderstorm -> Color(0xFFE8643A)
    } else when (c) {
        Condition.Clear -> Color(0xFF26338F)
        Condition.MostlyClear -> Color(0xFF4F60C0)
        Condition.PartlyCloudy -> Color(0xFF7E83A8)
        Condition.Cloudy -> Color(0xFF4C5565)
        Condition.Fog -> Color(0xFF85807C)
        Condition.Drizzle -> Color(0xFF8FB6E8)
        Condition.Rain -> Color(0xFF3F86E8)
        Condition.HeavyRain -> Color(0xFF7DB8FF)
        Condition.FreezingRain, Condition.Sleet -> Color(0xFF3FCFB0)
        Condition.Snow -> Color(0xFFE4EAFA)
        Condition.HeavySnow -> Color(0xFFD2CCF7)
        Condition.Thunderstorm -> Color(0xFFF0784A)
    }

    /** Two-stop gradient for the current weather, shared by the widget background and the top of the app. */
    fun skyGradient(c: Condition, day: Boolean): Pair<Color, Color> = if (day) when (c) {
        Condition.Clear, Condition.MostlyClear -> Color(0xFF2A6CC8) to Color(0xFF5B9FE4)
        Condition.PartlyCloudy -> Color(0xFF3A76C0) to Color(0xFF6BA2D6)
        Condition.Cloudy -> Color(0xFF5C7086) to Color(0xFF8296AA)
        Condition.Fog -> Color(0xFF76848F) to Color(0xFFA0ABB5)
        Condition.Snow, Condition.HeavySnow -> Color(0xFF6C8199) to Color(0xFFA4B5C8)
        Condition.Thunderstorm -> Color(0xFF2A2E41) to Color(0xFF515870)
        Condition.HeavyRain -> Color(0xFF2E3B4F) to Color(0xFF546478)
        else -> Color(0xFF3E506A) to Color(0xFF6A7E96)
    } else when (c) {
        Condition.Clear, Condition.MostlyClear -> Color(0xFF070E2A) to Color(0xFF2A3F78)
        Condition.PartlyCloudy -> Color(0xFF0C1530) to Color(0xFF2D3E69)
        Condition.Cloudy -> Color(0xFF19212F) to Color(0xFF3A4658)
        Condition.Fog -> Color(0xFF29313B) to Color(0xFF4B5663)
        Condition.Snow, Condition.HeavySnow -> Color(0xFF29344A) to Color(0xFF54647C)
        Condition.Thunderstorm -> Color(0xFF14131F) to Color(0xFF38364E)
        else -> Color(0xFF111A2B) to Color(0xFF34435A)
    }

    /** The gradient behind the header: the widget's colours, washed out in light mode so dark text stays readable. */
    fun appSky(c: Condition, day: Boolean, dark: Boolean): Pair<Color, Color> {
        val (from, to) = skyGradient(c, day)
        val mix = { x: Color -> if (dark) lerp(x, Color.Black, 0.35f) else lerp(x, Color.White, 0.72f) }
        return mix(from) to mix(to)
    }

    /** Colour for a temperature in °C on the chosen scale, used for bars and curves. */
    fun temperature(celsius: Double, palette: TempPalette): Color {
        val stops = palette.stops
        if (celsius <= stops.first().first) return Color(stops.first().second)
        if (celsius >= stops.last().first) return Color(stops.last().second)
        val i = stops.indexOfLast { it.first <= celsius }
        val (t0, c0) = stops[i]
        val (t1, c1) = stops[i + 1]
        return lerp(Color(c0), Color(c1), ((celsius - t0) / (t1 - t0)).toFloat())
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
