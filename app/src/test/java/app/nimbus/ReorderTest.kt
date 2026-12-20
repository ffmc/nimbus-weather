package app.nimbus

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nimbus.domain.HomeCard
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.ui.components.Formats
import app.nimbus.ui.components.LocalFormats
import app.nimbus.ui.home.WeatherPage
import app.nimbus.ui.preview.SampleData
import app.nimbus.ui.theme.NimbusTheme
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h3000dp-xxhdpi")
class ReorderTest {
    @get:Rule val compose = createComposeRule()

    private fun drag(tag: String, dx: Float, dy: Float, steps: Int): List<HomeCard>? {
        var saved: List<HomeCard>? = null
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides Formats(UnitFormatter(UnitSystem.Metric), true)) {
                    WeatherPage(SampleData.rainy(), SampleData.NOW, refreshing = false, error = null, onRefresh = {}, onCardOrder = { saved = it })
                }
            }
        }
        compose.onNodeWithTag(tag).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(steps) { moveBy(Offset(dx, dy)) }
            up()
        }
        compose.waitForIdle()
        return saved
    }

    @Test fun longPressDragMovesCardDown() {
        val saved = drag("card-Hourly", 0f, 80f, 12)!!
        assertEquals(HomeCard.Hourly, saved[saved.indexOf(HomeCard.Daily) + 1])
    }

    @Test fun longPressDragMovesTileSideways() {
        val saved = drag("card-Wind", 60f, 0f, 8)!!
        assertEquals(listOf(HomeCard.Humidity, HomeCard.Wind), saved.subList(saved.indexOf(HomeCard.Humidity), saved.indexOf(HomeCard.Humidity) + 2))
    }

    @Test fun tapOpensDetailSheet() {
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides Formats(UnitFormatter(UnitSystem.Metric), true)) {
                    WeatherPage(SampleData.rainy(), SampleData.NOW, refreshing = false, error = null, onRefresh = {})
                }
            }
        }
        compose.onNodeWithTag("card-Wind").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Gusts now").assertIsDisplayed()
    }
}
