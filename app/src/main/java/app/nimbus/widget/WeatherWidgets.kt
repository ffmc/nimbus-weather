package app.nimbus.widget

import kotlin.math.roundToInt
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import app.nimbus.domain.IconSet
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.format.DateFormat
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.currentState
import androidx.glance.GlanceModifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.background
import androidx.glance.appwidget.provideContent
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.nimbus.MainActivity
import app.nimbus.R
import app.nimbus.data.DarkStyle
import app.nimbus.domain.Condition
import app.nimbus.domain.DayPoint
import app.nimbus.domain.europeanAqiLabel
import app.nimbus.domain.GlanceChart
import app.nimbus.domain.HourPoint
import app.nimbus.domain.Outlook
import app.nimbus.domain.RainScale
import app.nimbus.domain.Signal
import app.nimbus.domain.TempPalette
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.domain.WeatherBundle
import app.nimbus.domain.lineYs
import app.nimbus.graph
import app.nimbus.ui.icons.WeatherIconPainter
import app.nimbus.ui.theme.DarkNimbus
import app.nimbus.ui.theme.LightNimbus
import app.nimbus.ui.theme.WeatherPalette
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// ---- data ----

/** What a widget renders: a forecast trimmed to "from now on", plus display preferences. */
class WidgetModel(
    val bundle: WeatherBundle,
    val now: Long,
    val units: UnitFormatter,
    val time: TimeFormat,
    val palette: TempPalette = TempPalette.Current,
    val iconSet: IconSet = IconSet.Soft,
    /** A plain dark or light background instead of the weather sky; [light] picks which. */
    val plain: Boolean = false,
    val light: Boolean = false,
    val grey: Boolean = false,
    val hiddenSignals: Set<Signal> = emptySet(),
    val glanceChart: GlanceChart = GlanceChart.Auto,
) {
    val hours: List<HourPoint> = bundle.hourly.filter { it.time + 3600 > now }
    val days: List<DayPoint> = bundle.daily.filter { it.date + 86400 > now }

    /** Current conditions, or the forecast for this hour if the data is old. */
    val stale = now - bundle.fetchedAt > 90 * 60
    val temperature: Double = if (stale) hours.firstOrNull()?.temperature ?: bundle.current.temperature else bundle.current.temperature
    val condition: Condition = if (stale) hours.firstOrNull()?.condition ?: bundle.current.condition else bundle.current.condition
    val isDay: Boolean = if (stale) hours.firstOrNull()?.isDay ?: bundle.current.isDay else bundle.current.isDay
    val today: DayPoint? = days.firstOrNull()
    val feelsLike: Double? = if (stale) null else bundle.current.feelsLike
    val outlook: Outlook by lazy { Outlook.of(bundle, now, units, time, hiddenSignals) }
}

object WidgetData {
    /** [fetch] false returns what is cached, however old, without waiting on the network. */
    suspend fun load(context: Context, fetch: Boolean = true): WidgetModel? {
        val g = context.graph
        val place = g.settings.chosenWidgetPlace() ?: g.settings.lastLocation.first() ?: g.settings.savedPlaces.first().firstOrNull() ?: return null
        val now = System.currentTimeMillis() / 1000
        val cached = g.repository.cached(place)
        val bundle = if (fetch && (cached == null || now - cached.fetchedAt > 60 * 60)) {
            withTimeoutOrNull(20_000) { runCatching { g.repository.weather(place) }.getOrNull() } ?: cached
        } else cached
        bundle ?: return null
        return WidgetModel(
            bundle = bundle,
            now = now,
            units = UnitFormatter(g.settings.current().units),
            time = TimeFormat(bundle.utcOffsetSeconds, DateFormat.is24HourFormat(context)),
            palette = g.settings.current().tempPalette,
            iconSet = g.settings.current().iconSet,
            hiddenSignals = g.settings.current().hiddenSignals,
            glanceChart = g.settings.current().glanceChart,
            grey = g.settings.current().darkStyle == DarkStyle.Grey,
            plain = !g.settings.current().widgetWeatherBackground,
            light = !g.settings.current().widgetWeatherBackground &&
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES,
        )
    }
}

// ---- theme ----

/** Text and mark colours: white over the sky and dark backgrounds, dark ink on the light plain background. */
private object Ink {
    @Volatile var light = false
    /** The app's own surface behind the widget, instead of the sky. */
    @Volatile var plain = false
    /** A clear daytime sky, nearly the same blue as the rain bars. */
    @Volatile var blueSky = false

    val main get() = if (light) 0xFF1B2433.toInt() else 0xFFFFFFFF.toInt()
    val secondary get() = if (light) 0xFF44546A.toInt() else 0xFFDCE6F2.toInt()
    val tertiary get() = if (light) 0xFF66778E.toInt() else 0xFFB4C2D4.toInt()
    private val rain get() = (if (light) LightNimbus else DarkNimbus).precip.toArgb()
    /** The app's rain colour, or a lighter tint of it where the sky would swallow it. */
    val bar get() = if (blueSky) 0xFFA8D4FF.toInt() else rain
    /** For rain text and icons; the lighter tint over any sky, where the app's colour is hard to read. */
    val precip get() = if (plain) rain else 0xFFA8D4FF.toInt()
    val sun get() = if (light) 0xFFC77700.toInt() else 0xFFFFC857.toInt()
    val faint get() = if (light) 0x1F000000 else 0x33FFFFFF
    val guide get() = if (light) 0x55000000 else 0x55FFFFFF
}

private fun provider(argb: Int) = ColorProvider(Color(argb), Color(argb))

private object W {
    val text get() = provider(Ink.main)
    val secondary get() = provider(Ink.secondary)
    val tertiary get() = provider(Ink.tertiary)
    val precip get() = provider(Ink.precip)

    fun style(size: Int, color: androidx.glance.unit.ColorProvider = text, weight: FontWeight = FontWeight.Normal) =
        TextStyle(
            color = color,
            fontSize = size.sp,
            fontWeight = weight,
            fontFamily = FontFamily.SansSerif,
        )
}

private fun painter(set: IconSet) =
    WeatherIconPainter(WeatherIconPainter.style(set, if (Ink.light) WeatherIconPainter.Surface.Light else WeatherIconPainter.Surface.Widget))

private fun icon(condition: Condition, isDay: Boolean, px: Int, set: IconSet = IconSet.Soft): ImageProvider =
    ImageProvider(painter(set).bitmap(px, condition, isDay))

/** The icon without its empty margins, so its drawing can be sized to match text. */
private fun croppedIcon(condition: Condition, isDay: Boolean, set: IconSet): Bitmap {
    val px = 192
    val bmp = painter(set).bitmap(px, condition, isDay)
    val pixels = IntArray(px * px).also { bmp.getPixels(it, 0, px, 0, 0, px, px) }
    val drawn = pixels.indices.filter { pixels[it] ushr 24 > 24 }
    val x = drawn.minOf { it % px }
    val y = drawn.first() / px
    return Bitmap.createBitmap(bmp, x, y, drawn.maxOf { it % px } - x + 1, drawn.last() / px - y + 1)
}

/** Temperature range bar as a bitmap: Glance cannot draw gradients itself. */
private fun rangeBar(min: Double, max: Double, lo: Double, hi: Double, palette: TempPalette): ImageProvider {
    val w = 360
    val h = 14
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0x337F8794
    c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
    val span = (hi - lo).coerceAtLeast(1.0)
    val x0 = ((min - lo) / span * w).toFloat()
    val x1 = maxOf(((max - lo) / span * w).toFloat(), x0 + h)
    p.color = 0xFF000000.toInt() // opaque, so the gradient isn't faded by the track's alpha
    p.shader = LinearGradient(
        x0, 0f, x1, 0f,
        WeatherPalette.temperature(min, palette).toArgb(), WeatherPalette.temperature(max, palette).toArgb(), Shader.TileMode.CLAMP,
    )
    c.drawRoundRect(RectF(x0, 0f, x1, h.toFloat()), h / 2f, h / 2f, p)
    return ImageProvider(bmp)
}

/** Height above the lane's bottom of a full bar, leaving room for the top guide label. */
/** Rain bars, one per column, on a fixed scale where [full] mm fills the lane, each with its amount written above it. */
private fun rainBars(mm: List<Double>, labels: List<String>, full: Double, widthDp: Int, heightDp: Int, fontScale: Float): ImageProvider {
    val k = 3f
    val w = (widthDp * k).toInt().coerceAtLeast(2)
    val h = (heightDp * k).toInt().coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = Ink.guide
    c.drawRect(0f, h - 1f * k, w.toFloat(), h.toFloat(), p)
    val col = w.toFloat() / mm.size
    val bw = minOf(22 * k, col - 8 * k)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11 * k * fontScale
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    val area = h - text.textSize - 3 * k
    mm.forEachIndexed { i, v ->
        val x = (i + 0.5f) * col
        val top = if (v > 0) h - RainScale.barHeight(v, full, area, k) else h - 1 * k
        if (v > 0) {
            p.color = Ink.bar
            c.drawRoundRect(RectF(x - bw / 2, top, x + bw / 2, h.toFloat()), minOf(4 * k, (h - top) / 2), minOf(4 * k, (h - top) / 2), p)
        }
        text.color = if (v > 0) Ink.main else Ink.tertiary
        c.drawText(labels[i], x, top - 4 * k, text)
    }
    return ImageProvider(bmp)
}

/**
 * One weather icon per column, as one bitmap so it spans the columns evenly. Each series is a smooth line; a second
 * one (the lows) has its numbers below it. Two series too short for lines become the numbers alone. [axis] draws a
 * thin line along the bottom, to set the temperatures apart from the rain below.
 */
private fun lineChart(
    icons: List<Pair<Condition, Boolean>>, lines: List<List<Double>>, temps: List<List<Double>>,
    labels: List<List<String>>, widthDp: Int, heightDp: Int, palette: TempPalette, minRange: Double, iconSet: IconSet, axis: Boolean,
): ImageProvider {
    val k = 3f
    val w = (widthDp * k).toInt().coerceAtLeast(2)
    val h = (heightDp * k).toInt().coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val n = icons.size
    val col = w.toFloat() / n
    val xs = List(n) { (it + 0.5f) * col }
    val short = heightDp < 64
    val numbersOnly = lines.size > 1 && heightDp < 84
    val iconSize = (if (numbersOnly) 14 else if (short) 16 else if (lines.size > 1) (heightDp * 0.22f).toInt().coerceIn(20, 28) else (heightDp * 0.3f).toInt().coerceIn(22, 32)) * k
    val painter = painter(iconSet)
    icons.forEachIndexed { i, (condition, isDay) ->
        c.save()
        c.translate(xs[i] - iconSize / 2, 1 * k)
        painter.draw(c, iconSize, iconSize, condition, isDay)
        c.restore()
    }
    if (axis) {
        p.color = Ink.secondary
        p.alpha = 90
        c.drawRect(0f, h - k, w.toFloat(), h.toFloat(), p)
        p.alpha = 255
    }
    if (numbersOnly) {
        val t = Paint(Paint.ANTI_ALIAS_FLAG)
        t.textSize = 13 * k
        t.textAlign = Paint.Align.CENTER
        t.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        labels.forEachIndexed { li, row ->
            t.color = if (li == 0) Ink.main else Ink.secondary
            val gap = if (heightDp >= 52) 19 else 14
            for (i in 0 until n) c.drawText(row[i], xs[i], iconSize + (gap + 14 * li) * k, t)
        }
        return ImageProvider(bmp)
    }

    val t = Paint(Paint.ANTI_ALIAS_FLAG)
    t.textSize = 15 * k
    t.textAlign = Paint.Align.CENTER
    t.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    val low = lines.size > 1
    // Room for the number above the highest point, clear of the icons.
    val top = minOf(1 * k + iconSize + (if (low) 26 else (heightDp - 42).coerceIn(22, 26)) * k, h - 4 * k)
    val ys = lineYs(lines, top, maxOf(h - (if (low) 26 else if (axis) 9 else 5) * k, top), minRange)
    lines.indices.forEach { li ->
        val y = ys[li]
        val path = Path().apply {
            moveTo(xs[0], y[0])
            for (i in 1 until n) {
                val i0 = maxOf(i - 2, 0)
                val i3 = minOf(i + 1, n - 1)
                cubicTo(
                    xs[i - 1] + (xs[i] - xs[i0]) / 6, y[i - 1] + (y[i] - y[i0]) / 6,
                    xs[i] - (xs[i3] - xs[i - 1]) / 6, y[i] - (y[i3] - y[i - 1]) / 6,
                    xs[i], y[i],
                )
            }
        }
        val colors = temps[li].map { WeatherPalette.temperature(it, palette).toArgb() }
        // Each line is drawn on its own layer, so clearing around its dots leaves the other line alone.
        val layer = c.saveLayer(null, null)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.5f * k
        p.strokeCap = Paint.Cap.ROUND
        p.color = colors[0]
        if (n > 1) p.shader = LinearGradient(xs.first(), 0f, xs.last() + 1f, 0f, colors.toIntArray(), FloatArray(n) { (xs[it] - xs.first()) / (xs.last() - xs.first() + 1f) }, Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.FILL
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        for (i in 0 until n) c.drawCircle(xs[i], y[i], 5f * k, p)
        p.xfermode = null
        t.color = if (li == 0) Ink.main else Ink.secondary
        for (i in 0 until n) {
            p.color = colors[i]
            c.drawCircle(xs[i], y[i], 3f * k, p)
            c.drawText(labels[li][i], xs[i], if (li == 0) y[i] - 9 * k else y[i] + 18 * k, t)
        }
        c.restoreToCount(layer)
    }
    return ImageProvider(bmp)
}

// ---- widgets ----

/** Current weather and the next hours, resizable: the layout is picked from its current size. */
open class NimbusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    protected open val daily = false

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // The first tap after an idle spell starts here, so show the cache now; the effect below refreshes it.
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
        Ink.light = model?.plain == true && model.light
        Ink.plain = model?.plain == true
        Ink.blueSky = model != null && !model.plain && model.isDay &&
            model.condition in setOf(Condition.Clear, Condition.MostlyClear, Condition.PartlyCloudy)
        val w = (size.width.value * 2).toInt().coerceAtLeast(2)
        val h = (size.height.value * 2).toInt().coerceAtLeast(2)
        val sky = if (model?.plain == true) SkyBackground.plain(w, h, 48f, model.light, model.grey)
        else SkyBackground.bitmap(w, h, 48f, model?.condition ?: Condition.PartlyCloudy, model?.isDay ?: true)
        Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(sky), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
            Box(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                val fs = LocalContext.current.resources.configuration.fontScale.coerceIn(1f, 1.6f)
                CompositionLocalProvider(LocalFs provides fs) {
                    if (model == null) Empty() else Content(model, daily)
                }
            }
        }
    }

    @Composable
    private fun Empty() {
        Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
            Image(icon(Condition.PartlyCloudy, true, 96), contentDescription = null, modifier = GlanceModifier.size(40.dp))
            Spacer(GlanceModifier.height(6.dp))
            Text("Open Nimbus to set up", style = W.style(13, W.secondary).copy(textAlign = TextAlign.Center))
        }
    }
}

/** Current weather and the coming days. */
class DailyWidget : NimbusWidget() {
    override val daily = true
}

@Composable
private fun PlaceLine(m: WidgetModel, height: Int = hourRowFor(LocalFs.current)) {
    Row(GlanceModifier.fillMaxWidth().height(height.dp), verticalAlignment = Alignment.CenterVertically) {
        if (m.bundle.place.isCurrentLocation) {
            IconSlot { Image(ImageProvider(R.drawable.ic_near_me), contentDescription = "Current location", colorFilter = ColorFilter.tint(W.text), modifier = GlanceModifier.size(12.dp)) }
            Spacer(GlanceModifier.width(3.dp))
        }
        Text(
            m.bundle.place.name,
            style = W.style(14, weight = FontWeight.Medium),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
    }
}

private const val DAY_ROW = 30
private const val DAY_ICON = 15
private const val DAY_GAP = 8
private const val DAY_MIN = 28
private const val DAY_MAX = 28
private const val DAY_BAR = 34
private const val DAY_LANE = 48
private const val DAY_LANE_GAP = 10
private const val DAY_TOP_GAP = 12
private const val ICON_SLOT = 20
private const val LEFT_WIDTH = 116
private const val GAP = 4
private const val MIN_CHART = 74
private const val LANE = 40
private const val GUTTER = 18
private const val TIGHT_LANE = 34
private const val TIGHT_CHART = 60

/** The height from which the day chart has room for rain bars without squeezing its two temperature lines. */
private fun dayBarsHeight(fs: Float) = hourRowFor(fs) + 104 + DAY_LANE_GAP + DAY_LANE.sc(fs) + DAY_LANE_GAP / 2 + valueRowFor(fs)

/** The system font scale, so fixed-height rows grow with larger text instead of cutting it off. */
private val LocalFs = compositionLocalOf { 1f }

private fun Int.sc(fs: Float) = kotlin.math.ceil(this * fs).toInt()
private fun hourRowFor(fs: Float) = maxOf(22, 16.sc(fs))
private fun valueRowFor(fs: Float) = 20.sc(fs)

@Composable
private fun Cell(height: Int, content: @Composable () -> Unit) {
    Box(GlanceModifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun MeasureIcon(res: Int, color: androidx.glance.unit.ColorProvider, size: Int = 16) {
    Image(ImageProvider(res), contentDescription = if (res == R.drawable.ic_feels) "Feels like" else null, colorFilter = ColorFilter.tint(color), modifier = GlanceModifier.size(size.dp))
}

/** Every icon in the left column is centred in a slot of one width, so icons and texts line up. */
@Composable
private fun IconSlot(content: @Composable () -> Unit) {
    Box(GlanceModifier.width(ICON_SLOT.dp), contentAlignment = Alignment.Center) { content() }
}

/** One metric, or two that share a line, each behind its own icon. */
private class TodayMetric(
    val icon: Int, val color: androidx.glance.unit.ColorProvider, val text: String,
    val icon2: Int = 0, val color2: androidx.glance.unit.ColorProvider = color, val text2: String = "",
)

private fun textWidth(text: String, fs: Float, size: Int = 13) = Paint().apply { textSize = size * fs }.measureText(text)

private fun windText(m: WidgetModel) = "${UnitFormatter.arrow(m.bundle.current.windDirection)} ${m.units.wind(m.bundle.current.windSpeed)}"

private fun rainAmount(m: WidgetModel, mm: Double) = shortAmount(m, mm) + if (m.units.system == UnitSystem.Imperial) "in" else "mm"

/** Everything the widgets can say about today, by icon. */
private fun todayMetrics(m: WidgetModel, width: Int, fs: Float): Map<Int, TodayMetric> = buildList {
    fun temperature(t: Double) = provider(WeatherPalette.temperature(t, m.palette).toArgb())
    m.feelsLike?.let { add(TodayMetric(R.drawable.ic_feels, temperature(it), m.units.temp(it))) }
    m.today?.let { add(TodayMetric(R.drawable.ic_high, temperature(it.tempMax), m.units.temp(it.tempMax), R.drawable.ic_low, temperature(it.tempMin), m.units.temp(it.tempMin))) }
    add(TodayMetric(R.drawable.ic_wind, W.secondary, windText(m)))
    m.today?.let { add(TodayMetric(R.drawable.ic_rain, W.precip, "${it.precipProbability}%", R.drawable.ic_precip, text2 = rainAmount(m, it.precipSum))) }
    add(TodayMetric(R.drawable.ic_humidity, W.precip, "${m.bundle.current.humidity}%"))
    m.bundle.air?.europeanAqi?.let { aqi ->
        val named = "$aqi · ${europeanAqiLabel(aqi).replace("Extremely poor", "Extreme")}"
        add(TodayMetric(R.drawable.ic_leaf, provider(WeatherPalette.aqi(aqi).toArgb()), if (textWidth(named, fs) <= width - ICON_SLOT - 3) named else "$aqi"))
    }
    m.today?.takeIf { it.sunrise > 0 }?.let {
        add(TodayMetric(R.drawable.ic_sunrise, provider(Ink.sun), m.time.clock(it.sunrise), R.drawable.ic_sunset, text2 = m.time.clock(it.sunset)))
    }
}.associateBy { it.icon }

/** The second icon starts [first] after the first text, so lines of two metrics form columns. */
@Composable
private fun MetricLine(x: TodayMetric, height: Int, first: Int) {
    Row(GlanceModifier.height(height.dp), verticalAlignment = Alignment.CenterVertically) {
        IconSlot { MeasureIcon(x.icon, x.color) }
        Spacer(GlanceModifier.width(3.dp))
        if (x.icon2 == 0) Text(x.text, style = W.style(13), maxLines = 1)
        else {
            Text(x.text, style = W.style(13), maxLines = 1, modifier = GlanceModifier.width(first.dp))
            MeasureIcon(x.icon2, x.color2)
            Spacer(GlanceModifier.width(3.dp))
            Text(x.text2, style = W.style(13), maxLines = 1)
        }
    }
}

/** Splits a line of two metrics that is too wide, so nothing is cut off. */
private fun TodayMetric.fitted(width: Int, first: Int, fs: Float): List<TodayMetric> =
    if (icon2 == 0 || ICON_SLOT + 3 + first + 19 + textWidth(text2, fs) + 3 <= width) listOf(this)
    else listOf(TodayMetric(icon, color, text), TodayMetric(icon2, color2, text2))

/** Between the first text of a pair and the second icon. */
private const val PAIR_GAP = 6

/** Today's metrics below the temperature, as many as fit in [height], evenly spaced down to the level of the chart's last row. */
@Composable
private fun TodayMetrics(m: WidgetModel, height: Int, width: Int, minRow: Int) {
    val fs = LocalFs.current
    val all = todayMetrics(m, width, fs)
    // The low and the rain amount share a column; only a wider text, such as 100% or a clock time, pushes its own line out.
    val column = maxOf(textWidth("88%", fs), all[R.drawable.ic_high]?.let { textWidth(it.text, fs) } ?: 0f)
    fun first(x: TodayMetric) = maxOf(column, textWidth(x.text, fs)).toInt() + PAIR_GAP
    val lines = all.values.flatMap { it.fitted(width, first(it), fs) }
    // A long list needs more air than two or three lines.
    val room = maxOf(minOf(3, height / minRow), height / (minRow + 2.sc(fs)))
    // In a small widget today's rain comes before the wind.
    val short = listOf(R.drawable.ic_high, R.drawable.ic_low, R.drawable.ic_rain, R.drawable.ic_feels).filter { i -> lines.any { it.icon == i } }.take(room)
    var shown = if (room <= 3) lines.filter { it.icon in short }.take(room) else lines.take(room)
    if (shown.lastOrNull()?.let { it.icon == R.drawable.ic_sunrise && it.icon2 == 0 } == true) shown = shown.dropLast(1)
    if (shown.isEmpty()) return
    val valueRow = valueRowFor(fs)
    val row = ((height - valueRow / 2f) / (shown.size - 0.5f)).toInt()
    val last = height - row * (shown.size - 1)
    Column(GlanceModifier.fillMaxWidth()) {
        shown.dropLast(1).forEach { MetricLine(it, row, first(it)) }
        Box(GlanceModifier.height(last.dp), contentAlignment = Alignment.BottomStart) { shown.last().let { MetricLine(it, minOf(valueRow, last), first(it)) } }
    }
}

/** The top of the tallest Nimbus Daily: place and temperature, then today's metrics in three columns. */
@Composable
private fun CompleteTop(m: WidgetModel, height: Int, width: Int) {
    val fs = LocalFs.current
    val size = LeftSize.Full
    val left = (width * 0.36f).toInt()
    val middle = (width * 0.41f).toInt()
    val row = (height - (size.place + size.temp).sc(fs)) / 3
    val all = todayMetrics(m, middle, fs)
    val sun = all[R.drawable.ic_sunrise]
    val uv = m.bundle.current.uvIndex
    @Composable
    fun Cells(width: Int, vararg cells: TodayMetric?) = Column(GlanceModifier.width(width.dp)) {
        cells.forEach { x ->
            val first = x?.let { textWidth(it.text, fs).toInt() + PAIR_GAP } ?: 0
            if (x == null) Spacer(GlanceModifier.height(row.dp)) else MetricLine(x.fitted(width, first, fs).first(), row, first)
        }
    }
    Column(GlanceModifier.fillMaxWidth().height(height.dp)) {
        PlaceLine(m, size.place.sc(fs))
        TempLine(m, m.units.temp(m.temperature), size.font, width, size.temp.sc(fs))
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            Cells(left, all[R.drawable.ic_feels], all[R.drawable.ic_high], all[R.drawable.ic_wind])
            Cells(middle, all[R.drawable.ic_rain], all[R.drawable.ic_humidity], all[R.drawable.ic_leaf])
            Cells(
                width - left - middle,
                TodayMetric(R.drawable.ic_uv, provider(WeatherPalette.uv(uv).toArgb()), "UV ${uv.roundToInt()}"),
                sun?.let { TodayMetric(it.icon, it.color, it.text) }, sun?.let { TodayMetric(it.icon2, it.color2, it.text2) },
            )
        }
    }
}

/** The temperature with the condition icon beside it, as tall as the digits and level with them. Both shrink to fit [width]. */
@Composable
private fun TempLine(m: WidgetModel, temp: String, font: Int, width: Int, height: Int) {
    val display = LocalContext.current.resources.displayMetrics
    val art = croppedIcon(m.condition, m.isDay, m.iconSet)
    // Measured at 100 px, so everything below is a share of the font size.
    val paint = Paint().apply { textSize = 100f }
    val digits = Rect().also { paint.getTextBounds("0", 0, 1, it) }
    val metrics = paint.fontMetrics
    val iconWidth = digits.height() * art.width / art.height
    // Android scales large text less than small text, so the font scale alone would be wrong here.
    fun unit(sp: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), display) / display.density / 100
    val fitted = (font downTo 12).firstOrNull { (paint.measureText(temp) + TEMP_GAP + iconWidth) * unit(it) <= width } ?: 12
    val unit = unit(fitted)
    // A set height, because the text brings padding of its own that would push the rows below off the widget.
    Row(GlanceModifier.height(height.dp)) {
        Text(temp, style = W.style(fitted), maxLines = 1)
        Spacer(GlanceModifier.width((TEMP_GAP * unit).dp))
        Column {
            Spacer(GlanceModifier.height(((digits.top - metrics.top) * unit).dp))
            Image(ImageProvider(art), contentDescription = m.condition.label, modifier = GlanceModifier.size((iconWidth * unit).dp, (digits.height() * unit).dp))
        }
    }
}

private const val TEMP_GAP = 14

/** Row heights and temperature size of the current conditions, roomiest first. */
private enum class LeftSize(val place: Int, val temp: Int, val font: Int, val row: Int) {
    Full(22, 55, 46, 20),
    Snug(20, 46, 38, 18),
    Low(20, 38, 32, 17),
    Tiny(18, 32, 26, 16);

    val height = place + temp + 3 * row
}

/** Place, temperature and [TodayMetrics]. The rows shrink step by step before any is dropped. */
@Composable
private fun CurrentColumn(m: WidgetModel, modifier: GlanceModifier, inner: Int, width: Int) {
    val fs = LocalFs.current
    val temp = m.units.temp(m.temperature)
    val size = LeftSize.entries.firstOrNull { inner >= it.height.sc(fs) } ?: LeftSize.Tiny
    val longest = if (temp.length >= 4) (if (width < 100) 30 else 36) else if (width < 100) 36 else if (width < 130) 42 else 46
    Column(modifier) {
        PlaceLine(m, size.place.sc(fs))
        TempLine(m, temp, minOf(size.font, longest), width, size.temp.sc(fs))
        TodayMetrics(m, inner - (size.place + size.temp).sc(fs), width, size.row.sc(fs))
    }
}

private class ChartRow(val cells: List<String>, val colors: List<androidx.glance.unit.ColorProvider>, val icon: Int, val size: Int = 13)

/**
 * Header labels, icons with temperature line(s), rain bars when [lane] is given, then rows of values. A left column
 * holds the row icons. [laneGap] is extra space above the bars, and half of it below.
 */
@Composable
private fun Chart(
    labels: List<String>, icons: List<Pair<Condition, Boolean>>, lines: List<List<Double>>, temps: List<List<Double>>,
    lineLabels: List<List<String>>, rows: List<ChartRow>,
    modifier: GlanceModifier, height: Int, widthDp: Int, palette: TempPalette, minRange: Double, iconSet: IconSet,
    lane: List<Double>? = null, laneLabels: List<String> = emptyList(), laneFull: Double = RainScale.HOUR_MAX, gutter: Int = 0, laneHeight: Int? = null, laneGap: Int = 0,
) {
    val fs = LocalFs.current
    val hourRow = hourRowFor(fs)
    val valueRow = valueRowFor(fs)
    val laneH = if (lane != null) laneHeight ?: LANE.sc(fs) else 0
    val gap = if (lane != null) laneGap else 0
    val chart = (height - hourRow - laneH - gap - gap / 2 - valueRow * rows.size).coerceAtLeast(30)
    Row(modifier) {
        if (gutter > 0) {
            Column(GlanceModifier.width(gutter.dp).fillMaxHeight()) {
                Cell(hourRow) {}
                Cell(chart) {}
                Spacer(GlanceModifier.height((laneH + gap + gap / 2).dp))
                rows.forEach { r -> Cell(valueRow) { MeasureIcon(r.icon, if (r.icon == R.drawable.ic_wind) W.tertiary else W.precip) } }
            }
        }
        Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
            Row(GlanceModifier.fillMaxWidth().height(hourRow.dp)) {
                labels.forEach { l ->
                    Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(l, style = W.style(if (widthDp / labels.size < 40) 11 else 12, W.secondary), maxLines = 1)
                    }
                }
            }
            Image(
                lineChart(icons, lines, temps, lineLabels, widthDp - gutter, chart, palette, minRange, iconSet, axis = lane != null || rows.isNotEmpty()),
                contentDescription = icons.joinToString { it.first.label },
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxWidth().height(chart.dp),
            )
            if (lane != null) {
                if (gap > 0) Spacer(GlanceModifier.height(gap.dp))
                Image(
                    rainBars(lane, laneLabels, laneFull, widthDp - gutter, laneH, fs),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = GlanceModifier.fillMaxWidth().height(laneH.dp),
                )
                if (gap > 0) Spacer(GlanceModifier.height((gap / 2).dp))
            }
            rows.forEach { r ->
                Row(GlanceModifier.fillMaxWidth().height(valueRow.dp)) {
                    r.cells.forEachIndexed { i, text ->
                        Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text(text, style = W.style(r.size, r.colors[i]), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** The label column, only where two columns still fit beside it. */
private fun gutterFor(chartWidth: Int) = if (chartWidth - GUTTER >= 84) GUTTER else 0

private fun amount(m: WidgetModel, mm: Double) = if (mm > 0) m.units.precip(mm).substringBefore(' ') else "0"

private fun minRange(m: WidgetModel) = if (m.units.system == UnitSystem.Imperial) 9.0 else 5.0

/** The next hours (the current one is on the left). With [block], rain amount bars with the chance below. */
@Composable
private fun HourChart(m: WidgetModel, modifier: GlanceModifier, count: Int, height: Int, showWind: Boolean, block: Boolean, showPop: Boolean, widthDp: Int, tightLane: Int?) {
    val hours = m.hours.drop(1).take(count)
    if (hours.isEmpty()) return
    val quiet = W.tertiary
    val rows = buildList {
        if (block || showPop) add(ChartRow(hours.map { "${it.precipProbability}%" }, hours.map { if (it.precipProbability >= 20) W.precip else quiet }, R.drawable.ic_rain))
        if (showWind) add(ChartRow(hours.map { "${UnitFormatter.arrow(it.windDirection)}${m.units.windValue(it.windSpeed)}" }, hours.map { W.secondary }, R.drawable.ic_wind))
    }
    Chart(
        hours.map { m.time.hour(it.time) }, hours.map { it.condition to it.isDay },
        listOf(hours.map { m.units.tempValue(it.temperature).toDouble() }), listOf(hours.map { it.temperature }),
        listOf(hours.map { m.units.temp(it.temperature) }), rows, modifier, height, widthDp, m.palette, minRange(m), m.iconSet,
        // A dry spell gets no empty chart; the line takes the space.
        lane = if (block && hours.any { it.precipitation > 0 }) hours.map { it.precipitation } else null,
        laneLabels = hours.map { amount(m, it.precipitation) },
        gutter = if (block || showPop) gutterFor(widthDp) else 0, laneHeight = tightLane,
    )
}

/**
 * The days from tomorrow, as today is in the block beside or above: icons over lines of highs and lows, then the
 * chance of rain. With enough height, and rain to show, the amounts are bars above the chance.
 */
@Composable
private fun DayChart(m: WidgetModel, modifier: GlanceModifier, height: Int, widthDp: Int) {
    val fs = LocalFs.current
    val showRain = height - hourRowFor(fs) - valueRowFor(fs) >= 64
    val gutter = if (showRain) gutterFor(widthDp) else 0
    val days = m.days.drop(1).take(((widthDp - gutter) / 42).coerceIn(2, 6))
    val bars = height >= dayBarsHeight(fs) && days.any { shortAmount(m, it.precipSum) != "0" }
    if (days.isEmpty()) return
    val cells = days.map { "${it.precipProbability}%" }
    val paint = Paint()
    val size = (13 downTo 9).firstOrNull { size -> paint.textSize = size * fs; cells.all { paint.measureText(it) <= (widthDp - gutter) / days.size - 4 } } ?: 9
    val rows = if (!showRain) emptyList() else listOf(
        ChartRow(cells, days.map { if (it.precipProbability >= 20) W.precip else W.tertiary }, R.drawable.ic_rain, size),
    )
    Chart(
        days.map { m.time.weekday(it.date + 12 * 3600) }, days.map { it.condition to true },
        listOf(days.map { m.units.tempValue(it.tempMax).toDouble() }, days.map { m.units.tempValue(it.tempMin).toDouble() }),
        listOf(days.map { it.tempMax }, days.map { it.tempMin }),
        listOf(days.map { m.units.temp(it.tempMax) }, days.map { m.units.temp(it.tempMin) }), rows, modifier, height, widthDp, m.palette, minRange(m), m.iconSet,
        lane = if (bars) days.map { it.precipSum } else null, laneLabels = days.map { shortAmount(m, it.precipSum) }, laneFull = RainScale.DAY_MAX,
        gutter = gutter, laneHeight = DAY_LANE.sc(fs), laneGap = DAY_LANE_GAP,
    )
}

/** Inches go without the leading zero. */
private fun shortAmount(m: WidgetModel, mm: Double) = when {
    mm <= 0 -> "0"
    m.units.system == UnitSystem.Imperial -> amount(m, mm).replace("0.", ".")
    else -> amount(m, mm)
}

internal val REFRESH_KEY = longPreferencesKey("refreshed")

@Composable
private fun DayMetric(icon: Int, iconColor: androidx.glance.unit.ColorProvider, text: String, color: androidx.glance.unit.ColorProvider, width: Int) {
    Row(GlanceModifier.width(width.dp), verticalAlignment = Alignment.CenterVertically) {
        MeasureIcon(icon, iconColor, DAY_ICON - 3)
        Spacer(GlanceModifier.width(3.dp))
        Text(text, style = W.style(12, color), maxLines = 1)
    }
}

@Composable
private fun DayRows(m: WidgetModel, count: Int, wide: Boolean, width: Int, rowH: Int) {
    val fs = LocalFs.current
    val showMin = wide || width >= 130
    val showDate = wide || width >= 130
    val showIcon = wide || width >= 100
    val days = m.days.take(count)
    val iconSize = (rowH - 6).coerceIn(24, if (wide) 36 else 32)
    val dateWidth = if (wide) 62.sc(fs) else 56
    // Rain chance, then amount, then wind, as far as they fit beside the shortest bar.
    val chances = days.map { "${it.precipProbability}%" }
    val rain = days.mapIndexed { i, d -> chances[i] + if (shortAmount(m, d.precipSum) == "0") "" else " · ${rainAmount(m, d.precipSum)}" }
    val winds = days.map { "${m.units.windValue(it.windMax)}" }
    fun column(texts: List<String>) = DAY_ICON + (texts.maxOfOrNull { textWidth(it, fs, 12) } ?: 0f).toInt() + 2 + DAY_GAP
    val room = if (wide) width - dateWidth - (iconSize + 6) - DAY_MIN - DAY_MAX - DAY_BAR else 0
    val rainTexts = listOf(rain, chances).firstOrNull { column(it) <= room }
    val showWind = rainTexts != null && column(rainTexts) + column(winds) <= room
    val lo = days.minOfOrNull { it.tempMin } ?: 0.0
    val hi = days.maxOfOrNull { it.tempMax } ?: 0.0
    // Glance caps a Column at 10 children, so the day rows get their own.
    Column(GlanceModifier.fillMaxWidth()) {
        days.forEachIndexed { i, d ->
            val at = d.date + 12 * 3600
            Row(GlanceModifier.fillMaxWidth().height(rowH.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (i == 0) "Today" else m.time.weekday(at)) + (if (showDate) " ${m.time.dayOfMonth(at)}" else ""),
                    style = W.style(if (wide) 14 else 13, weight = FontWeight.Medium),
                    modifier = if (showDate) GlanceModifier.width(dateWidth.dp) else GlanceModifier.defaultWeight(),
                    maxLines = 1,
                )
                if (showIcon) Box(GlanceModifier.size((iconSize + (if (wide) 6 else 2)).dp, iconSize.dp), contentAlignment = Alignment.CenterStart) {
                    Image(icon(d.condition, true, 108, m.iconSet), contentDescription = d.condition.label, modifier = GlanceModifier.size(iconSize.dp))
                }
                if (wide) {
                    if (rainTexts != null) {
                        val color = if (d.precipProbability >= 20) W.precip else W.tertiary
                        DayMetric(R.drawable.ic_rain, color, rainTexts[i], color, column(rainTexts))
                    }
                    if (showWind) DayMetric(R.drawable.ic_wind, W.tertiary, winds[i], W.secondary, column(winds))
                    Text(
                        m.units.temp(d.tempMin),
                        style = W.style(14, W.secondary).copy(textAlign = TextAlign.End),
                        modifier = GlanceModifier.width(DAY_MIN.dp),
                    )
                    Image(
                        rangeBar(d.tempMin, d.tempMax, lo, hi, m.palette),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = GlanceModifier.defaultWeight().height(6.dp).padding(horizontal = 6.dp),
                    )
                    Text(m.units.temp(d.tempMax), style = W.style(14, weight = FontWeight.Medium), modifier = GlanceModifier.width(DAY_MAX.dp))
                } else {
                    if (showDate) Spacer(GlanceModifier.defaultWeight())
                    if (showMin) Text(m.units.temp(d.tempMin), style = W.style(14, W.secondary), modifier = GlanceModifier.width(30.dp))
                    Text(m.units.temp(d.tempMax), style = W.style(14, weight = FontWeight.Medium), modifier = GlanceModifier.width(30.dp))
                }
            }
        }
    }
}

/**
 * Picks a layout from the widget's size and the font scale, and drops elements that do not fit instead of cutting them:
 * narrow: current conditions, plus days when tall; wide: current conditions and the hourly chart (rain and wind rows
 * when there is height), plus days when very tall.
 */
@Composable
private fun Content(m: WidgetModel, daily: Boolean) {
    val fs = LocalFs.current
    val size: DpSize = LocalSize.current
    val inner = (size.height.value - 24).toInt()
    val width = (size.width.value - 32).toInt()
    val naturalLeft = 180.sc(fs)
    if (width < LEFT_WIDTH + GAP + 84) {
        val days = ((inner - naturalLeft - 8) / DAY_ROW.sc(fs)).coerceAtMost(7).coerceAtMost(m.days.size)
        if (daily && days < 3) {
            val place = hourRowFor(fs)
            val count = ((inner - place) / DAY_ROW.sc(fs)).coerceIn(1, maxOf(1, m.days.size))
            Column(GlanceModifier.fillMaxSize()) {
                PlaceLine(m, place)
                DayRows(m, count, wide = false, width = width, rowH = ((inner - place) / count).coerceAtMost(46.sc(fs)))
            }
        } else if (days >= 1) {
            val rowH = ((inner - naturalLeft - 8) / days).coerceIn(DAY_ROW.sc(fs), 46.sc(fs))
            Column(GlanceModifier.fillMaxSize()) {
                CurrentColumn(m, GlanceModifier.fillMaxWidth(), inner = naturalLeft, width = width)
                Spacer(GlanceModifier.defaultWeight())
                DayRows(m, days, wide = false, width = width, rowH = rowH)
            }
        } else {
            CurrentColumn(m, GlanceModifier.fillMaxSize(), inner = inner, width = width)
        }
        return
    }
    val top = 150.sc(fs)
    if (daily && inner >= top + DAY_TOP_GAP + dayBarsHeight(fs)) {
        // Tall enough to stack: the days get the full width, so more of them fit.
        Column(GlanceModifier.fillMaxSize()) {
            CompleteTop(m, top, width)
            Spacer(GlanceModifier.height(DAY_TOP_GAP.dp))
            DayChart(m, GlanceModifier.fillMaxWidth().height((inner - top - DAY_TOP_GAP).dp), inner - top - DAY_TOP_GAP, width)
        }
        return
    }
    val hourRow = hourRowFor(fs)
    val valueRow = valueRowFor(fs)
    val beside = width - LEFT_WIDTH - GAP
    // The metrics are set apart from the chart with the width its columns do not need.
    val air = minOf(beside % 42, (beside - GUTTER) % 42, 16).coerceAtLeast(0)
    val leftWidth = LEFT_WIDTH + air / 2
    val chartWidth = beside - air
    val tight = fs > 1f && inner < hourRow + MIN_CHART + LANE.sc(fs) + valueRow
    val lane = if (tight) TIGHT_LANE else LANE.sc(fs)
    val minChart = if (tight) TIGHT_CHART else MIN_CHART
    val fullTop = hourRow + minChart + lane + valueRow
    val dayRows = ((inner - fullTop - 10) / DAY_ROW.sc(fs)).coerceAtMost(7).coerceAtMost(m.days.size)
    val withDays = !daily && dayRows >= 2
    val rowH = if (withDays) ((inner - fullTop - 10) / dayRows).coerceIn(DAY_ROW.sc(fs), 46.sc(fs)) else DAY_ROW.sc(fs)
    // Space the day rows do not need goes to the hourly block.
    val chartHeight = if (withDays) inner - 10 - dayRows * rowH else inner
    val spare = chartHeight - hourRow - minChart
    val block = spare >= lane + valueRow
    val showWind = block && spare >= lane + 2 * valueRow
    val showPop = !block && chartHeight - hourRow - valueRow >= 64
    val gutter = if (block || showPop) gutterFor(chartWidth) else 0
    val count = ((chartWidth - gutter) / 42).coerceIn(2, 6)
    val topSize = if (withDays) GlanceModifier.fillMaxWidth().height(chartHeight.dp) else GlanceModifier.fillMaxSize()
    Column(GlanceModifier.fillMaxSize()) {
        Row(topSize) {
            CurrentColumn(
                m, GlanceModifier.width(leftWidth.dp).fillMaxHeight(), inner = chartHeight, width = leftWidth,
            )
            Spacer(GlanceModifier.width((GAP + air - air / 2).dp))
            if (daily) DayChart(m, GlanceModifier.defaultWeight().fillMaxHeight(), chartHeight, chartWidth)
            else HourChart(m, GlanceModifier.defaultWeight().fillMaxHeight(), count, chartHeight, showWind, block, showPop, chartWidth, if (tight) lane else null)
        }
        if (withDays) {
            Spacer(GlanceModifier.height(6.dp))
            Box(GlanceModifier.fillMaxWidth().height(1.dp).background(Color(0x22808080), Color(0x33808080))) {}
            Spacer(GlanceModifier.defaultWeight())
            DayRows(m, dayRows, wide = true, width = width, rowH = rowH)
        }
    }
}

// ---- receivers ----

class DailyWidgetReceiver : NimbusWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyWidget()
}

open class NimbusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NimbusWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}
