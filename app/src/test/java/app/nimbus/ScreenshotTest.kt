package app.nimbus

import android.app.Application
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.asImageBitmap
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

    @Test fun homeHeavyRainDark() {
        compose.setContent { Home(heavyRain(), dark = true) }
        shoot("home_heavy_rain_dark")
    }

    @Config(qualifiers = "w400dp-h1300dp-xxhdpi")
    @Test fun homeBigFontDark() {
        RuntimeEnvironment.setFontScale(1.3f)
        compose.setContent { Home(heavyRain(), dark = true) }
        shoot("home_bigfont_dark")
    }

    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetPrecipitationHeavy() = sheet(HomeCard.Precipitation, heavyRain(), "sheet_precipitation_heavy_dark")

    /** A forecast with only [n] hours left, as after about two days offline. */
    private fun hoursLeft(n: Int): WeatherBundle {
        val b = SampleData.rainy()
        return b.copy(hourly = b.hourly.filter { it.time + 3600 > SampleData.NOW + 60 }.take(n))
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun homeOneHourLeft() {
        compose.setContent { Home(hoursLeft(1), dark = true) }
        shoot("home_one_hour_left_dark")
    }

    @Test fun homeNoHoursLeft() {
        compose.setContent { Home(hoursLeft(0), dark = true) }
        compose.onRoot().assertExists()
    }

    @Test fun sheetsWithNoHoursLeft() {
        var card by androidx.compose.runtime.mutableStateOf(HomeCard.entries.first())
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) { DetailSheetContent(card, hoursLeft(0), SampleData.NOW) }
            }
        }
        HomeCard.entries.forEach { card = it; compose.waitForIdle() }
    }

    @Test fun widgetTwoHoursLeft() = widget("widget_two_hours_left_dark", NimbusWidget(), 360, 170, true, bundle = hoursLeft(2))

    @Test fun homeHiddenCardsDark() {
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    Box(Modifier.background(Nimbus.colors.background)) {
                        WeatherPage(
                            SampleData.rainy(), SampleData.NOW, refreshing = false, error = null, onRefresh = {},
                            dismissedAlerts = SampleData.rainy().alerts.map { it.id }.toSet() +
                                "nexthour:${SampleData.rainy().place.id}:${SampleData.NOW / 10800}",
                        )
                    }
                }
            }
        }
        shoot("home_hidden_cards_dark")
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

    @Config(qualifiers = "w400dp-h700dp-xxhdpi")
    @Test fun dailyLineView() {
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Nimbus.colors.background).padding(16.dp)) {
                        app.nimbus.ui.components.DailyCard(SampleData.rainy(), SampleData.NOW, tenDays = true, onTenDays = {})
                    }
                }
            }
        }
        shoot("daily_list_dark")
        compose.onNodeWithContentDescription("Switch between list and line view").performClick()
        compose.waitForIdle()
        shoot("daily_line_dark")
    }

    private class FakeRadar : app.nimbus.data.RadarSource {
        override suspend fun frames() = app.nimbus.data.RadarFrames("https://x", List(8) { app.nimbus.data.RadarFrame(SampleData.NOW - (7 - it) * 600L, "/f$it") }, 8)
        override suspend fun tile(url: String): androidx.compose.ui.graphics.ImageBitmap? {
            val b = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888)
            if (url.contains("basemaps")) {
                b.eraseColor(0xFF1B2330.toInt())
                val p = android.graphics.Paint().apply { color = 0xFF2C3B52.toInt(); strokeWidth = 3f }
                val c = android.graphics.Canvas(b)
                c.drawLine(0f, 90f, 256f, 160f, p); c.drawLine(120f, 0f, 150f, 256f, p)
            } else {
                val c = android.graphics.Canvas(b)
                val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC3C9BFF.toInt() }
                c.drawCircle(128f, 128f, 70f, p)
            }
            return b.asImageBitmap()
        }
        override suspend fun forecastGrid(lats: List<Double>, lons: List<Double>, daily: Boolean): app.nimbus.data.ForecastGrid {
            val frames = if (daily) 7 else 48
            return app.nimbus.data.ForecastGrid(
                List(frames) { SampleData.NOW + it * (if (daily) 86400L else 3600L) },
                List(frames) { f -> FloatArray(lats.size) { i -> if ((i % 12) in (f % 6)..(f % 6 + 4) && i / 12 in 2..5) 2.5f else 0f } },
            )
        }
    }

    @Config(qualifiers = "w400dp-h700dp-xxhdpi")
    @Test fun radarCard() {
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats, app.nimbus.ui.components.LocalRadar provides FakeRadar()) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Nimbus.colors.background).padding(16.dp)) {
                        app.nimbus.ui.components.RadarCard(SampleData.rainy(), SampleData.NOW)
                    }
                }
            }
        }
        compose.waitForIdle()
        shoot("radar_dark")
        compose.onNodeWithText("Next hours").performClick()
        compose.waitForIdle()
        shoot("radar_hours_dark")
    }

    private fun sheet(card: HomeCard, bundle: WeatherBundle = SampleData.rainy(), name: String = "sheet_${card.name.lowercase()}_dark") {
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Nimbus.colors.surface)) {
                        DetailSheetContent(card, bundle, SampleData.NOW)
                    }
                }
            }
        }
        shoot(name)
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

    @Test fun settingsAppearanceDark() = settingsPage("Appearance", "settings_appearance_dark")

    @Test fun settingsHomeScreenDark() = settingsPage("Home screen", "settings_home_dark")
    @Test fun settingsForecastDark() = settingsPage("Forecast model", "settings_forecast_dark")

    private fun settingsPage(row: String, name: String) {
        compose.setContent {
            NimbusTheme(true) {
                app.nimbus.ui.settings.SettingsScreen(app.nimbus.data.Settings(), {}, {}, {}, {}, {}, { _, _ -> }, {}, {})
            }
        }
        compose.onNodeWithText(row).performClick()
        shoot(name)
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
    private fun widget(name: String, inner: NimbusWidget, w: Int, h: Int, dark: Boolean, palette: app.nimbus.domain.TempPalette = app.nimbus.domain.TempPalette.Current, daily: Boolean = false, fontScale: Float = 1f, bundle: WeatherBundle = SampleData.rainy(), system: UnitSystem = UnitSystem.Metric, iconSet: app.nimbus.domain.IconSet = app.nimbus.domain.IconSet.Soft, plain: Boolean = false) {
        RuntimeEnvironment.setFontScale(fontScale)
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val model = WidgetModel(
            bundle, SampleData.NOW + 60, UnitFormatter(system),
            TimeFormat(bundle.utcOffsetSeconds, true, Locale.UK), palette, iconSet, plain, plain && !dark,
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

    private fun heavyRain(): WeatherBundle {
        val b = SampleData.rainy()
        val first = b.hourly.indexOfFirst { it.time + 3600 > SampleData.NOW + 60 } + 1
        val mm = listOf(0.05, 2.5, 7.6, 12.0)
        return b.copy(hourly = b.hourly.mapIndexed { i, h -> mm.getOrNull(i - first)?.let { h.copy(precipitation = it) } ?: h })
    }

    @Test fun widgetPlainDark() = widget("widget_plain_dark", NimbusWidget(), 360, 170, true, plain = true)
    @Test fun widgetPlainLight() = widget("widget_plain_light", NimbusWidget(), 360, 170, false, plain = true)
    @Test fun widgetPlainLightLarge() = widget("widget_plain_light_large", NimbusWidget(), 360, 380, false, plain = true)
    @Test fun widgetHeavyRainDark() = widget("widget_heavy_rain_dark", NimbusWidget(), 360, 170, true, bundle = heavyRain())
    @Test fun widgetNarrowMediumDark() = widget("widget_narrow_medium_dark", NimbusWidget(), 260, 170, true)
    @Test fun widgetOutlineDark() = widget("widget_outline_dark", NimbusWidget(), 360, 170, true, iconSet = app.nimbus.domain.IconSet.Outline)
    @Test fun widgetVividDark() = widget("widget_vivid_dark", NimbusWidget(), 360, 170, true, iconSet = app.nimbus.domain.IconSet.Vivid, daily = true)
    @Test fun widgetMonoDark() = widget("widget_mono_dark", NimbusWidget(), 360, 170, true, iconSet = app.nimbus.domain.IconSet.Mono, daily = true)
    private fun dry(): WeatherBundle {
        val b = SampleData.rainy()
        return b.copy(hourly = b.hourly.map { it.copy(precipitation = 0.0) })
    }

    @Test fun widgetDryDark() = widget("widget_dry_dark", NimbusWidget(), 360, 170, true, bundle = dry())

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun homeDryDark() {
        compose.setContent { Home(dry(), dark = true) }
        shoot("home_dry_dark")
    }

    @Test fun widgetImperialDark() = widget("widget_imperial_dark", NimbusWidget(), 360, 170, true, system = UnitSystem.Imperial)
    @Test fun widgetCompactDailyDark() = widget("widget_compact_daily_dark", NimbusWidget(), 330, 110, true, daily = true)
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
