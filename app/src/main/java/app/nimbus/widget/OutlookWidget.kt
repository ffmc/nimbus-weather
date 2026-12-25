package app.nimbus.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.nimbus.MainActivity
import app.nimbus.R
import app.nimbus.domain.GlanceChart
import app.nimbus.domain.Intensity
import app.nimbus.domain.Outlook
import app.nimbus.domain.OutlookLine
import app.nimbus.domain.Signal
import app.nimbus.domain.UnitSystem
import app.nimbus.domain.lineYs
import app.nimbus.graph
import app.nimbus.ui.icons.WeatherIconPainter

private class Tone(val back: Int, val text: Int, val soft: Int)

private fun tone(back: Long, text: Long, soft: Long) = Tone(back.toInt(), text.toInt(), soft.toInt())

private fun toneFor(signal: Signal, dark: Boolean): Tone = if (dark) when (signal) {
    Signal.Warning -> tone(0xFF8E1B22, 0xFFFFFFFF, 0xFFF7D0D0)
    Signal.Gusts -> tone(0xFF6B4F08, 0xFFFFFFFF, 0xFFF0DFB6)
    Signal.Rain -> tone(0xFF14427A, 0xFFFFFFFF, 0xFFC3D9F3)
    Signal.Heat -> tone(0xFF9A3F10, 0xFFFFFFFF, 0xFFFAD8C4)
    Signal.Drop -> tone(0xFF4A2F7A, 0xFFFFFFFF, 0xFFDCCDF5)
    Signal.Calm -> tone(0xFF1A212C, 0xFFFFFFFF, 0xFFB4C2D4)
} else when (signal) {
    Signal.Warning -> tone(0xFFF7B5B2, 0xFF4A0A0C, 0xFF6F2628)
    Signal.Gusts -> tone(0xFFFBDF9A, 0xFF432E00, 0xFF674C10)
    Signal.Rain -> tone(0xFFC4DEFB, 0xFF0B2D57, 0xFF2F527D)
    Signal.Heat -> tone(0xFFFFC7A3, 0xFF4F1D00, 0xFF74391A)
    Signal.Drop -> tone(0xFFDDCFFA, 0xFF2A1458, 0xFF503A80)
    Signal.Calm -> tone(0xFFF1F4F9, 0xFF1B2433, 0xFF55647A)
}

/** Colours, font scale and text measuring for one drawing of the widget. */
private class Draw(val m: WidgetModel, val tone: Tone, val dark: Boolean, val fs: Float) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun width(text: String, size: Int, medium: Boolean = false): Float {
        paint.typeface = Typeface.create(if (medium) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        paint.textSize = size * fs
        return paint.measureText(text) + 2
    }

    fun fits(text: String, size: Int, room: Int, medium: Boolean = false) = width(text, size, medium) <= room

    fun fit(text: String, room: Int, sizes: IntProgression, medium: Boolean = false) = sizes.firstOrNull { fits(text, it, room, medium) } ?: sizes.last

    fun style(size: Int, soft: Boolean = false, medium: Boolean = false) = TextStyle(
        color = color(soft),
        fontSize = size.sp,
        fontWeight = if (medium) FontWeight.Medium else FontWeight.Normal,
    )

    fun color(soft: Boolean = false) = (if (soft) tone.soft else tone.text).let { ColorProvider(Color(it), Color(it)) }

    val temp = m.units.temp(m.temperature)
    val feels = (m.feelsLike ?: m.hours.firstOrNull()?.feelsLike)?.let { "feels ${m.units.temp(it)}" }
}

private fun OutlookLine.full() = "$lead $rest".trim()
private fun OutlookLine.compact() = "$short $rest".trim()

/** Says what is coming in the next 12 hours; the background colour shows which kind. */
class OutlookWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = WidgetData.load(context, fetch = false) ?: WidgetData.load(context)
        val settings = context.graph.settings
        provideContent {
            val current by settings.settings.collectAsState(initial = null)
            val state = currentState<Preferences>()
            var model by remember { mutableStateOf(first) }
            // A running session does not call provideGlance again, so reload here.
            LaunchedEffect(current, state[REFRESH_KEY]) {
                if (current != null) WidgetData.load(context)?.let { model = it }
            }
            Frame(model)
        }
    }

    @Composable
    fun Frame(model: WidgetModel?) {
        val size = LocalSize.current
        val config = LocalContext.current.resources.configuration
        val dark = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val tone = toneFor(model?.outlook?.signal ?: Signal.Calm, dark)
        val back = SkyBackground.solid((size.width.value * 2).toInt().coerceAtLeast(2), (size.height.value * 2).toInt().coerceAtLeast(2), 48f, tone.back)
        Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(back), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
            val low = size.height.value < 100
            Box(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (low) 6.dp else 12.dp), contentAlignment = Alignment.CenterStart) {
                if (model == null) {
                    val ink = ColorProvider(Color(tone.text), Color(tone.text))
                    Text("Open Nimbus to set up", style = TextStyle(color = ink, fontSize = 14.sp), maxLines = 2)
                } else {
                    val d = Draw(model, tone, dark, config.fontScale.coerceIn(1f, 1.6f))
                    val w = (size.width.value - 32).toInt()
                    val h = (size.height.value - if (low) 12 else 24).toInt()
                    when {
                        w >= 180 && h < 104 * d.fs -> Strip(d, w, h)
                        w >= 230 * d.fs -> Wide(d, w, h)
                        h < 80 * d.fs -> Cell(d, w, h)
                        else -> Small(d, w, h)
                    }
                }
            }
        }
    }
}

@Composable
private fun Sky(d: Draw, size: Int) {
    val surface = if (d.dark) WeatherIconPainter.Surface.Widget else WeatherIconPainter.Surface.Light
    val bitmap = WeatherIconPainter(WeatherIconPainter.style(d.m.iconSet, surface)).bitmap(size * 3, d.m.condition, d.m.isDay)
    Image(ImageProvider(bitmap), contentDescription = d.m.condition.label, modifier = GlanceModifier.size(size.dp))
}

@Composable
private fun Mark(d: Draw, res: Int, size: Int, label: String? = null) {
    Image(ImageProvider(res), contentDescription = label, colorFilter = ColorFilter.tint(d.color()), modifier = GlanceModifier.size(size.dp))
}

@Composable
private fun Temperature(d: Draw, size: Int, feels: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(d.temp, style = d.style(size), maxLines = 1)
        if (feels && d.feels != null) Text(d.feels, style = d.style(13, soft = true), maxLines = 1, modifier = GlanceModifier.padding(start = 5.dp, bottom = if (size > 28) 5.dp else 3.dp))
    }
}

private fun feelsWidth(d: Draw) = d.feels?.let { d.width(it, 13) + 5 } ?: 0f

/** One row high: icon, temperature and up to two lines. */
@Composable
private fun Strip(d: Draw, w: Int, h: Int) {
    val o = d.m.outlook
    val tempSize = if (h < 40 * d.fs) 26 else 32
    val warnWidth = if (o.warning != null) 22 else 0
    val base = 34 + 8 + d.width(d.temp, tempSize) + warnWidth + 12
    val beside = (w - base - feelsWidth(d)).toInt()
    val feels = beside >= 150 * d.fs && o.lines.all { d.fits(it.compact(), 14, beside, medium = true) }
    val room = (w - base - if (feels) feelsWidth(d) else 0f).toInt()
    val main = o.lines[0]
    val split = main.rest.isNotEmpty() && !d.fits(main.compact(), 14, room, medium = true)
    val top = if (split) main.short else if (d.fits(main.full(), 16, room, medium = true)) main.full() else main.compact()
    val under = if (split) main.rest else o.lines.getOrNull(1)?.let { l -> listOf(l.full(), l.compact()).firstOrNull { d.fits(it, 13, room) } ?: l.short }
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Sky(d, 34)
        Spacer(GlanceModifier.width(8.dp))
        Temperature(d, tempSize, feels)
        if (o.warning != null) {
            Spacer(GlanceModifier.width(6.dp))
            Mark(d, R.drawable.ic_stat_alert, 16, "Weather warning")
        }
        Spacer(GlanceModifier.width(12.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(top, style = d.style(d.fit(top, room, 17 downTo 12, medium = true), medium = true), maxLines = 1)
            if (under != null && h >= 40 * d.fs) Text(under, style = d.style(d.fit(under, room, 14 downTo 12), soft = !split), maxLines = 1)
        }
    }
}

/** Two by one: temperature and the headline on one line. */
@Composable
private fun Cell(d: Draw, w: Int, h: Int) {
    val tempSize = if (h < 50 * d.fs) 18 else 22
    val largest = ((h / d.fs - tempSize * 1.2f) / 1.25f).toInt().coerceIn(11, 16)
    val o = d.m.outlook
    val text = o.lines[0].let { if (d.fits(it.compact(), 11, w, medium = true)) it.compact() else it.short }
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Temperature(d, tempSize, feels = d.width(d.temp, tempSize) + feelsWidth(d) + 50 <= w)
            Spacer(GlanceModifier.defaultWeight())
            if (o.warning != null) {
                Mark(d, R.drawable.ic_stat_alert, 14, "Weather warning")
                Spacer(GlanceModifier.width(4.dp))
            }
            Sky(d, 22)
        }
        Text(text, style = d.style(d.fit(text, w, largest downTo 11, medium = true), medium = true), maxLines = 1)
    }
}

/** Square or narrow: temperature, one headline over two lines, and rain and wind when they fit. */
@Composable
private fun Small(d: Draw, w: Int, h: Int) {
    val o = d.m.outlook
    val main = o.lines[0]
    val second = o.lines.getOrNull(1)
    val tempSize = if (h < 110 * d.fs || w < 100) 26 else 32
    val iconSize = if (w < 100) 24 else 30
    val warn = o.warning != null
    val used = d.width(d.temp, tempSize) + iconSize + 6 + if (warn) 20 else 0
    var left = h - (tempSize * 1.2f * d.fs).toInt()
    val lead = d.fit(main.short, w, 19 downTo 13, medium = true)
    left -= (lead * 2.4f * d.fs).toInt() + 4
    val numbers = left >= 22 * d.fs
    if (numbers) left -= (22 * d.fs).toInt()
    val more = second != null && left >= 44 * d.fs
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Temperature(d, tempSize, feels = used + feelsWidth(d) <= w)
            Spacer(GlanceModifier.defaultWeight())
            if (warn) {
                Mark(d, R.drawable.ic_stat_alert, 16, "Weather warning")
                Spacer(GlanceModifier.width(4.dp))
            }
            Sky(d, iconSize)
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(main.short, style = d.style(lead, medium = true), maxLines = 1)
        if (main.rest.isNotEmpty()) Text(main.rest, style = d.style(d.fit(main.rest, w, lead downTo 12, medium = true), medium = true), maxLines = 1)
        if (more) {
            Spacer(GlanceModifier.height(6.dp))
            Text(second!!.compact(), style = d.style(14, soft = true), maxLines = 2)
        }
        Spacer(GlanceModifier.defaultWeight())
        if (numbers) Numbers(d, w)
    }
}

/** Two rows or more: place, both lines, rain and wind, and the chart when there is height for it. */
@Composable
private fun Wide(d: Draw, w: Int, h: Int) {
    val o = d.m.outlook
    val main = o.lines[0]
    val second = o.lines.getOrNull(1)
    val headSize = d.fit(main.full(), w, 24 downTo 16, medium = true)
    val subSize = second?.let { d.fit(it.full(), w, 16 downTo 13) } ?: 0
    val tempSize = if (h >= 130 * d.fs) 34 else 26
    val fixed = ((tempSize + headSize + subSize) * 1.25f * d.fs).toInt() + (24 * d.fs).toInt() + 4
    val chart = (h - fixed - 32).coerceAtMost(210)
    val withChart = chart >= 90 && o.hours.size >= 4
    val rainChart = when (d.m.glanceChart) {
        GlanceChart.Auto -> o.rough
        GlanceChart.Rain -> true
        GlanceChart.Temperature -> false
    }
    val place = d.m.bundle.place
    val until = o.warning?.until?.let { "until $it" }?.takeIf {
        d.width(place.name, 14, medium = true) + d.width(it, 13) + d.width(d.temp, tempSize) + feelsWidth(d) + 90 <= w
    }
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                if (place.isCurrentLocation) {
                    Mark(d, R.drawable.ic_near_me, 12, "Current location")
                    Spacer(GlanceModifier.width(5.dp))
                }
                Text(place.name, style = d.style(14, medium = true), maxLines = 1)
                if (o.warning != null) {
                    Spacer(GlanceModifier.width(8.dp))
                    Mark(d, R.drawable.ic_stat_alert, 14, "Weather warning")
                    Spacer(GlanceModifier.width(3.dp))
                    if (until != null) Text(until, style = d.style(13, soft = true), maxLines = 1)
                }
            }
            Sky(d, if (tempSize > 26) 32 else 26)
            Spacer(GlanceModifier.width(6.dp))
            Temperature(d, tempSize, feels = true)
        }
        if (withChart) Spacer(GlanceModifier.height(12.dp)) else Spacer(GlanceModifier.defaultWeight())
        Text(main.full(), style = d.style(headSize, medium = true), maxLines = 1)
        if (second != null) Text(second.full(), style = d.style(subSize), maxLines = 1, modifier = GlanceModifier.padding(top = 2.dp))
        Spacer(GlanceModifier.defaultWeight())
        if (withChart) {
            val painter = ChartPainter(d, w, chart)
            Image(ImageProvider(if (rainChart) painter.rain() else painter.temperature()), contentDescription = "${if (rainChart) "Rain and gusts" else "Temperature"} for the next 12 hours", contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxWidth().height(chart.dp))
            Spacer(GlanceModifier.defaultWeight())
        }
        Numbers(d, w)
    }
}

/** [low] follows the value behind its own icon. */
private class Metric(val icon: Int, val name: String, val value: String, val extra: String = "", val low: String? = null)

/** Rain over the next 12 hours, wind and humidity now, and today's high and low, as many as fit from the left. */
@Composable
private fun Numbers(d: Draw, w: Int) {
    val m = d.m
    val o = m.outlook
    val current = m.bundle.current
    val hour = m.hours.firstOrNull()?.takeIf { m.stale }
    val amount = if (o.rainAmount > 0) m.units.precip(o.rainAmount) else if (m.units.system == UnitSystem.Imperial) "0 in" else "0 mm"
    val chance = o.rainChance?.let { "$it%" }
    val steady = m.units.windValue(hour?.windSpeed ?: current.windSpeed)
    val gust = m.units.windValue(hour?.windGust ?: current.windGust)
    val wind = if (gust > steady) "$steady–$gust" else "$steady"
    val size = if (w < 340) 15 else 16

    fun metrics(amounts: Boolean, wind: String, unit: String = "") = listOfNotNull(
        Metric(R.drawable.ic_rain, "Rain", chance ?: amount, if (amounts && chance != null) amount else ""),
        Metric(R.drawable.ic_wind, "Wind", wind, unit),
        Metric(R.drawable.ic_humidity, "Humidity", "${hour?.humidity ?: current.humidity}%"),
        m.today?.let { Metric(R.drawable.ic_high, "High", m.units.temp(it.tempMax), low = m.units.temp(it.tempMin)) },
    )
    fun width(x: Metric) = (if (x.low != null) 15f else 22f) + d.width(x.value, size, medium = true) +
        (if (x.extra.isNotEmpty()) d.width(x.extra, size) + 5 else 0f) + if (x.low != null) d.width(x.low, size, medium = true) + 19 else 0f
    fun fitting(list: List<Metric>) = list.indices.reversed().map { list.take(it + 1) }.firstOrNull { l -> l.sumOf { width(it).toDouble() } + TIGHT_GAP * (l.size - 1) <= w }.orEmpty()

    // The rain amount, then the wind unit, make way when that lets all four in. Otherwise rain and wind keep their details.
    val all = listOf(metrics(true, wind, m.units.windUnit), metrics(false, wind, m.units.windUnit), metrics(false, wind))
    val shown = all.map(::fitting).firstOrNull { it.size == 4 } ?: listOf(
        metrics(true, wind, m.units.windUnit),
        metrics(true, wind),
        metrics(false, wind),
        metrics(false, "$steady"),
    ).map(::fitting).let { sets -> sets.firstOrNull { it.size >= 3 } ?: sets.firstOrNull { it.size >= 2 } ?: sets.last() }
    val spare = w - shown.sumOf { width(it).toDouble() }
    val gap = if (shown.size > 1) (spare / (shown.size - 1)).toInt().coerceIn(TIGHT_GAP, METRIC_GAP) else 0
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        shown.forEachIndexed { i, x ->
            // Glance caps a Row at 10 children, so each metric gets its own.
            Row(GlanceModifier.padding(start = if (i > 0) gap.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                Mark(d, x.icon, if (x.low != null) 14 else 17, x.name)
                Spacer(GlanceModifier.width(if (x.low != null) 1.dp else 5.dp))
                Text(x.value, style = d.style(size, medium = true), maxLines = 1)
                if (x.extra.isNotEmpty()) Text(x.extra, style = d.style(size, soft = true), maxLines = 1, modifier = GlanceModifier.padding(start = 5.dp))
                if (x.low != null) {
                    Spacer(GlanceModifier.width(4.dp))
                    Mark(d, R.drawable.ic_low, 14, "Low")
                    Spacer(GlanceModifier.width(1.dp))
                    Text(x.low, style = d.style(size, medium = true), maxLines = 1)
                }
            }
        }
    }
}

private const val METRIC_GAP = 14
private const val TIGHT_GAP = 7

/** Draws the chart for the next 12 hours: rain bars over a line of gusts, or a line of temperatures. */
private class ChartPainter(private val d: Draw, private val widthDp: Int, private val heightDp: Int) {
    private val o = d.m.outlook
    private val hours = o.hours
    private val k = 3f
    private val bmp = Bitmap.createBitmap((widthDp * k).toInt(), (heightDp * k).toInt(), Bitmap.Config.ARGB_8888)
    private val c = Canvas(bmp).apply { scale(k, k) }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11 * d.fs }
    private val label = 13 * d.fs
    private val col = widthDp / hours.size.toFloat()
    private val bottom = heightDp - label - 3
    private val faint = (d.tone.text and 0xFFFFFF) or 0x59000000

    private fun x(time: Long) = (time - hours.first().start) / 3600f * col

    private fun text(s: String, x: Float, y: Float) {
        t.color = d.tone.text
        t.textAlign = Paint.Align.CENTER
        val half = t.measureText(s) / 2
        c.drawText(s, x.coerceIn(half, widthDp - half), y, t)
    }

    private fun dot(x: Float, y: Float) {
        p.style = Paint.Style.FILL
        p.color = d.tone.text
        c.drawCircle(x.coerceIn(3.5f, widthDp - 3.5f), y, 3.5f, p)
    }

    /** A smooth line, thicker where [strong] says so. */
    private fun line(xs: List<Float>, ys: List<Float>, strong: (Int) -> Boolean) {
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.color = d.tone.text
        // Flat at every peak and dip, so the curve never passes the values it joins.
        val slopes = ys.indices.map { i ->
            if (i == 0) return@map (ys[1] - ys[0]) / (xs[1] - xs[0])
            if (i == ys.lastIndex) return@map (ys[i] - ys[i - 1]) / (xs[i] - xs[i - 1])
            val before = (ys[i] - ys[i - 1]) / (xs[i] - xs[i - 1])
            val after = (ys[i + 1] - ys[i]) / (xs[i + 1] - xs[i])
            if (before * after <= 0) 0f else 2 * before * after / (before + after)
        }
        for (i in 1 until xs.size) {
            val third = (xs[i] - xs[i - 1]) / 3
            p.strokeWidth = if (strong(i - 1) || strong(i)) 4.5f else 2f
            c.drawPath(Path().apply {
                moveTo(xs[i - 1], ys[i - 1])
                cubicTo(xs[i - 1] + third, ys[i - 1] + slopes[i - 1] * third, xs[i] - third, ys[i] - slopes[i] * third, xs[i], ys[i])
            }, p)
        }
        p.style = Paint.Style.FILL
    }

    private fun hourLabels() {
        t.color = d.tone.soft
        t.textAlign = Paint.Align.LEFT
        val names = hours.map { d.m.time.hour(it.start) }
        val step = (1..hours.size).first { it * col >= names.maxOf(t::measureText) + 6 }
        for (i in hours.indices step step) if (i * col + 2 + t.measureText(names[i]) <= widthDp) c.drawText(names[i], i * col + 2, heightDp - 3f, t)
    }

    fun rain(): Bitmap {
        val top = if (o.drop != null) label else 0f
        o.drop?.let { (at, temp) ->
            val x = x(at).coerceIn(0f, widthDp.toFloat())
            text(d.m.units.temp(temp), x, label - 3)
            p.color = faint
            var y = label
            while (y < bottom) {
                c.drawRect(x - 0.5f, y, x + 0.5f, minOf(y + 3, bottom), p)
                y += 6
            }
        }
        // Without rain the wind takes the whole height.
        val wet = hours.any { it.rain > 0 }
        val lane = if (wet) (bottom - top - 6) / 2 else bottom - top
        val area = lane - label - 2
        if (wet) {
            val full = maxOf(Intensity.MODERATE, hours.maxOf { it.rain })
            val peak = hours.indices.maxBy { hours[it].rain }
            val base = top + lane
            hours.forEachIndexed { i, h ->
                val height = maxOf((h.rain / full).toFloat() * area, 1.5f)
                p.color = if (h.rain > 0) d.tone.text else faint
                val r = minOf(3f, height / 2)
                c.drawRoundRect(RectF(i * col + 2, base - height, (i + 1) * col - 2, base), r, r, p)
                if (i == peak) text(d.m.units.precip(h.rain), (i + 0.5f) * col, base - height - 3)
            }
        }
        val least = hours.minOf { it.gust }
        val range = maxOf(hours.maxOf { it.gust } - least, 30.0)
        val xs = hours.indices.map { (it + 0.5f) * col }
        val ys = hours.map { bottom - 3 - ((it.gust - least) / range).toFloat() * (area - 3) }
        line(xs, ys) { hours[it].gust >= Outlook.GUST }
        val peak = hours.indices.maxBy { hours[it].gust }
        dot(xs[peak], ys[peak])
        text(d.m.units.wind(hours[peak].gust), xs[peak], ys[peak] - 7)
        hourLabels()
        return bmp
    }

    fun temperature(): Bitmap {
        val temps = o.temps.filter { it.first <= hours.last().end }
        val values = temps.map { it.second }
        val xs = temps.map { x(it.first).coerceIn(3.5f, widthDp - 3.5f) }
        val ys = lineYs(listOf(values), label + 8, bottom - label - 6, 5.0)[0]
        line(xs, ys) { false }
        val high = values.indices.maxBy { values[it] }
        val low = values.indices.minBy { values[it] }
        dot(xs[high], ys[high])
        text(d.m.units.temp(values[high]), xs[high], ys[high] - 8)
        if (d.m.units.temp(values[low]) != d.m.units.temp(values[high])) {
            dot(xs[low], ys[low])
            text(d.m.units.temp(values[low]), xs[low], ys[low] + label + 3)
        }
        hourLabels()
        return bmp
    }
}

class OutlookWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OutlookWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}
