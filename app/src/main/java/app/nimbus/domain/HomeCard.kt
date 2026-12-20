package app.nimbus.domain

enum class HomeCard(val label: String, val full: Boolean = false) {
    NextHour("Next hour", true),
    Hourly("Hourly", true),
    Daily("Daily", true),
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
        private val tiles = default.drop(3)

        private fun parseNames(stored: String?): List<HomeCard> =
            stored.orEmpty().split(',').filter { it.isNotBlank() }.flatMap { id ->
                if (id == "Details") tiles else listOfNotNull(entries.firstOrNull { it.name == id })
            }.distinct()

        fun parse(stored: String?): List<HomeCard> {
            val saved = parseNames(stored)
            return saved + (default - saved.toSet())
        }

        fun parseSet(stored: Set<String>?): Set<HomeCard> = parseNames(stored.orEmpty().joinToString(",")).toSet()
    }
}
