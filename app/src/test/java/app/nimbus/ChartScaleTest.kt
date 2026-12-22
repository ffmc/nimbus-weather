package app.nimbus

import app.nimbus.domain.RainScale
import app.nimbus.domain.lineYs
import org.junit.Assert.assertEquals
import app.nimbus.domain.rangeSpan
import org.junit.Test

class ChartScaleTest {
    @Test fun smallRiseStaysVisible() {
        val ys = lineYs(listOf(listOf(15.0, 16.0, 16.0, 17.0)), 0f, 20f, 5.0)[0]
        assertEquals(8f, ys.first() - ys.last(), 0.01f)
    }

    @Test fun highAndLowShareOneScaleAndStayApart() {
        val (hi, lo) = lineYs(listOf(listOf(16.0, 15.0), listOf(10.0, 9.0)), 0f, 21f, 5.0)
        assertEquals(18f, lo[0] - hi[0], 0.01f)
    }

    @Test fun equalTemperaturesAreCentred() =
        assertEquals(listOf(10f, 10f), lineYs(listOf(listOf(12.0, 12.0)), 0f, 20f, 5.0)[0])

    @Test fun lightRainAmountsHaveDifferentHeights() {
        val trace = RainScale.barHeight(0.05, RainScale.HOUR_MAX, 26f, 1f)
        val light = RainScale.barHeight(1.2, RainScale.HOUR_MAX, 26f, 1f)
        assertEquals(2f, trace, 0.01f)
        assertEquals(3.9f, light, 0.01f)
    }

    @Test fun rainScaleIsLinearAndCapped() {
        assertEquals(0.3f, RainScale.fraction(2.4, RainScale.HOUR_MAX), 0.001f)
        assertEquals(1f, RainScale.fraction(12.0, RainScale.HOUR_MAX), 0f)
    }

    @Test fun rangeBarFillsItsSlotOnlyForTheWholeRange() {
        assertEquals(10f to 110f, rangeSpan(0.0, 20.0, 0.0, 20.0, 10f, 110f, 4f))
        assertEquals(35f to 85f, rangeSpan(5.0, 15.0, 0.0, 20.0, 10f, 110f, 4f))
    }

    @Test fun flatRangeStaysVisibleInsideItsSlot() {
        val (top, bottom) = rangeSpan(0.0, 0.0, 0.0, 20.0, 10f, 110f, 4f)
        assertEquals(106f to 110f, top to bottom)
    }
}
