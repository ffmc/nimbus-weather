package app.nimbus.domain

/** How far a day's value is above normal: 0 = unremarkable, 3 = extreme. Inputs are metric (km/h, mm, °C). */
object Notable {
    fun wind(kmh: Double) = level(kmh, 30.0, 50.0, 75.0)
    fun rainAmount(mm: Double) = level(mm, 5.0, 15.0, 30.0)
    fun rainChance(percent: Int) = level(percent.toDouble(), 60.0, 80.0, 95.0)
    fun heat(celsius: Double) = level(celsius, 27.0, 32.0, 37.0)
    fun cold(celsius: Double) = level(-celsius, -3.0, 3.0, 10.0)

    private fun level(v: Double, a: Double, b: Double, c: Double) = when {
        v >= c -> 3
        v >= b -> 2
        v >= a -> 1
        else -> 0
    }
}
