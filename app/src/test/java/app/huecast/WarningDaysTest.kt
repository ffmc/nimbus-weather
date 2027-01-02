package app.huecast

import app.huecast.data.AlertsApi
import app.huecast.data.AppJson
import app.huecast.domain.Hazard
import app.huecast.domain.LevelPeriod
import app.huecast.domain.Place
import app.huecast.domain.Severity
import app.huecast.domain.Severity.Moderate
import app.huecast.domain.Severity.Severe
import app.huecast.domain.TimeFormat
import app.huecast.domain.WeatherAlert
import app.huecast.domain.hazardPeriods
import app.huecast.domain.hiddenWarnings
import app.huecast.domain.isHiddenWarning
import app.huecast.domain.timelineDays
import app.huecast.domain.warningBars
import app.huecast.domain.warningDays
import app.huecast.domain.warningsAreHidden
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

fun at(iso: String): Long = OffsetDateTime.parse(iso).toEpochSecond()

/** Porto's rough-sea warnings as published on 2026-12-29. */
fun portoWarnings(now: Long): List<WeatherAlert> = AlertsApi(OkHttpClient(), AppJson).parseMeteoAlarm(
    AlertsApi::class.java.classLoader!!.getResource("meteoalarm_porto.json")!!.readText(),
    Place("porto", "Porto", region = "Porto", countryCode = "PT", latitude = 41.15, longitude = -8.61), now,
)

class WarningDaysTest {
    private val time = TimeFormat(0, true)
    private val now = at("2026-12-29T20:00Z")
    private val thu = at("2026-12-31T00:00Z")
    private val today = at("2026-12-29T00:00Z")

    private fun thu(hour: Int) = thu + hour * 3600L

    private fun alert(severity: Severity, onset: Long?, expires: Long?, event: String = "Rain", hazard: Hazard? = null) =
        WeatherAlert(id = "$event$severity$onset", event = event, severity = severity, onset = onset, expires = expires, source = "test", hazard = hazard)

    private fun periods(vararg alerts: WeatherAlert) = hazardPeriods(alerts.toList(), now).values.single()

    private fun days(vararg alerts: WeatherAlert) = warningDays(alerts.toList(), now, time).map { it.start to it.hazards.single().periods }

    @Test fun portoIsTwoDays() {
        val days = warningDays(portoWarnings(now), now, time)
        assertEquals(listOf(thu, thu(24)), days.map { it.start })
        assertEquals(listOf(Hazard.Coast, Hazard.Coast), days.map { it.hazards.single().hazard })
        assertEquals(listOf(LevelPeriod(Moderate, thu(3), thu(9)), LevelPeriod(Severe, thu(9), thu(24))), days[0].hazards.single().periods)
        assertEquals(listOf(LevelPeriod(Severe, thu(24), thu(30)), LevelPeriod(Moderate, thu(30), thu(42))), days[1].hazards.single().periods)
    }

    private fun bars(vararg alerts: WeatherAlert, seen: Long = now) = warningBars(hazardPeriods(alerts.toList(), seen).values.single(), seen, time)

    @Test fun aBarChangesLevelAndStopsAtAGap() = assertEquals(
        listOf(listOf(LevelPeriod(Moderate, thu, thu(6)), LevelPeriod(Severe, thu(6), thu(30))), listOf(LevelPeriod(Moderate, thu(33), thu(36)))),
        bars(alert(Moderate, thu, thu(6)), alert(Severe, thu(6), thu(30)), alert(Moderate, thu(33), thu(36))),
    )

    @Test fun barsStartTodayAndAlwaysEnd() {
        assertEquals(listOf(listOf(LevelPeriod(Severe, today, thu))), bars(alert(Severe, today - 86400, thu)))
        assertEquals(listOf(listOf(LevelPeriod(Severe, thu(9), thu(24)))), bars(alert(Severe, thu(9), null)))
        assertEquals(listOf(listOf(LevelPeriod(Severe, today, today + 86400))), bars(alert(Severe, null, null)))
    }

    @Test fun theTimelineIsAWeekUnlessAWarningStartsLater() {
        fun count(vararg alerts: WeatherAlert) = timelineDays(alerts.toList(), now, time).size
        assertEquals(7, count(alert(Moderate, thu, thu(3))))
        assertEquals(7, count(alert(Moderate, thu, today + 9 * 86400)))
        assertEquals(10, count(alert(Moderate, thu, thu(3)), alert(Severe, today + 9 * 86400, today + 9 * 86400 + 3600)))
    }

    @Test fun hiddenUntilSomethingNewOrMoreSerious() {
        val rain = alert(Moderate, thu(9), thu(30))
        val hidden = hiddenWarnings("porto", listOf(rain), now).toSet()
        fun hidden(vararg alerts: WeatherAlert, seen: Long = now, place: String = "porto") = warningsAreHidden(place, alerts.toList(), seen, hidden)
        assertTrue(hidden(rain))
        assertTrue(hidden(rain, seen = thu(12)))
        assertTrue(hidden(alert(Moderate, thu(6), thu(33))))
        assertTrue(hidden(alert(Severity.Minor, thu(9), thu(30))))
        assertFalse(hidden(rain, place = "braga"))
        assertFalse(hidden(rain, alert(Moderate, thu(9), thu(12), "Wind")))
        assertFalse(hidden(rain, alert(Severe, thu(12), thu(15))))
        assertFalse(hidden(rain, alert(Moderate, thu(48), thu(50))))
        assertTrue(hidden.all { isHiddenWarning("porto", it) })
        assertFalse(hidden.any { isHiddenWarning("braga", it) })
    }

    @Test fun hiddenWithoutAnEndOrAStart() {
        val open = alert(Severe, null, null)
        assertTrue(warningsAreHidden("porto", listOf(open), now, hiddenWarnings("porto", listOf(open), now).toSet()))
    }

    @Test fun mostSeriousLevelWinsOverlaps() {
        val alerts = listOf(alert(Moderate, thu, thu(12)), alert(Severe, thu(6), thu(9)))
        val hazard = warningDays(alerts, now, time).single().hazards.single()
        assertEquals(listOf(LevelPeriod(Moderate, thu, thu(6)), LevelPeriod(Severe, thu(6), thu(9)), LevelPeriod(Moderate, thu(9), thu(12))), hazard.periods)
        assertEquals(Severe, hazard.severity)
    }

    @Test fun sameLevelJoins() {
        assertEquals(listOf(LevelPeriod(Moderate, thu, thu(12))), periods(alert(Moderate, thu, thu(6)), alert(Moderate, thu(6), thu(12))))
        assertEquals(listOf(LevelPeriod(Moderate, thu, thu(12))), periods(alert(Moderate, thu, thu(8)), alert(Moderate, thu(6), thu(12))))
    }

    @Test fun gapsStay() = assertEquals(
        listOf(LevelPeriod(Moderate, thu, thu(3)), LevelPeriod(Moderate, thu(6), thu(9))),
        periods(alert(Moderate, thu, thu(3)), alert(Moderate, thu(6), thu(9))),
    )

    @Test fun endingAtMidnightAddsNoDay() =
        assertEquals(listOf(thu to listOf(LevelPeriod(Severe, thu(9), thu(24)))), days(alert(Severe, thu(9), thu(24))))

    @Test fun noStartIsToday() = assertEquals(
        listOf(today to listOf(LevelPeriod(Severe, null, today + 86400)), today + 86400 to listOf(LevelPeriod(Severe, today + 86400, today + 108000))),
        days(alert(Severe, null, today + 108000)),
    )

    @Test fun noEndIsListedOnce() {
        assertEquals(listOf(thu to listOf(LevelPeriod(Severe, thu(9), null))), days(alert(Severe, thu(9), null)))
        assertEquals(listOf(today to listOf(LevelPeriod(Severe, today - 3600, null))), days(alert(Severe, today - 3600, null)))
        assertEquals(listOf(today to listOf(LevelPeriod(Severe, null, null))), days(alert(Severe, null, null)))
    }

    @Test fun endBeforeStartCountsAsNoEnd() =
        assertEquals(listOf(thu to listOf(LevelPeriod(Severe, thu(9), null))), days(alert(Severe, thu(9), thu(-15))))

    @Test fun aWarningWithNoEndOverridesALesserOne() = assertEquals(
        listOf(LevelPeriod(Moderate, thu, thu(6)), LevelPeriod(Severe, thu(6), null)),
        periods(alert(Moderate, thu, thu(12)), alert(Severe, thu(6), null)),
    )

    @Test fun aMoreSeriousPeriodInterruptsOneWithNoEnd() = assertEquals(
        listOf(LevelPeriod(Moderate, thu, thu(33)), LevelPeriod(Severe, thu(33), thu(36)), LevelPeriod(Moderate, thu(36), null)),
        periods(alert(Moderate, thu, null), alert(Severe, thu(33), thu(36))),
    )

    @Test fun pastDaysAreLeftOut() =
        assertEquals(listOf(today, today + 86400), warningDays(listOf(alert(Severe, today - 86400, today + 108000)), now, time).map { it.start })

    @Test fun expiredLeaves() = assertEquals(emptyList<Any>(), warningDays(listOf(alert(Severe, now - 7200, now - 3600)), now, time))

    @Test fun hazardsMostSeriousThenEarliest() = assertEquals(
        listOf(Hazard.Coast, Hazard.Rain, Hazard.Wind),
        warningDays(
            listOf(alert(Moderate, thu(1), thu(9), "Wind"), alert(Moderate, thu, thu(9), "Rain"), alert(Severe, thu(3), thu(9), "Surf")), now, time,
        ).single().hazards.map { it.hazard },
    )

    @Test fun unratedIsLastAndTiesKeepTheirOrder() = assertEquals(
        listOf(Hazard.Rain, Hazard.Wind, Hazard.Snow, Hazard.Heat),
        warningDays(
            listOf(
                alert(Severity.Unknown, thu, thu(9), "Heat"), alert(Severity.Minor, thu, thu(9), "Snow"),
                alert(Moderate, thu, thu(9), "Rain"), alert(Moderate, thu, thu(9), "Wind"),
            ),
            now, time,
        ).single().hazards.map { it.hazard },
    )

    @Test fun daysFollowTheCity() = assertEquals(
        listOf(at("2026-12-30T09:00Z"), at("2026-12-31T09:00Z")),
        warningDays(listOf(alert(Moderate, at("2026-12-30T21:11-09:00"), at("2026-12-31T01:00-09:00"))), now, TimeFormat(-9 * 3600, true)).map { it.start },
    )

    @Test fun officialTypeWins() =
        assertEquals(setOf(Hazard.Rain), hazardPeriods(listOf(alert(Moderate, thu, thu(3), "Storm", Hazard.Rain)), now).keys)
}
