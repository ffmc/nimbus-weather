package app.nimbus

import app.nimbus.data.AlertsApi
import app.nimbus.data.AppJson
import app.nimbus.domain.Place
import app.nimbus.domain.Severity
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertsParsingTest {
    private val api = AlertsApi(OkHttpClient(), AppJson)

    @Test fun parsesNws() {
        val body = """
            {"features":[{"properties":{
              "id":"urn:oid:2.49.0.1.840.0.1","event":"Winter Storm Warning",
              "headline":"Winter Storm Warning until 6 PM","description":"Heavy snow expected.",
              "instruction":"Avoid travel.","severity":"Severe",
              "onset":"2026-12-20T06:00:00-05:00","ends":"2026-12-20T18:00:00-05:00",
              "senderName":"NWS New York NY"}}]}
        """.trimIndent()
        val alerts = api.parseNws(body)
        assertEquals(1, alerts.size)
        assertEquals("Winter Storm Warning", alerts[0].event)
        assertEquals(Severity.Severe, alerts[0].severity)
        assertEquals(1797807600L, alerts[0].expires)
    }

    @Test fun meteoAlarmKeepsMatchingAreasOnly() {
        val body = """
            {"warnings":[
              {"uuid":"a","alert":{"identifier":"pt-1","info":[
                {"language":"pt-PT","event":"Precipitação","area":[{"areaDesc":"Lisboa"}]},
                {"language":"en-GB","event":"rain","headline":"Yellow rain warning","severity":"Moderate",
                 "onset":"2026-12-20T12:00:00+00:00","expires":"2026-12-20T21:00:00+00:00",
                 "parameter":[{"valueName":"awareness_level","value":"2; yellow; Moderate"}],
                 "area":[{"areaDesc":"Lisboa"}]}]}},
              {"uuid":"b","alert":{"identifier":"pt-2","info":[
                {"language":"en-GB","event":"wind","severity":"Severe",
                 "expires":"2026-12-20T21:00:00+00:00",
                 "parameter":[{"valueName":"awareness_level","value":"3; orange; Severe"}],
                 "area":[{"areaDesc":"Bragança"}]}]}},
              {"uuid":"c","alert":{"identifier":"pt-3","info":[
                {"language":"en-GB","event":"fog","expires":"2026-12-19T09:00:00+00:00",
                 "area":[{"areaDesc":"Lisboa"}]}]}}
            ]}
        """.trimIndent()
        val place = Place("geo:1", "Lisbon", region = "Lisbon", countryCode = "PT", latitude = 38.7, longitude = -9.1)
        val alerts = api.parseMeteoAlarm(body, place, now = 1797760800L)
        assertEquals(listOf("pt-1"), alerts.map { it.id })
        assertEquals("Rain", alerts[0].event)
        assertEquals(Severity.Moderate, alerts[0].severity)
    }

    @Test fun coverage() {
        assertTrue(api.supports(Place("x", "Porto", countryCode = "PT", latitude = 0.0, longitude = 0.0)))
        assertTrue(api.supports(Place("x", "Denver", countryCode = "US", latitude = 0.0, longitude = 0.0)))
        assertTrue(!api.supports(Place("x", "Tokyo", countryCode = "JP", latitude = 0.0, longitude = 0.0)))
    }
}
