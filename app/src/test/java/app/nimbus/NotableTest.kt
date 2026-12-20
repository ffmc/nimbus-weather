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
}
