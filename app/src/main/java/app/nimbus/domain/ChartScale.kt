package app.nimbus.domain

/** Y positions for temperature lines on one shared scale, centred between [top] and [bottom]. */
fun lineYs(lines: List<List<Double>>, top: Float, bottom: Float, minRange: Double): List<List<Float>> {
    val all = lines.flatten()
    val lo = all.min()
    val hi = all.max()
    val perDegree = (bottom - top).coerceAtLeast(0f) / maxOf(hi - lo, minRange)
    val mid = (lo + hi) / 2
    return lines.map { line -> line.map { ((top + bottom) / 2 - (it - mid) * perDegree).toFloat() } }
}

/** Fixed linear rain scale, so equal bar heights always mean equal amounts. */
object RainScale {
    const val HOUR_MAX = 8.0
    fun fraction(mm: Double, max: Double): Float = (mm / max).coerceIn(0.0, 1.0).toFloat()
    /** Bar height in the unit of [area]; the minimum only keeps a trace visible, so light amounts still differ. */
    fun barHeight(mm: Double, max: Double, area: Float, unit: Float): Float = maxOf(2 * unit, fraction(mm, max) * area)
}

/** Top and bottom of a vertical [min]-[max] bar in the slot [top]-[bottom], which stands for [lo]-[hi]. */
fun rangeSpan(min: Double, max: Double, lo: Double, hi: Double, top: Float, bottom: Float, minSize: Float): Pair<Float, Float> {
    val perDegree = (bottom - top) / (hi - lo).coerceAtLeast(1.0)
    val end = (bottom - (min - lo) * perDegree).toFloat()
    val start = minOf((bottom - (max - lo) * perDegree).toFloat(), end - minSize)
    return start to end
}
