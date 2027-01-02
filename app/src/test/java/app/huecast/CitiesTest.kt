package app.huecast

import android.app.Application
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.Place
import app.huecast.domain.TimeFormat
import app.huecast.ui.components.WarningsCard
import app.huecast.ui.locations.ReorderableSaved
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.DarkHuecast
import app.huecast.ui.theme.HuecastTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xxhdpi")
class CitiesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun savedCityMovesDownWithoutDragging() {
        val cities = listOf("Porto", "Braga", "Faro").map { Place(it, it, latitude = 41.15, longitude = -8.61) }
        var order = emptyList<String>()
        compose.setContent {
            HuecastTheme(true) { ReorderableSaved(cities, emptyMap(), onOpen = {}, onRemove = {}, onReorder = { new -> order = new.map { it.name } }) }
        }
        val actions = compose.onNodeWithContentDescription("Reorder Porto").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread { actions.first { it.label == "Move down" }.action() }
        assertEquals(listOf("Braga", "Porto", "Faro"), order)
    }

    @Test fun severityIsWrittenInTheTextColour() {
        val bundle = SampleData.rainy()
        compose.setContent {
            val time = TimeFormat(bundle.utcOffsetSeconds, true)
            HuecastTheme(true) { WarningsCard(bundle.alerts, SampleData.NOW, time, hidden = false, onHidden = {}) }
        }
        listOf("Today: rain, moderate", "Rain, moderate, ").forEach { compose.onNodeWithContentDescription(it, substring = true).performClick() }
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("Moderate", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(DarkHuecast.text, layouts.single().layoutInput.style.color)
    }
}
