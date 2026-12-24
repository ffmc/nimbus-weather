package app.nimbus.ui.components

import app.nimbus.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import app.nimbus.ui.icons.rememberIconPainter
import app.nimbus.domain.lineYs
import app.nimbus.domain.UnitSystem
import app.nimbus.domain.RainScale
import app.nimbus.domain.Intensity
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.Condition
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.theme.Inter
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.LocalTempPalette
import app.nimbus.ui.theme.WeatherPalette

private val COLUMN = 58.dp
private val GUIDE_START = 12.dp

private data class Run(val start: Int, val end: Int, val condition: Condition)

/**
 * 24-hour timeline: a weather icon per hour, a smooth temperature curve, rain bars on a fixed
 * scale, chance of precipitation, wind and the hour, in one horizontally scrolling canvas.
 */
@Composable
fun HourlyCard(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val upcoming = bundle.copy(hourly = bundle.hourly.filter { it.time + 3600 > now })
    if (upcoming.hourly.isEmpty()) return
    NimbusCard(modifier.fillMaxWidth(), padding = 0.dp) {
        Spacer(Modifier.height(16.dp))
        SectionLabel("Next 24 hours", Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(8.dp))
        HourlyTimeline(upcoming)
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun HourlyTimeline(bundle: WeatherBundle, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val f = LocalFormats.current
    val time = f.time(bundle)
    val hours = bundle.hourly.take(24)
    if (hours.isEmpty()) return
    val palette = LocalTempPalette.current
    val measurer = rememberTextMeasurer()
    val icons = rememberIconPainter()
    val runLabel = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = c.textSecondary)
    val tempStyle = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.text)
    val popStyle = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = c.precip)
    val popLowStyle = popStyle.copy(color = c.textTertiary)
    val windStyle = TextStyle(fontFamily = Inter, fontSize = 11.sp, color = c.textSecondary)
    val amountStyle = TextStyle(fontFamily = Inter, fontSize = 10.sp, color = c.precip)
    val hourStyle = TextStyle(fontFamily = Inter, fontSize = 12.sp, color = c.textSecondary)
    val dayStyle = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text)

    // Runs of the same condition, named above their first hour.
    val runs = remember(bundle.fetchedAt, hours.firstOrNull()?.time, hours.size) {
        val out = mutableListOf<Run>()
        var start = 0
        for (i in 1..hours.size) {
            if (i == hours.size || hours[i].condition != hours[start].condition) {
                out += Run(start, i, hours[start].condition)
                start = i
            }
        }
        out
    }
    val temps = hours.map { f.units.tempValue(it.temperature) }
    val minRange = if (f.units.system == UnitSystem.Imperial) 9.0 else 5.0
    val density = LocalDensity.current
    val larger = (density.fontScale - 1f).coerceAtLeast(0f)
    // Extra room for larger fonts: above the curve and above the rain lane.
    val curveExtra = (20 * larger).dp
    val laneExtra = (30 * larger).dp
    val column = COLUMN * (1f + larger)
    // Without rain in the whole day there is no chart, and the rows move up.
    val wet = hours.any { it.precipitation > 0 }
    val laneBase = if (wet) 150.dp + laneExtra else 100.dp + curveExtra
    val popY = laneBase + 6.dp
    val windY = laneBase + 24.dp + (8 * larger).dp
    val timeY = laneBase + 46.dp + (16 * larger).dp
    val height = laneBase + 68.dp + (20 * larger).dp
    val popIcon = painterResource(R.drawable.ic_rain)
    val windIcon = painterResource(R.drawable.ic_wind)
    val laneArea = 42.dp
    val guideStyle = TextStyle(fontFamily = Inter, fontSize = 10.sp, color = c.textTertiary)
    val guides = listOf(Intensity.MODERATE to "Moderate", Intensity.HEAVY to "Heavy")

    val labelWidth = if (wet) with(density) { guides.maxOf { measurer.measure(it.second, guideStyle).size.width }.toDp() } else 14.dp
    val guideWidth = labelWidth + GUIDE_START + 12.dp

    Row(modifier) {
        // Outside the scrolling canvas, so the scale stays readable at any hour.
        Canvas(Modifier.width(guideWidth).height(height)) {
            if (wet) guides.forEach { (mm, name) ->
                val t = measurer.measure(name, guideStyle)
                val y = laneBase.toPx() - RainScale.fraction(mm, RainScale.HOUR_MAX) * laneArea.toPx()
                drawText(t, topLeft = Offset(size.width - t.size.width - 8.dp.toPx(), y - t.size.height / 2))
            }
            val icon = 14.dp.toPx()
            listOf(Triple(popIcon, popY, c.precip), Triple(windIcon, windY, c.textSecondary)).forEach { (painter, y, tint) ->
                translate(size.width - icon - 8.dp.toPx(), y.toPx() + 1.dp.toPx()) {
                    with(painter) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(tint)) }
                }
            }
        }
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Canvas(Modifier.width(column * hours.size + 12.dp).height(height)) {
                val pad = 6.dp.toPx()
                val col = column.toPx()
                translate(left = pad) {
                    val totalW = col * hours.size
                    val iconSize = 26.dp.toPx()

                    runs.forEach { (s, e, cond) ->
                        val label = measurer.measure(cond.label, runLabel)
                        if (label.size.width < (e - s) * col - 4.dp.toPx()) {
                            drawText(label, topLeft = Offset(s * col + 2.dp.toPx(), 2.dp.toPx()))
                        }
                    }
                    hours.forEachIndexed { i, h ->
                        translate(i * col + (col - iconSize) / 2, 18.dp.toPx()) {
                            drawIntoCanvas { icons.draw(it.nativeCanvas, iconSize, iconSize, h.condition, h.isDay) }
                        }
                    }

                    // Temperature curve.
                    val ys = lineYs(listOf(temps.map { it.toDouble() }), 68.dp.toPx() + curveExtra.toPx(), 94.dp.toPx() + curveExtra.toPx(), minRange)[0]
                    val pts = ys.mapIndexed { i, y -> Offset(i * col + col / 2, y) }
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) {
                            val p0 = pts.getOrElse(i - 2) { pts[i - 1] }
                            val p1 = pts[i - 1]
                            val p2 = pts[i]
                            val p3 = pts.getOrElse(i + 1) { p2 }
                            cubicTo(
                                p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6,
                                p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6,
                                p2.x, p2.y,
                            )
                        }
                    }
                    val gradient = Brush.horizontalGradient(
                        hours.map { WeatherPalette.temperature(it.temperature, palette) }.let { if (it.size == 1) it + it else it },
                        startX = 0f, endX = totalW,
                    )
                    drawPath(path, gradient, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                    pts.forEachIndexed { i, p ->
                        drawCircle(c.surface, 4.dp.toPx(), p)
                        drawCircle(WeatherPalette.temperature(hours[i].temperature, palette), 2.5.dp.toPx(), p)
                        val t = measurer.measure("${temps[i]}°", tempStyle)
                        drawText(t, topLeft = Offset(p.x - t.size.width / 2 + 2.dp.toPx(), p.y - t.size.height - 6.dp.toPx()))
                    }

                    if (wet) {
                        // Rain amount bars on a fixed scale, each wet hour labelled.
                        val base = laneBase.toPx()
                        drawLine(c.divider, Offset(0f, base), Offset(totalW, base), 1.dp.toPx())
                        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
                        guides.forEach { (mm, _) ->
                            val y = base - RainScale.fraction(mm, RainScale.HOUR_MAX) * laneArea.toPx()
                            drawLine(c.divider, Offset(0f, y), Offset(totalW, y), 1.dp.toPx(), pathEffect = dash)
                        }
                        hours.forEachIndexed { i, h ->
                            if (h.precipitation <= 0) return@forEachIndexed
                            val bh = RainScale.barHeight(h.precipitation, RainScale.HOUR_MAX, laneArea.toPx(), 1.dp.toPx())
                            val bw = 22.dp.toPx()
                            val cx = i * col + col / 2
                            drawRoundRect(c.precip, Offset(cx - bw / 2, base - bh), Size(bw, bh), CornerRadius(minOf(4.dp.toPx(), bh / 2)))
                            val t = measurer.measure(f.units.precip(h.precipitation).substringBefore(' '), amountStyle)
                            drawText(t, topLeft = Offset(cx - t.size.width / 2, base - bh - t.size.height - 1.dp.toPx()))
                        }
                    }

                    // Hour labels (day name at midnight), chance of precipitation and wind.
                    hours.forEachIndexed { i, h ->
                        val cx = i * col + col / 2
                        val pop = measurer.measure("${h.precipProbability}%", if (h.precipProbability >= 20) popStyle else popLowStyle)
                        drawText(pop, topLeft = Offset(cx - pop.size.width / 2, popY.toPx()))
                        val wind = measurer.measure("${UnitFormatter.arrow(h.windDirection)} ${f.units.wind(h.windSpeed)}", windStyle)
                        drawText(wind, topLeft = Offset(cx - wind.size.width / 2, windY.toPx()))
                        val midnight = time.hourOfDay(h.time) == 0
                        val label = when {
                            i == 0 -> "Now"
                            midnight -> time.weekday(h.time)
                            else -> time.hour(h.time)
                        }
                        val t = measurer.measure(label, if (midnight || i == 0) dayStyle else hourStyle)
                        drawText(t, topLeft = Offset(cx - t.size.width / 2, timeY.toPx()))
                        if (midnight && i > 0) {
                            drawLine(
                                c.divider, Offset(i * col, 40.dp.toPx()), Offset(i * col, height.toPx() - 4.dp.toPx()),
                                1.dp.toPx(),
                            )
                        }
                    }
                }
            }
        }
    }
}
