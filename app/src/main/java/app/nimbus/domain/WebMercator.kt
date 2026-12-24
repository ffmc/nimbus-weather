package app.nimbus.domain

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh

/** Slippy-map projection: positions in "world pixels" at a zoom level, with 256 px tiles. */
object WebMercator {
    const val TILE = 256.0

    private fun size(zoom: Int) = TILE * 2.0.pow(zoom)

    fun x(lon: Double, zoom: Int) = (lon + 180) / 360 * size(zoom)

    fun y(lat: Double, zoom: Int): Double {
        val s = sin(Math.toRadians(lat.coerceIn(-85.0, 85.0)))
        return (0.5 - ln((1 + s) / (1 - s)) / (4 * PI)) * size(zoom)
    }

    fun lon(x: Double, zoom: Int) = x / size(zoom) * 360 - 180

    fun lat(y: Double, zoom: Int): Double = Math.toDegrees(atan(sinh(PI * (1 - 2 * y / size(zoom)))))
}

/** Colour of a rain amount on the forecast map, as ARGB; transparent when it is dry. [mm] is per hour, or per day when [daily]. */
fun rainColor(mm: Double, daily: Boolean): Int {
    val v = if (daily) mm / 6 else mm
    return when {
        v < 0.08 -> 0x00000000
        v < 0.4 -> 0x8C7FC8FF.toInt()
        v < 1.5 -> 0xB33C9BFF.toInt()
        v < 4 -> 0xCC2B5CE6.toInt()
        v < 10 -> 0xD97B3FE4.toInt()
        else -> 0xE6D63AA8.toInt()
    }
}
