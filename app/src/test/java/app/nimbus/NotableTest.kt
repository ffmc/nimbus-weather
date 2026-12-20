package app.nimbus

import app.nimbus.domain.Notable
import org.junit.Assert.assertEquals
import org.junit.Test

class NotableTest {
    @Test fun windLevels() {
        assertEquals(0, Notable.wind(20.0))
        assertEquals(1, Notable.wind(30.0))
        assertEquals(2, Notable.wind(55.0))
        assertEquals(3, Notable.wind(80.0))
    }

    @Test fun temperatureLevels() {
        assertEquals(0, Notable.heat(20.0))
        assertEquals(2, Notable.heat(33.0))
        assertEquals(0, Notable.cold(8.0))
        assertEquals(1, Notable.cold(3.0))
        assertEquals(2, Notable.cold(-4.0))
        assertEquals(3, Notable.cold(-12.0))
    }
}
