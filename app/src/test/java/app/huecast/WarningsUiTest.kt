package app.huecast

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.Severity
import app.huecast.domain.Severity.Moderate
import app.huecast.domain.Severity.Severe
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherAlert
import app.huecast.domain.daySpoken
import app.huecast.domain.label
import app.huecast.domain.warningDays
import app.huecast.ui.components.WarningsCard
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.home.WeatherPage
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.HuecastTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xxhdpi")
class WarningsUiTest {
    @get:Rule val compose = createComposeRule()

    private val now = at("2026-12-29T20:00Z")
    private val thu = at("2026-12-31T00:00Z")
    private val time = TimeFormat(0, true)

    private fun alert(event: String, severity: Severity, from: Int, to: Int, headline: String? = null, description: String? = null, instruction: String? = null) =
        WeatherAlert("$event$from", event, headline, description, instruction, severity, thu + from * 3600L, thu + to * 3600L, "IPMA")

    private fun home(vararg alerts: WeatherAlert) = home({ emptySet() }, {}, {}) { alerts.toList() }

    private fun home(remembered: () -> Set<String>, onHide: (List<String>) -> Unit, onShow: (List<String>) -> Unit, alerts: () -> List<WeatherAlert>) = compose.setContent {
        HuecastTheme(true) {
            CompositionLocalProvider(LocalFormats provides Formats(UnitFormatter(UnitSystem.Metric), true)) {
                WeatherPage(
                    SampleData.rainy().copy(alerts = alerts(), utcOffsetSeconds = 0, minutely = emptyList()), now,
                    refreshing = false, error = null, onRefresh = {},
                    dismissedAlerts = remembered(), onDismissAlerts = onHide, onRestoreAlerts = onShow,
                )
            }
        }
    }

    /** The card with the first day that has a warning open, and the timeline of its most serious hazard. */
    private fun opened(vararg alerts: WeatherAlert, fontScale: Float = 1f) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                HuecastTheme(true) { Column(Modifier.verticalScroll(rememberScrollState())) { WarningsCard(alerts.toList(), now, time, hidden = false, onHidden = {}) } }
            }
        }
        val day = warningDays(alerts.toList(), now, time).first()
        touch(daySpoken(day.start, day.hazards, now, time))
        compose.onNodeWithContentDescription("${day.hazards.first().hazard.label}, ${day.hazards.first().severity.label.lowercase()}", substring = true).performClick()
    }

    private fun touch(description: String) = compose.onNodeWithContentDescription(description).performClick()

    @Test fun aDayOpensAndClosesItsWarnings() {
        home(alert("Surf", Severe, 9, 30), alert("Rain", Moderate, 24, 33))
        val coast = "Coast, severe, 09:00 to fri 06:00"
        compose.onNodeWithContentDescription(coast).assertDoesNotExist()
        touch("Thursday: coast, severe")
        compose.onNodeWithContentDescription(coast).assertExists()
        touch("Friday: coast, severe; rain, moderate")
        compose.onNodeWithContentDescription(coast).assertDoesNotExist()
        listOf("Coast, severe, until 06:00", "Rain, moderate, 00:00 to 09:00").forEach { compose.onNodeWithContentDescription(it).assertExists() }
        touch("Friday: coast, severe; rain, moderate")
        compose.onNodeWithContentDescription("Coast, severe, until 06:00").assertDoesNotExist()
    }

    @Test fun aDayWithoutWarningsCannotBeTouched() {
        home(alert("Surf", Severe, 9, 12))
        compose.onNodeWithContentDescription("Friday: no warnings").assertHasNoClickAction()
    }

    @Test fun hidingLeavesOneLine() {
        var remembered by mutableStateOf(emptySet<String>())
        home({ remembered }, { remembered = remembered + it }, { remembered = remembered - it.toSet() }) { listOf(alert("Surf", Severe, 9, 12)) }
        touch("Warnings: coast, severe")
        compose.onNodeWithContentDescription("Thursday: coast, severe").assertDoesNotExist()
        touch("Warnings: coast, severe")
        compose.onNodeWithContentDescription("Thursday: coast, severe").assertExists()
        assertEquals(emptySet<String>(), remembered)
    }

    @Test fun severalTimelinesCanBeOpen() {
        opened(alert("Surf", Severe, 9, 12, description = "High waves"), alert("Rain", Moderate, 0, 3, description = "Heavy rain"))
        compose.onNodeWithText("High waves").assertExists()
        touch("Rain, moderate, 00:00 to 03:00")
        listOf("High waves", "Heavy rain").forEach { compose.onNodeWithText(it).assertExists() }
        touch("Coast, severe, 09:00 to 12:00")
        compose.onNodeWithText("High waves").assertDoesNotExist()
    }

    @Test fun stepsAreSpokenTimeFirst() {
        opened(alert("Surf", Moderate, 3, 9), alert("Surf", Severe, 9, 30))
        listOf("Thursday 03:00, Moderate", "Thursday 09:00, Rises to severe", "Friday 06:00, Ends").forEach { compose.onNodeWithContentDescription(it).assertExists() }
    }

    @Test fun fullTextHoldsTheRest() {
        opened(alert("Surf", Severe, 9, 12, description = "High waves", instruction = "Stay away"))
        compose.onNodeWithText("Stay away").assertDoesNotExist()
        compose.onNodeWithText("Full text").performClick()
        listOf("Surf", "Stay away").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onAllNodesWithText("High waves").assertCountEquals(1)
    }

    @Test fun repeatedTextPointsToTheFirst() {
        opened(alert("Surf", Moderate, 0, 3, description = "High waves"), alert("Surf", Moderate, 6, 9, description = "High waves"))
        compose.onAllNodesWithText("High waves").assertCountEquals(1)
        compose.onNodeWithText("Same as Thu 00:00").assertExists()
        compose.onAllNodesWithText("Full text").assertCountEquals(1)
    }

    @Test fun textOfAHiddenWarningIsKept() {
        opened(alert("Surf", Moderate, 0, 12, description = "High waves"), alert("Surf", Severe, 0, 12, description = "Very high waves"))
        compose.onNodeWithText("High waves").assertDoesNotExist()
        compose.onNodeWithText("Full text").performClick()
        listOf("Also in effect: moderate", "High waves").forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test fun headlineOnlyWhenItAddsSomething() {
        opened(
            alert("Yellow Rain Warning", Moderate, 0, 3, headline = "Yellow Rain Warning for Porto"),
            alert("Yellow Rain Warning", Moderate, 6, 9, headline = "Heavy rain after 15:00"),
        )
        repeat(2) { compose.onAllNodesWithText("Full text")[it].performClick() }
        compose.onNodeWithText("Yellow Rain Warning for Porto").assertDoesNotExist()
        compose.onNodeWithText("Heavy rain after 15:00").assertExists()
    }

    @Test fun headlineWithMoreThanAPlaceIsKept() {
        opened(alert("Wind Warning", Severe, 0, 3, headline = "Wind Warning for Cork and Kerry, gusts to 130 km/h"))
        compose.onNodeWithText("Full text").performClick()
        compose.onNodeWithText("Wind Warning for Cork and Kerry, gusts to 130 km/h").assertExists()
    }

    @Test fun largeFontKeepsTimes() {
        opened(alert("Surf", Severe, 9, 30), fontScale = 2f)
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithContentDescription("Thursday 09:00, Severe", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        assertTrue(layouts.single().getLineRight(0) <= layouts.single().size.width)
    }
}
