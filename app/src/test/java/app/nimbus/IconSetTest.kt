package app.nimbus

import android.app.Application
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nimbus.domain.Condition
import app.nimbus.domain.IconSet
import app.nimbus.ui.icons.WeatherIconPainter
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class IconSetTest {
    private fun centreAlpha(set: IconSet) = Color.alpha(
        WeatherIconPainter(WeatherIconPainter.style(set, WeatherIconPainter.Surface.Widget))
            .bitmap(100, Condition.Clear, true).getPixel(50, 50),
    )

    private fun rainIcon(set: IconSet) =
        WeatherIconPainter(WeatherIconPainter.style(set, WeatherIconPainter.Surface.Widget)).bitmap(100, Condition.Cloudy, true)

    @Test fun vividCloudDiffersFromSoftOnTheWidget() {
        val soft = rainIcon(IconSet.Soft)
        val vivid = rainIcon(IconSet.Vivid)
        assertEquals(false, soft.getPixel(45, 60) == vivid.getPixel(45, 60))
    }

    @Test fun outlineSunIsHollowAndOthersAreSolid() {
        assertEquals(0, centreAlpha(IconSet.Outline))
        listOf(IconSet.Soft, IconSet.Vivid, IconSet.Mono).forEach { assertEquals(255, centreAlpha(it)) }
    }
}
