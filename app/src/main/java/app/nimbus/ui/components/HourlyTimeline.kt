package app.nimbus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.Condition
import app.nimbus.domain.Summary
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.theme.Inter
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.LocalTempPalette
import app.nimbus.ui.theme.WeatherPalette

private val COLUMN = 58.dp

private data class Run(val start: Int, val end: Int, val condition: Condition, val day: Boolean)

/**
 * 24-hour timeline: a condition band (Dark Sky's signature strip), a smooth
 * temperature curve, chance of precipitation, wind and the hour, all in one horizontally
 * scrolling canvas.
 */
@Composable
fun HourlyCard(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val f = LocalFormats.current
    val time = f.time(bundle)
    val upcoming = bundle.copy(hourly = bundle.hourly.filter { it.time + 3600 > now })
    NimbusCard(modifier, padding = 0.dp) {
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
    val bandLabel = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = c.textSecondary)
    val tempStyle = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.text)
    val popStyle = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = c.precip)
    val popLowStyle = popStyle.copy(color = c.textTertiary)
    val windStyle = TextStyle(fontFamily = Inter, fontSize = 11.sp, color = c.textSecondary)
    val amountStyle = TextStyle(fontFamily = Inter, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = c.precip)
    val hourStyle = TextStyle(fontFamily = Inter, fontSize = 12.sp, color = c.textSecondary)
    val dayStyle = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text)

    // Runs of the same condition, for the band and its labels.
    val runs = remember(bundle.fetchedAt, hours.firstOrNull()?.time, hours.size) {
        val out = mutableListOf<Run>()
        var start = 0
        for (i in 1..hours.size) {
            if (i == hours.size || hours[i].condition != hours[start].condition || hours[i].isDay != hours[start].isDay) {
                out += Run(start, i, hours[start].condition, hours[start].isDay)
                start = i
            }
        }
        out
    }
    val temps = hours.map { f.units.tempValue(it.temperature) }
    val tMin = temps.min()
    val tMax = temps.max()

    Box(modifier.horizontalScroll(rememberScrollState())) {
        Canvas(Modifier.width(COLUMN * hours.size + 24.dp).height(206.dp)) {
            val pad = 12.dp.toPx()
            val col = COLUMN.toPx()
            translate(left = pad) {
                val totalW = col * hours.size

                // Condition band with labels for runs long enough to fit one.
                val bandY = 22.dp.toPx()
                val bandH = 8.dp.toPx()
                clipRect(0f, bandY, totalW, bandY + bandH) {
                    drawRoundRect(c.divider, Offset(0f, bandY), Size(totalW, bandH), CornerRadius(bandH / 2))
                }
                runs.forEach { (s, e, cond, day) ->
                    val x0 = s * col + 1f
                    val w = (e - s) * col - 2f
                    drawRoundRect(WeatherPalette.band(cond, day), Offset(x0, bandY), Size(w, bandH), CornerRadius(bandH / 2))
                    val label = measurer.measure(cond.label, bandLabel)
                    if (label.size.width < w - 4.dp.toPx()) {
                        drawText(label, topLeft = Offset(x0 + 2.dp.toPx(), 2.dp.toPx()))
                    }
                }

                // Temperature curve.
                val curveTop = 66.dp.toPx()
                val curveBottom = 92.dp.toPx()
                fun y(t: Int) = if (tMax == tMin) (curveTop + curveBottom) / 2 else
                    curveBottom - (t - tMin).toFloat() / (tMax - tMin) * (curveBottom - curveTop)
                val pts = temps.mapIndexed { i, t -> Offset(i * col + col / 2, y(t)) }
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
                    hours.map { WeatherPalette.temperature(it.temperature, palette) },
                    startX = 0f, endX = totalW,
                )
                drawPath(path, gradient, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                pts.forEachIndexed { i, p ->
                    drawCircle(c.surface, 4.dp.toPx(), p)
                    drawCircle(WeatherPalette.temperature(hours[i].temperature, palette), 2.5.dp.toPx(), p)
                    val t = measurer.measure("${temps[i]}°", tempStyle)
                    drawText(t, topLeft = Offset(p.x - t.size.width / 2 + 2.dp.toPx(), p.y - t.size.height - 6.dp.toPx()))
                }

                // Rain amount bars with the amount on the tallest ones.
                val laneBase = 134.dp.toPx()
                val laneMax = 26.dp.toPx()
                drawLine(c.divider, Offset(0f, laneBase), Offset(totalW, laneBase), 1.dp.toPx())
                hours.forEachIndexed { i, h ->
                    if (h.precipitation <= 0) return@forEachIndexed
                    val bh = maxOf(4.dp.toPx(), (h.precipitation / 4.0).coerceAtMost(1.0).toFloat() * laneMax)
                    val bw = 22.dp.toPx()
                    val cx = i * col + col / 2
                    drawRoundRect(c.precip, Offset(cx - bw / 2, laneBase - bh - 1.dp.toPx()), Size(bw, bh), CornerRadius(4.dp.toPx()))
                    if (bh > 14.dp.toPx()) {
                        val t = measurer.measure(f.units.precip(h.precipitation).substringBefore(' '), amountStyle)
                        drawText(t, topLeft = Offset(cx - t.size.width / 2, laneBase - bh - 1.dp.toPx() - t.size.height - 1.dp.toPx()))
                    }
                }

                // Hour labels (day name at midnight), chance of precipitation and wind.
                hours.forEachIndexed { i, h ->
                    val cx = i * col + col / 2
                    val pop = measurer.measure("${h.precipProbability}%", if (h.precipProbability >= 20) popStyle else popLowStyle)
                    drawText(pop, topLeft = Offset(cx - pop.size.width / 2, 164.dp.toPx()))
                    val wind = measurer.measure("${UnitFormatter.arrow(h.windDirection)} ${f.units.wind(h.windSpeed)}", windStyle)
                    drawText(wind, topLeft = Offset(cx - wind.size.width / 2, 184.dp.toPx()))
                    val midnight = time.hourOfDay(h.time) == 0
                    val label = when {
                        i == 0 -> "Now"
                        midnight -> time.weekday(h.time)
                        else -> time.hour(h.time)
                    }
                    val t = measurer.measure(label, if (midnight || i == 0) dayStyle else hourStyle)
                    drawText(t, topLeft = Offset(cx - t.size.width / 2, 146.dp.toPx()))
                    if (midnight && i > 0) {
                        drawLine(
                            c.divider, Offset(i * col, 40.dp.toPx()), Offset(i * col, 202.dp.toPx()),
                            1.dp.toPx(),
                        )
                    }
                }
            }
        }
    }
}
