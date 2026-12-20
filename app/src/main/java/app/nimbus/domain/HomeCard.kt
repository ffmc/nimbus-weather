package app.nimbus.domain

enum class HomeCard(val label: String) {
    NextHour("Next hour"),
    Hourly("Hourly"),
    Daily("Daily"),
    Details("Details");

    companion object {
        val default: List<HomeCard> = entries.toList()

        fun parse(stored: String?): List<HomeCard> {
            val saved = stored.orEmpty().split(',').mapNotNull { id -> entries.firstOrNull { it.name == id } }.distinct()
            return saved + (default - saved.toSet())
        }
    }
}
