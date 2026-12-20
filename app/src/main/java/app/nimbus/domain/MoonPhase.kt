package app.nimbus.domain

import kotlin.math.cos
import kotlin.math.PI

data class MoonPhase(
    /** 0 = new moon, 0.5 = full moon, back to 1 = new moon. */
    val fraction: Double,
    /** Illuminated fraction of the disc, 0..1. */
    val illumination: Double,
    val name: String,
) {
    val waxing: Boolean get() = fraction < 0.5

    companion object {
        private const val SYNODIC_MONTH = 29.530588853
        /** A known new moon: 2000-01-06 18:14 UTC. */
        private const val REFERENCE_NEW_MOON = 947182440L

        fun at(epochSeconds: Long): MoonPhase {
            val days = (epochSeconds - REFERENCE_NEW_MOON) / 86400.0
            var fraction = (days / SYNODIC_MONTH) % 1.0
            if (fraction < 0) fraction += 1.0
            val illumination = (1 - cos(2 * PI * fraction)) / 2
            val name = when {
                fraction < 0.0339 || fraction >= 0.9661 -> "New moon"
                fraction < 0.2161 -> "Waxing crescent"
                fraction < 0.2839 -> "First quarter"
                fraction < 0.4661 -> "Waxing gibbous"
                fraction < 0.5339 -> "Full moon"
                fraction < 0.7161 -> "Waning gibbous"
                fraction < 0.7839 -> "Last quarter"
                else -> "Waning crescent"
            }
            return MoonPhase(fraction, illumination, name)
        }
    }
}
