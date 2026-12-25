package app.nimbus.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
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
import app.nimbus.domain.Outlook
import app.nimbus.domain.OutlookLine
import app.nimbus.domain.Signal
import app.nimbus.domain.UnitSystem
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
    val feels = (m.feelsLike ?: m.hours.firstOrNull()?.feelsLike)?.let { "/${m.units.temp(it)}" }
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
        if (feels && d.feels != null) Text(d.feels, style = d.style(14, soft = true), maxLines = 1, modifier = GlanceModifier.padding(start = 2.dp, bottom = if (size > 28) 5.dp else 3.dp))
    }
}

private fun feelsWidth(d: Draw) = d.feels?.let { d.width(it, 14) + 2 } ?: 0f

/** One row high: icon, temperature and up to two lines. */
@Composable
private fun Strip(d: Draw, w: Int, h: Int) {
    val o = d.m.outlook
    val tempSize = if (h < 40 * d.fs) 26 else 32
    val warnWidth = if (o.warning != null) 22 else 0
    val base = 34 + 8 + d.width(d.temp, tempSize) + warnWidth + 12
    val feels = w - base - feelsWidth(d) >= 150 * d.fs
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
    val fixed = ((26 + headSize + subSize) * 1.25f * d.fs).toInt() + (24 * d.fs).toInt() + 4
    val chart = (h - fixed - 32).coerceAtMost(210)
    val withChart = chart >= 90 && o.hours.size >= 4
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                val place = d.m.bundle.place
                if (place.isCurrentLocation) {
                    Mark(d, R.drawable.ic_near_me, 12, "Current location")
                    Spacer(GlanceModifier.width(5.dp))
                }
                Text(place.name, style = d.style(14, medium = true), maxLines = 1)
                o.warning?.let {
                    Spacer(GlanceModifier.width(8.dp))
                    Mark(d, R.drawable.ic_stat_alert, 14, "Weather warning")
                    Spacer(GlanceModifier.width(3.dp))
                    if (it.until != null) Text("until ${it.until}", style = d.style(13, soft = true), maxLines = 1)
                }
            }
            Sky(d, 26)
            Spacer(GlanceModifier.width(6.dp))
            Temperature(d, 26, feels = true)
        }
        if (withChart) Spacer(GlanceModifier.height(12.dp)) else Spacer(GlanceModifier.defaultWeight())
        Text(main.full(), style = d.style(headSize, medium = true), maxLines = 1)
        if (second != null) Text(second.full(), style = d.style(subSize), maxLines = 1, modifier = GlanceModifier.padding(top = 2.dp))
        Spacer(GlanceModifier.defaultWeight())
        if (withChart) {
            Image(ImageProvider(chart(d, w, chart)), contentDescription = "Rain and gusts for the next 12 hours", contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxWidth().height(chart.dp))
            Spacer(GlanceModifier.defaultWeight())
        }
        Numbers(d, w)
    }
}

/** Rain over the next 12 hours on the left, wind now on the right; the least important parts go first when it is narrow. */
@Composable
private fun Numbers(d: Draw, w: Int) {
    val m = d.m
    val o = m.outlook
    val current = m.bundle.current
    val speed = if (m.stale) m.hours.firstOrNull()?.windSpeed ?: current.windSpeed else current.windSpeed
    val gustNow = if (m.stale) m.hours.firstOrNull()?.windGust ?: current.windGust else current.windGust
    val amount = if (o.rainAmount > 0) m.units.precip(o.rainAmount) else if (m.units.system == UnitSystem.Imperial) "0 in" else "0 mm"
    val chance = o.rainChance?.let { "$it%" }
    val wind = "${m.units.windValue(speed)}"
    val gust = "gust ${m.units.windValue(gustNow)}"
    val options = listOf(amount to "$gust ${m.units.windUnit}", amount to gust, "" to gust, "" to "")
    val size = if (w < 180) 15 else 16
    val icons = 2 * 22 + 12
    val (extra, gustText) = options.firstOrNull { (a, g) ->
        val left = d.width(chance ?: amount, size, medium = true) + if (chance != null && a.isNotEmpty()) d.width(a, size) + 6 else 0f
        val right = d.width(wind, size, medium = true) + if (g.isNotEmpty()) d.width(g, size) + 6 else 0f
        left + right + icons <= w
    } ?: options.last()
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Mark(d, R.drawable.ic_rain, 17, "Rain")
        Spacer(GlanceModifier.width(5.dp))
        Text(chance ?: amount, style = d.style(size, medium = true), maxLines = 1)
        if (chance != null && extra.isNotEmpty()) Text(extra, style = d.style(size, soft = true), maxLines = 1, modifier = GlanceModifier.padding(start = 6.dp))
        Spacer(GlanceModifier.defaultWeight())
        Mark(d, R.drawable.ic_wind, 17, "Wind")
        Spacer(GlanceModifier.width(5.dp))
        Text(wind, style = d.style(size, medium = true), maxLines = 1)
        if (gustText.isNotEmpty()) Text(gustText, style = d.style(size, soft = true), maxLines = 1, modifier = GlanceModifier.padding(start = 6.dp))
    }
}

/** Rain bars over gust bars, one per hour, with each lane's peak written on it and a temperature drop marked. */
private fun chart(d: Draw, widthDp: Int, heightDp: Int): Bitmap {
    val k = 3f
    val hours = d.m.outlook.hours
    val bmp = Bitmap.createBitmap((widthDp * k).toInt(), (heightDp * k).toInt(), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.scale(k, k)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 11 * d.fs }
    val label = 13 * d.fs
    val col = widthDp / hours.size.toFloat()
    val bottom = heightDp - label - 3
    val dropRow = if (d.m.outlook.drop != null) label else 0f
    val lane = (bottom - dropRow - 6) / 2
    fun faint(color: Int) = (color and 0xFFFFFF) or 0x59000000

    fun lane(base: Float, values: List<Double>, full: Double, text: (Double) -> String, strong: (Double) -> Boolean) {
        val area = lane - label - 2
        val peak = values.indices.maxBy { values[it] }
        values.forEachIndexed { i, v ->
            val height = maxOf((v / full).toFloat() * area, 1.5f)
            p.color = if (strong(v)) d.tone.text else faint(d.tone.text)
            val r = minOf(3f, height / 2)
            c.drawRoundRect(RectF(i * col + 2, base - height, (i + 1) * col - 2, base), r, r, p)
            if (i == peak && v > 0) {
                t.color = d.tone.text
                val half = t.measureText(text(v)) / 2
                c.drawText(text(v), ((i + 0.5f) * col).coerceIn(half, widthDp - half), base - height - 3, t)
            }
        }
    }

    d.m.outlook.drop?.let { (at, temp) ->
        val x = ((at - hours.first().start) / 3600f * col).coerceIn(0f, widthDp.toFloat())
        val text = d.m.units.temp(temp)
        val half = t.measureText(text) / 2
        t.color = d.tone.text
        c.drawText(text, x.coerceIn(half, widthDp - half), label - 3, t)
        p.color = faint(d.tone.text)
        var y = label
        while (y < bottom) {
            c.drawRect(x - 0.5f, y, x + 0.5f, minOf(y + 3, bottom), p)
            y += 6
        }
    }
    val rain = hours.map { it.rain }
    lane(dropRow + lane, rain, maxOf(2.5, rain.max()), { d.m.units.precip(it) }) { it > 0 }
    val gusts = hours.map { it.gust }
    lane(bottom, gusts, maxOf(Outlook.STRONG_GUST, gusts.max()), { d.m.units.wind(it) }) { it >= Outlook.GUST }

    t.color = d.tone.soft
    t.textAlign = Paint.Align.LEFT
    val names = hours.map { d.m.time.hour(it.start) }
    val step = (1..hours.size).first { it * col >= names.maxOf(t::measureText) + 6 }
    for (i in hours.indices step step) if (i * col + 2 + t.measureText(names[i]) <= widthDp) c.drawText(names[i], i * col + 2, heightDp - 3f, t)
    return bmp
}

class OutlookWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OutlookWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}
