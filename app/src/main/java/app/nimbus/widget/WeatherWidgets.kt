package app.nimbus.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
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

private fun hourBar(temp: Double, lo: Double, hi: Double, heightDp: Int, palette: TempPalette): ImageProvider {
    val w = 84
    val h = heightDp * 3
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val frac = if (hi - lo < 0.5) 0.6 else 0.3 + 0.7 * (temp - lo) / (hi - lo)
    val barH = (h * frac).toFloat()
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = WeatherPalette.temperature(temp, palette).toArgb()
    val inset = 18f
    Canvas(bmp).drawRoundRect(RectF(inset, h - barH, w - inset, h.toFloat()), 12f, 12f, p)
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
            Frame(if (model != null && s != null) model.with(UnitFormatter(s.units), s.tempPalette) else model)
        }
    }

    @Composable
    fun Frame(model: WidgetModel?) {
        val size = LocalSize.current
        val cur = model?.bundle?.current
        val sky = SkyBackground.bitmap(
            (size.width.value * 2).toInt().coerceAtLeast(2), (size.height.value * 2).toInt().coerceAtLeast(2), 48f,
            cur?.condition ?: Condition.PartlyCloudy, cur?.isDay ?: true, model?.bundle?.place?.id.hashCode().toLong(),
        )
        Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(sky), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
            Box(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (model == null) Empty() else Content(model)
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
private fun PlaceLine(m: WidgetModel) {
    Text(
        (if (m.bundle.place.isCurrentLocation) "➤ " else "") + m.bundle.place.name,
        style = W.style(14, weight = FontWeight.Medium),
        maxLines = 1,
    )
}

@Composable
private fun HighLow(m: WidgetModel, size: Int = 13) {
    val t = m.today ?: return
    Text("H ${m.units.temp(t.tempMax)}  L ${m.units.temp(t.tempMin)}", style = W.style(size, W.secondary), maxLines = 1)
}

private const val HOUR_ROW = 18
private const val ICON_ROW = 24
private const val VALUE_ROW = 22
private const val CHART_HEIGHT = 152
private const val DAY_ROW = 28
private const val LEFT_WIDTH = 120

private fun valueRowFor(chartHeight: Int) = if (chartHeight >= 120) VALUE_ROW else 19

@Composable
private fun Cell(height: Int, content: @Composable () -> Unit) {
    Box(GlanceModifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun MeasureIcon(res: Int, color: androidx.glance.unit.ColorProvider, size: Int = 14) {
    Image(ImageProvider(res), contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = GlanceModifier.size(size.dp))
}

/**
 * The left block: temperature with the feels-like beside it, the condition with its icon, high/low, then wind and
 * rain on the bottom rows. Those rows use the same height as the hourly chart's, so they line up with it.
 * Lines above them are added as the height allows.
 */
@Composable
private fun CurrentColumn(m: WidgetModel, modifier: GlanceModifier, inner: Int, tempSize: Int = 42, showWind: Boolean = false) {
    val valueRow = valueRowFor(inner)
    val avail = inner - valueRow * (if (showWind) 2 else 1)
    val temp = m.units.temp(m.temperature)
    Column(modifier) {
        PlaceLine(m)
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(temp, style = W.style(if (inner < 100) 34 else if (temp.length >= 4) 36 else tempSize), maxLines = 1)
            m.feelsLike?.let { Text("/${m.units.temp(it)}", style = W.style(15, W.secondary), maxLines = 1, modifier = GlanceModifier.padding(start = 2.dp, bottom = 6.dp)) }
        }
        if (avail >= 100) {
            val iconDp = if (avail >= 150) 28 else 22
            Row(GlanceModifier.fillMaxWidth().height((iconDp + 2).dp), verticalAlignment = Alignment.CenterVertically) {
                Image(icon(m.condition, m.isDay, 96), contentDescription = m.condition.label, modifier = GlanceModifier.size(iconDp.dp))
                Spacer(GlanceModifier.width(4.dp))
                Text(m.condition.label, style = W.style(13), maxLines = 1)
            }
        }
        if (avail >= 118) HighLow(m)
        Spacer(GlanceModifier.defaultWeight())
        if (showWind) {
            Row(GlanceModifier.fillMaxWidth().height(valueRow.dp), verticalAlignment = Alignment.CenterVertically) {
                MeasureIcon(R.drawable.ic_wind, W.secondary, 14)
                Spacer(GlanceModifier.width(3.dp))
                Text("${UnitFormatter.arrow(m.bundle.current.windDirection)} ${m.units.wind(m.bundle.current.windSpeed)}", style = W.style(13, W.secondary), maxLines = 1)
            }
        }
        m.today?.let { t ->
            Row(GlanceModifier.fillMaxWidth().height(valueRow.dp), verticalAlignment = Alignment.CenterVertically) {
                MeasureIcon(R.drawable.ic_rain, W.precip, 14)
                Spacer(GlanceModifier.width(3.dp))
                Text("${t.precipProbability}%", style = W.style(13, W.precip), maxLines = 1)
                Spacer(GlanceModifier.width(4.dp))
                MeasureIcon(R.drawable.ic_precip, W.precip, 14)
                Spacer(GlanceModifier.width(2.dp))
                Text(m.units.precipCompact(t.precipSum), style = W.style(13, W.precip), maxLines = 1)
            }
        }
    }
}

/** The next hours (the current one is on the left): icon, temperature bar, temperature, and wind and rain chance. */
@Composable
private fun HourChart(m: WidgetModel, modifier: GlanceModifier, count: Int, height: Int, showWind: Boolean) {
    val hours = m.hours.drop(1).take(count)
    val lo = hours.minOfOrNull { it.temperature } ?: 0.0
    val hi = hours.maxOfOrNull { it.temperature } ?: 0.0
    val hourRow = if (height >= 95) HOUR_ROW else 14
    val valueRow = valueRowFor(height)
    val iconRow = when { height >= 120 -> ICON_ROW; height >= 95 -> 20; else -> 0 }
    val bar = (height - hourRow - iconRow - valueRow * (if (showWind) 3 else 2)).coerceAtLeast(16)
    Row(modifier) {
        if (showWind) {
            Column(GlanceModifier.width(18.dp).fillMaxHeight()) {
                Cell(hourRow) {}
                if (iconRow > 0) Cell(iconRow) {}
                Cell(bar) {}
                Cell(valueRow) { MeasureIcon(R.drawable.ic_temp, W.tertiary) }
                Cell(valueRow) { MeasureIcon(R.drawable.ic_wind, W.tertiary) }
                Cell(valueRow) { MeasureIcon(R.drawable.ic_rain, W.tertiary) }
            }
        }
        hours.forEach { h ->
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Cell(hourRow) { Text(m.time.hour(h.time), style = W.style(12, W.secondary), maxLines = 1) }
                if (iconRow > 0) {
                    Cell(iconRow) {
                        Image(icon(h.condition, h.isDay, 72), contentDescription = h.condition.label, modifier = GlanceModifier.size((iconRow - 2).dp))
                    }
                }
                Image(
                    hourBar(h.temperature, lo, hi, bar, m.palette),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.fillMaxWidth().height(bar.dp),
                )
                Cell(valueRow) { Text(m.units.temp(h.temperature), style = W.style(15, weight = FontWeight.Medium), maxLines = 1) }
                if (showWind) {
                    Cell(valueRow) { Text("${UnitFormatter.arrow(h.windDirection)}${m.units.windValue(h.windSpeed)}", style = W.style(13, W.secondary), maxLines = 1) }
                }
                Cell(valueRow) {
                    val likely = h.precipProbability >= 20
                    Text("${h.precipProbability}%", style = W.style(13, if (likely) W.precip else W.tertiary), maxLines = 1)
                }
            }
        }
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
                    style = W.style(14, weight = FontWeight.Medium),
                    modifier = GlanceModifier.width(if (wide) 70.dp else 60.dp),
                    maxLines = 1,
                )
                Image(icon(d.condition, true, 64), contentDescription = d.condition.label, modifier = GlanceModifier.size(22.dp))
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
                    Text(m.units.temp(d.tempMin), style = W.style(14, W.secondary), modifier = GlanceModifier.width(34.dp))
                    Text(m.units.temp(d.tempMax), style = W.style(14, weight = FontWeight.Medium), modifier = GlanceModifier.width(32.dp))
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
private fun Content(m: WidgetModel) {
    val size: DpSize = LocalSize.current
    val inner = (size.height.value - 28).toInt()
    if (size.width.value < 200) {
        if (inner >= 230) {
            Column(GlanceModifier.fillMaxSize()) {
                CurrentColumn(m, GlanceModifier.fillMaxWidth(), inner = 200, tempSize = 46, showWind = true)
                Spacer(GlanceModifier.defaultWeight())
                DayRows(m, ((inner - 150 - 8) / DAY_ROW).coerceIn(1, 7), wide = false)
            }
        } else {
            CurrentColumn(m, GlanceModifier.fillMaxSize(), inner = inner, tempSize = 46, showWind = inner >= 170)
        }
        return
    }
    val withDays = inner >= 262
    val chartHeight = if (withDays) CHART_HEIGHT else inner
    val showWind = inner >= 170
    val count = ((size.width.value - 32 - LEFT_WIDTH - (if (showWind) 18 else 0)) / 40).toInt().coerceIn(3, 5)
    val top = if (withDays) GlanceModifier.fillMaxWidth().height(CHART_HEIGHT.dp) else GlanceModifier.fillMaxSize()
    Column(GlanceModifier.fillMaxSize()) {
        Row(top) {
            CurrentColumn(m, GlanceModifier.width(LEFT_WIDTH.dp).fillMaxHeight(), inner = chartHeight, showWind = showWind && !withDays)
            HourChart(m, GlanceModifier.defaultWeight().fillMaxHeight(), count, chartHeight, showWind)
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
