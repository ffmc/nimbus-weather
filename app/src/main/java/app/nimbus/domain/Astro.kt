package app.nimbus.domain

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Low-precision sun and moon positions (the SunCalc formulas), good to a few minutes for rise and set times. */
object Astro {
    private const val RAD = PI / 180
    private const val OBLIQUITY = RAD * 23.4397
    private const val SYNODIC_MONTH = 29.530588853

    fun dayStart(now: Long, utcOffsetSeconds: Int): Long = Math.floorDiv(now + utcOffsetSeconds, 86400L) * 86400 - utcOffsetSeconds

    private fun days(epoch: Long) = epoch / 86400.0 - 10957.5

    private fun ra(l: Double, b: Double) = atan2(sin(l) * cos(OBLIQUITY) - tan(b) * sin(OBLIQUITY), cos(l))
    private fun dec(l: Double, b: Double) = asin(sin(b) * cos(OBLIQUITY) + cos(b) * sin(OBLIQUITY) * sin(l))
    private fun altitude(h: Double, phi: Double, dec: Double) = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(h))
    private fun sidereal(d: Double, lw: Double) = RAD * (280.16 + 360.9856235 * d) - lw

    private fun sunLongitude(d: Double): Double {
        val m = RAD * (357.5291 + 0.98560028 * d)
        val c = RAD * (1.9148 * sin(m) + 0.02 * sin(2 * m) + 0.0003 * sin(3 * m))
        return m + c + RAD * 102.9372 + PI
    }

    private class Moon(val l: Double, val b: Double, val distance: Double)

    private fun moon(d: Double): Moon {
        val l0 = RAD * (218.316 + 13.176396 * d)
        val m = RAD * (134.963 + 13.064993 * d)
        val f = RAD * (93.272 + 13.229350 * d)
        return Moon(l0 + RAD * 6.289 * sin(m), RAD * 5.128 * sin(f), 385001 - 20905 * cos(m))
    }

    /** Sun altitude in degrees above the horizon. */
    fun sunAltitude(epoch: Long, lat: Double, lon: Double): Double {
        val d = days(epoch)
        val l = sunLongitude(d)
        val h = sidereal(d, RAD * -lon) - ra(l, 0.0)
        return altitude(h, RAD * lat, dec(l, 0.0)) / RAD
    }

    /** Moon altitude in degrees, refraction included. */
    fun moonAltitude(epoch: Long, lat: Double, lon: Double): Double {
        val d = days(epoch)
        val m = moon(d)
        val h = sidereal(d, RAD * -lon) - ra(m.l, m.b)
        val alt = altitude(h, RAD * lat, dec(m.l, m.b))
        val refr = 0.0002967 / tan(maxOf(alt, 0.0) + 0.00312536 / (maxOf(alt, 0.0) + 0.08901179))
        return (alt + refr) / RAD
    }

    fun moonDistanceKm(epoch: Long): Double = moon(days(epoch)).distance

    /** Angle from the sun to the moon along the ecliptic, 0 at new moon and 180 at full moon. */
    private fun elongation(epoch: Long): Double {
        val d = days(epoch)
        return (((moon(d).l - sunLongitude(d)) / RAD) % 360 + 360) % 360
    }

    /** Moon age in days since the new moon. */
    fun moonAge(epoch: Long): Double = elongation(epoch) / 360 * SYNODIC_MONTH

    /** The next moment the elongation reaches [target] degrees (0 new moon, 180 full moon) after [from]. */
    fun nextPhase(from: Long, target: Double): Long {
        fun f(t: Long) = ((elongation(t) - target + 540) % 360) - 180
        var a = from
        var fa = f(a)
        val step = 6 * 3600L
        repeat(130) {
            val b = a + step
            val fb = f(b)
            if (fa < 0 && fb >= 0 && fb - fa < 90) {
                var lo = a
                var hi = b
                repeat(20) {
                    val mid = (lo + hi) / 2
                    if (f(mid) < 0) lo = mid else hi = mid
                }
                return hi
            }
            a = b
            fa = fb
        }
        return from
    }

    class Crossing(val rise: Long?, val set: Long?)

    private fun crossings(start: Long, hours: Int, altitude: (Long) -> Double, threshold: Double): Crossing {
        var rise: Long? = null
        var set: Long? = null
        val step = 600L
        var t = start
        var prev = altitude(t) - threshold
        while (t < start + hours * 3600L) {
            val next = altitude(t + step) - threshold
            if (prev < 0 && next >= 0 && rise == null) rise = t + (step * (-prev / (next - prev))).toLong()
            if (prev >= 0 && next < 0 && set == null) set = t + (step * (prev / (prev - next))).toLong()
            t += step
            prev = next
        }
        return Crossing(rise, set)
    }

    fun moonTimes(dayStart: Long, lat: Double, lon: Double): Crossing =
        crossings(dayStart, 24, { moonAltitude(it, lat, lon) }, 0.133)

    private fun sunCrossing(dayStart: Long, lat: Double, lon: Double, degrees: Double) =
        crossings(dayStart, 24, { sunAltitude(it, lat, lon) }, degrees)

    class SunDay(
        val sunrise: Long?, val sunset: Long?,
        val dawn: Long?, val dusk: Long?,
        val goldenMorning: Pair<Long, Long>?, val goldenEvening: Pair<Long, Long>?,
        val noon: Long, val noonAltitude: Double,
    ) {
        val lengthSeconds: Long? get() = if (sunrise != null && sunset != null) sunset - sunrise else null
    }

    fun sunDay(dayStart: Long, lat: Double, lon: Double): SunDay {
        val horizon = sunCrossing(dayStart, lat, lon, -0.833)
        val civil = sunCrossing(dayStart, lat, lon, -6.0)
        val goldLow = sunCrossing(dayStart, lat, lon, -4.0)
        val goldHigh = sunCrossing(dayStart, lat, lon, 6.0)
        var noon = dayStart
        var best = -90.0
        var t = dayStart
        while (t < dayStart + 86400) {
            val a = sunAltitude(t, lat, lon)
            if (a > best) { best = a; noon = t }
            t += 300
        }
        fun span(a: Long?, b: Long?) = if (a != null && b != null) a to b else null
        return SunDay(
            horizon.rise, horizon.set, civil.rise, civil.set,
            span(goldLow.rise, goldHigh.rise), span(goldHigh.set, goldLow.set),
            noon, best,
        )
    }
}
