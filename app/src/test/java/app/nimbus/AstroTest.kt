package app.nimbus

import app.nimbus.domain.Astro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AstroTest {
    private fun utc(s: String) = Instant.parse(s).epochSecond

    @Test fun lisbonWinterSolstice() {
        val day = Astro.sunDay(utc("2026-12-21T00:00:00Z"), 38.7167, -9.1333)
        assertEquals(utc("2026-12-21T07:51:09Z").toDouble(), day.sunrise!!.toDouble(), 120.0)
        assertEquals(utc("2026-12-21T17:18:29Z").toDouble(), day.sunset!!.toDouble(), 120.0)
        assertTrue(day.dawn!! < day.sunrise!!)
        assertTrue(day.goldenEvening!!.first < day.sunset!!)
        assertEquals(27.8, day.noonAltitude, 1.0)
        val before = Astro.sunDay(utc("2026-12-20T00:00:00Z"), 38.7167, -9.1333)
        assertTrue(day.lengthSeconds!! >= before.lengthSeconds!! - 5)
    }

    @Test fun polarNightHasNoSunrise() {
        val day = Astro.sunDay(utc("2026-12-21T00:00:00Z"), 78.22, 15.65)
        assertEquals(null, day.sunrise)
    }

    @Test fun nextFullAndNewMoon() {
        val from = utc("2026-12-21T12:00:00Z")
        assertEquals(utc("2026-12-24T01:28:00Z").toDouble(), Astro.nextPhase(from, 180.0).toDouble(), 3 * 3600.0)
        assertEquals(utc("2027-01-07T19:24:00Z").toDouble(), Astro.nextPhase(from, 0.0).toDouble(), 4 * 3600.0)
    }

    @Test fun moonRisesAndSetsOnceADay() {
        val t = Astro.moonTimes(utc("2026-12-21T00:00:00Z"), 38.7167, -9.1333)
        assertTrue(t.rise != null || t.set != null)
        assertTrue(Astro.moonDistanceKm(utc("2026-12-21T12:00:00Z")) in 356_000.0..407_000.0)
    }
}
