package app.nimbus.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.nimbus.domain.HomeCard
import app.nimbus.domain.POLLEN_LEVELS
import app.nimbus.domain.POLLEN_TYPES
import app.nimbus.domain.pollenLevel
import app.nimbus.ui.theme.LocalTempPalette
import androidx.compose.ui.graphics.drawscope.clipPath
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
        HomeCard.Humidity -> Tile("Humidity", "${cur.humidity}%", "Dew point ${u.temp(cur.dewPoint)}", modifier, side = {
            Droplet(cur.humidity / 100f, Modifier.size(36.dp, 52.dp))
        })
        HomeCard.Uv -> {
            val uv = today?.uvMax?.let { max -> maxOf(max, cur.uvIndex) } ?: cur.uvIndex
            val dayStart = today?.date ?: 0L
            val todayHours = bundle.hourly.filter { it.time >= dayStart && it.time < dayStart + 86400 }
            Tile("UV index", "${cur.uvIndex.roundToInt()}", "${uvLabel(cur.uvIndex)} · today's peak ${uv.roundToInt()}", modifier, side = {
                UvCurve(todayHours.map { it.uvIndex }, todayHours.indexOfLast { it.time <= now }, Modifier.size(64.dp, 32.dp))
            }) {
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
                Tile("Air quality", "$aqi", "${europeanAqiLabel(aqi)} · European AQI", modifier, side = {
                    Lungs(aqi, Modifier.size(48.dp))
                }) {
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
            Tile("Feels like", u.temp(cur.feelsLike), note, modifier, side = {
                Thermometer(cur.temperature, cur.feelsLike, Modifier.size(34.dp, 56.dp))
            })
        }
        HomeCard.Precipitation -> Tile(
            "Precipitation",
            u.precip(today?.precipSum ?: 0.0),
            if (today != null) "${today.precipProbability}% chance today" else "",
            modifier,
            side = { RainGauge(((today?.precipSum ?: 0.0) / 30.0).toFloat(), Modifier.size(24.dp, 56.dp)) },
        )
        HomeCard.Pressure -> {
            val p = cur.pressure
            val note = when {
                p >= 1022 -> "High · settled weather"
                p <= 1005 -> "Low · unsettled weather"
                else -> "Normal"
            }
            val (value, unit) = u.pressure(p).split(' ')
            Tile("Pressure", value, note, modifier, unit = unit, side = { PressureGauge(p, Modifier.size(24.dp, 56.dp)) })
        }
        HomeCard.Visibility -> {
            val v = cur.visibility
            val note = when {
                v >= 10_000 -> "Clear view"
                v >= 4_000 -> "Light haze"
                v >= 1_000 -> "Haze or mist"
                else -> "Fog"
            }
            val (value, unit) = u.visibility(v).split(' ')
            Tile("Visibility", value, note, modifier, unit = unit, side = { HorizonStrip(v, Modifier.size(56.dp, 40.dp)) })
        }
        HomeCard.Sun -> SunCard(bundle, now)
        HomeCard.Moon -> MoonCard(bundle, now)
        else -> {}
    }
}

@Composable
private fun PollenTile(pollen: Map<String, Double>, modifier: Modifier) {
    val levels = POLLEN_TYPES.mapNotNull { t -> pollen[t.name]?.let { t to it } }
    val top = levels.maxByOrNull { (t, v) -> pollenLevel(t, v) * 1e6 + v / t.thresholds[1] }
    val level = top?.let { pollenLevel(it.first, it.second) } ?: 0
    val note = levels.filter { (t, v) -> pollenLevel(t, v) > 0 }.sortedByDescending { (t, v) -> v / t.thresholds[1] }.take(2)
        .joinToString(" · ") { (t, v) -> "${t.name} ${v.roundToInt()}" }
        .let { if (it.isEmpty()) "No pollen detected" else "$it /m³" }
    val name = POLLEN_LEVELS[level]
    // "Moderate" and "Very high" need a smaller size to fit beside the flower.
    val style = if (name.length > 4) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge
    Tile("Pollen", name, note, modifier, valueStyle = style, side = { Flower(level, Modifier.size(44.dp)) }) {
        LinearMeter(
            level / 4f,
            listOf(WeatherPalette.aqi(10), WeatherPalette.aqi(30), WeatherPalette.aqi(50), WeatherPalette.aqi(70), WeatherPalette.aqi(90), WeatherPalette.aqi(120)),
            marker = true,
        )
    }
}

private val TILE_HEIGHT = 160.dp

@Composable
private fun Tile(
    title: String,
    value: String,
    note: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    valueStyle: TextStyle = MaterialTheme.typography.headlineLarge,
    side: (@Composable () -> Unit)? = null,
    visual: (@Composable () -> Unit)? = null,
) {
    val c = Nimbus.colors
    NimbusCard(modifier.height(TILE_HEIGHT), padding = 16.dp) {
        SectionLabel(title)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(value, style = valueStyle, color = c.text, maxLines = 1)
                if (unit != null) Text(unit, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            side?.invoke()
        }
        Spacer(Modifier.weight(1f))
        if (visual != null) {
            visual()
            Spacer(Modifier.height(10.dp))
        }
        Text(note, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2)
    }
}

/** A pair of lungs in the colour of the air quality index. */
@Composable
private fun Lungs(aqi: Int, modifier: Modifier) {
    val c = Nimbus.colors
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val lobe = Path().apply {
            moveTo(w * 0.39f, h * 0.30f)
            cubicTo(w * 0.22f, h * 0.30f, w * 0.04f, h * 0.60f, w * 0.06f, h * 0.84f)
            cubicTo(w * 0.07f, h * 0.99f, w * 0.20f, h * 0.94f, w * 0.34f, h * 0.88f)
            cubicTo(w * 0.43f, h * 0.84f, w * 0.43f, h * 0.76f, w * 0.43f, h * 0.66f)
            lineTo(w * 0.43f, h * 0.36f)
            cubicTo(w * 0.43f, h * 0.32f, w * 0.41f, h * 0.30f, w * 0.39f, h * 0.30f)
            close()
        }
        val color = WeatherPalette.aqi(aqi)
        drawPath(lobe, color)
        scale(-1f, 1f) { drawPath(lobe, color) }
        val pipe = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.5f, h * 0.44f)
            moveTo(w * 0.36f, h * 0.58f)
            lineTo(w * 0.5f, h * 0.44f)
            lineTo(w * 0.64f, h * 0.58f)
        }
        drawPath(pipe, c.text, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** A blossom coloured by the pollen level, grey when there is none. */
@Composable
private fun Flower(level: Int, modifier: Modifier) {
    val c = Nimbus.colors
    val color = if (level == 0) c.textSecondary else WeatherPalette.aqi(level * 25)
    Canvas(modifier) {
        val r = size.minDimension / 2
        for (i in 0 until 6) {
            rotate(i * 60f) {
                drawOval(color.copy(alpha = 0.75f), Offset(center.x - r * 0.28f, center.y - r), Size(r * 0.56f, r * 0.95f))
            }
        }
        drawCircle(c.surface, r * 0.3f)
        drawCircle(c.text, r * 0.18f)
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
    NimbusCard(modifier.height(TILE_HEIGHT), padding = 16.dp) {
        SectionLabel("Wind")
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${u.windValue(speed)}", style = MaterialTheme.typography.headlineLarge, color = c.text)
                Text(u.windUnit, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            Compass(direction, Modifier.size(48.dp))
        }
        Spacer(Modifier.weight(1f))
        WindBar(speed, gust)
        Spacer(Modifier.height(8.dp))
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

@Composable
private fun Droplet(fraction: Float, modifier: Modifier) {
    val c = Nimbus.colors
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w / 2, 0f)
            cubicTo(w * 0.55f, h * 0.2f, w, h * 0.4f, w, h - w / 2)
            arcTo(Rect(0f, h - w, w, h), 0f, 180f, false)
            cubicTo(0f, h * 0.4f, w * 0.45f, h * 0.2f, w / 2, 0f)
            close()
        }
        drawPath(path, c.divider)
        clipPath(path) {
            val top = h * (1 - fraction.coerceIn(0f, 1f))
            drawRect(Brush.verticalGradient(listOf(c.precipSoft, c.precip), top, h), Offset(0f, top), Size(w, h - top))
        }
        drawPath(path, c.textTertiary.copy(alpha = 0.6f), style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
private fun UvCurve(values: List<Double>, nowIndex: Int, modifier: Modifier) {
    val c = Nimbus.colors
    if (values.size < 2) return
    Canvas(modifier) {
        val max = maxOf(values.max(), 3.0)
        fun pt(i: Int) = Offset(size.width * i / (values.size - 1), size.height * (1 - (values[i] / max).toFloat()))
        val line = Path().apply { values.indices.forEach { i -> pt(i).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        val area = Path().apply { addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        val grad = Brush.verticalGradient(listOf(WeatherPalette.uv(max), WeatherPalette.uv(0.0)))
        drawPath(area, grad, alpha = 0.35f)
        drawPath(line, grad, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        if (nowIndex in values.indices) {
            val p = pt(nowIndex)
            drawCircle(c.surface, 4.5.dp.toPx(), p)
            drawCircle(c.text, 2.8.dp.toPx(), p)
        }
    }
}

@Composable
private fun Thermometer(actual: Double, feels: Double, modifier: Modifier) {
    val c = Nimbus.colors
    val palette = LocalTempPalette.current
    Canvas(modifier) {
        val tubeW = 9.dp.toPx()
        val bulb = 8.dp.toPx()
        val cx = tubeW / 2 + 2.dp.toPx()
        val bulbCy = size.height - bulb
        val tubeTop = 2.dp.toPx()
        val span = bulbCy - tubeTop
        fun y(t: Double) = bulbCy - span * ((t + 10) / 50).coerceIn(0.0, 1.0).toFloat()
        drawRoundRect(c.divider, Offset(cx - tubeW / 2, tubeTop), Size(tubeW, span + bulb), CornerRadius(tubeW / 2))
        drawCircle(c.divider, bulb, Offset(cx, bulbCy))
        val fill = WeatherPalette.temperature(actual, palette)
        drawRoundRect(fill, Offset(cx - 2.5.dp.toPx(), y(actual)), Size(5.dp.toPx(), bulbCy - y(actual)), CornerRadius(2.5.dp.toPx()))
        drawCircle(fill, bulb - 2.dp.toPx(), Offset(cx, bulbCy))
        val fy = y(feels)
        val fc = WeatherPalette.temperature(feels, palette)
        drawLine(fc, Offset(cx + tubeW / 2 + 2.dp.toPx(), fy), Offset(size.width - 6.dp.toPx(), fy), 2.dp.toPx(), StrokeCap.Round)
        drawCircle(fc, 3.dp.toPx(), Offset(size.width - 4.dp.toPx(), fy))
    }
}

@Composable
private fun RainGauge(fraction: Float, modifier: Modifier) {
    val c = Nimbus.colors
    Canvas(modifier) {
        val r = CornerRadius(5.dp.toPx())
        drawRoundRect(c.divider, Offset.Zero, size, r)
        val fh = (size.height * fraction.coerceIn(0f, 1f)).let { if (fraction > 0f) maxOf(it, 3.dp.toPx()) else 0f }
        clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(Offset.Zero, size), r)) }) {
            drawRect(c.precip, Offset(0f, size.height - fh), Size(size.width, fh))
        }
        listOf(0.25f, 0.5f, 0.75f).forEach {
            val y = size.height * it
            drawLine(c.textTertiary.copy(alpha = 0.7f), Offset(size.width - 7.dp.toPx(), y), Offset(size.width, y), 1.dp.toPx())
        }
    }
}

/** A barometer column: low, normal and high bands from the bottom up, with a pointer at the reading. */
@Composable
private fun PressureGauge(hpa: Double, modifier: Modifier) {
    val c = Nimbus.colors
    Canvas(modifier) {
        val w = 10.dp.toPx()
        fun y(v: Double) = size.height * (1 - ((v - 970) / 80).toFloat().coerceIn(0f, 1f))
        val column = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(Offset.Zero, Size(w, size.height)), CornerRadius(w / 2))) }
        clipPath(column) {
            drawRect(Color(0xFFB4C2D4), Offset.Zero, Size(w, y(1022.0)))
            drawRect(Color(0xFF8FE6D2), Offset(0f, y(1022.0)), Size(w, y(1005.0) - y(1022.0)))
            drawRect(Color(0xFF5EA2F0), Offset(0f, y(1005.0)), Size(w, size.height - y(1005.0)))
        }
        val at = y(hpa).coerceIn(5.dp.toPx(), size.height - 5.dp.toPx())
        val pointer = Path().apply {
            moveTo(w + 3.dp.toPx(), at)
            lineTo(size.width, at - 5.dp.toPx())
            lineTo(size.width, at + 5.dp.toPx())
            close()
        }
        drawPath(pointer, c.text)
        drawLine(c.text, Offset(0f, at), Offset(w, at), 2.dp.toPx())
    }
}

@Composable
private fun HorizonStrip(metres: Double, modifier: Modifier) {
    val c = Nimbus.colors
    Canvas(modifier) {
        val r = CornerRadius(8.dp.toPx())
        val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(Offset.Zero, size), r)) }
        clipPath(clip) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF7FB3F0), Color(0xFFCFE4FA))))
            val w = size.width
            val h = size.height
            fun ridge(col: Color, base: Float, peak: Float, shift: Float) = drawPath(
                Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * base)
                    lineTo(w * (0.3f + shift), h * peak)
                    lineTo(w * (0.55f + shift), h * base)
                    lineTo(w * (0.8f + shift), h * (peak + 0.08f))
                    lineTo(w, h * base)
                    lineTo(w, h)
                    close()
                },
                col,
            )
            ridge(Color(0xFF8CA3BD), 0.62f, 0.3f, -0.1f)
            ridge(Color(0xFF4F6D8F), 0.8f, 0.5f, 0.1f)
            val fog = (1f - (metres / 10_000).toFloat()).coerceIn(0f, 1f)
            drawRect(Color(0xFFE6EBF0).copy(alpha = fog * 0.92f))
        }
    }
}

@Composable
private fun WindBar(speed: Double, gust: Double) {
    val c = Nimbus.colors
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val h = 5.dp.toPx()
        val y = (size.height - h) / 2
        fun x(v: Double) = size.width * (v / 90).toFloat().coerceIn(0f, 1f)
        drawRoundRect(c.divider, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
        drawRoundRect(Color(0xFF22B8A0), Offset(0f, y), Size(maxOf(x(speed), h), h), CornerRadius(h / 2))
        val gx = x(gust).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
        drawLine(c.text, Offset(gx, 0f), Offset(gx, size.height), 2.dp.toPx(), StrokeCap.Round)
    }
}
