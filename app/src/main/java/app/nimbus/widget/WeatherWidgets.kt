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
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
import app.nimbus.domain.Condition
import app.nimbus.domain.DayPoint
import app.nimbus.domain.HourPoint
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
) {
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
        )
    }
}

// ---- theme ----

private object W {
    val bg = Color(0xFFFFFFFF) to Color(0xFF15181D)
    val text = ColorProvider(Color(0xFF15171A), Color(0xFFF1F2F4))
    val secondary = ColorProvider(Color(0xFF666B73), Color(0xFF959BA5))
    val tertiary = ColorProvider(Color(0xFF9EA3AA), Color(0xFF6A707A))
    val precip = ColorProvider(Color(0xFF3D86DA), Color(0xFF5EA2F0))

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
private fun rangeBar(min: Double, max: Double, lo: Double, hi: Double): ImageProvider {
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
        WeatherPalette.temperature(min).toArgb(), WeatherPalette.temperature(max).toArgb(), Shader.TileMode.CLAMP,
    )
    c.drawRoundRect(RectF(x0, 0f, x1, h.toFloat()), h / 2f, h / 2f, p)
    return ImageProvider(bmp)
}

private fun hourBar(temp: Double, lo: Double, hi: Double): ImageProvider {
    val w = 84
    val h = 120
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val frac = if (hi - lo < 0.5) 0.6 else 0.3 + 0.7 * (temp - lo) / (hi - lo)
    val barH = (h * frac).toFloat()
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = WeatherPalette.temperature(temp).toArgb()
    val inset = 18f
    Canvas(bmp).drawRoundRect(RectF(inset, h - barH, w - inset, h.toFloat()), 12f, 12f, p)
    return ImageProvider(bmp)
}

// ---- widgets ----

abstract class NimbusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = WidgetData.load(context)
        provideContent { Frame(model) }
    }

    @Composable
    fun Frame(model: WidgetModel?) {
        Box(
            GlanceModifier
                .fillMaxSize()
                .background(W.bg.first, W.bg.second)
                .cornerRadius(24.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            if (model == null) Empty() else Content(model)
        }
    }

    @Composable
    abstract fun Content(m: WidgetModel)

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
        style = W.style(13, weight = FontWeight.Medium),
        maxLines = 1,
    )
}

@Composable
private fun HighLow(m: WidgetModel, size: Int = 12) {
    val t = m.today ?: return
    Text("H ${m.units.temp(t.tempMax)}  L ${m.units.temp(t.tempMin)}", style = W.style(size, W.secondary), maxLines = 1)
}

private const val HOUR_ROW = 16
private const val BAR_ROW = 40
private const val ICON_ROW = 24
private const val CHART_HEIGHT = 140

@Composable
private fun Cell(height: Int, content: @Composable () -> Unit) {
    Box(GlanceModifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun CurrentColumn(m: WidgetModel, modifier: GlanceModifier, tempSize: Int = 38) {
    Column(modifier) {
        PlaceLine(m)
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(m.units.temp(m.temperature), style = W.style(tempSize), maxLines = 1, modifier = GlanceModifier.defaultWeight())
            Image(icon(m.condition, m.isDay, 96), contentDescription = m.condition.label, modifier = GlanceModifier.size(28.dp))
        }
        Text(m.condition.label, style = W.style(12), maxLines = 1)
        Spacer(GlanceModifier.height(6.dp))
        HighLow(m)
        m.feelsLike?.let { Text("Feels ${m.units.temp(it)}", style = W.style(12, W.secondary), maxLines = 1) }
    }
}

@Composable
private fun HourChart(m: WidgetModel, modifier: GlanceModifier) {
    val hours = m.hours.take(5)
    val lo = hours.minOfOrNull { it.temperature } ?: 0.0
    val hi = hours.maxOfOrNull { it.temperature } ?: 0.0
    Row(modifier) {
        Column(GlanceModifier.width(18.dp).fillMaxHeight()) {
            Cell(HOUR_ROW) {}
            Cell(ICON_ROW) {}
            Cell(BAR_ROW) {}
            for (letter in listOf("T", "W", "R")) {
                Cell(HOUR_ROW + 4) { Text(letter, style = W.style(11, W.tertiary, FontWeight.Medium)) }
            }
        }
        hours.forEachIndexed { i, h ->
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Cell(HOUR_ROW) { Text(if (i == 0) "Now" else m.time.hour(h.time), style = W.style(11, W.secondary), maxLines = 1) }
                Cell(ICON_ROW) {
                    Image(icon(h.condition, h.isDay, 72), contentDescription = h.condition.label, modifier = GlanceModifier.size(22.dp))
                }
                Image(
                    hourBar(h.temperature, lo, hi),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.fillMaxWidth().height(BAR_ROW.dp),
                )
                Cell(HOUR_ROW + 4) { Text(m.units.temp(h.temperature), style = W.style(13, weight = FontWeight.Medium), maxLines = 1) }
                Cell(HOUR_ROW + 4) { Text("${m.units.windValue(h.windSpeed)}", style = W.style(12, W.secondary), maxLines = 1) }
                Cell(HOUR_ROW + 4) {
                    Text("${h.precipProbability}%", style = W.style(12, if (h.precipProbability >= 20) W.precip else W.tertiary), maxLines = 1)
                }
            }
        }
    }
}

/** Current conditions on the left, the next five hours as temperature bars with wind and rain chance on the right. */
@Composable
private fun TopBlock(m: WidgetModel, modifier: GlanceModifier) {
    Row(modifier) {
        CurrentColumn(m, GlanceModifier.width(96.dp).fillMaxHeight())
        HourChart(m, GlanceModifier.defaultWeight().fillMaxHeight())
    }
}

/** 2×2: the current conditions block on its own. */
class SmallWeatherWidget : NimbusWidget() {
    @Composable
    override fun Content(m: WidgetModel) = CurrentColumn(m, GlanceModifier.fillMaxSize(), tempSize = 44)
}

/** 4×2: current conditions and the next five hours. */
class MediumWeatherWidget : NimbusWidget() {
    @Composable
    override fun Content(m: WidgetModel) = TopBlock(m, GlanceModifier.fillMaxSize())
}

/** 4×4: the medium layout on top, the coming days with range bars below. */
class LargeWeatherWidget : NimbusWidget() {
    @Composable
    override fun Content(m: WidgetModel) {
        val size: DpSize = LocalSize.current
        val dayCount = ((size.height.value - 28 - CHART_HEIGHT - 14) / 27).toInt().coerceIn(2, 7)
        val days = m.days.take(dayCount)
        val lo = days.minOfOrNull { it.tempMin } ?: 0.0
        val hi = days.maxOfOrNull { it.tempMax } ?: 0.0
        Column(GlanceModifier.fillMaxSize()) {
            TopBlock(m, GlanceModifier.fillMaxWidth().height(CHART_HEIGHT.dp))
            Spacer(GlanceModifier.height(6.dp))
            Box(GlanceModifier.fillMaxWidth().height(1.dp).background(Color(0x22808080), Color(0x33808080))) {}
            Spacer(GlanceModifier.defaultWeight())
            // Glance caps a Column at 10 children, so the day rows get their own.
            Column(GlanceModifier.fillMaxWidth()) {
                days.forEachIndexed { i, d ->
                    val at = d.date + 12 * 3600
                    Row(GlanceModifier.fillMaxWidth().height(27.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (if (i == 0) "Today" else m.time.weekday(at)) + " ${m.time.dayOfMonth(at)}",
                            style = W.style(13, weight = FontWeight.Medium),
                            modifier = GlanceModifier.width(64.dp),
                            maxLines = 1,
                        )
                        Image(icon(d.condition, true, 64), contentDescription = d.condition.label, modifier = GlanceModifier.size(22.dp))
                        Text(
                            if (d.precipProbability >= 20) "${d.precipProbability}%" else "",
                            style = W.style(11, W.precip).copy(textAlign = TextAlign.Center),
                            modifier = GlanceModifier.width(36.dp),
                        )
                        Text(
                            m.units.temp(d.tempMin),
                            style = W.style(13, W.secondary).copy(textAlign = TextAlign.End),
                            modifier = GlanceModifier.width(34.dp),
                        )
                        Image(
                            rangeBar(d.tempMin, d.tempMax, lo, hi),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier.defaultWeight().height(6.dp).padding(horizontal = 8.dp),
                        )
                        Text(m.units.temp(d.tempMax), style = W.style(13, weight = FontWeight.Medium), modifier = GlanceModifier.width(32.dp))
                    }
                }
            }
        }
    }
}

// ---- receivers ----

abstract class NimbusWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}

class SmallWidgetReceiver : NimbusWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallWeatherWidget()
}

class MediumWidgetReceiver : NimbusWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MediumWeatherWidget()
}

class LargeWidgetReceiver : NimbusWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LargeWeatherWidget()
}
