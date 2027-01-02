package app.huecast

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.huecast.data.dataStore
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import app.huecast.data.AppUpdate
import app.huecast.data.Settings
import app.huecast.data.UpdateState
import app.huecast.ui.settings.UpdateActions
import app.huecast.data.SettingsStore
import app.huecast.domain.ForecastModel
import app.huecast.domain.HomeCard
import app.huecast.domain.Place
import app.huecast.domain.Signal
import app.huecast.domain.Summary
import app.huecast.domain.UnitFormatter
import app.huecast.domain.ColorSet
import app.huecast.domain.UnitSystem
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.home.WeatherPage
import app.huecast.ui.preview.SampleData
import app.huecast.ui.settings.SettingsScreen
import app.huecast.ui.theme.HuecastTheme
import app.huecast.widget.ForecastConfig
import app.huecast.widget.OutlookConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h2900dp-xxhdpi")
class HideAndSettingsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun glanceAlertsCanBeSwitchedOff() {
        var saved = emptySet<Signal>()
        compose.setContent {
            var hidden by remember { mutableStateOf(emptySet<Signal>()) }
            HuecastTheme(true) { OutlookConfig(hidden, UnitSystem.Metric, { hidden = it }) { saved = hidden } }
        }
        compose.onAllNodes(isToggleable())[Signal.alerts.indexOf(Signal.Rain)].performClick()
        compose.onNodeWithText("Done").performClick()
        assertEquals(setOf(Signal.Rain), saved)
    }

    @Test fun setupExplainsTouchAndResize() {
        var added = 0
        compose.setContent { HuecastTheme(true) { ForecastConfig("Huecast", app.huecast.widget.sampleModel()) { added++ } } }
        compose.onNodeWithText("Opens Huecast").assertExists()
        compose.onNodeWithText("Changes to days").assertExists()
        compose.onNodeWithContentDescription("Forecast by hour").performClick()
        compose.onNodeWithText("Changes to hours").assertExists()
        listOf("Small", "Medium", "Large").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Add widget").performClick()
        assertEquals(1, added)
    }

    @Test fun shortNextHourLabel() =
        assertEquals("Rain in 15 min", Summary.nextHourShort(SampleData.rainy(), SampleData.NOW))

    private fun page() {
        compose.setContent {
            var dismissed by remember { mutableStateOf(emptySet<String>()) }
            HuecastTheme(true) {
                androidx.compose.runtime.CompositionLocalProvider(LocalFormats provides Formats(UnitFormatter(UnitSystem.Metric), true)) {
                    WeatherPage(
                        SampleData.rainy(), SampleData.NOW, refreshing = false, error = null, onRefresh = {},
                        dismissedAlerts = dismissed,
                        onDismissAlerts = { dismissed = dismissed + it },
                        onRestoreAlerts = { dismissed = dismissed - it.toSet() },
                    )
                }
            }
        }
    }

    @Test fun warningOpensItsOfficialText() {
        page()
        compose.onNodeWithText("Yellow rain warning", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Today: rain, moderate").performClick()
        compose.onNodeWithContentDescription("Rain, moderate, ", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Full text").performSemanticsAction(SemanticsActions.OnClick)
        compose.onAllNodesWithText("Yellow rain warning", substring = true).onFirst().assertExists()
    }

    @Test fun closedNextHourCardCanBeBroughtBack() {
        page()
        compose.onNodeWithContentDescription("Dismiss").performClick()
        compose.onNodeWithText("Next hour", ignoreCase = true).assertDoesNotExist()
        compose.onNodeWithText("Rain in 15 min").performClick()
        compose.onNodeWithText("Next hour", ignoreCase = true).assertExists()
    }

    @Test fun helpOpensOnceAndOnlyOnANewInstall() = runBlocking {
        val store = SettingsStore(ApplicationProvider.getApplicationContext())
        assertEquals(false, store.opensWithHelp(newInstall = false))
        assertEquals(true, store.opensWithHelp(newInstall = true))
        store.setHelpSeen()
        assertEquals(false, store.opensWithHelp(newInstall = true))
    }

    @Test fun widgetCityFallsBackToLocationWhenDeleted() = runBlocking {
        val store = SettingsStore(ApplicationProvider.getApplicationContext())
        val porto = Place("porto", "Porto", latitude = 41.15, longitude = -8.61)
        store.addPlace(porto)
        assertEquals(null, store.chosenWidgetPlace())
        store.setWidgetPlace(porto.id)
        assertEquals(porto, store.chosenWidgetPlace())
        store.removePlace(porto.id)
        assertEquals(null, store.chosenWidgetPlace())
    }

    private val porto = Place("porto", "Porto", latitude = 41.15, longitude = -8.61)
    private var shown = Settings()

    private fun settings(start: Settings = Settings(), places: List<Place> = listOf(porto)) {
        shown = start
        compose.setContent {
            var s by remember { mutableStateOf(start) }
            fun set(new: Settings) { s = new; shown = new }
            HuecastTheme(true) {
                SettingsScreen(
                    s, onBack = {}, onUnits = { set(s.copy(units = it)) }, onTheme = {}, onColorSet = { set(s.copy(colorSet = it)) },
                    onCardOrder = { set(s.copy(cardOrder = it)) }, onCardHidden = { _, _ -> }, onRefresh = {}, onAlerts = {},
                    onForecastModel = { set(s.copy(forecastModel = it)) }, savedPlaces = places,
                    onWidgetPlace = { set(s.copy(widgetPlaceId = it)) },
                )
            }
        }
    }

    @Test fun checkingForUpdatesLeadsToTheCard() {
        var update by mutableStateOf<UpdateState?>(null)
        val found = UpdateState(AppUpdate(99, "9.0.0", 3_600_000, ""))
        compose.setContent {
            HuecastTheme(true) {
                SettingsScreen(Settings(), {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, update = update, updateActions = UpdateActions({ update = found }, {}, {}, {}, {}, {}))
            }
        }
        compose.onNodeWithText("Check for updates").performScrollTo().performClick()
        compose.onNodeWithText("Huecast 9.0.0").assertIsDisplayed()
        compose.onNodeWithText("Check for updates").assertDoesNotExist()
    }

    private fun option(text: String) = compose.onNode(hasText(text) and isSelectable())

    @Test fun mainListShowsCurrentValues() {
        settings(Settings(widgetPlaceId = porto.id))
        listOf("Porto", "30 min", "Best match", "13 of 13", "5 alerts").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test fun theColorBlindSetCanBeChosen() {
        settings()
        compose.onNodeWithText("Colours").performClick()
        option("Colour-blind friendly").performClick()
        assertEquals(ColorSet.ColorBlind, shown.colorSet)
    }

    @Test fun unitsChangeInTheRow() {
        settings()
        compose.onNodeWithText("Imperial").performClick()
        assertEquals(UnitSystem.Imperial, shown.units)
    }

    @Test fun choosingAModelClosesTheSheet() {
        settings()
        compose.onNodeWithText("Weather model").performClick()
        option("ECMWF").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Forecasts still come from", substring = true).assertDoesNotExist()
        assertEquals(ForecastModel.Ecmwf, shown.forecastModel)
        compose.onNodeWithText("ECMWF").assertExists()
    }

    @Test fun widgetCityCanBeChosen() {
        settings()
        compose.onNodeWithText("City").performClick()
        option("Porto").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("porto", shown.widgetPlaceId)
        compose.onNodeWithText("City").performClick()
        option("Current location").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(null, shown.widgetPlaceId)
    }

    @Config(qualifiers = "w400dp-h800dp-xxhdpi")
    @Test fun lastOfThirtyCitiesCanBeChosen() {
        settings(places = (1..30).map { porto.copy(id = "city$it", name = "City $it") })
        compose.onNodeWithText("City").performScrollTo().performClick()
        option("City 30").performScrollTo().assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("city30", shown.widgetPlaceId)
    }

    @Test fun homeCardMovesDownWithoutDragging() {
        settings()
        compose.onNodeWithText("Home cards").performClick()
        val actions = compose.onNodeWithContentDescription("Reorder Next hour")
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread { actions.first { it.label == "Move down" }.action() }
        assertEquals(listOf(HomeCard.Daily, HomeCard.NextHour), shown.cardOrder.take(2))
    }

    @Test fun longValueStaysClearOfTheName() {
        RuntimeEnvironment.setFontScale(2f)
        val long = porto.copy(id = "famalicao", name = "Vila Nova de Famalicão")
        settings(Settings(widgetPlaceId = long.id), listOf(long))
        val name = compose.onNodeWithText("City", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val value = compose.onNodeWithText(long.name, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$value overlaps $name", value.left >= name.right)
    }

    @Test fun backFromAPageReturnsToTheList() {
        settings()
        compose.onNodeWithText("Units").assertExists()
        compose.onNodeWithText("Huecast Glance").performClick()
        compose.onNodeWithText("Units").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Units").assertExists()
    }

    @Test fun oldGreyChoiceIsIgnored() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.dataStore.edit { it[stringPreferencesKey("dark_style")] = "Grey" }
        val store = SettingsStore(context)
        store.setUnits(UnitSystem.Imperial)
        assertEquals(UnitSystem.Imperial, store.current().units)
        assertEquals(emptyList<String>(), Settings::class.java.declaredFields.map { it.name }.filter { it == "darkStyle" })
    }
}
