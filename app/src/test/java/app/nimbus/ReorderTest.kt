package app.nimbus

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xxhdpi")
class ReorderTest {
    @get:Rule val compose = createComposeRule()

    @Test fun longPressDragMovesCardDown() {
        var saved: List<HomeCard>? = null
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides Formats(UnitFormatter(UnitSystem.Metric), true)) {
                    WeatherPage(SampleData.rainy(), SampleData.NOW, refreshing = false, error = null, onRefresh = {}, onCardOrder = { saved = it })
                }
            }
        }
        compose.onNodeWithTag("card-Hourly").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(12) { moveBy(Offset(0f, 80f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf(HomeCard.NextHour, HomeCard.Daily, HomeCard.Hourly, HomeCard.Details), saved)
    }
}
