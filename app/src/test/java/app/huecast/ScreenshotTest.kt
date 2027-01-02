package app.huecast

import android.app.Application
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.HourPoint
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherBundle
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.home.HomeScaffold
import app.huecast.ui.home.WeatherPage
import app.huecast.ui.preview.SampleData
import app.huecast.domain.HomeCard
import app.huecast.ui.components.DetailSheetContent
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
        HuecastTheme(dark) {
            CompositionLocalProvider(LocalFormats provides formats) {
                val c = Huecast.colors
                HomeScaffold(
                    title = bundle.place.name,
                    isCurrent = bundle.place.isCurrentLocation,
                    pageCount = pages,
                    page = 0,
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

    private fun colorBlind(dark: Boolean) {
        compose.setContent {
            CompositionLocalProvider(app.huecast.ui.theme.LocalColorSet provides app.huecast.domain.ColorSet.ColorBlind) { Home(SampleData.rainy(), dark) }
        }
        shoot("home_color_blind_${if (dark) "dark" else "light"}")
    }

    @Test fun homeColorBlindDark() = colorBlind(true)
    @Test fun homeColorBlindLight() = colorBlind(false)

    @Test fun noForecastDark() {
        compose.setContent {
            HuecastTheme(true) { Box(Modifier.background(Huecast.colors.background)) { app.huecast.ui.home.Message("No forecast", "You seem to be offline.", "Try again", {}) } }
        }
        shoot("no_forecast_dark")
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
    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun homeOneHourLeft() {
        compose.setContent { Home(hoursLeft(1), dark = true) }
        shoot("home_one_hour_left_dark")
    }

    @Test fun homeNoHoursLeft() {
        compose.setContent { Home(hoursLeft(0), dark = true) }
        compose.onRoot().assertExists()
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun homeSnowDark() {
        compose.setContent { Home(snowy(), dark = true) }
        shoot("home_snow_dark")
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun homeSnowLight() {
        compose.setContent { Home(snowy(), dark = false) }
        shoot("home_snow_light")
    }

    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetSnow() = sheet(HomeCard.Precipitation, snowy(), "sheet_snow_dark")

    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetSnowLight() = sheet(HomeCard.Precipitation, snowy(), "sheet_snow_light", dark = false)

    @Test fun sheetsWithNoHoursLeft() {
        var card by androidx.compose.runtime.mutableStateOf(HomeCard.entries.first())
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) { DetailSheetContent(card, hoursLeft(0), SampleData.NOW) }
            }
        }
        HomeCard.entries.forEach { card = it; compose.waitForIdle() }
    }

    @Test fun homeHiddenCardsDark() {
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    Box(Modifier.background(Huecast.colors.background)) {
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

    private val warningsNow = at("2026-12-29T20:00Z")

    private fun warnings() = portoWarnings(warningsNow) + app.huecast.domain.WeatherAlert(
        "rain", "Yellow Rain Warning", description = "Precipitation sometimes HEAVY.", severity = app.huecast.domain.Severity.Moderate,
        onset = at("2026-12-30T15:00Z"), expires = at("2026-12-31T12:00Z"), source = "IPMA",
    )

    private fun signs(name: String, dark: Boolean, fontScale: Float = 1f, alerts: List<app.huecast.domain.WeatherAlert> = warnings()) {
        val b = SampleData.rainy().copy(alerts = alerts, utcOffsetSeconds = 0)
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            HuecastTheme(dark) {
                CompositionLocalProvider(
                    LocalFormats provides formats,
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density, fontScale),
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background)) {
                        app.huecast.ui.home.WeatherPage(
                            b, warningsNow, refreshing = false, error = null, onRefresh = {},
                            dismissedAlerts = setOf("nexthour:${b.place.id}:${warningsNow / 10800}"),
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(2000)
        shoot(name)
    }

    @Test fun signsLargeFont() = signs("signs_large_font", dark = false, fontScale = 1.8f)
    @Test fun signsEveryHazard() = signs(
        "signs_every_hazard", dark = false,
        alerts = app.huecast.domain.Hazard.entries.mapIndexed { i, h ->
            app.huecast.domain.WeatherAlert(h.name, h.label, severity = app.huecast.domain.Severity.Moderate, onset = warningsNow + i / 7 * 86400, expires = warningsNow + i / 7 * 86400 + 3600, source = "test", hazard = h)
        },
    )

    /** The warnings card with a day open, and one of its hazards. */
    private fun warningsCard(name: String, dark: Boolean, day: String? = null, hazard: String? = null, hidden: Boolean = false, fontScale: Float = 1f, alerts: List<app.huecast.domain.WeatherAlert> = warnings()) {
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            HuecastTheme(dark) {
                CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density, fontScale)) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background).padding(app.huecast.ui.theme.Tokens.Space.lg)) {
                        app.huecast.ui.components.WarningsCard(alerts, warningsNow, app.huecast.domain.TimeFormat(0, true), hidden, onHidden = {})
                    }
                }
            }
        }
        listOfNotNull(day, hazard).forEach { compose.onNodeWithContentDescription(it, substring = true).performClick() }
        shoot(name)
    }

    private fun busy() = warnings() + listOf(
        Triple("Wind", 1 * 24 + 22, 2 * 24 + 1), Triple("Cold", 4 * 24, 5 * 24 + 10), Triple("Fog", 0, 23), Triple("Snow", 6 * 24 + 22, 8 * 24),
    ).map { (name, from, to) ->
        app.huecast.domain.WeatherAlert(name, name, severity = app.huecast.domain.Severity.Moderate, onset = at("2026-12-29T00:00Z") + from * 3600, expires = at("2026-12-29T00:00Z") + to * 3600, source = "IPMA")
    }

    @Test fun warningsCardLight() = warningsCard("warnings_card_light", dark = false, day = "Thursday: ")
    @Test fun warningsCardDark() = warningsCard("warnings_card_dark", dark = true, day = "Thursday: ")
    @Test fun warningsCardHidden() = warningsCard("warnings_card_hidden", dark = true, hidden = true, alerts = busy())
    @Test fun warningsCardBusy() = warningsCard("warnings_card_busy", dark = true, day = "Friday: ", alerts = busy())
    @Test fun warningsCardOpenLight() = warningsCard("warnings_card_open_light", dark = false, day = "Thursday: ", hazard = "Coast, severe, ")
    @Test fun warningsCardLargeFont() = warningsCard("warnings_card_large_font", dark = false, day = "Thursday: ", fontScale = 1.8f)
    @Test fun signsJoined() = signs("signs_joined", dark = true, alerts = portoWarnings(warningsNow))

    @Test fun signsDark() = signs("signs_dark", dark = true)
    @Test fun signsLight() = signs("signs_light", dark = false)

    private fun dailyList(name: String, days: (List<app.huecast.domain.StripHour>) -> List<app.huecast.domain.StripHour> = { it }) {
        val b = SampleData.rainy()
        compose.setContent {
            HuecastTheme(false) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background).padding(16.dp)) {
                        app.huecast.ui.components.DailyCard(b.copy(stripHours = days(b.stripHours)), SampleData.NOW, tenDays = false, onTenDays = {})
                    }
                }
            }
        }
        shoot(name)
    }

    @Config(qualifiers = "w360dp-h480dp-xxhdpi")
    @Test fun dailyListNarrow() = dailyList("daily_list_narrow_light")

    @Config(qualifiers = "w412dp-h480dp-xxhdpi")
    @Test fun dailyListShortForecast() = dailyList("daily_list_short_light") { it.take(3 * 24 + 9) }

    @Config(qualifiers = "w400dp-h760dp-xxhdpi")
    @Test fun dailyLineView() {
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background).padding(16.dp)) {
                        app.huecast.ui.components.DailyCard(SampleData.rainy(), SampleData.NOW, tenDays = true, onTenDays = {})
                    }
                }
            }
        }
        shoot("daily_list_dark")
        compose.onNodeWithContentDescription("Show as lines").performClick()
        compose.waitForIdle()
        shoot("daily_line_dark")
    }

    private fun openedDay(name: String, touch: String, now: Long = SampleData.NOW, lines: Boolean = false, dark: Boolean = true) {
        compose.setContent {
            HuecastTheme(dark) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background).padding(16.dp)) {
                        app.huecast.ui.components.DailyCard(tenDays(), now, tenDays = false, onTenDays = {})
                    }
                }
            }
        }
        if (lines) compose.onNodeWithContentDescription("Show as lines").performClick()
        compose.onNode(if (lines) androidx.compose.ui.test.hasContentDescription(touch, substring = true) else androidx.compose.ui.test.hasText(touch)).performClick()
        compose.waitForIdle()
        shoot(name)
    }

    @Config(qualifiers = "w400dp-h760dp-xxhdpi")
    @Test fun openedDayInList() = openedDay("day_hours_dark", "Mon")
    @Config(qualifiers = "w400dp-h760dp-xxhdpi")
    @Test fun openedTodayLight() = openedDay("day_hours_today_light", "Today", dark = false)
    @Config(qualifiers = "w400dp-h760dp-xxhdpi")
    @Test fun openedDayInLines() = openedDay("day_hours_lines_dark", "Tue,", lines = true)
    @Config(qualifiers = "w400dp-h760dp-xxhdpi")
    @Test fun openedTonight() = openedDay("day_hours_tonight_dark", "Tonight", now = SampleData.NOW + 16 * 3600)

    /** The whole strip at once, for rain coming, a hot evening and a cold, windy night. */
    @Config(qualifiers = "w1600dp-h1100dp-hdpi")
    @Test fun nowAndNext() {
        val rain = SampleData.rainy()
        val hot = rain.copy(
            current = rain.current.copy(weatherCode = 0, temperature = 31.0, feelsLike = 33.0),
            minutely = emptyList(),
            hourly = rain.hourly.mapIndexed { i, it -> it.copy(weatherCode = 0, precipitation = 0.0, precipProbability = 0, windSpeed = 8.0, windGust = 12.0, temperature = 25 + 6 * kotlin.math.cos(i * Math.PI / 12)) },
            stripHours = rain.stripHours.map { it.copy(temperature = it.temperature + 16) },
        )
        val cold = SampleData.clearNight().let { b ->
            b.copy(current = b.current.copy(windSpeed = 45.0, windGust = 60.0), hourly = b.hourly.mapIndexed { i, it -> it.copy(windSpeed = 48.0 - i * 3, windGust = 60.0 - i * 3) }, stripHours = b.stripHours.map { it.copy(temperature = it.temperature - 14) })
        }
        compose.setContent {
            CompositionLocalProvider(LocalFormats provides formats) {
                androidx.compose.foundation.layout.Column {
                    listOf(rain to true, hot to false, cold to true).forEach { (bundle, dark) ->
                        HuecastTheme(dark) {
                            androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background)) { app.huecast.ui.components.NowAndNext(bundle, SampleData.NOW) }
                        }
                    }
                }
            }
        }
        shoot("now_and_next")
    }

    private fun sheet(card: HomeCard, bundle: WeatherBundle = tenDays(), name: String = "sheet_${card.name.lowercase()}_dark", dark: Boolean = true, touch: String? = null) {
        compose.setContent {
            HuecastTheme(dark) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.surface).padding(horizontal = app.huecast.ui.theme.Tokens.Space.xl)) {
                        DetailSheetContent(card, bundle, SampleData.NOW)
                    }
                }
            }
        }
        if (touch != null) {
            compose.onNodeWithText(touch).performClick()
            compose.waitForIdle()
        }
        shoot(name)
    }

    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetWind() = sheet(HomeCard.Wind)

    /** A steady moderate wind, with strong gusts from the evening on. */
    @Test fun sheetWindGusts() = sheet(HomeCard.Wind, tenDays().let { b ->
        b.copy(hourly = b.hourly.mapIndexed { i, h -> h.copy(windSpeed = 25.0, windGust = if (i >= 9) 55.0 else 35.0) })
    }, "sheet_wind_gusts_dark")
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetWindDay() {
        sheet(HomeCard.Wind, name = "sheet_wind_day_light", dark = false, touch = "Tue")
        compose.onNodeWithText("· Tuesday", substring = true, ignoreCase = true).assertExists()
        compose.onNodeWithText("Tuesday, hour by hour").assertExists()
    }
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetAirQualityDay() {
        sheet(HomeCard.AirQuality, name = "sheet_airquality_day_light", dark = false, touch = "Thu")
        compose.onNodeWithText("· Thursday", substring = true, ignoreCase = true).assertExists()
        compose.onNodeWithText("Thursday, hour by hour").assertExists()
    }
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetPollenDay() {
        sheet(HomeCard.Pollen, name = "sheet_pollen_day_light", dark = false, touch = "Wed")
        compose.onNodeWithText("· Wednesday", substring = true, ignoreCase = true).assertExists()
        compose.onNodeWithText("Wednesday, hour by hour").assertExists()
        compose.onNodeWithText("Thu").assertDoesNotExist()
    }
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetFeelsLikeDay() = sheet(HomeCard.FeelsLike, name = "sheet_feelslike_day_light", dark = false, touch = "Tue")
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
    @Test fun sheetVisibilityLight() = sheet(HomeCard.Visibility, name = "sheet_visibility_light", dark = false)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetAirQuality() = sheet(HomeCard.AirQuality)

    /** Every level, from a fill too low for its number to one over 100. */
    @Test fun sheetAirQualityLevels() = sheet(HomeCard.AirQuality, tenDays().let { b ->
        val levels = listOf(4, 15, 24, 45, 70, 92, 108, 140)
        b.copy(air = b.air!!.copy(europeanAqi = levels[0], hourly = b.air!!.hourly.mapIndexed { i, h -> h.copy(europeanAqi = levels[i / 3 % 8]) }))
    }, "sheet_airquality_levels_light", dark = false)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetPollen() = sheet(HomeCard.Pollen)
    @Config(qualifiers = "w400dp-h1000dp-xxhdpi")
    @Test fun sheetSun() = sheet(HomeCard.Sun)
    @Config(qualifiers = "w400dp-h1000dp-xxhdpi")
    @Test fun sheetMoon() = sheet(HomeCard.Moon)

    private fun settings(dark: Boolean = true) {
        compose.setContent {
            HuecastTheme(dark) {
                app.huecast.ui.settings.SettingsScreen(
                    app.huecast.data.Settings(widgetPlaceId = "porto"), {}, {}, {}, {}, {}, { _, _ -> }, {}, {},
                    savedPlaces = listOf(app.huecast.domain.Place("porto", "Porto", "Porto", country = "Portugal", latitude = 41.15, longitude = -8.61)),
                )
            }
        }
    }

    /** Every step of an update, one below the other. */
    private fun updateSteps(dark: Boolean) {
        val update = app.huecast.data.AppUpdate(99, "1.11.0", 3_600_000, "", listOf("Something new in this version", "A longer change, which takes two lines on most phones because it says more"))
        compose.setContent {
            HuecastTheme(dark) {
                androidx.compose.foundation.layout.Column(Modifier.background(Huecast.colors.background).padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
                    app.huecast.data.UpdateStep.entries.forEach {
                        app.huecast.ui.settings.UpdateCard(app.huecast.data.UpdateState(update, it, 1_500_000), app.huecast.ui.settings.UpdateActions({}, {}, {}, {}, {}, {}))
                    }
                }
            }
        }
        shoot("update_steps_${if (dark) "dark" else "light"}")
    }

    @Config(qualifiers = "w400dp-h1500dp-xxhdpi")
    @Test fun updateStepsDark() = updateSteps(true)
    @Config(qualifiers = "w360dp-h1600dp-xxhdpi")
    @Test fun updateStepsLight() = updateSteps(false)

    @Config(qualifiers = "w400dp-h100dp-xxhdpi")
    @Test fun homeUpdateDot() {
        compose.setContent { HuecastTheme(true) { HomeScaffold("Porto", true, 3, 0, {}, {}, hasUpdate = true) {} } }
        compose.onNodeWithContentDescription("Settings, update available").assertExists()
        shoot("home_update_dot_dark")
    }

    @Config(qualifiers = "w400dp-h1200dp-xxhdpi")
    @Test fun settingsCheckForUpdates() {
        compose.setContent {
            HuecastTheme(true) {
                app.huecast.ui.settings.SettingsScreen(
                    app.huecast.data.Settings(), {}, {}, {}, {}, {}, { _, _ -> }, {}, {},
                    updateCheck = app.huecast.data.UpdateCheck.UpToDate, updateActions = app.huecast.ui.settings.UpdateActions({}, {}, {}, {}, {}, {}),
                )
            }
        }
        shoot("settings_check_dark")
    }

    @Test fun settingsDark() {
        settings()
        shoot("settings_dark")
    }

    @Test fun settingsLight() {
        settings(dark = false)
        shoot("settings_light")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun settingsThemeSheetDark() {
        settings()
        compose.onNodeWithText("Theme").performClick()
        compose.waitForIdle()
        captureScreenRoboImage("screenshots/settings_theme_sheet_dark.png")
    }

    @Test fun settingsColorsDark() {
        settings()
        compose.onNodeWithText("Colours").performClick()
        shoot("settings_colors_dark")
    }

    @Test fun settingsAboutDark() {
        settings()
        compose.onNodeWithText("Huecast").performScrollTo()
        shoot("settings_about_dark")
    }

    @Test fun settingsNewsDark() {
        settings()
        compose.onNodeWithText("Huecast").performScrollTo().performClick()
        compose.onNodeWithText("What's new").assertExists()
        shoot("settings_news_dark")
    }

    @Test fun settingsAboutLight() {
        settings(dark = false)
        compose.onNodeWithText("Huecast").performScrollTo()
        shoot("settings_about_light")
    }

    @Test fun settingsHomeCardsDark() {
        settings()
        compose.onNodeWithText("Home cards").performClick()
        shoot("settings_home_cards_dark")
    }

    @Test fun settingsGlanceDark() {
        settings()
        compose.onNodeWithText("Huecast Glance").performClick()
        shoot("settings_glance_dark")
    }

    @Test fun forecastConfigDark() {
        compose.setContent { HuecastTheme(true) { app.huecast.widget.ForecastConfig("Huecast", app.huecast.widget.sampleModel()) {} } }
        shoot("forecast_config_dark")
    }

    @Test fun outlookConfigLight() {
        compose.setContent { HuecastTheme(false) { app.huecast.widget.OutlookConfig(setOf(app.huecast.domain.Signal.Drop), UnitSystem.Metric, {}) {} } }
        shoot("outlook_config_light")
    }

    @Test fun citiesDark() {
        val cities = listOf("Porto" to "Porto", "Braga" to "Braga", "Faro" to "Faro")
            .map { (name, region) -> app.huecast.domain.Place(name, name, region, country = "Portugal", latitude = 41.15, longitude = -8.61) }
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    Box(Modifier.background(Huecast.colors.background).padding(16.dp)) {
                        app.huecast.ui.locations.ReorderableSaved(cities, mapOf("Porto" to SampleData.rainy(), "Braga" to heavyRain().let { b -> b.copy(current = b.current.copy(temperature = 7.0)) }, "Faro" to dry().let { b -> b.copy(current = b.current.copy(weatherCode = 0, temperature = 19.0)) }), {}, {}, {})
                    }
                }
            }
        }
        shoot("cities_dark")
    }

    private fun controls(dark: Boolean) {
        compose.setContent {
            HuecastTheme(dark) {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.background(app.huecast.ui.theme.Huecast.colors.background).padding(16.dp)) {
                    app.huecast.ui.components.HuecastCard {
                        app.huecast.ui.components.SwitchRow("Severe weather alerts", true, {}, "Official warnings")
                        app.huecast.ui.components.SwitchRow("Strong gusts", false, {}, "50 km/h or more")
                        app.huecast.ui.components.SwitchRow("Not available", true, {}, "Disabled", enabled = false)
                        app.huecast.ui.components.Segmented(listOf("Metric" to 0, "Imperial" to 1), 0, {})
                        app.huecast.ui.components.Segmented(listOf("System" to 0, "Light" to 1, "Dark" to 2), 0, {}, full = true)
                        app.huecast.ui.components.IconSegmented(listOf(R.drawable.ic_view_list to "List", R.drawable.ic_view_line to "Lines"), 0, {})
                        app.huecast.ui.components.SelectRow("Best match", true, {}, "Picks the best model for your location")
                        app.huecast.ui.components.SelectRow("ECMWF", false, {}, "European centre, global, 10 days")
                        app.huecast.ui.components.SettingsRow("City", "Porto", {})
                        app.huecast.ui.components.PrimaryButton("Done", {})
                    }
                }
            }
        }
        shoot("controls_" + if (dark) "dark" else "light")
    }

    @Test fun controlsDark() = controls(true)
    @Test fun controlsLight() = controls(false)

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun homeDryDark() {
        compose.setContent { Home(dry(), dark = true) }
        shoot("home_dry_dark")
    }
}

internal fun heavyRain(): WeatherBundle {
    val b = SampleData.rainy()
    val first = b.hourly.indexOfFirst { it.time + 3600 > SampleData.NOW + 60 } + 1
    val mm = listOf(0.05, 2.5, 7.6, 12.0)
    return b.copy(hourly = b.hourly.mapIndexed { i, h -> mm.getOrNull(i - first)?.let { h.copy(precipitation = it) } ?: h })
}

internal fun dry(): WeatherBundle {
    val b = SampleData.rainy()
    return b.copy(hourly = b.hourly.map { it.copy(precipitation = 0.0) })
}

internal fun hoursLeft(n: Int): WeatherBundle {
    val b = SampleData.rainy()
    return b.copy(hourly = b.hourly.filter { it.time + 3600 > SampleData.NOW + 60 }.take(n))
}

/** The sample with hours for ten days, as the real forecast has, and wind that changes. */
internal fun tenDays(): WeatherBundle {
    val b = SampleData.rainy()
    return b.copy(
        // As far as the real forecasts go: pollen ends a day before air quality.
        air = b.air!!.copy(hourly = List(112) { i ->
            val h = b.air!!.hourly[i % 48]
            h.copy(time = SampleData.NOW + i * 3600L, europeanAqi = 18 + i / 2, pollenLevel = if (i < 88) 1 + i / 24 % 4 else null)
        }),
        hourly = List(240) { i ->
            val wind = 22 + 20 * kotlin.math.sin(i / 7.0) + 8 * kotlin.math.sin(i / 31.0)
            val hour = (10 + i) % 24
            b.hourly[i % 48].copy(
                time = SampleData.NOW + i * 3600L, windSpeed = wind.coerceAtLeast(1.0), windGust = wind.coerceAtLeast(1.0) * 1.5,
                uvIndex = if (hour in 8..18) 6 * kotlin.math.sin((hour - 7) / 12.0 * Math.PI) else 0.0,
                visibility = if (i % 48 in 12..20) 900.0 + 400 * (i % 48 - 12) else 18000.0,
            )
        },
    ).let { it.copy(hourly = it.hourly.take(48), later = it.hourly.drop(48)) }
}

/** Rain that turns to snow in three hours, a snowy day after it and strong wind on two days. */
internal fun snowy(): WeatherBundle {
    val b = tenDays()
    val midnight = SampleData.NOW - 10 * 3600
    fun snow(time: Long) = (time - SampleData.NOW) / 3600 in 3..8 || (time - midnight) / 86_400 == 2L && (time - midnight) / 3600 % 24 in 6..17
    fun turn(h: HourPoint) = if (!snow(h.time)) h.copy(temperature = h.temperature - 11, feelsLike = h.feelsLike - 11) else h.copy(
        temperature = h.temperature - 11, feelsLike = h.feelsLike - 11, weatherCode = 73, precipitation = 1.5 + (h.time / 3600 % 4), precipProbability = 85,
        snowfall = .7 * (1.5 + (h.time / 3600 % 4)),
    )
    return b.copy(
        hourly = b.hourly.map(::turn), later = b.later.map(::turn),
        daily = b.daily.mapIndexed { i, d ->
            val windy = if (i == 1) 48.0 else if (i == 3) 66.0 else d.windMax
            val gusts = if (i == 4) 64.0 else d.gustMax
            if (i == 2) d.copy(weatherCode = 73, precipProbability = 85, precipSum = 30.0, snowSum = 21.0, tempMin = -4.0, tempMax = 1.0)
            else d.copy(tempMin = d.tempMin - 11, tempMax = d.tempMax - 11, windMax = windy, gustMax = gusts)
        },
        stripHours = b.stripHours.map { h -> h.copy(temperature = h.temperature - 11, precipitation = if (snow(h.time)) 2.0 else h.precipitation, snow = snow(h.time)) },
        minutely = b.minutely, alerts = emptyList(),
    )
}
