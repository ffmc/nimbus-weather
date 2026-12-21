package app.nimbus.widget

import android.content.Context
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.background
import androidx.glance.appwidget.cornerRadius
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
import app.nimbus.domain.Condition
import app.nimbus.domain.DayPoint
import app.nimbus.domain.HourPoint
import app.nimbus.domain.TempPalette
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.WeatherBundle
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
) {
    fun with(units: UnitFormatter, palette: TempPalette) = WidgetModel(bundle, now, units, time, palette)

    val hours: List<HourPoint> = bundle.hourly.filter { it.time + 3600 > now }
    val days: List<DayPoint> = bundle.daily.filter { it.date + 86400 > now }

    /** Current conditions, or the forecast for this hour if the data is old. */
    private val stale = now - bundle.fetchedAt > 90 * 60
    val temperature: Double = if (stale) hours.firstOrNull()?.temperature ?: bundle.current.temperature else bundle.current.temperature
    val condition: Condition = if (stale) hours.firstOrNull()?.condition ?: bundle.current.condition else bundle.current.condition
    val isDay: Boolean = if (stale) hours.firstOrNull()?.isDay ?: bundle.current.isDay else bundle.current.isDay
    val today: DayPoint? = days.firstOrNull()
    val feelsLike: Double? = if (stale) null else bundle.current.feelsLike
}

object WidgetData {
    suspend fun load(context: Context): WidgetModel? {
        val g = context.graph
        val place = g.settings.lastLocation.first() ?: g.settings.savedPlaces.first().firstOrNull() ?: return null
        val now = System.currentTimeMillis() / 1000
        val cached = g.repository.cached(place)
        val bundle = if (cached == null || now - cached.fetchedAt > 60 * 60) {
            withTimeoutOrNull(20_000) { runCatching { g.repository.weather(place) }.getOrNull() } ?: cached
        } else cached
        bundle ?: return null
        return WidgetModel(
            bundle = bundle,
            now = now,
            units = UnitFormatter(g.settings.current().units),
            time = TimeFormat(bundle.utcOffsetSeconds, DateFormat.is24HourFormat(context)),
            palette = g.settings.current().tempPalette,
        )
    }
}

// ---- theme ----

private object W {
    val text = ColorProvider(Color(0xFFFFFFFF), Color(0xFFFFFFFF))
    val secondary = ColorProvider(Color(0xFFDCE6F2), Color(0xFFDCE6F2))
    val tertiary = ColorProvider(Color(0xFFB4C2D4), Color(0xFFB4C2D4))
    val precip = ColorProvider(Color(0xFFA8D4FF), Color(0xFFA8D4FF))

    fun style(size: Int, color: androidx.glance.unit.ColorProvider = text, weight: FontWeight = FontWeight.Normal) =
        TextStyle(
            color = color,
            fontSize = size.sp,
            fontWeight = weight,
            fontFamily = FontFamily.SansSerif,
        )
}

private val iconPainter = ThreadLocal.withInitial { WeatherIconPainter(WeatherIconPainter.Neutral) }

private fun icon(condition: Condition, isDay: Boolean, px: Int): ImageProvider =
    ImageProvider(iconPainter.get()!!.bitmap(px, condition, isDay))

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

/** Sky band plus smooth temperature line(s) for the chart columns, as one bitmap so it spans them evenly. */
private fun lineChart(
    sky: List<Pair<Condition, Boolean>>, lines: List<List<Double>>, scale: Pair<Double, Double>, temps: List<List<Double>>,
    labels: List<List<String>>, widthDp: Int, heightDp: Int, palette: TempPalette,
): ImageProvider {
    val k = 3f
    val w = (widthDp * k).toInt().coerceAtLeast(2)
    val h = (heightDp * k).toInt().coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val n = sky.size
    val col = w.toFloat() / n
    val bandY = 4 * k
    val bandH = 6 * k

    p.color = 0x33FFFFFF
    c.drawRoundRect(RectF(0f, bandY, w.toFloat(), bandY + bandH), bandH / 2, bandH / 2, p)
    var start = 0
    for (i in 1..n) {
        if (i == n || sky[i] != sky[start]) {
            p.color = WeatherPalette.band(sky[start].first, sky[start].second).toArgb()
            c.drawRoundRect(RectF(start * col + 1f, bandY, i * col - 1f, bandY + bandH), bandH / 2, bandH / 2, p)
            start = i
        }
    }

    val (lo, hi) = scale
    val top = bandY + bandH + 26 * k
    val bottom = h - (if (lines.size > 1) 26 else 6) * k
    val xs = List(n) { (it + 0.5f) * col }
    lines.forEachIndexed { li, values ->
        val alpha = if (li == 0) 0xFF else 0x99
        val ys = values.map {
            val f = if (hi - lo < 0.5) 0.5 else ((it - lo) / (hi - lo)).coerceIn(0.0, 1.0)
            bottom - f.toFloat() * (bottom - top).coerceAtLeast(1f)
        }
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
        val colors = temps[li].map { (WeatherPalette.temperature(it, palette).toArgb() and 0x00FFFFFF) or (alpha shl 24) }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.5f * k
        p.strokeCap = Paint.Cap.ROUND
        p.shader = LinearGradient(xs.first(), 0f, xs.last() + 1f, 0f, colors.toIntArray(), FloatArray(n) { (xs[it] - xs.first()) / (xs.last() - xs.first() + 1f) }, Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.FILL
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        for (i in 0 until n) c.drawCircle(xs[i], ys[i], 5f * k, p)
        p.xfermode = null
        for (i in 0 until n) {
            p.color = colors[i]
            c.drawCircle(xs[i], ys[i], 3f * k, p)
        }
        val t = Paint(Paint.ANTI_ALIAS_FLAG)
        t.color = if (li == 0) 0xFFFFFFFF.toInt() else 0xFFDCE6F2.toInt()
        t.textSize = 15 * k
        t.textAlign = Paint.Align.CENTER
        t.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        for (i in 0 until n) c.drawText(labels[li][i], xs[i], if (li == 0) ys[i] - 9 * k else ys[i] + 9 * k + t.textSize * 0.75f, t)
    }
    return ImageProvider(bmp)
}

// ---- widgets ----

/** One resizable widget: the layout is picked from its current size. */
class NimbusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = WidgetData.load(context)
        val settings = context.graph.settings
        provideContent {
            val current by settings.settings.collectAsState(initial = null)
            val s = current
            Frame(if (model != null && s != null) model.with(UnitFormatter(s.units), s.tempPalette) else model, currentState<Preferences>()[DAILY_KEY] ?: false)
        }
    }

    @Composable
    fun Frame(model: WidgetModel?, daily: Boolean = false) {
        val size = LocalSize.current
        val cur = model?.bundle?.current
        val sky = SkyBackground.bitmap(
            (size.width.value * 2).toInt().coerceAtLeast(2), (size.height.value * 2).toInt().coerceAtLeast(2), 48f,
            cur?.condition ?: Condition.PartlyCloudy, cur?.isDay ?: true,
        )
        Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(sky), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
            Box(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (model == null) Empty() else Content(model, daily)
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
private fun PlaceLine(m: WidgetModel, daily: Boolean?) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            (if (m.bundle.place.isCurrentLocation) "➤ " else "") + m.bundle.place.name,
            style = W.style(14, weight = FontWeight.Medium),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        if (daily != null) ViewToggle(daily)
    }
}

@Composable
private fun HighLow(m: WidgetModel, size: Int = 13) {
    val t = m.today ?: return
    Text("H ${m.units.temp(t.tempMax)}  L ${m.units.temp(t.tempMin)}", style = W.style(size, W.secondary), maxLines = 1)
}

private const val HOUR_ROW = 18
private const val VALUE_ROW = 22
private const val CHART_HEIGHT = 152
private const val DAY_ROW = 30
private const val LEFT_WIDTH = 124
private const val GAP = 8

private fun valueRowFor(chartHeight: Int) = if (chartHeight >= 120) VALUE_ROW else 19

@Composable
private fun Cell(height: Int, content: @Composable () -> Unit) {
    Box(GlanceModifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun MeasureIcon(res: Int, color: androidx.glance.unit.ColorProvider, size: Int = 16) {
    Image(ImageProvider(res), contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = GlanceModifier.size(size.dp))
}

/**
 * The left block: temperature with the feels-like beside it, the condition with its icon, high/low, then wind and
 * rain on the bottom rows. Those rows use the same height as the hourly chart's, so they line up with it.
 * Lines above them are added as the height allows.
 */
@Composable
private fun CurrentColumn(m: WidgetModel, modifier: GlanceModifier, inner: Int, tempSize: Int = 42, showWind: Boolean = false, daily: Boolean? = null) {
    val valueRow = valueRowFor(inner)
    val avail = inner - valueRow * (if (showWind) 2 else 1)
    val temp = m.units.temp(m.temperature)
    Column(modifier) {
        PlaceLine(m, daily)
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(temp, style = W.style(if (inner < 100) 34 else if (temp.length >= 4) 36 else tempSize), maxLines = 1)
            m.feelsLike?.takeIf { temp.length < 4 }?.let { Text("/${m.units.temp(it)}", style = W.style(15, W.secondary), maxLines = 1, modifier = GlanceModifier.padding(start = 2.dp, bottom = 6.dp)) }
        }
        if (avail >= 100) {
            Row(GlanceModifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(skyPill(WeatherPalette.band(m.condition, m.isDay), 22, 8), contentDescription = null, modifier = GlanceModifier.size(22.dp, 8.dp))
                Spacer(GlanceModifier.width(6.dp))
                Text(m.condition.label, style = W.style(13), maxLines = 1)
            }
        }
        if (avail >= 118) HighLow(m)
        Spacer(GlanceModifier.defaultWeight())
        if (showWind) {
            Row(GlanceModifier.fillMaxWidth().height(valueRow.dp), verticalAlignment = Alignment.CenterVertically) {
                MeasureIcon(R.drawable.ic_wind, W.secondary, 16)
                Spacer(GlanceModifier.width(3.dp))
                Text("${UnitFormatter.arrow(m.bundle.current.windDirection)} ${m.units.wind(m.bundle.current.windSpeed)}", style = W.style(13, W.secondary), maxLines = 1)
            }
        }
        m.today?.let { t ->
            Row(GlanceModifier.fillMaxWidth().height(valueRow.dp), verticalAlignment = Alignment.CenterVertically) {
                MeasureIcon(R.drawable.ic_rain, W.precip, 16)
                Spacer(GlanceModifier.width(3.dp))
                Text("${t.precipProbability}%", style = W.style(13, W.precip), maxLines = 1)
                Spacer(GlanceModifier.width(4.dp))
                MeasureIcon(R.drawable.ic_precip, W.precip, 16)
                Spacer(GlanceModifier.width(2.dp))
                Text(m.units.precipCompact(t.precipSum), style = W.style(13, W.precip), maxLines = 1)
            }
        }
    }
}

private class ChartRow(val cells: List<String>, val size: Int, val colors: List<androidx.glance.unit.ColorProvider>, val medium: Boolean = false, val icon: Int? = null)

/** Header labels, a sky band with temperature line(s), then rows of values. An icon column is added when rows carry icons. */
@Composable
private fun Chart(
    labels: List<String>, sky: List<Pair<Condition, Boolean>>, lines: List<List<Double>>, scale: Pair<Double, Double>, temps: List<List<Double>>,
    lineLabels: List<List<String>>, rows: List<ChartRow>,
    modifier: GlanceModifier, height: Int, widthDp: Int, palette: TempPalette,
) {
    val hourRow = if (height >= 95) HOUR_ROW else 14
    val valueRow = valueRowFor(height)
    val chart = (height - hourRow - valueRow * rows.size).coerceAtLeast(30)
    val iconCol = rows.any { it.icon != null }
    Row(modifier) {
        if (iconCol) {
            Column(GlanceModifier.width(18.dp).fillMaxHeight()) {
                Cell(hourRow) {}
                Cell(chart) {}
                rows.forEach { r -> Cell(valueRow) { r.icon?.let { MeasureIcon(it, W.tertiary) } } }
            }
        }
        Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
            Row(GlanceModifier.fillMaxWidth().height(hourRow.dp)) {
                labels.forEach { l ->
                    Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(l, style = W.style(12, W.secondary), maxLines = 1)
                    }
                }
            }
            Image(
                lineChart(sky, lines, scale, temps, lineLabels, widthDp - (if (iconCol) 18 else 0), chart, palette),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxWidth().height(chart.dp),
            )
            rows.forEach { r ->
                Row(GlanceModifier.fillMaxWidth().height(valueRow.dp)) {
                    r.cells.forEachIndexed { i, text ->
                        Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text(text, style = W.style(r.size, r.colors[i], if (r.medium) FontWeight.Medium else FontWeight.Normal), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** The next hours (the current one is on the left). */
@Composable
private fun HourChart(m: WidgetModel, modifier: GlanceModifier, count: Int, height: Int, showWind: Boolean, widthDp: Int) {
    val hours = m.hours.drop(1).take(count)
    if (hours.isEmpty()) return
    val rows = buildList {
        if (showWind) add(ChartRow(hours.map { "${UnitFormatter.arrow(it.windDirection)}${m.units.windValue(it.windSpeed)}" }, 13, hours.map { W.secondary }, icon = R.drawable.ic_wind))
        if (height >= 96) add(ChartRow(hours.map { "${it.precipProbability}%" }, 13, hours.map { if (it.precipProbability >= 20) W.precip else W.tertiary }, icon = if (showWind) R.drawable.ic_rain else null))
    }
    val shown = hours.map { m.units.tempValue(it.temperature).toDouble() }
    val span = m.hours.drop(1).take(24).map { m.units.tempValue(it.temperature).toDouble() }
    Chart(
        hours.map { m.time.hour(it.time) }, hours.map { it.condition to it.isDay }, listOf(shown), span.min() to span.max(), listOf(hours.map { it.temperature }),
        listOf(hours.map { m.units.temp(it.temperature) }), rows, modifier, height, widthDp, m.palette)
}

/** The coming days: sky band and high and low lines with their temperatures, then rain chance. */
@Composable
private fun DayChart(m: WidgetModel, modifier: GlanceModifier, count: Int, height: Int, widthDp: Int) {
    val days = m.days.take(count)
    if (days.isEmpty()) return
    val rows = buildList {
        if (height >= 110) add(ChartRow(days.map { "${it.precipProbability}%" }, 13, days.map { if (it.precipProbability >= 20) W.precip else W.tertiary }))
    }
    val labels = days.mapIndexed { i, d -> if (i == 0) "Today" else m.time.weekday(d.date + 12 * 3600) }
    Chart(labels, days.map { it.condition to true }, listOf(days.map { m.units.tempValue(it.tempMax).toDouble() }, days.map { m.units.tempValue(it.tempMin).toDouble() }),
        m.days.take(7).let { w -> m.units.tempValue(w.minOf { it.tempMin }).toDouble() to m.units.tempValue(w.maxOf { it.tempMax }).toDouble() },
        listOf(days.map { it.tempMax }, days.map { it.tempMin }),
        listOf(days.map { m.units.temp(it.tempMax) }, days.map { m.units.temp(it.tempMin) }), rows, modifier, height, widthDp, m.palette)
}

class ToggleViewAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { it[DAILY_KEY] = !(it[DAILY_KEY] ?: false) }
        NimbusWidget().update(context, glanceId)
    }
}

private val DAILY_KEY = booleanPreferencesKey("daily")

private fun pill(widthDp: Int, heightDp: Int): ImageProvider {
    val w = widthDp * 3
    val h = heightDp * 3
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0x40FFFFFF
    Canvas(bmp).drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
    return ImageProvider(bmp)
}

private fun skyPill(color: Color, widthDp: Int, heightDp: Int): ImageProvider {
    val w = widthDp * 3
    val h = heightDp * 3
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = color.toArgb()
    Canvas(bmp).drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
    return ImageProvider(bmp)
}

@Composable
private fun ViewToggle(daily: Boolean) {
    Box(GlanceModifier.size(30.dp, 22.dp).clickable(actionRunCallback<ToggleViewAction>()), contentAlignment = Alignment.Center) {
        Image(pill(30, 22), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
        Image(
            ImageProvider(if (daily) R.drawable.ic_view_hours else R.drawable.ic_view_days),
            contentDescription = if (daily) "Show hours" else "Show days",
            colorFilter = ColorFilter.tint(W.text),
            modifier = GlanceModifier.size(14.dp),
        )
    }
}

@Composable
private fun DayRows(m: WidgetModel, count: Int, wide: Boolean) {
    val days = m.days.take(count)
    val lo = days.minOfOrNull { it.tempMin } ?: 0.0
    val hi = days.maxOfOrNull { it.tempMax } ?: 0.0
    // Glance caps a Column at 10 children, so the day rows get their own.
    Column(GlanceModifier.fillMaxWidth()) {
        days.forEachIndexed { i, d ->
            val at = d.date + 12 * 3600
            Row(GlanceModifier.fillMaxWidth().height(DAY_ROW.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (i == 0) "Today" else m.time.weekday(at)) + " ${m.time.dayOfMonth(at)}",
                    style = W.style(if (wide) 14 else 13, weight = FontWeight.Medium),
                    modifier = GlanceModifier.width(if (wide) 70.dp else 56.dp),
                    maxLines = 1,
                )
                Box(GlanceModifier.size(if (wide) 30.dp else 26.dp, 22.dp), contentAlignment = Alignment.CenterStart) {
                    Image(skyPill(WeatherPalette.band(d.condition, true), 22, 8), contentDescription = d.condition.label, modifier = GlanceModifier.size(22.dp, 8.dp))
                }
                if (wide) {
                    Text(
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
                    Spacer(GlanceModifier.defaultWeight())
                    Text(m.units.temp(d.tempMin), style = W.style(14, W.secondary), modifier = GlanceModifier.width(30.dp))
                    Text(m.units.temp(d.tempMax), style = W.style(14, weight = FontWeight.Medium), modifier = GlanceModifier.width(30.dp))
                }
            }
        }
    }
}

/**
 * Picks a layout from the widget's size (inner height excludes padding):
 * narrow: current conditions, plus days when tall; wide: current conditions and the hourly chart
 * (wind and rain rows when there is height), plus days when very tall.
 */
@Composable
private fun Content(m: WidgetModel, daily: Boolean) {
    val size: DpSize = LocalSize.current
    val inner = (size.height.value - 28).toInt()
    if (size.width.value < 200) {
        if (inner >= 240) {
            Column(GlanceModifier.fillMaxSize()) {
                CurrentColumn(m, GlanceModifier.fillMaxWidth(), inner = 200, tempSize = 46, showWind = true)
                Spacer(GlanceModifier.defaultWeight())
                DayRows(m, ((inner - 180) / DAY_ROW).coerceIn(1, 7), wide = false)
            }
        } else {
            CurrentColumn(m, GlanceModifier.fillMaxSize(), inner = inner, tempSize = 46, showWind = inner >= 170)
        }
        return
    }
    val withDays = inner >= 262
    val chartHeight = if (withDays) CHART_HEIGHT else inner
    val showWind = inner >= 170
    val chartWidth = (size.width.value - 32 - LEFT_WIDTH - GAP).toInt()
    val showDays = daily && !withDays
    val count = ((chartWidth - (if (showWind && !showDays) 18 else 0)) / 42).coerceIn(3, 6)
    val top = if (withDays) GlanceModifier.fillMaxWidth().height(CHART_HEIGHT.dp) else GlanceModifier.fillMaxSize()
    Column(GlanceModifier.fillMaxSize()) {
        Row(top) {
            CurrentColumn(m, GlanceModifier.width(LEFT_WIDTH.dp).fillMaxHeight(), inner = chartHeight, showWind = showWind && !withDays, daily = if (withDays) null else daily)
            Spacer(GlanceModifier.width(GAP.dp))
            if (showDays) DayChart(m, GlanceModifier.defaultWeight().fillMaxHeight(), count, chartHeight, chartWidth)
            else HourChart(m, GlanceModifier.defaultWeight().fillMaxHeight(), count, chartHeight, showWind, chartWidth)
        }
        if (withDays) {
            Spacer(GlanceModifier.height(6.dp))
            Box(GlanceModifier.fillMaxWidth().height(1.dp).background(Color(0x22808080), Color(0x33808080))) {}
            Spacer(GlanceModifier.defaultWeight())
            DayRows(m, ((inner - CHART_HEIGHT - 14) / DAY_ROW).coerceIn(1, 7), wide = true)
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
