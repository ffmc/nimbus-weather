package app.nimbus.domain

enum class HomeCard(val label: String, val full: Boolean = false) {
    NextHour("Next hour", true),
    Hourly("Hourly", true),
    Daily("Daily", true),
    Radar("Radar", true),
    Wind("Wind"),
    Humidity("Humidity"),
    Uv("UV index"),
    AirQuality("Air quality"),
    Pollen("Pollen"),
    FeelsLike("Feels like"),
    Precipitation("Precipitation"),
    Pressure("Pressure"),
    Visibility("Visibility"),
    Sun("Sun", true),
    Moon("Moon", true);

    companion object {
        val default: List<HomeCard> = entries.toList()
        private val tiles = default.filter { !it.full || it == Sun || it == Moon }

        private fun parseNames(stored: String?): List<HomeCard> =
            stored.orEmpty().split(',').filter { it.isNotBlank() }.flatMap { id ->
                if (id == "Details") tiles else listOfNotNull(entries.firstOrNull { it.name == id })
            }.distinct()

        fun parse(stored: String?): List<HomeCard> {
            val saved = parseNames(stored)
            val missing = default - saved.toSet()
            // A card added later goes where it belongs by default, not at the very end.
            val withRadar = if (Radar in missing && Daily in saved) saved.toMutableList().apply { add(indexOf(Daily) + 1, Radar) } else saved
            return withRadar + (missing - withRadar.toSet())
        }

        fun parseSet(stored: Set<String>?): Set<HomeCard> = parseNames(stored.orEmpty().joinToString(",")).toSet()
    }
}
