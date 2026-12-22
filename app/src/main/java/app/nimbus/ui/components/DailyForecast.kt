package app.nimbus.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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

/** Five- or ten-day forecast: Dark Sky's range bars on a shared scale, with tap-to-expand details. */
@Composable
fun DailyCard(bundle: WeatherBundle, now: Long, tenDays: Boolean, onTenDays: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val f = LocalFormats.current
    val time = f.time(bundle)
    val days = bundle.daily.take(if (tenDays) 10 else 5)
    if (days.isEmpty()) return
    val lo = days.minOf { it.tempMin }
    val hi = days.maxOf { it.tempMax }
    var expanded by rememberSaveable(bundle.place.id) { mutableIntStateOf(-1) }
    NimbusCard(modifier, padding = 0.dp) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp)) {
            SectionLabel("Next ${days.size} days")
        }
        days.forEachIndexed { i, day ->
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
