package app.huecast

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.Severity
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherBundle
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.Tokens
import app.huecast.widget.GlanceDrawing
import app.huecast.widget.TextScale
import app.huecast.widget.WidgetModel
import com.github.takahirom.roborazzi.captureRoboImage
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

internal fun widgetModel(bundle: WeatherBundle, system: UnitSystem = UnitSystem.Metric, light: Boolean = false) =
    WidgetModel(bundle, SampleData.NOW + 60, UnitFormatter(system), TimeFormat(bundle.utcOffsetSeconds, true, Locale.UK), light = light)

/** Overcast morning with rain, gusts, heat, a drop or a warning ahead, as asked. */
internal fun ahead(rain: Boolean = false, gust: Double = 34.0, peak: Double = 18.0, evening: Double = 13.0, warning: Boolean = false): WeatherBundle {
    val b = SampleData.rainy()
    val mm = mapOf(2 to 0.6, 3 to 0.9, 4 to 0.5, 5 to 0.3, 6 to 0.1)
    return b.copy(
        current = b.current.copy(windGust = 34.0),
        minutely = b.minutely.map { it.copy(precipitation = 0.0) },
        hourly = b.hourly.mapIndexed { i, h ->
            val wet = if (rain) mm[i] ?: 0.0 else 0.0
            h.copy(
                precipitation = wet, precipProbability = if (wet > 0) 85 else 10, weatherCode = if (wet > 0) 61 else 3,
                temperature = if (i in 3..7) peak else if (i > 7) evening else 14.0,
                windGust = if (i in 4..7) gust - (i - 5) * (i - 5) else minOf(gust, 34.0) - i % 4,
            )
        },
        alerts = if (warning) listOf(b.alerts.first().copy(event = "Orange wind warning", severity = app.huecast.domain.Severity.Severe, onset = SampleData.NOW + 2 * 3600, expires = SampleData.NOW + 20 * 3600)) else emptyList(),
    ).let { b -> b.copy(stripHours = b.stripHours.map { s -> b.hourly.find { it.time == s.time }?.let { s.copy(temperature = it.temperature, precipitation = it.precipitation) } ?: s }) }
}

internal fun wetAndWindy() = ahead(rain = true, gust = 55.0)

/** A hot afternoon. */
internal fun hot() = ahead(peak = 34.0, evening = 27.0).let { b ->
    b.copy(
        current = b.current.copy(weatherCode = 0, temperature = 26.0, feelsLike = 27.0, humidity = 41),
        hourly = b.hourly.mapIndexed { i, h -> h.copy(weatherCode = 0, precipProbability = 0, temperature = if (i < 3) 27.0 + i else h.temperature) },
        daily = b.daily.mapIndexed { i, d -> if (i == 0) d.copy(tempMin = 19.0, tempMax = 34.0) else d },
    )
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class GlanceWidgetTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val snow = wetAndWindy().let { b -> b.copy(hourly = b.hourly.map { if (it.precipitation > 0) it.copy(weatherCode = 73) else it }) }
    private val kinds = listOf(
        "rain and gusts" to wetAndWindy(), "warning" to ahead(rain = true, gust = 80.0, warning = true), "gusts" to ahead(gust = 75.0), "calm" to ahead().let { b -> b.copy(daily = b.daily.mapIndexed { i, d -> if (i == 3 || i == 5) d.copy(gustMax = 65.0) else d }) },
        "heat" to hot(), "drop" to ahead(evening = 9.0), "snow" to snow, "no data" to ahead().copy(hourly = emptyList(), minutely = emptyList()),
    )

    private fun draw(canvas: Canvas, bundle: WeatherBundle, w: Int, h: Int, font: Float, light: Boolean) =
        GlanceDrawing(context, canvas, light, TextScale(font, context.resources.displayMetrics), w.toFloat(), h.toFloat()).apply { draw(widgetModel(bundle, light = light)) }

    @Test fun sizes() {
        val sizes = listOf(164 to 76, 344 to 76, 164 to 164, 344 to 164, 344 to 200, 344 to 252, 344 to 340)
        for (font in listOf(1f, 1.3f)) {
            val sheet = Bitmap.createBitmap(1420 * 2, 1370 * 4, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet).apply { scale(2f, 2f); drawColor(0xFF777777.toInt()) }
            kinds.forEachIndexed { i, (_, bundle) ->
                var x = 10f + i % 4 * 352
                var y = 10f + i / 4 * 1370
                sizes.forEach { (w, h) ->
                    canvas.save()
                    canvas.translate(x, y)
                    draw(canvas, bundle, w, h, font, light = i % 2 == 1)
                    canvas.restore()
                    y += h + 8
                }
                x = 0f
            }
            sheet.captureRoboImage("screenshots/glance_${(font * 100).toInt()}.png")
        }
    }

    @Test fun preview() {
        val image = Bitmap.createBitmap(344 * 2, 164 * 2, Bitmap.Config.ARGB_8888)
        draw(Canvas(image).apply { scale(2f, 2f) }, wetAndWindy(), 344, 164, 1f, light = false)
        image.captureRoboImage("screenshots/glance_preview.png")
    }

    /** Strong wind that the sentence is not about changes the picture on every size. */
    @Test fun strongWindShowsOnEverySize() {
        val missing = mutableListOf<String>()
        fun calm(b: WeatherBundle) = b.copy(hourly = b.hourly.map { it.copy(windGust = 0.0) }, daily = b.daily.map { it.copy(gustMax = 0.0) })
        val rainWarning = ahead(rain = true, gust = 55.0, warning = true).let { b -> b.copy(alerts = b.alerts.map { it.copy(event = "Orange rain warning") }) }
        for ((name, bundle) in kinds.filter { it.first in listOf("rain and gusts", "calm", "snow") } + ("rain warning" to rainWarning)) {
            for (font in listOf(1f, 1.3f, 2f)) for (w in listOf(164, 250, 344, 450)) for (h in listOf(60, 64, 76, 90, 110, 164, 252)) {
                fun pixels(b: WeatherBundle): Pair<IntArray, Int> {
                    val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val days = draw(Canvas(image), b, w, h, font, light = false).days
                    return IntArray(w * h).also { image.getPixels(it, 0, w, 0, 0, w, h) } to days
                }
                val (windy, days) = pixels(bundle)
                // The first windy day of the calm week is the fourth.
                if (name == "calm" && days < 4) continue
                if (windy.contentEquals(pixels(calm(bundle)).first)) missing += "$name ${w}x$h at $font"
            }
        }
        assertEquals("", missing.joinToString("\n"))
    }

    /** The two lowest sizes with rain, snow, a warning and a dry week, each with strong wind. */
    @Test fun windyLow() {
        val rainWarning = ahead(rain = true, gust = 55.0, warning = true).let { b -> b.copy(alerts = b.alerts.map { it.copy(event = "Orange rain warning") }) }
        val sheet = Bitmap.createBitmap(1060 * 2, 350 * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(2f, 2f); drawColor(0xFF777777.toInt()) }
        listOf(wetAndWindy(), snow, rainWarning, kinds.first { it.first == "calm" }.second).forEachIndexed { i, bundle ->
            var x = 6f
            for (font in listOf(1f, 1.3f)) for (w in listOf(344, 164)) {
                canvas.save()
                canvas.translate(x, 6f + i * 84)
                draw(canvas, bundle, w, 76, font, light = i % 2 == 1)
                canvas.restore()
                x += w + 8
            }
        }
        sheet.captureRoboImage("screenshots/glance_windy_low.png")
    }

    /** Nothing may touch the edge, and a larger widget never shows fewer days. */
    @Test fun everySizeIsCompleteAndOnlyAdds() {
        val widths = listOf(110, 140, 164, 210, 250, 290, 344, 400, 450)
        val heights = listOf(60, 64, 76, 90, 110, 140, 164, 220, 252, 340, 420)
        val problems = mutableListOf<String>()
        for ((name, bundle) in kinds) for (font in listOf(1f, 1.3f, 2f)) {
            val days = mutableMapOf<Pair<Int, Int>, Int>()
            for (w in widths) for (h in heights) {
                val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                days[w to h] = draw(Canvas(image), bundle, w, h, font, light = false).days
                val pixels = IntArray(w * h).also { image.getPixels(it, 0, w, 0, 0, w, h) }
                fun plain(x: Int, y: Int) = pixels[y * w + x] == Tokens.Widget.backgroundDark
                val sides = (24 until h - 24).all { y -> (0..11).all { plain(it, y) && plain(w - 1 - it, y) } }
                val ends = (24 until w - 24).all { x -> (0..2).all { plain(x, it) && plain(x, h - 1 - it) } }
                if (!sides || !ends) problems += "$name ${w}x$h font $font touches the edge"
            }
            for (w in widths) heights.zipWithNext { a, b -> if (days.getValue(w to b) < days.getValue(w to a)) problems += "$name ${w}x$b font $font loses a day" }
            for (h in heights) widths.zipWithNext { a, b -> if (days.getValue(b to h) < days.getValue(a to h)) problems += "$name ${b}x$h font $font loses a day" }
        }
        assertEquals("", problems.joinToString("\n"))
    }
}
