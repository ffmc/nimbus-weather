package app.nimbus

import app.nimbus.data.AppJson
import app.nimbus.data.OpenMeteoApi
import app.nimbus.domain.Condition
import app.nimbus.domain.MoonPhase
import app.nimbus.domain.Summary
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.ui.preview.SampleData
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DomainTest {
    private val time = TimeFormat(0, is24h = true, locale = Locale.UK)
    private val metric = UnitFormatter(UnitSystem.Metric)

    @Test fun wmoCodesMapToConditions() {
        assertEquals(Condition.Clear, Condition.fromWmo(0))
        assertEquals(Condition.PartlyCloudy, Condition.fromWmo(2))
        assertEquals(Condition.Fog, Condition.fromWmo(45))
        assertEquals(Condition.Drizzle, Condition.fromWmo(53))
        assertEquals(Condition.Rain, Condition.fromWmo(80))
        assertEquals(Condition.HeavyRain, Condition.fromWmo(65))
        assertEquals(Condition.FreezingRain, Condition.fromWmo(66))
        assertEquals(Condition.Snow, Condition.fromWmo(73))
        assertEquals(Condition.HeavySnow, Condition.fromWmo(86))
        assertEquals(Condition.Thunderstorm, Condition.fromWmo(99))
    }

    @Test fun moonPhaseMatchesKnownDates() {
        // Full moon 2024-01-25 17:54 UTC, new moon 2024-01-11 11:57 UTC.
        val full = MoonPhase.at(1706205240)
        assertEquals("Full moon", full.name)
        assertTrue(full.illumination > 0.99)
        val new = MoonPhase.at(1704974220)
        assertEquals("New moon", new.name)
        assertTrue(new.illumination < 0.01)
    }

    @Test fun unitsConvert() {
        val imperial = UnitFormatter(UnitSystem.Imperial)
        assertEquals("21°", metric.temp(21.4))
        assertEquals("71°", imperial.temp(21.4))
        assertEquals("12 km/h", metric.wind(12.3))
        assertEquals("8 mph", imperial.wind(12.3))
        assertEquals("NW", UnitFormatter.direction(315))
        assertEquals("N", UnitFormatter.direction(355))
        assertEquals("20+ km", metric.visibility(44700.0))
    }

    @Test fun nextHourSummaryAnnouncesIncomingRain() {
        val bundle = SampleData.rainy()
        assertEquals("Moderate rain starting in 15 min.", Summary.nextHour(bundle, SampleData.NOW))
        assertTrue(Summary.hasNextHourPrecip(bundle, SampleData.NOW))
    }

    @Test fun nextHourSummaryFallsBackToCondition() {
        val bundle = SampleData.clearNight()
        assertEquals("Clear.", Summary.nextHour(bundle, SampleData.NOW))
    }

    @Test fun daySummaryDescribesRainWindow() {
        assertEquals("Light rain from 12:00 to 17:00.", Summary.day(SampleData.rainy(), time))
    }

    @Test fun weekSummaryListsWetDays() {
        val s = Summary.week(SampleData.rainy(), metric, time)
        assertEquals("Rain on Sunday, Friday and Saturday, with highs peaking at 20° on Thursday.", s)
    }

    @Test fun parsesRealOpenMeteoResponse() {
        val body = javaClass.classLoader!!.getResource("forecast_lisbon.json")!!.readText()
        val f = OpenMeteoApi(OkHttpClient(), AppJson).parseForecast(body)
        assertEquals(48, f.hourly.size)
        assertEquals(10, f.daily.size)
        assertEquals(8, f.minutely.size)
        assertTrue(f.current.temperature in -30.0..50.0)
        assertTrue(f.daily.all { it.sunset > it.sunrise })
    }
}
