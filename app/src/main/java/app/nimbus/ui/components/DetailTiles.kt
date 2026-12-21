package app.nimbus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import app.nimbus.domain.HomeCard
import app.nimbus.domain.MoonPhase
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.WeatherBundle
import app.nimbus.domain.Astro
import app.nimbus.domain.europeanAqiLabel
import app.nimbus.domain.uvLabel
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.WeatherPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun hasTile(card: HomeCard, bundle: WeatherBundle): Boolean = when (card) {
    HomeCard.Pollen -> bundle.air?.pollen?.isNotEmpty() == true
    HomeCard.Sun -> (bundle.daily.firstOrNull()?.sunrise ?: 0) > 0
    else -> true
}

@Composable
fun DetailTile(card: HomeCard, bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val u = LocalFormats.current.units
    val cur = bundle.current
    val today = bundle.daily.firstOrNull()
    when (card) {
        HomeCard.Wind -> WindTile(cur.windSpeed, cur.windGust, cur.windDirection, u, modifier)
        HomeCard.Humidity -> Tile("Humidity", "${cur.humidity}%", "Dew point ${u.temp(cur.dewPoint)}", modifier) {
            LinearMeter(cur.humidity / 100f, listOf(Nimbus.colors.precipSoft, Nimbus.colors.precip))
        }
        HomeCard.Uv -> {
            val uv = today?.uvMax?.let { max -> maxOf(max, cur.uvIndex) } ?: cur.uvIndex
            Tile("UV index", "${cur.uvIndex.roundToInt()}", "${uvLabel(cur.uvIndex)} · today's peak ${uv.roundToInt()}", modifier) {
                LinearMeter(
                    (cur.uvIndex / 11).toFloat(),
                    listOf(WeatherPalette.uv(0.0), WeatherPalette.uv(4.0), WeatherPalette.uv(7.0), WeatherPalette.uv(9.0), WeatherPalette.uv(12.0)),
                    marker = true,
                )
            }
        }
        HomeCard.AirQuality -> {
            val aqi = bundle.air?.europeanAqi
            if (aqi != null) {
                Tile("Air quality", "$aqi", "${europeanAqiLabel(aqi)} · European AQI", modifier) {
                    LinearMeter(
                        (aqi / 100f),
                        listOf(WeatherPalette.aqi(10), WeatherPalette.aqi(30), WeatherPalette.aqi(50), WeatherPalette.aqi(70), WeatherPalette.aqi(90), WeatherPalette.aqi(120)),
                        marker = true,
                    )
                }
            } else {
                Tile("Air quality", "—", "Not available here", modifier)
            }
        }
        HomeCard.Pollen -> bundle.air?.pollen?.let { PollenTile(it, modifier) }
        HomeCard.FeelsLike -> {
            val diff = cur.feelsLike - cur.temperature
            val note = when {
                diff <= -3 -> "Wind makes it feel colder"
                diff >= 3 -> "Humidity makes it feel warmer"
                else -> "Similar to the actual temperature"
            }
            Tile("Feels like", u.temp(cur.feelsLike), note, modifier)
        }
        HomeCard.Precipitation -> Tile(
            "Precipitation",
            u.precip(today?.precipSum ?: 0.0),
            if (today != null) "${today.precipProbability}% chance today" else "",
            modifier,
        )
        HomeCard.Pressure -> {
            val p = cur.pressure
            val note = when {
                p >= 1022 -> "High · settled weather"
                p <= 1005 -> "Low · unsettled weather"
                else -> "Normal"
            }
            Tile("Pressure", u.pressure(p), note, modifier)
        }
        HomeCard.Visibility -> {
            val v = cur.visibility
            val note = when {
                v >= 10_000 -> "Clear view"
                v >= 4_000 -> "Light haze"
                v >= 1_000 -> "Haze or mist"
                else -> "Fog"
            }
            Tile("Visibility", u.visibility(v), note, modifier)
        }
        HomeCard.Sun -> SunCard(bundle, now)
        HomeCard.Moon -> MoonCard(bundle, now)
        else -> {}
    }
}

@Composable
private fun PollenTile(pollen: Map<String, Double>, modifier: Modifier) {
    val top = pollen.maxOf { it.value }
    val level = when {
        top < 1 -> "None"
        top < 10 -> "Low"
        top < 50 -> "Moderate"
        top < 200 -> "High"
        else -> "Very high"
    }
    val note = pollen.entries.filter { it.value >= 1 }.sortedByDescending { it.value }.take(2)
        .joinToString(" · ") { "${it.key} ${it.value.roundToInt()}" }
        .let { if (it.isEmpty()) "No pollen detected" else "$it /m³" }
    Tile("Pollen", level, note, modifier) {
        LinearMeter(
            (top / 200).toFloat(),
            listOf(WeatherPalette.aqi(10), WeatherPalette.aqi(30), WeatherPalette.aqi(50), WeatherPalette.aqi(70), WeatherPalette.aqi(90), WeatherPalette.aqi(120)),
            marker = true,
        )
    }
}

@Composable
private fun Tile(
    title: String,
    value: String,
    note: String,
    modifier: Modifier = Modifier,
    visual: (@Composable () -> Unit)? = null,
) {
    val c = Nimbus.colors
    NimbusCard(modifier.height(148.dp), padding = 16.dp) {
        SectionLabel(title)
        Spacer(Modifier.height(10.dp))
        Text(value, style = MaterialTheme.typography.headlineLarge, color = c.text, maxLines = 1)
        Spacer(Modifier.weight(1f))
        if (visual != null) {
            visual()
            Spacer(Modifier.height(10.dp))
        }
        Text(note, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2)
    }
}

@Composable
private fun LinearMeter(fraction: Float, colors: List<Color>, marker: Boolean = false) {
    val c = Nimbus.colors
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val h = 5.dp.toPx()
        val y = (size.height - h) / 2
        val f = fraction.coerceIn(0f, 1f)
        if (marker) {
            drawRoundRect(Brush.horizontalGradient(colors), Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
            val x = (size.width * f).coerceIn(h, size.width - h)
            drawCircle(c.surface, size.height * 0.75f, Offset(x, size.height / 2))
            drawCircle(c.text, size.height * 0.45f, Offset(x, size.height / 2))
        } else {
            drawRoundRect(c.divider, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
            drawRoundRect(Brush.horizontalGradient(colors), Offset(0f, y), Size(maxOf(size.width * f, h), h), CornerRadius(h / 2))
        }
    }
}

@Composable
private fun WindTile(speed: Double, gust: Double, direction: Int, u: UnitFormatter, modifier: Modifier) {
    val c = Nimbus.colors
    NimbusCard(modifier.height(148.dp), padding = 16.dp) {
        SectionLabel("Wind")
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${u.windValue(speed)}", style = MaterialTheme.typography.headlineLarge, color = c.text)
                Text(u.windUnit, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            Compass(direction, Modifier.size(56.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(
            "From ${UnitFormatter.direction(direction)} · gusts ${u.wind(gust)}",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
            maxLines = 2,
        )
    }
}

@Composable
private fun Compass(direction: Int, modifier: Modifier) {
    val c = Nimbus.colors
    Canvas(modifier) {
        val r = size.minDimension / 2
        val center = Offset(size.width / 2, size.height / 2)
        for (i in 0 until 36) {
            val a = i * 10 * PI / 180
            val long = i % 9 == 0
            val r0 = if (long) r * 0.78f else r * 0.86f
            drawLine(
                if (long) c.textSecondary else c.textTertiary.copy(alpha = 0.6f),
                center + Offset((sin(a) * r0).toFloat(), (-cos(a) * r0).toFloat()),
                center + Offset((sin(a) * r).toFloat(), (-cos(a) * r).toFloat()),
                if (long) 1.5.dp.toPx() else 1.dp.toPx(),
            )
        }
        // Arrow points where the wind is blowing to.
        rotate(direction + 180f, center) {
            val arrow = Path().apply {
                moveTo(center.x, center.y - r * 0.62f)
                lineTo(center.x + r * 0.2f, center.y + r * 0.1f)
                lineTo(center.x, center.y)
                lineTo(center.x - r * 0.2f, center.y + r * 0.1f)
                close()
            }
            drawPath(arrow, c.precip)
            drawLine(c.textTertiary, center, Offset(center.x, center.y + r * 0.6f), 2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun SunCard(bundle: WeatherBundle, now: Long) {
    val c = Nimbus.colors
    val time = LocalFormats.current.time(bundle)
    val today = bundle.daily.first()
    val tomorrow = bundle.daily.getOrNull(1)
    val rise = today.sunrise
    val set = today.sunset
    val progress = ((now - rise).toFloat() / (set - rise)).coerceIn(0f, 1f)
    val daylight = (set - rise) / 60
    NimbusCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        SectionLabel("Sun")
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(110.dp)) {
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                val baseY = size.height - 8.dp.toPx()
                val w = size.width
                val rx = w * 0.42f
                val ry = baseY - 14.dp.toPx()
                val cx = w / 2
                drawLine(c.divider, Offset(0f, baseY), Offset(w, baseY), 1.dp.toPx())
                val track = Path().apply {
                    for (i in 0..60) {
                        val a = PI * (1 - i / 60.0)
                        val p = Offset(cx + (cos(a) * rx).toFloat(), baseY - (sin(a) * ry).toFloat())
                        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
                drawPath(track, c.textTertiary, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()))))
                val done = Path().apply {
                    val steps = (60 * progress).toInt().coerceAtLeast(1)
                    for (i in 0..steps) {
                        val a = PI * (1 - progress * i / steps)
                        val p = Offset(cx + (cos(a) * rx).toFloat(), baseY - (sin(a) * ry).toFloat())
                        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
                drawPath(done, c.accent, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                val a = PI * (1 - progress)
                val sun = Offset(cx + (cos(a) * rx).toFloat(), baseY - (sin(a) * ry).toFloat())
                val up = now in rise..set
                drawCircle(c.accent.copy(alpha = 0.25f), 14.dp.toPx(), sun)
                drawCircle(if (up) c.accent else c.textTertiary, 7.dp.toPx(), sun)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            LabeledValue("Sunrise", time.clock(rise), Modifier.weight(1f))
            LabeledValue("Daylight", "${daylight / 60}h ${daylight % 60}m", Modifier.weight(1f), Alignment.CenterHorizontally)
            LabeledValue("Sunset", time.clock(set), Modifier.weight(1f), Alignment.End)
        }
        if (tomorrow != null) {
            val delta = ((tomorrow.sunset - tomorrow.sunrise) - (set - rise)) / 60
            Spacer(Modifier.height(10.dp))
            val untilText = when {
                now < rise -> "Sunrise in ${(rise - now) / 3600}h ${(rise - now) % 3600 / 60}m"
                now < set -> "Sunset in ${(set - now) / 3600}h ${(set - now) % 3600 / 60}m"
                else -> tomorrow.sunrise.takeIf { it > now }?.let { "Sunrise in ${(it - now) / 3600}h ${(it - now) % 3600 / 60}m" }
            }
            untilText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.text) }
            Text(
                when {
                    delta > 0 -> "Tomorrow will be $delta min longer."
                    delta < 0 -> "Tomorrow will be ${abs(delta)} min shorter."
                    else -> "Tomorrow will be about the same length."
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String, modifier: Modifier, align: Alignment.Horizontal = Alignment.Start) {
    val c = Nimbus.colors
    Column(modifier, horizontalAlignment = align) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = c.text)
    }
}

@Composable
private fun MoonCard(bundle: WeatherBundle, now: Long) {
    val c = Nimbus.colors
    val time = LocalFormats.current.time(bundle)
    val moon = MoonPhase.at(now)
    val next = remember(now / 600, bundle.place.id) {
        val start = Astro.dayStart(now, bundle.utcOffsetSeconds)
        val lat = bundle.place.latitude
        val lon = bundle.place.longitude
        val events = listOf(start, start + 86400).flatMap {
            val t = Astro.moonTimes(it, lat, lon)
            listOfNotNull(t.rise?.let { r -> "Moonrise" to r }, t.set?.let { s -> "Moonset" to s })
        }
        events.filter { it.second > now }.minByOrNull { it.second }
    }
    NimbusCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        SectionLabel("Moon")
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(64.dp)) { drawMoon(moon, c.textTertiary.copy(alpha = 0.35f), if (c.isDark) Color(0xFFE9ECF2) else Color(0xFFB7C0CF)) }
            Spacer(Modifier.width(18.dp))
            Column {
                Text(moon.name, style = MaterialTheme.typography.titleLarge, color = c.text)
                Spacer(Modifier.height(2.dp))
                Text(
                    "${(moon.illumination * 100).roundToInt()}% illuminated · ${if (moon.waxing) "waxing" else "waning"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                next?.let {
                    Spacer(Modifier.height(2.dp))
                    Text("${it.first} ${time.clock(it.second)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            }
        }
    }
}

/** Draws the moon disc with its lit portion; the terminator is a half-ellipse. */
fun DrawScope.drawMoon(moon: MoonPhase, dark: Color, lit: Color) {
    val r = size.minDimension / 2
    val center = Offset(size.width / 2, size.height / 2)
    drawCircle(dark, r, center)
    val f = moon.fraction
    val k = cos(2 * PI * f).toFloat() // 1 at new, -1 at full
    val rx = abs(k) * r
    val path = Path().apply {
        // Lit limb: right half when waxing, left half when waning.
        val rect = Rect(center.x - r, center.y - r, center.x + r, center.y + r)
        val ellipse = Rect(center.x - rx, center.y - r, center.x + rx, center.y + r)
        if (moon.waxing) {
            arcTo(rect, -90f, 180f, true)
            // Back up along the terminator: bulges left past centre when gibbous (k < 0).
            arcTo(ellipse, 90f, if (k < 0) 180f else -180f, false)
        } else {
            arcTo(rect, 90f, 180f, true)
            arcTo(ellipse, -90f, if (k < 0) 180f else -180f, false)
        }
        close()
    }
    drawPath(path, lit)
}
