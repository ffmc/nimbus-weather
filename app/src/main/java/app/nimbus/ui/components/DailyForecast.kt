package app.nimbus.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import app.nimbus.domain.lineYs
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import app.nimbus.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.nimbus.domain.DayPoint
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.icons.WeatherIcon
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.LocalTempPalette
import app.nimbus.ui.theme.WeatherPalette

/** Five- or ten-day forecast: range bars on a shared scale, with tap-to-expand details. */
@Composable
fun DailyCard(bundle: WeatherBundle, now: Long, tenDays: Boolean, onTenDays: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val f = LocalFormats.current
    val time = f.time(bundle)
    val days = bundle.daily.take(if (tenDays) 10 else 5)
    if (days.isEmpty()) return
    val lo = days.minOf { it.tempMin }
    val hi = days.maxOf { it.tempMax }
    var expanded by rememberSaveable(bundle.place.id) { mutableIntStateOf(-1) }
    var line by rememberSaveable { mutableStateOf(false) }
    NimbusCard(modifier, padding = 0.dp) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Next ${days.size} days", Modifier.weight(1f))
            ViewPill(R.drawable.ic_view_list, R.drawable.ic_view_line, second = line, onChange = { line = it }, description = "Switch between list and line view")
        }
        if (line) DayLines(days, bundle.current.temperature, now, time)
        else days.forEachIndexed { i, day ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = Nimbus.colors.divider)
            DayRow(
                day = day,
                label = time.relativeDay(day.date + 12 * 3600, now),
                dayNumber = time.dayOfMonth(day.date + 12 * 3600),
                lo = lo,
                hi = hi,
                currentTemp = if (i == 0) bundle.current.temperature else null,
                expanded = expanded == i,
                onClick = { expanded = if (expanded == i) -1 else i },
            )
            AnimatedVisibility(
                expanded == i,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                DayDetails(day, f.units, time.clock(day.sunrise), time.clock(day.sunset))
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = Nimbus.colors.divider)
        Text(
            if (tenDays) "Show 5 days" else "Show 10 days",
            style = MaterialTheme.typography.labelLarge,
            color = Nimbus.colors.precip,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable { onTenDays(!tenDays) }.padding(vertical = 14.dp),
        )
    }
}

@Composable
private fun DayRow(
    day: DayPoint,
    label: String,
    dayNumber: Int,
    lo: Double,
    hi: Double,
    currentTemp: Double?,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val c = Nimbus.colors
    val units = LocalFormats.current.units
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(56.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = c.text)
            Text("$dayNumber", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        WeatherIcon(day.condition, isDay = true, modifier = Modifier.size(30.dp), animated = false)
        Text(
            if (day.precipProbability >= 10) "${day.precipProbability}%" else "",
            style = MaterialTheme.typography.labelMedium,
            color = c.precip,
            modifier = Modifier.width(42.dp),
            textAlign = TextAlign.Center,
        )
        Text(
            units.temp(day.tempMin),
            style = MaterialTheme.typography.bodyLarge,
            color = c.textSecondary,
            modifier = Modifier.width(38.dp),
            textAlign = TextAlign.End,
        )
        RangeBar(day.tempMin, day.tempMax, lo, hi, currentTemp, Modifier.weight(1f).height(20.dp).padding(horizontal = 10.dp))
        Text(
            units.temp(day.tempMax),
            style = MaterialTheme.typography.bodyLarge,
            color = c.text,
            modifier = Modifier.width(34.dp),
        )
        Canvas(Modifier.size(12.dp).graphicsLayer { rotationZ = chevron }) {
            val w = size.width
            val stroke = 1.6.dp.toPx()
            drawLine(c.textTertiary, Offset(w * 0.15f, w * 0.35f), Offset(w * 0.5f, w * 0.7f), stroke)
            drawLine(c.textTertiary, Offset(w * 0.5f, w * 0.7f), Offset(w * 0.85f, w * 0.35f), stroke)
        }
    }
}

/** A min–max bar placed on the week's overall range, coloured by temperature. */
@Composable
fun RangeBar(min: Double, max: Double, lo: Double, hi: Double, current: Double?, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val palette = LocalTempPalette.current
    Canvas(modifier) {
        val h = 6.dp.toPx()
        val y = (size.height - h) / 2
        val span = (hi - lo).coerceAtLeast(1.0)
        fun x(t: Double) = ((t - lo) / span * size.width).toFloat()
        drawRoundRect(c.divider, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
        val x0 = x(min)
        val x1 = maxOf(x(max), x0 + h)
        drawRoundRect(
            Brush.horizontalGradient(
                listOf(WeatherPalette.temperature(min, palette), WeatherPalette.temperature(max, palette)),
                startX = x0, endX = x1,
            ),
            Offset(x0, y), Size(x1 - x0, h), CornerRadius(h / 2),
        )
        if (current != null) {
            val cx = x(current.coerceIn(min, max))
            drawCircle(c.surface, h * 0.9f, Offset(cx, size.height / 2))
            drawCircle(c.text, h * 0.55f, Offset(cx, size.height / 2))
        }
    }
}

@Composable
private fun DayDetails(day: DayPoint, units: UnitFormatter, sunrise: String, sunset: String) {
    val c = Nimbus.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf(
            R.drawable.ic_precip to units.precip(day.precipSum),
            R.drawable.ic_wind to "${units.wind(day.windMax)} ${UnitFormatter.direction(day.windDirection)}",
            R.drawable.ic_uv to "${day.uvMax.toInt()}",
            R.drawable.ic_sunrise to "$sunrise–$sunset",
        ).forEach { (icon, v) ->
            Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(v, style = MaterialTheme.typography.bodySmall, color = c.text, maxLines = 1)
            }
        }
    }
}

private val DAY_COLUMN = 84.dp

/** Called with true while a finger is on a sideways-scrolling chart, so the home pager does not also take the swipe. */
val LocalPagerLock = androidx.compose.runtime.compositionLocalOf<(Boolean) -> Unit> { {} }

/** Highs and lows as two temperature lines, one column per day, scrolling sideways. */
@Composable
private fun DayLines(days: List<DayPoint>, currentTemp: Double, now: Long, time: app.nimbus.domain.TimeFormat) {
    val c = Nimbus.colors
    val units = LocalFormats.current.units
    val palette = LocalTempPalette.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val icons = app.nimbus.ui.icons.rememberIconPainter()
    val density = LocalDensity.current
    val larger = (density.fontScale - 1f).coerceAtLeast(0f)
    val column = DAY_COLUMN * (1f + larger)
    val height = 226.dp + (40 * larger).dp
    val dayStyle = androidx.compose.ui.text.TextStyle(fontFamily = app.nimbus.ui.theme.Inter, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = c.text)
    val numberStyle = androidx.compose.ui.text.TextStyle(fontFamily = app.nimbus.ui.theme.Inter, fontSize = 11.sp, color = c.textSecondary)
    val highStyle = androidx.compose.ui.text.TextStyle(fontFamily = app.nimbus.ui.theme.Inter, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = c.text)
    val lowStyle = highStyle.copy(color = c.textSecondary)
    val popStyle = androidx.compose.ui.text.TextStyle(fontFamily = app.nimbus.ui.theme.Inter, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = c.precip)
    val highs = days.map { units.tempValue(it.tempMax).toDouble() }
    val lows = days.map { units.tempValue(it.tempMin).toDouble() }
    val minRange = if (units.system == app.nimbus.domain.UnitSystem.Imperial) 9.0 else 5.0
    val lock = LocalPagerLock.current
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { lock(false) } }
    Box(
        Modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    lock(true)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    lock(false)
                }
            }
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 12.dp),
    ) {
        Canvas(Modifier.width(column * days.size + 12.dp).height(height)) {
            val col = column.toPx()
            translate(left = 6.dp.toPx()) {
                val iconSize = 30.dp.toPx()
                val top = 100.dp.toPx() + 30.dp.toPx() * larger
                val bottom = 158.dp.toPx() + 40.dp.toPx() * larger
                val ys = lineYs(listOf(highs, lows), top, bottom, minRange)
                listOf(ys[0] to days.map { it.tempMax }, ys[1] to days.map { it.tempMin }).forEachIndexed { line, (y, temps) ->
                    val pts = y.mapIndexed { i, v -> Offset(i * col + col / 2, v) }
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
                    val colors = temps.map { WeatherPalette.temperature(it, palette) }
                    val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                    if (pts.size == 1) drawCircle(colors[0], 2.5.dp.toPx(), pts[0])
                    else drawPath(path, Brush.horizontalGradient(colors, startX = pts.first().x, endX = pts.last().x), style = stroke)
                    pts.forEachIndexed { i, p ->
                        drawCircle(c.surface, 4.dp.toPx(), p)
                        drawCircle(colors[i], 2.5.dp.toPx(), p)
                        val t = measurer.measure(units.temp(temps[i]), if (line == 0) highStyle else lowStyle)
                        val ty = if (line == 0) p.y - t.size.height - 7.dp.toPx() else p.y + 7.dp.toPx()
                        drawText(t, topLeft = Offset(p.x - t.size.width / 2, ty))
                    }
                }
                days.forEachIndexed { i, day ->
                    val cx = i * col + col / 2
                    val at = day.date + 12 * 3600
                    val name = measurer.measure(time.relativeDay(at, now), dayStyle)
                    drawText(name, topLeft = Offset(cx - name.size.width / 2, 6.dp.toPx()))
                    val number = measurer.measure("${time.dayOfMonth(at)}", numberStyle)
                    drawText(number, topLeft = Offset(cx - number.size.width / 2, 6.dp.toPx() + name.size.height))
                    translate(cx - iconSize / 2, 50.dp.toPx()) {
                        drawIntoCanvas { icons.draw(it.nativeCanvas, iconSize, iconSize, day.condition, true) }
                    }
                    if (day.precipProbability >= 10) {
                        val pop = measurer.measure("${day.precipProbability}%", popStyle)
                        drawText(pop, topLeft = Offset(cx - pop.size.width / 2, height.toPx() - pop.size.height - 8.dp.toPx()))
                    }
                    if (i > 0) drawLine(c.divider, Offset(i * col, 6.dp.toPx()), Offset(i * col, height.toPx() - 8.dp.toPx()), 1.dp.toPx())
                }
            }
        }
    }
}
