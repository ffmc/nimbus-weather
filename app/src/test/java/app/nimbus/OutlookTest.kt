package app.nimbus

import app.nimbus.domain.Outlook
import app.nimbus.domain.Severity
import app.nimbus.domain.Signal
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.domain.WeatherAlert
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.preview.SampleData
import app.nimbus.ui.preview.SampleData.NOW
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

/** NOW is 10:00. Hourly rain and gusts cover the hour before their timestamp. */
class OutlookTest {
    private val h = 3600L

    /** [rain], [gust] and [temp] are keyed by the hour of the day in which they start (rain, gust) or hold (temp). */
    private fun bundle(
        rain: IntRange? = null, chance: Int = 80, gust: Map<IntRange, Double> = emptyMap(), code: Int = 61,
        temp: (Int) -> Double = { 14.0 }, alerts: List<WeatherAlert> = emptyList(),
    ): WeatherBundle {
        val b = SampleData.rainy()
        return b.copy(
            fetchedAt = NOW,
            current = b.current.copy(temperature = temp(10)),
            minutely = b.minutely.map { it.copy(precipitation = if (rain != null && (10 + (it.time - 900 - NOW).floorDiv(h)).toInt() in rain) 0.3 else 0.0) },
            hourly = b.hourly.mapIndexed { i, p ->
                val start = 10 + i - 1
                val wet = rain != null && start in rain
                p.copy(
                    temperature = temp(10 + i),
                    precipitation = if (wet) 1.0 else 0.0,
                    precipProbability = if (wet) chance else 5,
                    weatherCode = if (wet) code else 3,
                    windGust = gust.entries.firstOrNull { start in it.key }?.value ?: 20.0,
                )
            },
            alerts = alerts,
        )
    }

    private fun outlook(b: WeatherBundle, now: Long = NOW, hidden: Set<Signal> = emptySet()) =
        Outlook.of(b, now, UnitFormatter(UnitSystem.Metric), TimeFormat(0, true, Locale.UK), hidden)

    private fun text(b: WeatherBundle, now: Long = NOW) = outlook(b, now).lines.map { "${it.lead} ${it.rest}".trim() }

    private fun warning(onset: Long?, expires: Long?, severity: Severity = Severity.Severe) =
        WeatherAlert("a", "Orange wind warning", severity = severity, onset = onset, expires = expires, source = "IPMA")

    @Test fun rainLater() = assertEquals(listOf("Rain at 12:00", "Between 14° and 16°"), text(bundle(rain = 12..13, temp = { if (it == 15) 16.0 else 14.0 })))

    @Test fun rainNow() = assertEquals("Rain until 14:00", text(bundle(rain = 10..13), NOW + 60).first())

    @Test fun rainBeyondWindow() = assertEquals("Rain past 22:00", text(bundle(rain = 10..30)).first())

    @Test fun rainWithinTwoHoursUsesQuarters() {
        val b = bundle()
        assertEquals("Rain at 10:30", text(b.copy(minutely = b.minutely.map { it.copy(precipitation = if (it.time > NOW + 1800) 0.3 else 0.0) })).first())
    }

    @Test fun lowChanceStaysDry() = assertEquals("Dry until tonight", text(bundle(rain = 14..15, chance = 40)).first())

    @Test fun modelWithoutChanceUsesAmount() {
        val b = bundle(rain = 14..15)
        val o = outlook(b.copy(hourly = b.hourly.map { it.copy(precipProbability = 0) }))
        assertEquals("at 14:00", o.lines.first().rest)
        assertNull(o.rainChance)
    }

    @Test fun snow() = assertEquals("Snow at 13:00", text(bundle(rain = 13..14, code = 73)).first())

    @Test fun rainThenGusts() = assertEquals(listOf("Rain at 12:00", "Gusts to 55 km/h from 14:00"), text(bundle(rain = 12..14, gust = mapOf(14..16 to 55.0))))

    @Test fun strongGustsLead() {
        val o = outlook(bundle(rain = 12..14, gust = mapOf(14..16 to 75.0)))
        assertEquals(listOf(Signal.Gusts, Signal.Rain), o.lines.map { it.signal })
    }

    @Test fun gustsOnly() = assertEquals(listOf("Gusts to 55 km/h from 14:00", "Dry until tonight"), text(bundle(gust = mapOf(14..16 to 55.0))))

    @Test fun gustsBelowThreshold() = assertEquals(Signal.Calm, outlook(bundle(gust = mapOf(14..16 to 49.0))).signal)

    @Test fun heat() {
        val b = bundle(temp = { if (it in 14..17) 34.0 else 29.0 })
        assertEquals(listOf("Up to 34° from 14:00", "Dry until tonight"), text(b))
        assertEquals("Up to 34° until 17:00", text(b, NOW + 5 * h).first())
        assertEquals(Signal.Calm, outlook(bundle(temp = { if (it in 14..17) 31.0 else 28.0 })).signal)
    }

    @Test fun heatRanksAfterGustsAndBeforeDrop() {
        val o = outlook(bundle(gust = mapOf(14..16 to 55.0), temp = { if (it in 14..17) 34.0 else 24.0 }))
        assertEquals(listOf(Signal.Gusts, Signal.Heat), o.lines.map { it.signal })
        assertEquals(Signal.Drop, outlook(bundle(temp = { if (it < 16) 20.0 else 12.0 })).signal)
    }

    @Test fun drop() {
        val temp = { hour: Int -> when { hour < 16 -> 18.0; hour == 16 -> 15.0; hour == 17 -> 12.0; else -> 9.0 } }
        assertEquals(listOf("Dropping to 9° by 18:00", "Dry until tonight"), text(bundle(temp = temp)))
        assertEquals(Signal.Calm, outlook(bundle(temp = { 20.0 - (it - 10) * 1.5 })).signal)
        assertEquals(NOW + 8 * h, outlook(bundle(rain = 12..13, gust = mapOf(14..15 to 55.0), temp = temp)).drop?.first)
    }

    @Test fun calm() = assertEquals(listOf("Dry until tonight", "Steady at 14°"), text(bundle()))

    @Test fun warningAroundItsStartThenMark() {
        val b = bundle(alerts = listOf(warning(NOW + 5 * h, NOW + 29 * h)))
        outlook(b).let { assertEquals(Signal.Calm, it.signal); assertNull(it.warning); assertEquals(NOW + 2 * h, it.changesAt) }
        assertEquals("Severe wind warning from 15:00", text(b, NOW + 2 * h).first())
        assertEquals("Severe wind warning until Mon 15:00", text(b, NOW + 5 * h).first())
        outlook(b, NOW + 6 * h).let { assertEquals(Signal.Calm, it.signal); assertEquals("Mon 15:00", it.warning?.until) }
        assertNull(outlook(b, NOW + 29 * h).warning)
    }

    @Test fun warningWithoutTimesIsOnlyAMark() {
        val o = outlook(bundle(alerts = listOf(warning(null, null))))
        assertEquals(Signal.Calm, o.signal)
        assertNull(o.warning!!.until)
    }

    @Test fun mildWarningsAreLeftOut() {
        listOf(Severity.Minor, Severity.Moderate, Severity.Unknown).forEach {
            val o = outlook(bundle(alerts = listOf(warning(NOW, NOW + h, it))))
            assertEquals(Signal.Calm, o.signal)
            assertNull(o.warning)
        }
    }

    @Test fun hiddenAlertsAreLeftOut() {
        val b = bundle(rain = 12..14, gust = mapOf(14..16 to 55.0), temp = { if (it < 16) 33.0 else 20.0 }, alerts = listOf(warning(NOW, NOW + 9 * h)))
        val order = listOf(Signal.Warning, Signal.Rain, Signal.Gusts, Signal.Heat, Signal.Drop)
        order.forEachIndexed { i, signal -> assertEquals(signal, outlook(b, hidden = order.take(i).toSet()).signal) }
        val none = outlook(b, hidden = order.toSet())
        assertNull(none.warning)
        assertNull(none.drop)
        // Rain is coming, so it must not claim to be dry.
        assertEquals(listOf("Between 20°"), none.lines.map { it.lead })
    }

    @Test fun roughWeatherIsKnownEvenWithItsAlertsHidden() {
        val hidden = Signal.alerts.toSet()
        assertEquals(true, outlook(bundle(rain = 12..13), hidden = hidden).rough)
        assertEquals(true, outlook(bundle(gust = mapOf(14..16 to 55.0)), hidden = hidden).rough)
        assertEquals(false, outlook(bundle(temp = { if (it in 14..17) 34.0 else 29.0 })).rough)
    }

    @Test fun noHoursLeft() = assertEquals("No forecast yet", text(bundle().copy(hourly = emptyList()), NOW + 100 * h).first())
}
