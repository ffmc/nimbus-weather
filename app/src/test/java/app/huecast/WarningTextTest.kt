package app.huecast

import app.huecast.domain.Hazard
import app.huecast.domain.HazardDay
import app.huecast.domain.LevelPeriod
import app.huecast.domain.Severity
import app.huecast.domain.Severity.Moderate
import app.huecast.domain.Severity.Severe
import app.huecast.domain.TimeFormat
import app.huecast.domain.dayText
import app.huecast.domain.daySpoken
import app.huecast.domain.hazardPeriods
import app.huecast.domain.label
import app.huecast.domain.remaining
import app.huecast.domain.timelineDay
import app.huecast.domain.warningSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class WarningTextTest {
    private val time = TimeFormat(0, true, Locale.UK)
    private val now = at("2026-12-29T20:00Z")
    private val today = at("2026-12-29T00:00Z")
    private val thu = at("2026-12-31T00:00Z")

    private fun thu(hour: Int) = thu + hour * 3600L

    private fun summary(seen: Long, vararg periods: LevelPeriod) = warningSummary(periods.toList(), seen, time)

    private val porto = hazardPeriods(portoWarnings(now), now).values.single().toTypedArray()

    @Test fun levels() = assertEquals(listOf("Minor", "Moderate", "Severe", "Extreme", "Advisory"), Severity.entries.map { it.label })

    @Test fun dayNames() = assertEquals(
        listOf("Today", "Wed", "Thu", "Mon", "5 Jan"),
        listOf(0, 1, 2, 6, 7).map { timelineDay(today + it * 86400L, now, time) },
    )

    @Test fun dayIsSpokenInFull() {
        fun hazard(h: Hazard, s: Severity) = HazardDay(h, listOf(LevelPeriod(s, thu, thu(3))))
        val hazards = listOf(hazard(Hazard.Coast, Severe), hazard(Hazard.Rain, Moderate))
        assertEquals("Thursday: coast, severe; rain, moderate", daySpoken(thu, hazards, now, time))
        assertEquals("Today: no warnings", daySpoken(today, emptyList(), now, time))
    }

    @Test fun dayTexts() {
        fun text(day: Long, severity: Severity, vararg periods: LevelPeriod) = dayText(severity, periods.toList(), day, now, time)
        assertEquals("Severe, 09:00 to Fri 06:00", text(thu, Severe, *porto))
        assertEquals("Severe, until 06:00", text(thu(24), Severe, *porto))
        assertEquals("Moderate, 09:00 to 12:00 and 15:00 to 18:00", text(thu, Moderate, LevelPeriod(Moderate, thu(9), thu(12)), LevelPeriod(Moderate, thu(15), thu(18))))
        assertEquals("Moderate, all day", text(thu, Moderate, LevelPeriod(Moderate, thu(-3), thu(24))))
        assertEquals("Moderate, from 09:00", text(thu, Moderate, LevelPeriod(Moderate, thu(9), thu(24))))
        assertEquals("Severe, from 09:00, no end time given", text(thu, Severe, LevelPeriod(Severe, thu(9), null)))
        assertEquals("Severe, no end time given", text(today, Severe, LevelPeriod(Severe, null, null)))
    }

    @Test fun summaryBeforeAndDuring() {
        assertEquals("Thu 03:00 – Fri 18:00, severe from Thu 09:00", summary(now, *porto))
        assertEquals("Until Fri 18:00, severe from Thu 09:00", summary(thu(4), *porto))
        assertEquals("Until Fri 18:00, severe until Fri 06:00", summary(thu(12), *porto))
    }

    @Test fun summaryOfOneLevel() = assertEquals("Thu 03:00 – 09:00, moderate", summary(now, LevelPeriod(Moderate, thu(3), thu(9))))

    @Test fun summaryWhenItEases() = assertEquals(
        "Thu 03:00 – 12:00, severe until Thu 09:00",
        summary(now, LevelPeriod(Severe, thu(3), thu(9)), LevelPeriod(Moderate, thu(9), thu(12))),
    )

    @Test fun summaryStopsAtAGap() = assertEquals(
        "Thu 03:00 – 09:00, moderate",
        summary(now, LevelPeriod(Moderate, thu(3), thu(9)), LevelPeriod(Moderate, thu(12), thu(15))),
    )

    @Test fun summaryNamesAMoreSeriousLaterPeriod() = assertEquals(
        "Thu 03:00 – 09:00, moderate; severe from Fri 09:00",
        summary(now, LevelPeriod(Moderate, thu(3), thu(9)), LevelPeriod(Severe, thu(33), thu(36))),
    )

    @Test fun summaryWithNoEnd() {
        assertEquals("From Thu 09:00, severe", summary(now, LevelPeriod(Severe, thu(9), null)))
        assertEquals("In effect, severe", summary(thu(10), LevelPeriod(Severe, thu(9), null)))
    }

    @Test fun remainingDropsWhatIsOver() = assertEquals(
        listOf(LevelPeriod(Severe, null, thu(30)), LevelPeriod(Moderate, thu(30), thu(42))),
        remaining(porto.toList(), thu(10)),
    )
}
