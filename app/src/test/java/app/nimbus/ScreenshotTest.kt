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
import app.nimbus.widget.DailyWidget
import app.nimbus.widget.NimbusWidget
import app.nimbus.widget.OutlookWidget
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

    @Test fun settingsWidgetsDark() = settingsPage(
        "Widgets", "settings_widgets_dark", app.nimbus.data.Settings(widgetPlaceId = "porto"),
        listOf(app.nimbus.domain.Place("porto", "Porto", "Porto", country = "Portugal", latitude = 41.15, longitude = -8.61)),
    )

    @Test fun outlookConfigLight() {
        compose.setContent { NimbusTheme(false) { app.nimbus.widget.OutlookConfig(setOf(app.nimbus.domain.Signal.Drop), app.nimbus.domain.GlanceChart.Auto, UnitSystem.Metric, {}, {}) {} } }
        shoot("outlook_config_light")
    }

    @Test fun settingsAppearancePlainGrey() = settingsPage(
        "Appearance", "settings_appearance_grey",
        app.nimbus.data.Settings(weatherBackground = false, widgetWeatherBackground = false, darkStyle = app.nimbus.data.DarkStyle.Grey),
    )

    private fun settingsPage(row: String, name: String, settings: app.nimbus.data.Settings = app.nimbus.data.Settings(), places: List<app.nimbus.domain.Place> = emptyList()) {
        compose.setContent {
            NimbusTheme(true, grey = settings.darkStyle == app.nimbus.data.DarkStyle.Grey) {
                app.nimbus.ui.settings.SettingsScreen(settings, {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, savedPlaces = places)
            }
        }
        compose.onNodeWithText(row).performClick()
        shoot(name)
    }

    // ---- widgets ----

    /** Wraps a Nimbus widget so it renders a fixed model instead of loading data. */
    private class Fixed(private val inner: GlanceAppWidget, private val model: WidgetModel) : GlanceAppWidget() {
        override val sizeMode = SizeMode.Exact
        override suspend fun provideGlance(context: Context, id: GlanceId) {
            provideContent { if (inner is OutlookWidget) inner.Frame(model) else (inner as NimbusWidget).Frame(model) }
        }
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun widget(name: String, inner: GlanceAppWidget, w: Int, h: Int, dark: Boolean, palette: app.nimbus.domain.TempPalette = app.nimbus.domain.TempPalette.Current, daily: Boolean = false, fontScale: Float = 1f, bundle: WeatherBundle = SampleData.rainy(), system: UnitSystem = UnitSystem.Metric, iconSet: app.nimbus.domain.IconSet = app.nimbus.domain.IconSet.Soft, plain: Boolean = false, chart: app.nimbus.domain.GlanceChart = app.nimbus.domain.GlanceChart.Auto) {
        RuntimeEnvironment.setFontScale(fontScale)
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val model = WidgetModel(
            bundle, SampleData.NOW + 60, UnitFormatter(system),
            TimeFormat(bundle.utcOffsetSeconds, true, Locale.UK), palette, iconSet, plain, plain && !dark, glanceChart = chart,
        )
        val views = runBlocking { Fixed(if (daily) DailyWidget() else inner, model).compose(context, size = DpSize(w.dp, h.dp)) }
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
    @Test fun dailyLargeDark() = widget("widget_daily_large_dark", NimbusWidget(), 360, 360, true, daily = true)
    @Test fun dailyLarge220() = widget("widget_daily_220_dark", NimbusWidget(), 360, 220, true, daily = true)
    @Test fun dailyLarge270() = widget("widget_daily_270_dark", NimbusWidget(), 360, 270, true, daily = true)
    @Test fun dailyLarge310() = widget("widget_daily_310_light", NimbusWidget(), 360, 310, false, daily = true, plain = true)
    @Test fun dailyLarge400() = widget("widget_daily_400_dark", NimbusWidget(), 360, 400, true, daily = true)
    @Test fun dailyLarge400Dry() = widget("widget_daily_400_dry_dark", NimbusWidget(), 360, 400, true, daily = true, bundle = dry().let { b -> b.copy(daily = b.daily.map { it.copy(precipSum = 0.0, precipProbability = 0) }) })
    private fun wetDays() = heavyRain().let { b -> b.copy(daily = b.daily.mapIndexed { i, d -> d.copy(precipSum = listOf(12.0, 3.4, 0.4, 28.0, 14.0, 0.0, 9.0)[i % 7], precipProbability = listOf(90, 60, 30, 100, 90, 5, 70)[i % 7]) }) }
    @Test fun dailyLarge400Wet() = widget("widget_daily_400_wet_light", NimbusWidget(), 374, 420, false, daily = true, plain = true, bundle = wetDays())
    @Test fun dailyLarge290ClearWet() = widget("widget_daily_290_clear_wet_dark", NimbusWidget(), 360, 290, true, daily = true, bundle = wetDays().let { b -> b.copy(current = b.current.copy(weatherCode = 0)) })
    @Test fun dailyLarge290PlainWet() = widget("widget_daily_290_plain_wet_dark", NimbusWidget(), 360, 290, true, daily = true, plain = true, bundle = wetDays())
    @Test fun dailyLarge290Wet() = widget("widget_daily_290_wet_dark", NimbusWidget(), 360, 290, true, daily = true, bundle = wetDays())
    @Test fun dailyLargeBigFont() = widget("widget_daily_large_bigfont_dark", NimbusWidget(), 360, 480, true, daily = true, fontScale = 1.3f)
    @Test fun dailyLarge270BigFont() = widget("widget_daily_270_bigfont_dark", NimbusWidget(), 360, 270, true, daily = true, fontScale = 1.3f)
    @Test fun dailySmallDark() = widget("widget_daily_small_dark", NimbusWidget(), 170, 170, true, daily = true)
    @Test fun dailyTallDark() = widget("widget_daily_tall_dark", NimbusWidget(), 170, 380, true, daily = true)
    @Test fun dailyBigFontDark() = widget("widget_daily_bigfont_dark", NimbusWidget(), 360, 170, true, daily = true, fontScale = 1.3f)
    @Test fun dailyImperialDark() = widget("widget_daily_imperial_dark", NimbusWidget(), 360, 170, true, daily = true, system = UnitSystem.Imperial)
    @Test fun dailyPlainLight() = widget("widget_daily_plain_light", NimbusWidget(), 360, 170, false, daily = true, plain = true)
    @Test fun widgetTinyDark() = widget("widget_tiny_dark", NimbusWidget(), 110, 110, true)
    @Test fun widgetNarrowWideDark() = widget("widget_narrow_wide_dark", NimbusWidget(), 250, 120, true)
    @Test fun widgetNarrowTallDark() = widget("widget_narrow_tall_dark", NimbusWidget(), 120, 250, true)
    @Test fun widgetMediumBigFontDark() = widget("widget_medium_bigfont_dark", NimbusWidget(), 360, 170, true, fontScale = 1.3f)
    @Test fun widgetCompactBigFontDark() = widget("widget_compact_bigfont_dark", NimbusWidget(), 330, 110, true, fontScale = 1.3f)
    @Test fun widgetSmallBigFontDark() = widget("widget_small_bigfont_dark", NimbusWidget(), 170, 170, true, fontScale = 1.3f)
    @Test fun widgetPhoneDark() = widget("widget_phone_dark", NimbusWidget(), 374, 163, true)
    @Test fun widgetMediumDark() = widget("widget_medium_dark", NimbusWidget(), 360, 170, true)
    @Test fun widgetWideTallDark() = widget("widget_wide_tall_dark", NimbusWidget(), 360, 250, true)
    @Test fun widgetLargeLight() = widget("widget_large_light", NimbusWidget(), 360, 380, false)
    @Test fun widgetLargeBigFontDark() = widget("widget_large_bigfont_dark", NimbusWidget(), 360, 480, true, fontScale = 1.3f)
    @Test fun widgetLargeImperialDark() = widget("widget_large_imperial_dark", NimbusWidget(), 360, 480, true, system = UnitSystem.Imperial)
    @Test fun widgetLargeNarrowDark() = widget("widget_large_narrow_dark", NimbusWidget(), 290, 380, true)
    @Test fun widgetLargeDark() = widget("widget_large_dark", NimbusWidget(), 360, 380, true)

    /** Overcast morning with rain, gusts, heat, a drop or a warning ahead, as asked. */
    private fun ahead(rain: Boolean = false, gust: Double = 34.0, peak: Double = 18.0, evening: Double = 13.0, warning: Boolean = false): WeatherBundle {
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
            alerts = if (warning) listOf(b.alerts.first().copy(event = "Orange wind warning", severity = app.nimbus.domain.Severity.Severe, onset = SampleData.NOW + 2 * 3600, expires = SampleData.NOW + 20 * 3600)) else emptyList(),
        )
    }

    private fun outlook(name: String, w: Int, h: Int, dark: Boolean, bundle: WeatherBundle, fontScale: Float = 1f, system: UnitSystem = UnitSystem.Metric, chart: app.nimbus.domain.GlanceChart = app.nimbus.domain.GlanceChart.Auto) =
        widget("outlook_$name", OutlookWidget(), w, h, dark, bundle = bundle, fontScale = fontScale, system = system, chart = chart)

    private fun wetAndWindy() = ahead(rain = true, gust = 55.0)

    @Test fun outlookMediumRainDark() = outlook("medium_rain_dark", 360, 170, true, wetAndWindy())
    @Test fun outlookMediumRainLight() = outlook("medium_rain_light", 360, 170, false, wetAndWindy())
    @Test fun outlookMediumGustsDark() = outlook("medium_gusts_dark", 360, 170, true, ahead(gust = 55.0))
    @Test fun outlookMediumGustsLight() = outlook("medium_gusts_light", 360, 170, false, ahead(gust = 55.0))
    @Test fun outlookMediumHeatDark() = outlook("medium_heat_dark", 360, 170, true, ahead(peak = 34.0, evening = 30.0))
    @Test fun outlookMediumHeatLight() = outlook("medium_heat_light", 360, 170, false, ahead(peak = 34.0, evening = 30.0))
    @Test fun outlookMediumDropDark() = outlook("medium_drop_dark", 360, 170, true, ahead(evening = 9.0))
    @Test fun outlookMediumDropLight() = outlook("medium_drop_light", 360, 170, false, ahead(evening = 9.0))
    @Test fun outlookMediumWarningDark() = outlook("medium_warning_dark", 360, 170, true, ahead(gust = 80.0, warning = true))
    @Test fun outlookMediumWarningLight() = outlook("medium_warning_light", 360, 170, false, ahead(gust = 80.0, warning = true))
    @Test fun outlookMediumCalmDark() = outlook("medium_calm_dark", 360, 170, true, ahead())
    @Test fun outlookMediumCalmLight() = outlook("medium_calm_light", 360, 170, false, ahead())
    @Test fun outlookMediumMarkDark() = outlook("medium_mark_dark", 360, 170, true, ahead(warning = true).let { b -> b.copy(alerts = b.alerts.map { it.copy(onset = SampleData.NOW - 7200) }) })
    @Test fun outlookWideHighLowDark() = outlook("wide_highlow_dark", 450, 170, true, wetAndWindy())
    @Test fun outlookWideHighLowLight() = outlook("wide_highlow_light", 420, 170, false, ahead())
    @Test fun outlookSmallRainDark() = outlook("small_rain_dark", 170, 170, true, wetAndWindy())
    @Test fun outlookSmallGustsLight() = outlook("small_gusts_light", 170, 170, false, ahead(gust = 55.0))
    @Test fun outlookSmallWarningDark() = outlook("small_warning_dark", 170, 170, true, ahead(warning = true))
    @Test fun outlookTinyRainDark() = outlook("tiny_rain_dark", 110, 110, true, wetAndWindy())
    @Test fun outlookTallRainDark() = outlook("tall_rain_dark", 170, 360, true, wetAndWindy())
    @Test fun outlookStripRainDark() = outlook("strip_rain_dark", 360, 80, true, wetAndWindy())
    @Test fun outlookStripGustsLight() = outlook("strip_gusts_light", 360, 80, false, ahead(gust = 55.0))
    @Test fun outlookStripWarningDark() = outlook("strip_warning_dark", 360, 80, true, ahead(warning = true))
    @Test fun outlookStripCalmDark() = outlook("strip_calm_dark", 360, 80, true, ahead())
    @Test fun outlookStripNarrowDark() = outlook("strip_narrow_dark", 250, 64, true, wetAndWindy())
    @Test fun outlookCellDark() = outlook("cell_dark", 170, 64, true, wetAndWindy())
    @Test fun outlookCellGustsBigFontLight() = outlook("cell_bigfont_light", 160, 64, false, ahead(gust = 55.0), fontScale = 1.3f)
    @Test fun outlookThreeWideDark() = outlook("three_wide_dark", 264, 170, true, wetAndWindy())
    @Test fun outlookLargeRainDark() = outlook("large_rain_dark", 360, 360, true, wetAndWindy())
    @Test fun outlookLargeRainLight() = outlook("large_rain_light", 360, 360, false, wetAndWindy())
    @Test fun outlookLargeDropDark() = outlook("large_drop_dark", 360, 360, true, ahead(rain = true, gust = 55.0, evening = 9.0))
    @Test fun outlookLargeCalmLight() = outlook("large_calm_light", 360, 360, false, ahead())
    /** A dry day that warms up to [peak] in the afternoon. */
    private fun warm(peak: Double): WeatherBundle = ahead().let { b ->
        b.copy(hourly = b.hourly.mapIndexed { i, h -> h.copy(temperature = peak - (i - 6) * (i - 6) * 0.3) }, current = b.current.copy(temperature = peak - 10.8, feelsLike = peak - 11))
    }
    @Test fun outlookLargeHeatLight() = outlook("large_heat_light", 360, 360, false, warm(34.0))
    @Test fun outlookLargeWarmDark() = outlook("large_warm_dark", 360, 360, true, warm(24.0))
    @Test fun outlookLargeRainTempsDark() = outlook("large_rain_temps_dark", 360, 360, true, wetAndWindy(), chart = app.nimbus.domain.GlanceChart.Temperature)
    @Test fun outlookLargeDryRainChart() = outlook("large_dry_rainchart_dark", 360, 360, true, ahead(), chart = app.nimbus.domain.GlanceChart.Rain)
    @Test fun outlookLargeBigFontDark() = outlook("large_bigfont_dark", 360, 360, true, wetAndWindy(), fontScale = 1.3f)
    @Test fun outlookLargeImperialDark() = outlook("large_imperial_dark", 360, 360, true, wetAndWindy(), system = UnitSystem.Imperial)
    @Test fun outlookThreeMarkDark() = outlook("three_mark_dark", 264, 170, true, ahead(warning = true).let { b -> b.copy(alerts = b.alerts.map { it.copy(onset = SampleData.NOW - 7200) }) })
    @Test fun outlookMediumBigFontDark() = outlook("medium_bigfont_dark", 360, 170, true, wetAndWindy(), fontScale = 1.3f)
    @Test fun outlookSmallBigFontDark() = outlook("small_bigfont_dark", 170, 170, true, wetAndWindy(), fontScale = 1.3f)
    @Test fun outlookStripBigFontDark() = outlook("strip_bigfont_dark", 360, 80, true, wetAndWindy(), fontScale = 1.3f)
    @Test fun outlookImperialDark() = outlook("medium_imperial_dark", 360, 170, true, wetAndWindy(), system = UnitSystem.Imperial)
}
