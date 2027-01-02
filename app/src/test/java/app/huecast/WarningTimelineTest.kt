package app.huecast

import app.huecast.domain.Hazard
import app.huecast.domain.LevelPeriod
import app.huecast.domain.Severity
import app.huecast.domain.Severity.Extreme
import app.huecast.domain.Severity.Moderate
import app.huecast.domain.Severity.Severe
import app.huecast.domain.TimeFormat
import app.huecast.domain.WeatherAlert
import app.huecast.domain.sameAsText
import app.huecast.domain.stepTime
import app.huecast.domain.warningTimelines
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WarningTimelineTest {
    private val time = TimeFormat(0, true, Locale.UK)
    private val now = at("2026-12-29T20:00Z")
    private val thu = at("2026-12-31T00:00Z")

    private fun thu(hour: Int) = thu + hour * 3600L

    private fun alert(severity: Severity, from: Int?, to: Int?, event: String = "Surf", text: String = "$severity") =
        WeatherAlert("$event$severity$from", event, description = text, severity = severity, onset = from?.let(::thu), expires = to?.let(::thu), source = "IPMA")

    private fun one(vararg alerts: WeatherAlert, seen: Long = now) = warningTimelines(alerts.toList(), seen).single()

    private fun steps(vararg alerts: WeatherAlert, seen: Long = now) =
        one(*alerts, seen = seen).steps.map { "${stepTime(it, seen, time)} ${it.change}".trim() }

    @Test fun portoIsFourSteps() {
        val porto = portoWarnings(now)
        val coast = warningTimelines(porto, now).single()
        assertEquals(Hazard.Coast, coast.hazard)
        assertEquals(
            listOf("Thu 03:00 Moderate", "Thu 09:00 Rises to severe", "Fri 06:00 Back to moderate", "Fri 18:00 Ends"),
            coast.steps.map { "${stepTime(it, now, time)} ${it.change}" },
        )
        assertEquals(LevelPeriod(Severe, thu(9), thu(30)), coast.worst)
        assertEquals("Same as Thu 03:00", sameAsText(coast.steps[2].sameAs!!, now, time))
        assertEquals(porto.toSet(), coast.steps.flatMap { it.alerts }.toSet())
    }

    @Test fun aLevelNotSeenBeforeIsADrop() = assertEquals(
        listOf("Thu 00:00 Severe", "Thu 06:00 Drops to moderate", "Thu 09:00 Ends"),
        steps(alert(Severe, 0, 6), alert(Moderate, 6, 9)),
    )

    @Test fun oneInEffectStartsNow() {
        val alerts = arrayOf(alert(Moderate, 0, 6), alert(Severe, 6, 12))
        assertEquals(listOf("Now Moderate", "Thu 06:00 Rises to severe", "Thu 12:00 Ends"), steps(*alerts, seen = thu(3)))
        assertEquals(listOf("Now Severe", "Thu 12:00 Ends"), steps(*alerts, seen = thu(8)))
    }

    @Test fun noEnd() = assertEquals(listOf("Thu 09:00 Severe", "No end time given"), steps(alert(Severe, 9, null)))

    @Test fun aWarningThatReturnsStaysInOneTimeline() = assertEquals(
        listOf("Thu 00:00 Moderate", "Thu 03:00 Ends", "Fri 09:00 Severe", "Fri 12:00 Ends"),
        steps(alert(Moderate, 0, 3), alert(Severe, 33, 36)),
    )

    @Test fun anotherHazardDoesNotCutATimeline() {
        val timelines = warningTimelines(listOf(alert(Moderate, 0, 9, "Rain"), alert(Severe, 9, 30)), now)
        assertEquals(listOf(Hazard.Coast, Hazard.Rain), timelines.map { it.hazard })
        assertEquals(LevelPeriod(Severe, thu(9), thu(30)), timelines[0].worst)
    }

    @Test fun equallySeriousHazardsAreInTimeOrder() =
        assertEquals(listOf(Hazard.Wind, Hazard.Rain), warningTimelines(listOf(alert(Moderate, 6, 9, "Rain"), alert(Moderate, 0, 9, "Wind")), now).map { it.hazard })

    @Test fun theWorstPeriodIsTheCurrentOrNextOne() {
        val alerts = arrayOf(alert(Severe, 0, 3), alert(Severe, 24, 27))
        assertEquals(LevelPeriod(Severe, thu(0), thu(3)), one(*alerts).worst)
        assertEquals(LevelPeriod(Severe, null, thu(3)), one(*alerts, seen = thu(1)).worst)
        assertEquals(LevelPeriod(Severe, thu(24), thu(27)), one(*alerts, seen = thu(5)).worst)
    }

    @Test fun datesFromAWeekAhead() = assertEquals(
        listOf("Mon 00:00 Moderate", "5 Jan 03:00 Ends"),
        steps(alert(Moderate, 4 * 24, 5 * 24 + 3)),
    )

    @Test fun aHiddenWarningIsKeptAtTheFirstStepItCovers() {
        val hidden = alert(Moderate, 3, 9)
        val steps = one(alert(Severe, 0, 6), alert(Extreme, 6, 12), hidden).steps
        assertEquals(listOf(listOf(hidden), emptyList(), emptyList()), steps.map { it.overlapped })
    }

    @Test fun aWarningAroundAnotherKeepsItsOwnSteps() {
        val steps = one(alert(Moderate, 0, 12), alert(Severe, 3, 6)).steps
        assertEquals(listOf("Moderate", "Rises to severe", "Back to moderate", "Ends"), steps.map { it.change })
        assertEquals(steps[0], steps[2].sameAs)
        assertEquals(emptyList<WeatherAlert>(), steps.flatMap { it.overlapped })
    }

    @Test fun differentTextIsNotCalledTheSame() =
        assertNull(one(alert(Moderate, 0, 3, text = "Waves of 4 m"), alert(Moderate, 6, 9, text = "Waves of 5 m")).steps[2].sameAs)

    @Test fun nothingLeft() = assertEquals(emptyList<Any>(), warningTimelines(listOf(alert(Severe, 0, 3)), thu(4)))
}
