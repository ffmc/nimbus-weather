package app.nimbus.ui.components

import app.nimbus.domain.RainScale
import app.nimbus.domain.Intensity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nimbus.domain.HomeCard
import app.nimbus.domain.POLLEN_LEVELS
import app.nimbus.domain.POLLEN_TYPES
import app.nimbus.domain.pollenLevel
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.WeatherBundle
import app.nimbus.domain.europeanAqiLabel
import app.nimbus.ui.theme.Inter
import app.nimbus.ui.theme.LocalTempPalette
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.WeatherPalette
import kotlin.math.roundToInt

private val sheetCards = setOf(
    HomeCard.Wind, HomeCard.Humidity, HomeCard.Uv, HomeCard.FeelsLike,
    HomeCard.Precipitation, HomeCard.Pressure, HomeCard.Visibility, HomeCard.AirQuality, HomeCard.Pollen, HomeCard.Sun, HomeCard.Moon,
)

fun hasSheet(card: HomeCard) = card in sheetCards

fun hasSheet(card: HomeCard, bundle: WeatherBundle, now: Long) =
    hasSheet(card) && (card != HomeCard.AirQuality || bundle.air?.europeanAqi != null) &&
        (card == HomeCard.Sun || card == HomeCard.Moon || bundle.hourly.any { it.time + 3600 > now })

private class Band(val label: String, val from: Double, val color: Color)

private class SheetData(
    val title: String,
    val value: String,
    val times: List<Long>,
    val values: List<Double>,
    val bars: Boolean,
    val color: (Double) -> Color,
    val format: (Double) -> String,
    val facts: List<Pair<String, String>>,
    val nowIndex: Int = 0,
    val second: List<Double>? = null,
    val bands: List<Band>? = null,
    val marker: Double? = null,
    val days: List<Pair<String, String>> = emptyList(),
    val floor: Double? = null,
    val ceiling: Double? = null,
    /** Named reference values. When present they replace the evenly spaced grid lines. */
    val guides: List<Pair<Double, String>> = emptyList(),
    val extra: (@Composable () -> Unit)? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(card: HomeCard, bundle: WeatherBundle, now: Long, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Nimbus.colors.surface,
    ) {
        DetailSheetContent(card, bundle, now, Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp))
    }
}

@Composable
fun DetailSheetContent(card: HomeCard, bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    if (card == HomeCard.Sun) return SunSheetContent(bundle, now, modifier)
    if (card == HomeCard.Moon) return MoonSheetContent(bundle, now, modifier)
    val f = LocalFormats.current
    val time = f.time(bundle)
    val palette = LocalTempPalette.current
    val data = remember(card, bundle, now / 60, f.units, f.is24h, palette) { sheetData(card, bundle, now, f.units, time, palette) } ?: return
    val c = Nimbus.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
        SectionLabel(data.title)
        Spacer(Modifier.height(4.dp))
        Text(data.value, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 44.sp, lineHeight = 48.sp), color = c.text)
        Spacer(Modifier.height(18.dp))
        if (data.values.size >= 2) {
            HourChart(data, time)
            Spacer(Modifier.height(18.dp))
        }
        data.facts.forEachIndexed { i, (k, v) ->
            if (i > 0) HorizontalDivider(color = c.divider)
            Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
                Text(k, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                Text(v, style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
        }
        data.extra?.let {
            Spacer(Modifier.height(10.dp))
            it()
        }
        data.bands?.let { bands ->
            Spacer(Modifier.height(14.dp))
            ScaleBar(bands, data.marker ?: 0.0)
        }
        if (data.days.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            SectionLabel("Next ${data.days.size} days")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                data.days.forEach { (day, v) ->
                    Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        Text(day, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(v, style = MaterialTheme.typography.bodySmall, color = c.text, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun HourChart(d: SheetData, time: TimeFormat) {
    val c = Nimbus.colors
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val step = 34.dp
    val scroll = rememberScrollState()
    LaunchedEffect(d.nowIndex) {
        scroll.scrollTo(with(density) { (step * (d.nowIndex - 1).coerceAtLeast(0)).roundToPx() })
    }
    val labelStyle = TextStyle(fontFamily = Inter, fontSize = 11.sp, color = c.textTertiary)
    val valueStyle = TextStyle(fontFamily = Inter, fontSize = 12.sp, color = c.text)
    val n = d.values.size
    Row(Modifier.fillMaxWidth()) {
        if (d.guides.isNotEmpty()) {
            val labelWidth = with(density) { d.guides.maxOf { measurer.measure(it.second, labelStyle).size.width }.toDp() } + 8.dp
        Canvas(Modifier.width(labelWidth).height(170.dp)) {
                val chartH = size.height - 44.dp.toPx()
                d.guides.forEach { (v, name) ->
                    val t = measurer.measure(name, labelStyle)
                    val y = 22.dp.toPx() + chartH * (1 - (v / d.ceiling!!)).toFloat()
                    drawText(t, topLeft = Offset(0f, y - t.size.height / 2))
                }
            }
        }
        Box(Modifier.weight(1f).horizontalScroll(scroll)) {
            Canvas(Modifier.width(step * n).height(170.dp)) {
                val axisH = 22.dp.toPx()
                val topPad = 22.dp.toPx()
                val chartH = size.height - axisH - topPad
                val all = d.values + (d.second ?: emptyList())
                val lo = d.floor ?: if (d.bars) 0.0 else all.min()
                var hi = d.ceiling ?: all.max()
                if (hi - lo < 1e-6) hi = lo + 1
                val pad = if (d.bars || d.ceiling != null) 0.0 else (hi - lo) * 0.12
                val yLo = if (d.floor != null || d.bars) lo else lo - pad
                val yHi = hi + pad
                fun y(v: Double) = topPad + chartH * (1 - ((v - yLo) / (yHi - yLo)).coerceIn(0.0, 1.0)).toFloat()
                fun x(i: Int) = step.toPx() * (i + 0.5f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
                val grid = if (d.guides.isEmpty()) listOf(0f, 0.5f, 1f).map { topPad + chartH * it } else d.guides.map { y(it.first) }
                for (gy in grid) {
                    drawLine(c.divider, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx(), pathEffect = dash)
                }
                drawLine(c.divider, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 1.dp.toPx())

                if (d.bars) {
                    val bw = step.toPx() * 0.5f
                    d.values.forEachIndexed { i, v ->
                        val top = y(v)
                        val h = (topPad + chartH - top).coerceAtLeast(if (v > 0) 3.dp.toPx() else 0f)
                        drawRoundRect(d.color(v), Offset(x(i) - bw / 2, topPad + chartH - h), Size(bw, h), CornerRadius(4.dp.toPx()))
                    }
                } else {
                    d.second?.let { s ->
                        val p = Path()
                        s.forEachIndexed { i, v -> if (i == 0) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v)) }
                        drawPath(p, c.textTertiary, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash))
                    }
                    val p = Path()
                    d.values.forEachIndexed { i, v -> if (i == 0) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v)) }
                    drawPath(p, d.color(d.values[d.nowIndex.coerceIn(0, n - 1)]), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    d.values.forEachIndexed { i, v -> if (i == d.nowIndex) drawCircle(d.color(v), 4.5.dp.toPx(), Offset(x(i), y(v))) }
                }

                if (d.nowIndex > 0) {
                    drawLine(c.textTertiary, Offset(x(d.nowIndex), topPad), Offset(x(d.nowIndex), topPad + chartH), 1.dp.toPx(), pathEffect = dash)
                }

                val maxI = d.values.indices.maxBy { d.values[it] }
                val minI = d.values.indices.minBy { d.values[it] }
                val over = d.ceiling?.let { top -> d.values.indices.filter { d.values[it] > top } }.orEmpty()
                val marks = if (d.bars) (over + maxI).distinct().filter { d.values[it] > 0 } else listOf(maxI, minI).distinct()
                marks.forEach { i ->
                    val t = measurer.measure(d.format(d.values[i]), valueStyle)
                    val ty = if (d.bars || i == maxI) y(d.values[i]) - t.size.height - 6.dp.toPx() else y(d.values[i]) + 6.dp.toPx()
                    drawText(t, topLeft = Offset((x(i) - t.size.width / 2).coerceIn(0f, size.width - t.size.width), ty.coerceAtLeast(0f)))
                }

                d.times.forEachIndexed { i, ts ->
                    val hour = time.hourOfDay(ts)
                    if (i % 3 == 0 || hour == 0) {
                        val label = if (hour == 0) time.weekday(ts) else time.hour(ts)
                        val t = measurer.measure(label, labelStyle)
                        drawText(t, topLeft = Offset(x(i) - t.size.width / 2, size.height - t.size.height))
                    }
                }
            }
        }
    }
}

@Composable
private fun ScaleBar(bands: List<Band>, value: Double, edges: Boolean = false) {
    val c = Nimbus.colors
    val idx = bands.indexOfLast { value >= it.from }.coerceAtLeast(0)
    val start = bands[idx].from
    val end = bands.getOrNull(idx + 1)?.from ?: (start * 1.5 + 1)
    val within = ((value - start) / (end - start)).coerceIn(0.0, 1.0).toFloat()
    val position = (idx + within) / bands.size
    Column {
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val gap = 3.dp.toPx()
            val w = (size.width - gap * (bands.size - 1)) / bands.size
            bands.forEachIndexed { i, b ->
                drawRoundRect(b.color, Offset(i * (w + gap), 7.dp.toPx()), Size(w, 5.dp.toPx()), CornerRadius(3.dp.toPx()))
            }
            val mx = (size.width * position).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
            drawCircle(c.surface, 8.dp.toPx(), Offset(mx, size.height / 2))
            drawCircle(c.text, 5.dp.toPx(), Offset(mx, size.height / 2))
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            bands.forEachIndexed { i, b ->
                Text(
                    if (edges) b.from.roundToInt().toString() else b.label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == idx) c.text else c.textTertiary,
                    textAlign = if (edges) TextAlign.Start else TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun sheetData(card: HomeCard, bundle: WeatherBundle, now: Long, u: UnitFormatter, time: TimeFormat, palette: app.nimbus.domain.TempPalette): SheetData? {
    val cur = bundle.current
    val hours = bundle.hourly.filter { it.time + 3600 > now }.take(48)
    if (hours.isEmpty()) return null
    val next24 = hours.take(24)
    val times = hours.map { it.time }
    val today = bundle.daily.firstOrNull()
    val days = bundle.daily.filter { it.date + 86400 > now }.take(5)
    fun dayLabel(i: Int, date: Long) = if (i == 0) "Today" else time.weekday(date + 12 * 3600)
    fun peak(sel: (app.nimbus.domain.HourPoint) -> Double) = next24.maxBy(sel)
    fun low(sel: (app.nimbus.domain.HourPoint) -> Double) = next24.minBy(sel)
    return when (card) {
        HomeCard.Wind -> {
            val top = peak { it.windSpeed }
            SheetData(
                "Wind", "${u.windValue(cur.windSpeed)} ${u.windUnit} ${UnitFormatter.direction(cur.windDirection)}",
                times, hours.map { it.windSpeed }, false, { WIND_COLOR }, { "${u.windValue(it)}" },
                listOf(
                    "Gusts now" to u.wind(cur.windGust),
                    "Blowing from" to "${UnitFormatter.direction(cur.windDirection)} ${UnitFormatter.arrow(cur.windDirection)}",
                    "Strongest next 24h" to "${u.wind(top.windSpeed)} at ${time.clock(top.time)}",
                    "Calmest next 24h" to "${u.wind(low { it.windSpeed }.windSpeed)} at ${time.clock(low { it.windSpeed }.time)}",
                ),
                bands = windBands, marker = cur.windSpeed,
                days = days.mapIndexed { i, d -> dayLabel(i, d.date) to u.wind(d.windMax).replace(" ", "\n") },
            )
        }
        HomeCard.Precipitation -> {
            val wettest = peak { it.precipProbability.toDouble() }
            SheetData(
                "Precipitation", u.precip(today?.precipSum ?: 0.0),
                times, hours.map { it.precipitation }, true, { RAIN_COLOR }, { u.precip(it).substringBefore(' ') },
                listOf(
                    "Chance today" to "${today?.precipProbability ?: 0}%",
                    "Next 24 hours" to u.precip(next24.sumOf { it.precipitation }),
                    "Most likely" to "${wettest.precipProbability}% at ${time.clock(wettest.time)}",
                    "Right now" to u.precip(cur.precipitation),
                ),
                bands = rainBands, marker = cur.precipitation,
                days = days.mapIndexed { i, d -> dayLabel(i, d.date) to "${u.precip(d.precipSum).replace(" ", "\n")}\n${d.precipProbability}%" },
                ceiling = RainScale.HOUR_MAX,
                guides = listOf(Intensity.MODERATE to "Moderate", Intensity.HEAVY to "Heavy"),
            )
        }
        HomeCard.Humidity -> SheetData(
            "Humidity", "${cur.humidity}%",
            times, hours.map { it.humidity.toDouble() }, false, { HUMID_COLOR }, { "${it.roundToInt()}%" },
            listOf(
                "Dew point" to u.temp(cur.dewPoint),
                "Highest next 24h" to "${next24.maxOf { it.humidity }}% at ${time.clock(peak { it.humidity.toDouble() }.time)}",
                "Lowest next 24h" to "${next24.minOf { it.humidity }}% at ${time.clock(low { it.humidity.toDouble() }.time)}",
            ),
            bands = humidityBands, marker = cur.humidity.toDouble(), floor = 0.0, ceiling = 100.0,
        )
        HomeCard.Uv -> {
            val top = peak { it.uvIndex }
            val exposed = next24.filter { it.uvIndex >= 3 }
            SheetData(
                "UV index", "${cur.uvIndex.roundToInt()}",
                times, hours.map { it.uvIndex }, true, { WeatherPalette.uv(it) }, { "${it.roundToInt()}" },
                listOf(
                    "Peak" to "${top.uvIndex.roundToInt()} at ${time.clock(top.time)}",
                    "Sun protection" to if (exposed.isEmpty()) "Not needed" else "${time.clock(exposed.first().time)}\u2013${time.clock(exposed.last().time + 3600)}",
                ),
                bands = uvBands, marker = cur.uvIndex,
                days = days.mapIndexed { i, d -> dayLabel(i, d.date) to "${d.uvMax.roundToInt()}" },
            )
        }
        HomeCard.FeelsLike -> {
            val feels = hours.map { it.feelsLike }
            SheetData(
                "Feels like", u.temp(cur.feelsLike),
                times, feels, false, { WeatherPalette.temperature(it, palette) }, { u.temp(it) },
                listOf(
                    "Actual temperature" to u.temp(cur.temperature),
                    "Humidity and wind" to "${cur.humidity}% \u00b7 ${u.wind(cur.windSpeed)}",
                    "Warmest next 24h" to "${u.temp(next24.maxOf { it.feelsLike })} at ${time.clock(peak { it.feelsLike }.time)}",
                    "Coolest next 24h" to "${u.temp(next24.minOf { it.feelsLike })} at ${time.clock(low { it.feelsLike }.time)}",
                ),
                second = hours.map { it.temperature },
                days = days.mapIndexed { i, d -> dayLabel(i, d.date) to "${u.temp(d.tempMax)}\n${u.temp(d.tempMin)}" },
            )
        }
        HomeCard.Pressure -> {
            val past = bundle.past.takeLast(24)
            val series = (past.map { it.pressure } + hours.map { it.pressure }).filter { it > 0 }
            val ago = past.lastOrNull { it.time <= now - 3 * 3600 }?.pressure?.takeIf { it > 0 }
            val diff = ago?.let { cur.pressure - it }
            val trend = when {
                diff == null -> "Not available yet"
                diff >= 1 -> "Rising"
                diff <= -1 -> "Falling"
                else -> "Steady"
            }
            if (series.size < 2) return null
            val offset = (past.size + hours.size) - series.size
            SheetData(
                "Pressure", u.pressure(cur.pressure),
                (past + hours).map { it.time }.drop(offset), series, false, { PRESSURE_COLOR }, { u.pressure(it).substringBefore(' ') },
                listOf(
                    "Last 3 hours" to trend,
                    "Highest next 24h" to u.pressure(next24.maxOf { it.pressure }),
                    "Lowest next 24h" to u.pressure(next24.minOf { it.pressure }),
                ),
                nowIndex = (past.size - offset).coerceAtLeast(0),
                bands = pressureBands, marker = cur.pressure,
            )
        }
        HomeCard.Visibility -> SheetData(
            "Visibility", u.visibility(cur.visibility),
            times, hours.map { it.visibility }, false, { VISIBILITY_COLOR }, { u.visibility(it).substringBefore(' ') },
            listOf(
                "Best next 24h" to "${u.visibility(next24.maxOf { it.visibility })} at ${time.clock(peak { it.visibility }.time)}",
                "Worst next 24h" to "${u.visibility(next24.minOf { it.visibility })} at ${time.clock(low { it.visibility }.time)}",
            ),
            bands = visibilityBands, marker = cur.visibility, floor = 0.0, ceiling = 25_000.0,
        )
        HomeCard.AirQuality -> {
            val air = bundle.air ?: return null
            val aqi = air.europeanAqi ?: return null
            val series = air.hourly.filter { it.time + 3600 > now }.take(48)
            val n24 = series.take(24)
            fun ug(v: Double?) = v?.let { "${it.roundToInt()} \u00b5g/m\u00b3" }
            SheetData(
                "Air quality", "$aqi \u00b7 ${europeanAqiLabel(aqi)}",
                series.map { it.time }, series.map { it.europeanAqi.toDouble() }, false, { WeatherPalette.aqi(it.roundToInt()) }, { "${it.roundToInt()}" },
                listOfNotNull(
                    "European AQI" to "$aqi",
                    air.usAqi?.let { "US AQI" to "$it" },
                    n24.maxByOrNull { it.europeanAqi }?.let { "Worst next 24h" to "${it.europeanAqi} (${europeanAqiLabel(it.europeanAqi)}) at ${time.clock(it.time)}" },
                    n24.minByOrNull { it.europeanAqi }?.let { "Best next 24h" to "${it.europeanAqi} (${europeanAqiLabel(it.europeanAqi)}) at ${time.clock(it.time)}" },
                ),
                bands = aqiBands, marker = aqi.toDouble(), floor = 0.0,
                extra = { PollutantBars(air) },
            )
        }
        HomeCard.Pollen -> {
            val air = bundle.air ?: return null
            if (air.pollen.isEmpty()) return null
            val series = air.hourly.filter { it.time + 3600 > now }.take(48)
            val levels = POLLEN_TYPES.mapNotNull { t -> air.pollen[t.name]?.let { t to it } }
            val driver = levels.filter { (t, v) -> pollenLevel(t, v) > 0 }.maxByOrNull { (t, v) -> pollenLevel(t, v) * 1e6 + v / t.thresholds[1] }
            val topLevel = levels.maxOfOrNull { (t, v) -> pollenLevel(t, v) } ?: 0
            SheetData(
                "Pollen", POLLEN_LEVELS[topLevel],
                series.map { it.time }, series.map { it.pollen }, false, { POLLEN_COLOR }, { "${it.roundToInt()}" },
                listOfNotNull(
                    driver?.let { (t, v) -> "Main allergen" to "${t.name} \u00b7 ${v.roundToInt()} grains/m\u00b3" },
                    series.take(24).maxByOrNull { it.pollen }?.takeIf { it.pollen > 0 }?.let { "Highest next 24h" to "${it.pollen.roundToInt()} grains/m\u00b3 at ${time.clock(it.time)}" },
                ),
                extra = { PollenBars(air.pollen, bundle.place.latitude >= 0) },
            )
        }
        else -> null
    }
}

private val pollutants = listOf(
    "PM2.5" to listOf(0, 10, 20, 25, 50, 75),
    "PM10" to listOf(0, 20, 40, 50, 100, 150),
    "Ozone" to listOf(0, 50, 100, 130, 240, 380),
    "Nitrogen dioxide" to listOf(0, 40, 90, 120, 230, 340),
)

@Composable
private fun PollutantBars(air: app.nimbus.domain.AirQuality) {
    val c = Nimbus.colors
    val values = mapOf("PM2.5" to air.pm25, "PM10" to air.pm10, "Ozone" to air.ozone, "Nitrogen dioxide" to air.no2)
    Column {
        pollutants.forEach { (name, edges) ->
            val v = values[name] ?: return@forEach
            val bands = aqiBands.mapIndexed { i, b -> Band(b.label, edges[i].toDouble(), b.color) }
            val level = bands.indexOfLast { v >= it.from }.coerceAtLeast(0)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(name, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                Text("${v.roundToInt()} \u00b5g/m\u00b3 \u00b7 ${bands[level].label}", style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
            Spacer(Modifier.height(4.dp))
            ScaleBar(bands, v, edges = true)
        }
    }
}

private val POLLEN_COLOR = Color(0xFFE8B931)

@Composable
private fun PollenBars(pollen: Map<String, Double>, northern: Boolean) {
    val c = Nimbus.colors
    Column {
        POLLEN_TYPES.forEach { t ->
            val v = pollen[t.name] ?: return@forEach
            val level = pollenLevel(t, v)
            val colors = listOf(WeatherPalette.aqi(10), WeatherPalette.aqi(50), WeatherPalette.aqi(70), WeatherPalette.aqi(90))
            val bands = listOf("Low", "Moderate", "High", "V. high").mapIndexed { i, l -> Band(l, t.thresholds[i].toDouble(), colors[i]) }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(t.name, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    Text(
                        t.group.label + if (northern) " \u00b7 season ${t.season}" else "",
                        style = MaterialTheme.typography.labelSmall, color = c.textTertiary,
                    )
                }
                Text("${v.roundToInt()} grains/m\u00b3 \u00b7 ${POLLEN_LEVELS[level]}", style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
            Spacer(Modifier.height(4.dp))
            ScaleBar(bands, v, edges = true)
        }
    }
}

private val aqiBands = listOf(
    Band("Good", 0.0, WeatherPalette.aqi(10)), Band("Fair", 20.0, WeatherPalette.aqi(30)), Band("Moderate", 40.0, WeatherPalette.aqi(50)),
    Band("Poor", 60.0, WeatherPalette.aqi(70)), Band("V. poor", 80.0, WeatherPalette.aqi(90)), Band("Extreme", 100.0, WeatherPalette.aqi(120)),
)

private val WIND_COLOR = Color(0xFF22B8A0)
private val RAIN_COLOR = Color(0xFF3D86DA)
private val HUMID_COLOR = Color(0xFF5EA2F0)
private val PRESSURE_COLOR = Color(0xFF8DA2C0)
private val VISIBILITY_COLOR = Color(0xFF9AA7B5)

private val windBands = listOf(
    Band("Calm", 0.0, Color(0xFF8A93A0)), Band("Light", 2.0, Color(0xFF8FE6D2)), Band("Moderate", 20.0, Color(0xFF22B8A0)),
    Band("Strong", 39.0, Color(0xFF0E7F86)), Band("Gale", 62.0, Color(0xFF7C5CD6)), Band("Storm", 89.0, Color(0xFFB03A6E)),
)
private val rainBands = listOf(
    Band("None", 0.0, Color(0xFF8A93A0)), Band("Light", 0.1, Color(0xFF8FD0FF)), Band("Moderate", 2.5, Color(0xFF3D86DA)),
    Band("Heavy", 7.6, Color(0xFF1F4FB8)), Band("Violent", 50.0, Color(0xFF7C3AED)),
)
private val humidityBands = listOf(
    Band("Dry", 0.0, Color(0xFFE8B931)), Band("Comfortable", 30.0, Color(0xFF5DB075)),
    Band("Humid", 60.0, Color(0xFF5EA2F0)), Band("Very humid", 80.0, Color(0xFF3D86DA)),
)
private val uvBands = listOf(
    Band("Low", 0.0, Color(0xFF5DB075)), Band("Moderate", 3.0, Color(0xFFE8B931)), Band("High", 6.0, Color(0xFFF28C28)),
    Band("Very high", 8.0, Color(0xFFE5484D)), Band("Extreme", 11.0, Color(0xFF9B59D0)),
)
private val pressureBands = listOf(
    Band("Low", 0.0, Color(0xFF5EA2F0)), Band("Normal", 1005.0, Color(0xFF8FE6D2)), Band("High", 1022.0, Color(0xFFB4C2D4)),
)
private val visibilityBands = listOf(
    Band("Fog", 0.0, Color(0xFF8A93A0)), Band("Mist", 1000.0, Color(0xFFB4C2D4)),
    Band("Haze", 4000.0, Color(0xFF8FD0FF)), Band("Clear", 10000.0, Color(0xFF5EA2F0)),
)
