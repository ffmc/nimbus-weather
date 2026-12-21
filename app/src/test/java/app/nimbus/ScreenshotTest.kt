package app.nimbus

import android.app.Application
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.components.Formats
import app.nimbus.ui.components.LocalFormats
import app.nimbus.ui.home.HomeScaffold
import app.nimbus.ui.home.WeatherPage
import app.nimbus.ui.preview.SampleData
import app.nimbus.domain.HomeCard
import app.nimbus.ui.components.DetailSheetContent
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusTheme
import app.nimbus.ui.theme.WeatherPalette
import app.nimbus.widget.NimbusWidget
import app.nimbus.widget.WidgetModel
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/**
 * Renders the main screens and the widgets with sample data.
 * Run with: ./gradlew recordRoborazziDebug   (images land in app/screenshots/)
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val formats = Formats(UnitFormatter(UnitSystem.Metric), is24h = true)

    @Composable
    private fun Home(bundle: WeatherBundle, dark: Boolean, pages: Int = 3) {
        NimbusTheme(dark) {
            CompositionLocalProvider(LocalFormats provides formats) {
                val c = Nimbus.colors
                val sky = WeatherPalette.appSky(bundle.current.condition, bundle.current.isDay, c.isDark)
                HomeScaffold(
                    title = bundle.place.name,
                    isCurrent = bundle.place.isCurrentLocation,
                    pageCount = pages,
                    page = 0,
                    skyFrom = sky.first,
                    skyTo = sky.second,
                    onLocations = {},
                    onSettings = {},
                ) {
                    WeatherPage(bundle, SampleData.NOW, refreshing = false, error = null, onRefresh = {})
                }
            }
        }
    }

    private fun shoot(name: String) = compose.onRoot().captureRoboImage("screenshots/$name.png")

    @Test fun homeRainyDark() {
        compose.setContent { Home(SampleData.rainy(), dark = true) }
        shoot("home_rainy_dark")
    }

    @Test fun homeRainyLight() {
        compose.setContent { Home(SampleData.rainy(), dark = false) }
        shoot("home_rainy_light")
    }

    @Test fun homeClearNightDark() {
        compose.setContent { Home(SampleData.clearNight(), dark = true) }
        shoot("home_clear_night_dark")
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun fullPageDark() {
        compose.setContent { Home(SampleData.rainy(), dark = true) }
        shoot("full_page_dark")
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun fullPageLight() {
        compose.setContent { Home(SampleData.rainy(), dark = false) }
        shoot("full_page_light")
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun dayDetailsDark() {
        compose.setContent { Home(SampleData.rainy(), dark = true) }
        compose.onNodeWithText("Mon").performClick()
        shoot("day_details_dark")
    }

    @Test fun homeClearDayDark() {
        val b = SampleData.rainy()
        compose.setContent { Home(b.copy(current = b.current.copy(weatherCode = 0, isDay = true)), dark = true) }
        shoot("home_clear_day_dark")
    }

    @Test fun homeClearDayLight() {
        val b = SampleData.rainy()
        compose.setContent { Home(b.copy(current = b.current.copy(weatherCode = 0, isDay = true)), dark = false) }
        shoot("home_clear_day_light")
    }

    private fun sheet(card: HomeCard) {
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Nimbus.colors.surface)) {
                        DetailSheetContent(card, SampleData.rainy(), SampleData.NOW)
                    }
                }
            }
        }
        shoot("sheet_${card.name.lowercase()}_dark")
    }

    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetWind() = sheet(HomeCard.Wind)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetPrecipitation() = sheet(HomeCard.Precipitation)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetHumidity() = sheet(HomeCard.Humidity)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetUv() = sheet(HomeCard.Uv)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetFeelsLike() = sheet(HomeCard.FeelsLike)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetPressure() = sheet(HomeCard.Pressure)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetVisibility() = sheet(HomeCard.Visibility)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetAirQuality() = sheet(HomeCard.AirQuality)
    @Config(qualifiers = "w400dp-h1000dp-xxhdpi")
    @Test fun sheetSun() = sheet(HomeCard.Sun)
    @Config(qualifiers = "w400dp-h1000dp-xxhdpi")
    @Test fun sheetMoon() = sheet(HomeCard.Moon)

    @Test fun settingsDark() {
        compose.setContent {
            NimbusTheme(true) {
                app.nimbus.ui.settings.SettingsScreen(
                    app.nimbus.data.Settings(), {}, {}, {}, {}, {}, { _, _ -> }, {}, {},
                )
            }
        }
        shoot("settings_dark")
    }

    // ---- widgets ----

    /** Wraps a Nimbus widget so it renders a fixed model instead of loading data. */
    private class Fixed(private val inner: NimbusWidget, private val model: WidgetModel, private val daily: Boolean) : GlanceAppWidget() {
        override val sizeMode = SizeMode.Exact
        override suspend fun provideGlance(context: Context, id: GlanceId) {
            provideContent { inner.Frame(model, daily) }
        }
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun widget(name: String, inner: NimbusWidget, w: Int, h: Int, dark: Boolean, palette: app.nimbus.domain.TempPalette = app.nimbus.domain.TempPalette.Current, daily: Boolean = false, fontScale: Float = 1f) {
        RuntimeEnvironment.setFontScale(fontScale)
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bundle = SampleData.rainy()
        val model = WidgetModel(
            bundle, SampleData.NOW + 60, UnitFormatter(UnitSystem.Metric),
            TimeFormat(bundle.utcOffsetSeconds, true, Locale.UK), palette,
        )
        val views = runBlocking { Fixed(inner, model, daily).compose(context, size = DpSize(w.dp, h.dp)) }
        val density = context.resources.displayMetrics.density
        val pad = (20 * density).toInt()
        val frame = FrameLayout(context).apply {
            // A soft "wallpaper" so the widget's rounded card reads as it would on a home screen.
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (dark) intArrayOf(0xFF1D2433.toInt(), 0xFF0B0E14.toInt()) else intArrayOf(0xFFB9CBE4.toInt(), 0xFFE9D9C4.toInt()),
            )
            setPadding(pad, pad, pad, pad)
        }
        val child = views.apply(context, frame)
        frame.addView(child, FrameLayout.LayoutParams((w * density).toInt(), (h * density).toInt()))
        val spec = { px: Int -> View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY) }
        val fw = (w * density).toInt() + 2 * pad
        val fh = (h * density).toInt() + 2 * pad
        frame.measure(spec(fw), spec(fh))
        frame.layout(0, 0, fw, fh)
        val bmp = android.graphics.Bitmap.createBitmap(fw, fh, android.graphics.Bitmap.Config.ARGB_8888)
        frame.draw(android.graphics.Canvas(bmp))
        bmp.captureRoboImage("screenshots/$name.png")
    }

    @Test fun widgetMediumSunsetDark() = widget("widget_medium_sunset_dark", NimbusWidget(), 360, 170, true, app.nimbus.domain.TempPalette.Sunset)
    @Test fun widgetSmallLight() = widget("widget_small_light", NimbusWidget(), 170, 170, false)
    @Test fun widgetSmallDark() = widget("widget_small_dark", NimbusWidget(), 170, 170, true)
    @Test fun widgetTallDark() = widget("widget_tall_dark", NimbusWidget(), 170, 380, true)
    @Test fun widgetCompactDark() = widget("widget_compact_dark", NimbusWidget(), 330, 110, true)
    @Test fun widgetCompactLowDark() = widget("widget_compact_low_dark", NimbusWidget(), 330, 90, true)
    @Test fun widgetMediumLight() = widget("widget_medium_light", NimbusWidget(), 360, 170, false)
    @Test fun widgetMediumDailyDark() = widget("widget_medium_daily_dark", NimbusWidget(), 360, 170, true, daily = true)
    @Test fun widgetTinyDark() = widget("widget_tiny_dark", NimbusWidget(), 110, 110, true)
    @Test fun widgetNarrowWideDark() = widget("widget_narrow_wide_dark", NimbusWidget(), 250, 120, true)
    @Test fun widgetNarrowTallDark() = widget("widget_narrow_tall_dark", NimbusWidget(), 120, 250, true)
    @Test fun widgetMediumBigFontDark() = widget("widget_medium_bigfont_dark", NimbusWidget(), 360, 170, true, fontScale = 1.3f)
    @Test fun widgetCompactBigFontDark() = widget("widget_compact_bigfont_dark", NimbusWidget(), 330, 110, true, fontScale = 1.3f)
    @Test fun widgetSmallBigFontDark() = widget("widget_small_bigfont_dark", NimbusWidget(), 170, 170, true, fontScale = 1.3f)
    @Test fun widgetMediumDark() = widget("widget_medium_dark", NimbusWidget(), 360, 170, true)
    @Test fun widgetWideTallDark() = widget("widget_wide_tall_dark", NimbusWidget(), 360, 250, true)
    @Test fun widgetLargeLight() = widget("widget_large_light", NimbusWidget(), 360, 380, false)
    @Test fun widgetLargeDark() = widget("widget_large_dark", NimbusWidget(), 360, 380, true)
}
