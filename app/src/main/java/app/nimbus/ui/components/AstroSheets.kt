package app.nimbus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nimbus.domain.Astro
import app.nimbus.domain.MoonPhase
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.theme.Nimbus
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

private val NIGHT = Color(0xFF1B2A4A)
private val TWILIGHT = Color(0xFF5468A0)
private val GOLDEN = Color(0xFFF2A93B)
private val DAYLIGHT = Color(0xFFF7D774)

private fun duration(seconds: Long): String = "${seconds / 3600}h ${seconds % 3600 / 60}m"

@Composable
private fun FactRows(facts: List<Pair<String, String>>) {
    val c = Nimbus.colors
    facts.forEachIndexed { i, (k, v) ->
        if (i > 0) HorizontalDivider(color = c.divider)
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
            Text(k, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
            Text(v, style = MaterialTheme.typography.bodyMedium, color = c.text, textAlign = TextAlign.End, modifier = Modifier.weight(1.3f))
        }
    }
}

@Composable
fun SunSheetContent(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val time = LocalFormats.current.time(bundle)
    val lat = bundle.place.latitude
    val lon = bundle.place.longitude
    val dayStart = Astro.dayStart(now, bundle.utcOffsetSeconds)
    val sun = remember(dayStart, lat, lon) { Astro.sunDay(dayStart, lat, lon) }
    val yesterday = remember(dayStart, lat, lon) { Astro.sunDay(dayStart - 86400, lat, lon) }
    val altitudes = remember(dayStart, lat, lon) { List(144) { Astro.sunAltitude(dayStart + it * 600L, lat, lon) } }
    val length = sun.lengthSeconds
    val before = yesterday.lengthSeconds

    Column(modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
        SectionLabel("Sun")
        Spacer(Modifier.height(4.dp))
        Text(
            length?.let { duration(it) } ?: if (sun.noonAltitude > -0.833) "Sun stays up" else "Sun stays down",
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 44.sp, lineHeight = 48.sp), color = c.text,
        )
        if (length != null && before != null) {
            val delta = length - before
            Text(
                when {
                    abs(delta) < 1 -> "Same as yesterday"
                    else -> "${if (abs(delta) >= 60) "${abs(delta) / 60}m " else ""}${abs(delta) % 60}s ${if (delta > 0) "longer" else "shorter"} than yesterday"
                },
                style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
            )
        }
        Spacer(Modifier.height(18.dp))
        Canvas(Modifier.fillMaxWidth().height(30.dp)) {
            val w = size.width
            val seg = w / altitudes.size
            val shape = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, size.height, CornerRadius(8.dp.toPx()))) }
            clipPath(shape) {
                altitudes.forEachIndexed { i, a ->
                    val color = when {
                        a < -6 -> NIGHT
                        a < -0.833 -> TWILIGHT
                        a < 6 -> GOLDEN
                        else -> DAYLIGHT
                    }
                    drawRect(color, Offset(i * seg, 0f), Size(seg + 1f, size.height))
                }
            }
            if (now in dayStart until dayStart + 86400) {
                val x = (now - dayStart) / 86400f * w
                drawCircle(Color.White, 6.dp.toPx(), Offset(x, size.height / 2))
                drawCircle(Color(0xFF222222), 3.dp.toPx(), Offset(x, size.height / 2))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf(0, 6, 12, 18).forEach { h ->
                Text(
                    time.hour(dayStart + h * 3600L),
                    style = MaterialTheme.typography.labelSmall, color = c.textTertiary, modifier = Modifier.weight(1f),
                    textAlign = if (h == 0) TextAlign.Start else TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            listOf("Night" to NIGHT, "Twilight" to TWILIGHT, "Golden" to GOLDEN, "Day" to DAYLIGHT).forEach { (label, color) ->
                Canvas(Modifier.size(8.dp)) { drawCircle(color) }
                Spacer(Modifier.size(5.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(14.dp))

        fun clock(t: Long?) = t?.let { time.clock(it) } ?: "\u2014"
        fun range(r: Pair<Long, Long>?) = r?.let { "${time.clock(it.first)}\u2013${time.clock(it.second)}" } ?: "\u2014"
        val sunset = sun.sunset
        val cloud = sunset?.let { s -> bundle.hourly.firstOrNull { it.time <= s && s < it.time + 3600 }?.cloudCover }
        FactRows(
            listOfNotNull(
                "Dawn" to clock(sun.dawn),
                "Sunrise" to clock(bundle.daily.firstOrNull()?.sunrise?.takeIf { it > 0 } ?: sun.sunrise),
                "Solar noon" to "${time.clock(sun.noon)} \u00b7 ${sun.noonAltitude.roundToInt()}\u00b0 high",
                "Sunset" to clock(bundle.daily.firstOrNull()?.sunset?.takeIf { it > 0 } ?: sun.sunset),
                "Dusk" to clock(sun.dusk),
                "Golden hour, morning" to range(sun.goldenMorning),
                "Golden hour, evening" to range(sun.goldenEvening),
                cloud?.let {
                    "Sky at sunset" to when {
                        it < 15 -> "Clear, a plain sunset ($it% cloud)"
                        it <= 60 -> "Some cloud, good sunset likely ($it%)"
                        else -> "Mostly cloudy, little colour ($it%)"
                    }
                },
            ),
        )
        val days = bundle.daily.filter { it.date + 86400 > now }.take(5)
        if (days.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            SectionLabel("Next ${days.size} days")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                days.forEachIndexed { i, d ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (i == 0) "Today" else time.weekday(d.date + 12 * 3600), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        val len = (d.sunset - d.sunrise)
                        Text(
                            "${time.clock(d.sunrise)}\n${time.clock(d.sunset)}\n${duration(len)}",
                            style = MaterialTheme.typography.bodySmall, color = c.text, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

private fun inDays(t: Long, dayStart: Long): String = when (val n = floor((t - dayStart) / 86400.0).toInt()) {
    0 -> "today"
    1 -> "tomorrow"
    else -> "in $n days"
}

@Composable
fun MoonSheetContent(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val time = LocalFormats.current.time(bundle)
    val lat = bundle.place.latitude
    val lon = bundle.place.longitude
    val dayStart = Astro.dayStart(now, bundle.utcOffsetSeconds)
    val phase = MoonPhase.at(now)
    val times = remember(dayStart, lat, lon) { Astro.moonTimes(dayStart, lat, lon) }
    val nextFull = remember(now / 600) { Astro.nextPhase(now, 180.0) }
    val nextNew = remember(now / 600) { Astro.nextPhase(now, 0.0) }
    val age = Astro.moonAge(now)
    val distance = Astro.moonDistanceKm(now)
    val sunset = remember(dayStart, lat, lon) { Astro.sunDay(dayStart, lat, lon).sunset } ?: (dayStart + 18 * 3600)
    val night = bundle.hourly.filter { it.time >= sunset - 3600 && it.time < sunset + 6 * 3600 }
    val cloud = night.takeIf { it.isNotEmpty() }?.map { it.cloudCover }?.average()?.roundToInt()
    val mid = sunset + 3 * 3600
    val moonUp = Astro.moonAltitude(mid, lat, lon) > 0
    val bright = MoonPhase.at(mid).illumination
    val dark = if (c.isDark) Color(0xFF3A4252) else Color(0xFFD5DAE3)
    val lit = if (c.isDark) Color(0xFFE9ECF2) else Color(0xFFB7C0CF)

    Column(modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
        SectionLabel("Moon")
        Spacer(Modifier.height(4.dp))
        Text(phase.name, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 42.sp), color = c.text)
        Text(
            "${(phase.illumination * 100).roundToInt()}% illuminated \u00b7 ${if (phase.waxing) "waxing" else "waning"}",
            style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { i ->
                val at = dayStart + i * 86400L + 43200
                val p = MoonPhase.at(at)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (i == 0) "Today" else time.weekday(at), style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Canvas(Modifier.size(34.dp)) { drawMoon(p, dark, lit) }
                    Spacer(Modifier.height(6.dp))
                    Text("${(p.illumination * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        fun clock(t: Long?) = t?.let { time.clock(it) } ?: "None today"
        fun date(t: Long) = "${time.weekday(t)} ${time.dayOfMonth(t)} \u00b7 ${inDays(t, dayStart)}"
        val note = when {
            phase.illumination > 0.9 && distance < 361_000 -> " \u00b7 supermoon"
            phase.illumination > 0.9 && distance > 405_000 -> " \u00b7 micromoon"
            else -> ""
        }
        FactRows(
            listOfNotNull(
                "Moonrise" to clock(times.rise),
                "Moonset" to clock(times.set),
                "Moon age" to "Day ${age.toInt() + 1} of 29.5",
                "Next full moon" to date(nextFull),
                "Next new moon" to date(nextNew),
                "Distance" to "%,d km%s".format(distance.roundToInt(), note),
                cloud?.let {
                    "Stargazing tonight" to when {
                        it >= 70 -> "Mostly cloudy, poor ($it% cloud)"
                        moonUp && bright > 0.6 -> "Bright moon washes out faint stars"
                        it < 30 && (!moonUp || bright < 0.25) -> "Excellent, dark and clear"
                        else -> "Good, stars should show ($it% cloud)"
                    }
                },
            ),
        )
    }
}
