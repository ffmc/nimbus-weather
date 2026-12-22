package app.nimbus

import app.nimbus.domain.HomeCard
import app.nimbus.domain.Summary
import app.nimbus.ui.components.hasSheet
import app.nimbus.ui.preview.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeadEndTest {
    @Test fun tilesWithoutHoursDoNotOpenAnEmptySheet() {
        val old = SampleData.rainy().copy(hourly = emptyList())
        assertFalse(hasSheet(HomeCard.Wind, old, SampleData.NOW))
        assertTrue(hasSheet(HomeCard.Sun, old, SampleData.NOW))
        assertTrue(hasSheet(HomeCard.Wind, SampleData.rainy(), SampleData.NOW))
    }

    @Test fun rainDataThatRanOutIsNotRepeated() {
        val minutely = SampleData.rainy().minutely
        val longAfter = minutely.last().time + 24 * 3600
        assertEquals(0.0, Summary.minuteSeries(minutely, longAfter).max(), 0.0)
    }
}
