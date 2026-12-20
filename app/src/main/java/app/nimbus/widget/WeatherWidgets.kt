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

    fun style(size: Int, color: androidx.glance.unit.ColorProvider = text, weight: FontWeight = FontWeight.Normal, light: Boolean = false) =
        TextStyle(
            color = color,
            fontSize = size.sp,
            fontWeight = weight,
            fontFamily = if (light) FontFamily("sans-serif-light") else FontFamily.SansSerif,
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

/** 2×2: place, big temperature, icon, condition and high/low. */
class SmallWeatherWidget : NimbusWidget() {
    @Composable
    override fun Content(m: WidgetModel) {
        Column(GlanceModifier.fillMaxSize()) {
            PlaceLine(m)
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(m.units.temp(m.temperature), style = W.style(44, light = true), modifier = GlanceModifier.defaultWeight())
                Image(icon(m.condition, m.isDay, 120), contentDescription = m.condition.label, modifier = GlanceModifier.size(44.dp))
            }
            Text(m.condition.label, style = W.style(13), maxLines = 1)
            HighLow(m)
        }
    }
}

@Composable
private fun CurrentHeader(m: WidgetModel) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(GlanceModifier.defaultWeight()) {
            PlaceLine(m)
            Text(m.units.temp(m.temperature), style = W.style(40, light = true), maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Image(icon(m.condition, m.isDay, 120), contentDescription = m.condition.label, modifier = GlanceModifier.size(38.dp))
            Text(m.condition.label, style = W.style(12), maxLines = 1)
            HighLow(m)
        }
    }
}

@Composable
private fun HourlyRow(m: WidgetModel, count: Int, showPrecip: Boolean = true) {
    Row(GlanceModifier.fillMaxWidth()) {
        m.hours.take(count).forEachIndexed { i, h ->
            Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (i == 0) "Now" else m.time.hour(h.time), style = W.style(11, W.secondary), maxLines = 1)
                Spacer(GlanceModifier.height(3.dp))
                Image(icon(h.condition, h.isDay, 72), contentDescription = h.condition.label, modifier = GlanceModifier.size(24.dp))
                Spacer(GlanceModifier.height(2.dp))
                Text(m.units.temp(h.temperature), style = W.style(13, weight = FontWeight.Medium), maxLines = 1)
                if (showPrecip) {
                    if (h.precipProbability >= 20) {
                        Text("${h.precipProbability}%", style = W.style(10, W.precip), maxLines = 1)
                    } else {
                        Spacer(GlanceModifier.height(13.dp))
                    }
                }
            }
        }
    }
}

/** 4×2: current conditions and the next few hours. */
class MediumWeatherWidget : NimbusWidget() {
    @Composable
    override fun Content(m: WidgetModel) {
        val size: DpSize = LocalSize.current
        val count = ((size.width.value - 32) / 50).toInt().coerceIn(4, 8)
        Column(GlanceModifier.fillMaxSize()) {
            CurrentHeader(m)
            Spacer(GlanceModifier.defaultWeight())
            HourlyRow(m, count, showPrecip = size.height.value >= 200)
        }
    }
}

/** 4×4: current conditions, hourly strip and the coming days with range bars. */
class LargeWeatherWidget : NimbusWidget() {
    @Composable
    override fun Content(m: WidgetModel) {
        val size: DpSize = LocalSize.current
        val hourCount = ((size.width.value - 32) / 50).toInt().coerceIn(4, 8)
        val dayCount = ((size.height.value - 28 - 76 - 76) / 27).toInt().coerceIn(2, 7)
        val days = m.days.take(dayCount)
        val lo = days.minOfOrNull { it.tempMin } ?: 0.0
        val hi = days.maxOfOrNull { it.tempMax } ?: 0.0
        Column(GlanceModifier.fillMaxSize()) {
            CurrentHeader(m)
            Spacer(GlanceModifier.height(10.dp))
            HourlyRow(m, hourCount)
            Spacer(GlanceModifier.height(6.dp))
            Box(GlanceModifier.fillMaxWidth().height(1.dp).background(Color(0x22808080), Color(0x33808080))) {}
            Spacer(GlanceModifier.defaultWeight())
            // Glance caps a Column at 10 children, so the day rows get their own.
            Column(GlanceModifier.fillMaxWidth()) {
            days.forEachIndexed { i, d ->
                Row(GlanceModifier.fillMaxWidth().height(27.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (i == 0) "Today" else m.time.weekday(d.date + 12 * 3600),
                        style = W.style(13, weight = FontWeight.Medium),
                        modifier = GlanceModifier.width(48.dp),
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
