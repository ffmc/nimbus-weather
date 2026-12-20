package app.nimbus

import app.nimbus.data.AlertsApi
import app.nimbus.data.AppJson
import app.nimbus.data.OpenMeteoApi
import app.nimbus.domain.Place
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parses responses captured from the live services on 2026-12-20. */
class RealResponsesTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private val alerts = AlertsApi(OkHttpClient(), AppJson)
    private val meteo = OpenMeteoApi(OkHttpClient(), AppJson)

    @Test fun meteoAlarmPortugalFiltersByAreaAndTime() {
        val viana = Place("geo:1", "Viana do Castelo", region = "Viana do Castelo", countryCode = "PT", latitude = 41.7, longitude = -8.8)
        val now = 1797760800L // 2026-12-20 10:00 UTC
        val found = alerts.parseMeteoAlarm(res("meteoalarm_portugal.json"), viana, now)
        assertTrue("expected active warnings for Viana do Castelo", found.isNotEmpty())
        assertTrue(found.all { (it.expires ?: Long.MAX_VALUE) >= now })
        assertEquals(found.size, found.map { Triple(it.event, it.onset, it.expires) }.toSet().size)
        // A place far from any warned district gets nothing.
        val nowhere = Place("geo:2", "Zzyzx", region = "Zzyzx", countryCode = "PT", latitude = 0.0, longitude = 0.0)
        assertTrue(alerts.parseMeteoAlarm(res("meteoalarm_portugal.json"), nowhere, now).isEmpty())
    }

    @Test fun nwsAlaska() {
        val found = alerts.parseNws(res("nws_alaska.json"))
        assertEquals(9, found.size)
        assertTrue(found.all { it.event.isNotBlank() && it.source.isNotBlank() })
    }

    @Test fun geocodingAndAirQuality() {
        val places = meteo.parseSearch(res("geocoding_lisbon.json"))
        assertEquals("Lisbon", places.first().name)
        assertEquals("PT", places.first().countryCode)
        assertEquals(23, meteo.parseAirQuality(res("air_lisbon.json")).europeanAqi)
    }
}
