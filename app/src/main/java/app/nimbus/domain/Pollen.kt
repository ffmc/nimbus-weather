package app.nimbus.domain

val POLLEN_LEVELS = listOf("None", "Low", "Moderate", "High", "Very high")

enum class PollenGroup(val label: String) { Tree("Tree"), Grass("Grass"), Weed("Weed") }

class PollenType(val name: String, val group: PollenGroup, val thresholds: List<Int>, val season: String)

val POLLEN_TYPES = listOf(
    PollenType("Alder", PollenGroup.Tree, listOf(1, 15, 90, 1500), "Jan\u2013Apr"),
    PollenType("Birch", PollenGroup.Tree, listOf(1, 15, 90, 1500), "Mar\u2013May"),
    PollenType("Olive", PollenGroup.Tree, listOf(1, 15, 90, 1500), "Apr\u2013Jun"),
    PollenType("Grass", PollenGroup.Grass, listOf(1, 5, 20, 200), "May\u2013Jul"),
    PollenType("Mugwort", PollenGroup.Weed, listOf(1, 5, 20, 200), "Jul\u2013Sep"),
    PollenType("Ragweed", PollenGroup.Weed, listOf(1, 5, 20, 200), "Aug\u2013Oct"),
)

fun pollenLevel(type: PollenType, value: Double): Int = type.thresholds.count { value >= it }
