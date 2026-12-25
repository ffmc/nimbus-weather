package app.nimbus

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nimbus.data.Settings
import app.nimbus.domain.GlanceChart
import app.nimbus.domain.Signal
import app.nimbus.domain.Summary
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.ui.components.Formats
import app.nimbus.ui.components.LocalFormats
import app.nimbus.ui.home.WeatherPage
import app.nimbus.ui.preview.SampleData
import app.nimbus.ui.settings.SettingsScreen
import app.nimbus.ui.theme.NimbusTheme
import app.nimbus.widget.OutlookConfig
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h2900dp-xxhdpi")
class HideAndSettingsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun glanceAlertsCanBeSwitchedOff() {
        var saved = emptySet<Signal>()
        var savedChart = GlanceChart.Auto
        compose.setContent {
            var hidden by remember { mutableStateOf(emptySet<Signal>()) }
            var chart by remember { mutableStateOf(GlanceChart.Auto) }
            NimbusTheme(true) { OutlookConfig(hidden, chart, UnitSystem.Metric, { hidden = it }, { chart = it }) { saved = hidden; savedChart = chart } }
        }
        compose.onAllNodes(isToggleable())[Signal.alerts.indexOf(Signal.Rain)].performClick()
        compose.onNodeWithText("Temperature").performClick()
        compose.onNodeWithText("Done").performClick()
        assertEquals(GlanceChart.Temperature, savedChart)
        assertEquals(setOf(Signal.Rain), saved)
    }

    @Test fun shortNextHourLabel() =
        assertEquals("Rain in 15 min", Summary.nextHourShort(SampleData.rainy(), SampleData.NOW))

    @Test fun closedWarningAndNextHourCardCanBeBroughtBack() {
        compose.setContent {
            var dismissed by remember { mutableStateOf(emptySet<String>()) }
            NimbusTheme(true) {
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
        compose.onAllNodesWithContentDescription("Dismiss").onFirst().performClick()
        compose.onNodeWithText("Yellow rain warning", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Warning").performClick()
        compose.onNodeWithText("Yellow rain warning", substring = true).assertExists()

        compose.onAllNodesWithContentDescription("Dismiss")[1].performClick()
        compose.onNodeWithText("Next hour", ignoreCase = true).assertDoesNotExist()
        compose.onNodeWithText("Rain in 15 min").performClick()
        compose.onNodeWithText("Next hour", ignoreCase = true).assertExists()
    }

    @Test fun settingsPagesOpenAndGoBack() {
        compose.setContent { NimbusTheme(true) { SettingsScreen(Settings(), {}, {}, {}, {}, {}, { _, _ -> }, {}, {}) } }
        compose.onNodeWithText("Temperature colours", ignoreCase = true).assertDoesNotExist()
        compose.onNodeWithText("Appearance").performClick()
        compose.onNodeWithText("Temperature colours", ignoreCase = true).assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Notifications").assertExists()
    }
}
