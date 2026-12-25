package app.nimbus.widget

import app.nimbus.domain.rangeSpan
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import java.util.concurrent.ConcurrentHashMap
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
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.format.DateFormat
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
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import kotlinx.coroutines.delay
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.state.updateAppWidgetState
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
import app.nimbus.domain.GlanceChart
import app.nimbus.domain.HourPoint
import app.nimbus.domain.Intensity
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
        val place = g.settings.lastLocation.first() ?: g.settings.savedPlaces.first().firstOrNull() ?: return null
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

    val main get() = if (light) 0xFF1B2433.toInt() else 0xFFFFFFFF.toInt()
    val secondary get() = if (light) 0xFF44546A.toInt() else 0xFFDCE6F2.toInt()
    val tertiary get() = if (light) 0xFF66778E.toInt() else 0xFFB4C2D4.toInt()
    val precip get() = if (light) 0xFF1F6FD0.toInt() else 0xFFA8D4FF.toInt()
    val bar get() = if (light) 0xFF2F7FE0.toInt() else 0xFF6FB4FF.toInt()
    val faint get() = if (light) 0x1F000000 else 0x33FFFFFF
    val guide get() = if (light) 0x55000000 else 0x55FFFFFF
    val shadow get() = if (light) 0x00000000 else 0x73000000
    val barText get() = if (light) 0xFF1B2433.toInt() else 0xE6FFFFFF.toInt()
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
private fun barArea(h: Int, k: Float) = h - 6 * k

/**
 * Rain bars, one per column, on a fixed scale where [full] mm fills the lane. Each amount is written at the foot
 * of its column, with a faint shadow so it reads over both the bar and the sky.
 */
private fun rainBars(mm: List<Double>, labels: List<String>, full: Double, guides: Boolean, widthDp: Int, heightDp: Int, fontScale: Float): ImageProvider {
    val k = 3f
    val w = (widthDp * k).toInt().coerceAtLeast(2)
    val h = (heightDp * k).toInt().coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = Ink.guide
    c.drawRect(0f, h - 1f * k, w.toFloat(), h.toFloat(), p)
    val col = w.toFloat() / mm.size
    val bw = minOf(36 * k, col - 4 * k)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11 * k * fontScale
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        setShadowLayer(2 * k, 0f, 0f, Ink.shadow)
    }
    if (guides) {
        listOf(Intensity.MODERATE, Intensity.HEAVY).forEach { v ->
            val y = h - RainScale.fraction(v, full) * barArea(h, k)
            val behindText = y > h - 4 * k - text.textSize
            var x = 0f
            while (x < w) {
                val i = (x / col).toInt().coerceAtMost(mm.size - 1)
                val clear = text.measureText(labels[i]) / 2 + 4 * k
                if (!behindText || kotlin.math.abs(x + 1.5f * k - (i + 0.5f) * col) > clear) c.drawRect(x, y, x + 3 * k, y + 1f * k, p)
                x += 7 * k
            }
        }
    }
    mm.forEachIndexed { i, v ->
        val x = (i + 0.5f) * col
        if (v > 0) {
            val top = h - RainScale.barHeight(v, full, barArea(h, k), k)
            p.color = Ink.bar
            c.drawRoundRect(RectF(x - bw / 2, top, x + bw / 2, h.toFloat()), minOf(3 * k, (h - top) / 2), minOf(3 * k, (h - top) / 2), p)
        }
        text.color = if (v > 0) Ink.barText else Ink.tertiary
        c.drawText(labels[i], x, h - 4 * k, text)
    }
    return ImageProvider(bmp)
}

/** "mod" and "heavy", level with the guide lines of [rainBars]. */
private fun guideLabels(full: Double, widthDp: Int, heightDp: Int): ImageProvider {
    val k = 3f
    val w = (widthDp * k).toInt()
    val h = (heightDp * k).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ink.secondary
        textSize = 9 * k
        textAlign = Paint.Align.RIGHT
    }
    listOf(Intensity.MODERATE to "mod", Intensity.HEAVY to "heavy").forEach { (v, name) ->
        c.drawText(name, w - 1 * k, h - RainScale.fraction(v, full) * barArea(h, k) + 3 * k, t)
    }
    return ImageProvider(bmp)
}

/**
 * One weather icon per column, as one bitmap so it spans the columns evenly. One series is drawn as a smooth line.
 * High and low series become vertical range bars with the numbers in fixed rows above and below, or the numbers
 * alone when too short for a bar. [current] is marked on the first bar.
 */
private fun lineChart(
    icons: List<Pair<Condition, Boolean>>, lines: List<List<Double>>, temps: List<List<Double>>,
    labels: List<List<String>>, widthDp: Int, heightDp: Int, palette: TempPalette, minRange: Double, iconSet: IconSet, current: Double?,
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
    val numbersOnly = lines.size > 1 && heightDp < 72
    val iconSize = (if (numbersOnly) 14 else if (short) 16 else if (lines.size > 1) (heightDp * 0.22f).toInt().coerceIn(20, 28) else (heightDp * 0.3f).toInt().coerceIn(22, 32)) * k
    val painter = painter(iconSet)
    icons.forEachIndexed { i, (condition, isDay) ->
        c.save()
        c.translate(xs[i] - iconSize / 2, 1 * k)
        painter.draw(c, iconSize, iconSize, condition, isDay)
        c.restore()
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

    if (lines.size > 1) {
        val (highs, lows) = temps
        val lo = lows.min()
        val hi = highs.max()
        val highBase = iconSize + 16 * k
        val top = highBase + 5 * k
        val bottom = h - 19 * k
        val bw = 7 * k
        for (i in 0 until n) {
            p.color = Ink.faint
            c.drawRoundRect(RectF(xs[i] - bw / 2, top, xs[i] + bw / 2, bottom), bw / 2, bw / 2, p)
            val (y0, y1) = rangeSpan(lows[i], highs[i], lo, hi, top, bottom, bw)
            p.color = 0xFF000000.toInt() // opaque, so the gradient isn't faded by the track's alpha
            p.shader = LinearGradient(
                0f, y0, 0f, y1,
                WeatherPalette.temperature(highs[i], palette).toArgb(), WeatherPalette.temperature(lows[i], palette).toArgb(), Shader.TileMode.CLAMP,
            )
            c.drawRoundRect(RectF(xs[i] - bw / 2, y0, xs[i] + bw / 2, y1), bw / 2, bw / 2, p)
            p.shader = null
            if (i == 0 && current != null) {
                val at = current.coerceIn(lows[i], highs[i])
                val y = rangeSpan(at, at, lo, hi, top, bottom, 0f).second.coerceIn(y0 + bw / 2, y1 - bw / 2)
                p.color = 0xFF33415C.toInt()
                c.drawCircle(xs[i], y, bw * 0.6f, p)
                p.color = 0xFFFFFFFF.toInt()
                c.drawCircle(xs[i], y, bw * 0.35f, p)
            }
            t.color = Ink.main
            c.drawText(labels[0][i], xs[i], highBase, t)
            t.color = Ink.secondary
            c.drawText(labels[1][i], xs[i], h - 3 * k, t)
        }
        return ImageProvider(bmp)
    }

    val top = 1 * k + iconSize + 17 * k
    val ys = lineYs(lines, top, maxOf(h - 5 * k, top), minRange)[0]
    val path = Path().apply {
        moveTo(xs[0], ys[0])
        for (i in 1 until n) {
            val i0 = maxOf(i - 2, 0)
            val i3 = minOf(i + 1, n - 1)
            cubicTo(
                xs[i - 1] + (xs[i] - xs[i0]) / 6, ys[i - 1] + (ys[i] - ys[i0]) / 6,
                xs[i] - (xs[i3] - xs[i - 1]) / 6, ys[i] - (ys[i3] - ys[i - 1]) / 6,
                xs[i], ys[i],
            )
        }
    }
    val colors = temps[0].map { WeatherPalette.temperature(it, palette).toArgb() }
    p.style = Paint.Style.STROKE
    p.strokeWidth = 2.5f * k
    p.strokeCap = Paint.Cap.ROUND
    p.color = colors[0]
    if (n > 1) p.shader = LinearGradient(xs.first(), 0f, xs.last() + 1f, 0f, colors.toIntArray(), FloatArray(n) { (xs[it] - xs.first()) / (xs.last() - xs.first() + 1f) }, Shader.TileMode.CLAMP)
    c.drawPath(path, p)
    p.shader = null
    p.style = Paint.Style.FILL
    p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    for (i in 0 until n) c.drawCircle(xs[i], ys[i], 5f * k, p)
    p.xfermode = null
    t.color = Ink.main
    for (i in 0 until n) {
        p.color = colors[i]
        c.drawCircle(xs[i], ys[i], 3f * k, p)
        c.drawText(labels[0][i], xs[i], ys[i] - 9 * k, t)
    }
    return ImageProvider(bmp)
}

// ---- widgets ----

/** One resizable widget: the layout is picked from its current size. */
class NimbusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    companion object {
        /** Widgets with a running session, which can redraw fast enough to animate. */
        val live: MutableSet<GlanceId> = ConcurrentHashMap.newKeySet()
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // The first tap after an idle spell starts here, so show the cache now; the effect below refreshes it.
        val first = WidgetData.load(context, fetch = false) ?: WidgetData.load(context)
        val settings = context.graph.settings
        provideContent {
            val current by settings.settings.collectAsState(initial = null)
            val state = currentState<Preferences>()
            DisposableEffect(Unit) {
                live += id
                onDispose { live -= id }
            }
            var model by remember { mutableStateOf(first) }
            // A running session does not call provideGlance again, so reload here.
            LaunchedEffect(current, state[REFRESH_KEY]) {
                if (current != null) WidgetData.load(context)?.let { model = it }
            }
            CompositionLocalProvider(LocalPill provides state[PILL_KEY]) { Frame(model, state[DAILY_KEY] ?: false) }
        }
    }

    @Composable
    fun Frame(model: WidgetModel?, daily: Boolean = false) {
        val size = LocalSize.current
        Ink.light = model?.plain == true && model.light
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

@Composable
private fun PlaceLine(m: WidgetModel, daily: Boolean?, height: Int = hourRowFor(LocalFs.current)) {
    Row(GlanceModifier.fillMaxWidth().height(height.dp), verticalAlignment = Alignment.CenterVertically) {
        if (m.bundle.place.isCurrentLocation) {
            IconSlot { Image(ImageProvider(R.drawable.ic_near_me), contentDescription = "Current location", colorFilter = ColorFilter.tint(W.text), modifier = GlanceModifier.size(12.dp)) }
            Spacer(GlanceModifier.width(3.dp))
        }
        val name = m.bundle.place.name
        Text(
            name,
            style = W.style(if (daily == null) 14 else when { name.length <= 7 -> 14; name.length <= 10 -> 12; else -> 11 }, weight = FontWeight.Medium),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
    }
}

@Composable
private fun HighLow(m: WidgetModel) {
    val t = m.today ?: return
    Text("H ${m.units.temp(t.tempMax)}  L ${m.units.temp(t.tempMin)}", style = W.style(13, W.secondary), maxLines = 1)
}

private const val DAY_ROW = 30
private const val ICON_SLOT = 20
private const val LEFT_WIDTH = 116
private const val GAP = 4
private const val MIN_CHART = 74
private const val LANE = 32
private const val DAY_GUTTER = 18
private const val GUTTER = 26
private const val TIGHT_LANE = 30
private const val TIGHT_CHART = 64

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
private fun MeasureIcon(res: Int, color: androidx.glance.unit.ColorProvider) {
    Image(ImageProvider(res), contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = GlanceModifier.size(16.dp))
}

/** Every icon in the left column is centred in a slot of one width, so icons and texts line up. */
@Composable
private fun IconSlot(content: @Composable () -> Unit) {
    Box(GlanceModifier.width(ICON_SLOT.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun DetailLine(res: Int, color: androidx.glance.unit.ColorProvider, text: String, height: Int) {
    Row(GlanceModifier.height(height.dp), verticalAlignment = Alignment.CenterVertically) {
        IconSlot { MeasureIcon(res, color) }
        Spacer(GlanceModifier.width(3.dp))
        Text(text, style = W.style(13, color), maxLines = 1)
    }
}

/**
 * The left block. What is kept as the widget shrinks, most important first:
 * place and temperature, view toggle, high/low, condition, rain chance, rain amount, wind, feels like.
 * [wind] and [rain] allow those lines; with a view toggle ([daily] not null) there are no rain lines.
 */
@Composable
private fun CurrentColumn(
    m: WidgetModel, modifier: GlanceModifier, inner: Int, width: Int, tempSize: Int = 42,
    wind: Boolean = true, rain: Boolean = true, daily: Boolean? = null,
) {
    val fs = LocalFs.current
    val row = valueRowFor(fs)
    val temp = m.units.temp(m.temperature)
    val low = inner < 110
    val hasToggle = daily != null
    val tiny = !hasToggle && inner < 90
    // With a toggle, the rows shrink step by step before high/low or the condition are given up.
    val size = if (!hasToggle) null else LeftSize.entries.firstOrNull { inner >= it.height.sc(fs) }
    // Below the smallest step the toggle has no row of its own and sits beside the temperature.
    val toggleBeside = hasToggle && size == null
    val placeH = when { tiny -> 18.sc(fs); size != null -> size.place.sc(fs); toggleBeside -> 20.sc(fs); else -> hourRowFor(fs) }
    val tempH = (size?.temp ?: if (tiny) 35 else if (toggleBeside) 42 else if (low) 40 else 55).sc(fs)
    val toggleRow = size?.toggle?.sc(fs) ?: 0
    var left = inner - placeH - tempH - toggleRow
    val hlH = (size?.line ?: 18).sc(fs)
    // High/low comes before the condition when only one of them fits beside a toggle.
    val toggleHl = hasToggle && m.today != null && width >= 90 && left >= hlH
    if (toggleHl) left -= hlH
    // Chance and amount share a line where both fit, and are stacked where they do not.
    val oneLine = width >= 130 * fs
    var rainLines = 0
    var rainH = row
    if (!hasToggle && rain && m.today != null) {
        val wanted = if (oneLine) 1 else 2
        if (left < wanted * rainH) rainH = 16.sc(fs)
        rainLines = (left / rainH).coerceIn(0, wanted)
        left -= rainLines * rainH
    }
    val condH = (size?.cond ?: if (toggleBeside) 20 else 26).sc(fs)
    val showCond = left >= condH
    if (showCond) left -= condH
    val hl = m.today?.let { "H ${m.units.temp(it.tempMax)}  L ${m.units.temp(it.tempMin)}" }
    val inlineHl = !hasToggle && showCond && hl != null && (m.condition.label.length + 3 + hl.length) * 6.6 * fs <= width - 30
    var showHl = toggleHl
    if (!hasToggle && !inlineHl && width >= 90 && left >= hlH) {
        showHl = true
        left -= hlH
    }
    val showWind = wind && width >= 100 && left >= row
    val compact = width < 118 * fs
    val tempFont = when {
        tiny -> 26
        toggleBeside -> 30
        size != null && size != LeftSize.Full -> if (temp.length >= 4) minOf(size.font, 32) else size.font
        low -> 30
        temp.length >= 4 -> if (width < 100) 30 else 36
        width < 100 -> 36
        else -> tempSize
    }
    Column(modifier) {
        PlaceLine(m, daily, placeH)
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(temp, style = W.style(tempFont), maxLines = 1)
            m.feelsLike?.takeIf { !toggleBeside && temp.length < 4 && width >= 110 }?.let {
                val feels = "feels ${m.units.temp(it)}"
                val paint = Paint().apply { textSize = tempFont * fs }
                val room = width - paint.measureText(temp) - 6
                val feelsFont = (13 downTo 11).firstOrNull { size -> paint.textSize = size * fs; paint.measureText(feels) <= room }
                if (feelsFont != null) Text(feels, style = W.style(feelsFont, W.secondary), maxLines = 1, modifier = GlanceModifier.padding(start = 4.dp, bottom = 6.dp))
            }
            if (daily != null && toggleBeside) {
                Spacer(GlanceModifier.defaultWeight())
                ViewToggle(daily)
            }
        }
        if (showCond) {
            Row(GlanceModifier.fillMaxWidth().height(condH.dp), verticalAlignment = Alignment.CenterVertically) {
                IconSlot { Image(icon(m.condition, m.isDay, 72, m.iconSet), contentDescription = null, modifier = GlanceModifier.size(ICON_SLOT.dp)) }
                Spacer(GlanceModifier.width(3.dp))
                Text(m.condition.label, style = W.style(if (compact) 12 else 13), maxLines = 1)
                if (inlineHl && hl != null) Text("  \u00b7  $hl", style = W.style(if (compact) 12 else 13, W.secondary), maxLines = 1)
            }
        }
        if (showHl) HighLow(m)
        Spacer(GlanceModifier.defaultWeight())
        if (showWind) {
            DetailLine(R.drawable.ic_wind, W.secondary, "${UnitFormatter.arrow(m.bundle.current.windDirection)} ${m.units.wind(m.bundle.current.windSpeed)}", row)
        }
        m.today?.takeIf { rainLines > 0 }?.let { t ->
            val chance = "${t.precipProbability}%"
            val amount = m.units.precipCompact(t.precipSum)
            if (oneLine) Row(GlanceModifier.fillMaxWidth()) {
                DetailLine(R.drawable.ic_rain, W.precip, chance, rainH)
                Spacer(GlanceModifier.width(4.dp))
                DetailLine(R.drawable.ic_precip, W.precip, amount, rainH)
            } else {
                DetailLine(R.drawable.ic_rain, W.precip, chance, rainH)
                if (rainLines > 1) DetailLine(R.drawable.ic_precip, W.precip, amount, rainH)
            }
        }
        if (daily != null && !toggleBeside) Box(GlanceModifier.fillMaxWidth().height(toggleRow.dp), contentAlignment = Alignment.BottomStart) {
            ViewToggle(daily)
        }
    }
}

/** Row heights and temperature size of the left block beside a toggle, roomiest first. */
private enum class LeftSize(val place: Int, val temp: Int, val font: Int, val cond: Int, val line: Int, val toggle: Int) {
    Full(22, 55, 42, 26, 18, 30),
    Medium(22, 50, 38, 22, 16, 28),
    Small(20, 42, 32, 20, 16, 28);

    val height = place + temp + cond + line + toggle
}

private class ChartRow(val cells: List<String>, val colors: List<androidx.glance.unit.ColorProvider>, val icon: Int? = null)

/**
 * Header labels, icons with temperature line(s), rain bars when [lane] is given, then rows of values. A left column
 * holds the rain guide labels and the row icons.
 */
@Composable
private fun Chart(
    labels: List<String>, icons: List<Pair<Condition, Boolean>>, lines: List<List<Double>>, temps: List<List<Double>>,
    lineLabels: List<List<String>>, rows: List<ChartRow>,
    modifier: GlanceModifier, height: Int, widthDp: Int, palette: TempPalette, minRange: Double, iconSet: IconSet,
    lane: List<Double>? = null, laneLabels: List<String> = emptyList(), laneFull: Double = RainScale.HOUR_MAX, gutter: Int = 0, guides: Boolean = false, tightLane: Int? = null, current: Double? = null,
) {
    val fs = LocalFs.current
    val hourRow = hourRowFor(fs)
    val valueRow = valueRowFor(fs)
    val laneH = if (lane != null) tightLane ?: LANE.sc(fs) else 0
    val chart = (height - hourRow - laneH - valueRow * rows.size).coerceAtLeast(30)
    Row(modifier) {
        if (gutter > 0) {
            Column(GlanceModifier.width(gutter.dp).fillMaxHeight()) {
                Cell(hourRow) {}
                Cell(chart) {}
                if (lane != null) Image(guideLabels(laneFull, gutter, laneH), contentDescription = null, modifier = GlanceModifier.size(gutter.dp, laneH.dp))
                rows.forEach { r -> Cell(valueRow) { r.icon?.let { MeasureIcon(it, if (it == R.drawable.ic_wind) W.tertiary else W.precip) } } }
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
                lineChart(icons, lines, temps, lineLabels, widthDp - gutter, chart, palette, minRange, iconSet, current),
                contentDescription = icons.joinToString { it.first.label },
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxWidth().height(chart.dp),
            )
            if (lane != null) {
                Image(
                    rainBars(lane, laneLabels, laneFull, guides, widthDp - gutter, laneH, fs),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = GlanceModifier.fillMaxWidth().height(laneH.dp),
                )
            }
            rows.forEach { r ->
                Row(GlanceModifier.fillMaxWidth().height(valueRow.dp)) {
                    r.cells.forEachIndexed { i, text ->
                        Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text(text, style = W.style(13, r.colors[i]), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** The label column, only where two columns still fit beside it. */
private fun gutterFor(chartWidth: Int, gutter: Int = GUTTER) = if (chartWidth - gutter >= 84) gutter else 0

private fun amount(m: WidgetModel, mm: Double) = if (mm > 0) m.units.precip(mm).substringBefore(' ') else "0"

private fun minRange(m: WidgetModel) = if (m.units.system == UnitSystem.Imperial) 9.0 else 5.0

/** The next hours (the current one is on the left). With [block], rain amount bars with the chance below. */
@Composable
private fun HourChart(m: WidgetModel, modifier: GlanceModifier, count: Int, height: Int, showWind: Boolean, block: Boolean, showPop: Boolean, widthDp: Int, tightLane: Int?) {
    val hours = m.hours.drop(1).take(count)
    if (hours.isEmpty()) return
    val quiet = W.tertiary
    val rows = buildList {
        if (block || showPop) add(ChartRow(hours.map { "${it.precipProbability}%" }, hours.map { if (it.precipProbability >= 20) W.precip else quiet }, icon = R.drawable.ic_rain))
        if (showWind) add(ChartRow(hours.map { "${UnitFormatter.arrow(it.windDirection)}${m.units.windValue(it.windSpeed)}" }, hours.map { W.secondary }, icon = R.drawable.ic_wind))
    }
    Chart(
        hours.map { m.time.hour(it.time) }, hours.map { it.condition to it.isDay },
        listOf(hours.map { m.units.tempValue(it.temperature).toDouble() }), listOf(hours.map { it.temperature }),
        listOf(hours.map { m.units.temp(it.temperature) }), rows, modifier, height, widthDp, m.palette, minRange(m), m.iconSet,
        // A dry spell gets no empty chart; the line takes the space.
        lane = if (block && hours.any { it.precipitation > 0 }) hours.map { it.precipitation } else null,
        laneLabels = hours.map { amount(m, it.precipitation) },
        gutter = if (block) gutterFor(widthDp) else if (showPop) gutterFor(widthDp, DAY_GUTTER) else 0, guides = block, tightLane = tightLane,
    )
}

/** The coming days: icons with a high-low range bar and its temperatures, then rain amount and chance. */
@Composable
private fun DayChart(m: WidgetModel, modifier: GlanceModifier, count: Int, height: Int, block: Boolean, showPop: Boolean, widthDp: Int) {
    val days = m.days.take(count)
    if (days.isEmpty()) return
    val gutter = if (block || showPop) gutterFor(widthDp, DAY_GUTTER) else 0
    val rows = buildList {
        if (block) add(ChartRow(days.map { amount(m, it.precipSum) }, days.map { W.precip }, icon = R.drawable.ic_precip))
        if (block || showPop) add(ChartRow(days.map { "${it.precipProbability}%" }, days.map { W.precip }, icon = R.drawable.ic_rain))
    }
    val labels = days.mapIndexed { i, d -> if (i == 0) "Today" else m.time.weekday(d.date + 12 * 3600) }
    Chart(
        labels, days.map { it.condition to true },
        listOf(days.map { m.units.tempValue(it.tempMax).toDouble() }, days.map { m.units.tempValue(it.tempMin).toDouble() }),
        listOf(days.map { it.tempMax }, days.map { it.tempMin }),
        listOf(days.map { m.units.temp(it.tempMax) }, days.map { m.units.temp(it.tempMin) }), rows, modifier, height, widthDp, m.palette, minRange(m), m.iconSet,
        gutter = gutter, current = m.temperature,
    )
}

class ToggleViewAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        var target = false
        updateAppWidgetState(context, glanceId) { target = !(it[DAILY_KEY] ?: false) }
        val from = if (target) 0f else 1f
        // Widgets cannot animate, so slide the highlight with a few quick updates, then switch the content.
        // A stopped session is too slow to start for that, so it switches in one step.
        for (t in if (glanceId in NimbusWidget.live) listOf(0.25f, 0.6f, 0.9f) else emptyList()) {
            updateAppWidgetState(context, glanceId) { it[PILL_KEY] = from + (if (target) t else -t) }
            NimbusWidget().update(context, glanceId)
            delay(45)
        }
        updateAppWidgetState(context, glanceId) {
            it[DAILY_KEY] = target
            it.remove(PILL_KEY)
        }
        NimbusWidget().update(context, glanceId)
    }
}

private val DAILY_KEY = booleanPreferencesKey("daily")
private val PILL_KEY = floatPreferencesKey("pill")
private val LocalPill = compositionLocalOf<Float?> { null }
internal val REFRESH_KEY = longPreferencesKey("refreshed")

/** Track and highlight of the view switch; [at] is 0 for the first icon, 1 for the second, in between while sliding. */
private fun pill(widthDp: Int, heightDp: Int, at: Float): ImageProvider {
    val k = 3
    val w = widthDp * k
    val h = heightDp * k
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = if (Ink.light) 0x14000000 else 0x30FFFFFF
    c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
    val inset = 2f * k
    val slot = (w - 2 * inset) / 2
    p.color = if (Ink.light) 0x26000000 else 0x99FFFFFF.toInt()
    val x = inset + slot * at
    c.drawRoundRect(RectF(x, inset, x + slot, h - inset), (h - 2 * inset) / 2, (h - 2 * inset) / 2, p)
    return ImageProvider(bmp)
}

private const val PILL_W = 52
private const val PILL_H = 26
private val unselectedIcon: androidx.glance.unit.ColorProvider get() = if (Ink.light) W.secondary else provider(0xE6FFFFFF.toInt())
private val selectedIcon: androidx.glance.unit.ColorProvider get() = if (Ink.light) W.text else provider(0xFF33415C.toInt())

/** Hours and days icons in one pill; the selected one sits on the highlight. Any tap on it switches. */
@Composable
private fun ViewToggle(daily: Boolean) {
    val pw = PILL_W
    val ph = PILL_H
    val at = LocalPill.current ?: if (daily) 1f else 0f
    Box(GlanceModifier.size(pw.dp, (ph + 2).dp), contentAlignment = Alignment.CenterStart) {
    Box(GlanceModifier.size(pw.dp, ph.dp).clickable(actionRunCallback<ToggleViewAction>()), contentAlignment = Alignment.CenterStart) {
        Image(pill(pw, ph, at), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
        Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            listOf(R.drawable.ic_view_hours to "Hours", R.drawable.ic_view_days to "Days").forEachIndexed { i, (icon, label) ->
                val selected = (at >= 0.5f) == (i == 1)
                Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Image(
                        ImageProvider(icon),
                        contentDescription = if (selected) "$label, selected" else "Show ${label.lowercase()}",
                        colorFilter = ColorFilter.tint(if (selected) selectedIcon else unselectedIcon),
                        modifier = GlanceModifier.size(16.dp),
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun DayRows(m: WidgetModel, count: Int, wide: Boolean, width: Int, rowH: Int) {
    val showPop = wide && width >= 250
    val showMin = wide || width >= 130
    val showDate = wide || width >= 130
    val showIcon = wide || width >= 100
    val days = m.days.take(count)
    val iconSize = (rowH - 6).coerceIn(24, if (wide) 36 else 32)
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
                    modifier = if (showDate) GlanceModifier.width(if (wide) 70.dp else 56.dp) else GlanceModifier.defaultWeight(),
                    maxLines = 1,
                )
                if (showIcon) Box(GlanceModifier.size((iconSize + (if (wide) 6 else 2)).dp, iconSize.dp), contentAlignment = Alignment.CenterStart) {
                    Image(icon(d.condition, true, 108, m.iconSet), contentDescription = d.condition.label, modifier = GlanceModifier.size(iconSize.dp))
                }
                if (wide) {
                    if (showPop) Text(
                        if (d.precipProbability >= 20) "${d.precipProbability}%" else "",
                        style = W.style(12, W.precip).copy(textAlign = TextAlign.Center),
                        modifier = GlanceModifier.width(38.dp),
                    )
                    Text(
                        m.units.temp(d.tempMin),
                        style = W.style(14, W.secondary).copy(textAlign = TextAlign.End),
                        modifier = GlanceModifier.width(36.dp),
                    )
                    Image(
                        rangeBar(d.tempMin, d.tempMax, lo, hi, m.palette),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = GlanceModifier.defaultWeight().height(6.dp).padding(horizontal = 8.dp),
                    )
                    Text(m.units.temp(d.tempMax), style = W.style(14, weight = FontWeight.Medium), modifier = GlanceModifier.width(34.dp))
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
    val naturalLeft = 164.sc(fs)
    if (width < LEFT_WIDTH + GAP + 84) {
        val days = ((inner - naturalLeft - 8) / DAY_ROW.sc(fs)).coerceAtMost(7).coerceAtMost(m.days.size)
        if (days >= 1) {
            val rowH = ((inner - naturalLeft - 8) / days).coerceIn(DAY_ROW.sc(fs), 46.sc(fs))
            Column(GlanceModifier.fillMaxSize()) {
                CurrentColumn(m, GlanceModifier.fillMaxWidth(), inner = naturalLeft, width = width, tempSize = 46)
                Spacer(GlanceModifier.defaultWeight())
                DayRows(m, days, wide = false, width = width, rowH = rowH)
            }
        } else {
            CurrentColumn(m, GlanceModifier.fillMaxSize(), inner = inner, width = width, tempSize = 46)
        }
        return
    }
    val hourRow = hourRowFor(fs)
    val valueRow = valueRowFor(fs)
    val chartWidth = width - LEFT_WIDTH - GAP
    val tight = fs > 1f && inner < hourRow + MIN_CHART + LANE.sc(fs) + valueRow
    val lane = if (tight) TIGHT_LANE else LANE.sc(fs)
    val minChart = if (tight) TIGHT_CHART else MIN_CHART
    val fullTop = hourRow + minChart + lane + valueRow
    val dayRows = ((inner - fullTop - 14) / DAY_ROW.sc(fs)).coerceAtMost(7).coerceAtMost(m.days.size)
    val withDays = dayRows >= 2
    val rowH = if (withDays) ((inner - fullTop - 14) / dayRows).coerceIn(DAY_ROW.sc(fs), 46.sc(fs)) else DAY_ROW.sc(fs)
    // Space the day rows do not need goes to the hourly block.
    val chartHeight = if (withDays) inner - 14 - dayRows * rowH else inner
    val spare = chartHeight - hourRow - minChart
    val block = spare >= lane + valueRow
    val showWind = block && spare >= lane + 2 * valueRow
    val showPop = !block && chartHeight - hourRow - valueRow >= 64
    val showDays = daily && !withDays
    val gutter = if (block) gutterFor(chartWidth, if (showDays) DAY_GUTTER else GUTTER) else if (showPop) gutterFor(chartWidth, DAY_GUTTER) else 0
    val count = ((chartWidth - gutter) / 42).coerceIn(2, 6)
    val top = if (withDays) GlanceModifier.fillMaxWidth().height(chartHeight.dp) else GlanceModifier.fillMaxSize()
    Column(GlanceModifier.fillMaxSize()) {
        Row(top) {
            CurrentColumn(
                m, GlanceModifier.width(LEFT_WIDTH.dp).fillMaxHeight(), inner = chartHeight, width = LEFT_WIDTH,
                wind = !withDays,
                rain = false,
                daily = if (withDays) null else daily,
            )
            Spacer(GlanceModifier.width(GAP.dp))
            if (showDays) DayChart(m, GlanceModifier.defaultWeight().fillMaxHeight(), count, chartHeight, block, showPop, chartWidth)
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

class NimbusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NimbusWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}
