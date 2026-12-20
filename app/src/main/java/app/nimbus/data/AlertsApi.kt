package app.nimbus.data

import app.nimbus.domain.Place
import app.nimbus.domain.Severity
import app.nimbus.domain.WeatherAlert
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.text.Normalizer
import java.time.OffsetDateTime
import java.util.Locale

/**
 * Official severe-weather alerts. Coverage: the US (National Weather Service) and
 * Europe (MeteoAlarm, EUMETNET). Elsewhere [supports] is false.
 */
class AlertsApi(private val http: OkHttpClient, private val json: Json) {

    fun supports(place: Place): Boolean {
        val cc = place.countryCode?.uppercase() ?: return false
        return cc == "US" || cc in meteoAlarmCountries
    }

    suspend fun alerts(place: Place, now: Long): List<WeatherAlert> {
        val cc = place.countryCode?.uppercase() ?: return emptyList()
        return when {
            cc == "US" -> {
                val url = "https://api.weather.gov/alerts/active".toHttpUrl().newBuilder()
                    .addQueryParameter("point", "%.4f,%.4f".format(Locale.US, place.latitude, place.longitude))
                    .build()
                parseNws(http.getString(url, mapOf("Accept" to "application/geo+json")))
            }
            cc in meteoAlarmCountries -> {
                val url = "https://feeds.meteoalarm.org/api/v1/warnings/feeds-${meteoAlarmCountries.getValue(cc)}".toHttpUrl()
                parseMeteoAlarm(http.getString(url), place, now)
            }
            else -> emptyList()
        }
    }

    fun parseNws(body: String): List<WeatherAlert> {
        val features = json.parseToJsonElement(body).jsonObject["features"]?.jsonArray ?: return emptyList()
        return features.mapNotNull { f ->
            val p = f.obj("properties") ?: return@mapNotNull null
            WeatherAlert(
                id = p.str("id") ?: return@mapNotNull null,
                event = p.str("event") ?: "Weather alert",
                headline = p.str("headline"),
                description = p.str("description"),
                instruction = p.str("instruction"),
                severity = severityOf(p.str("severity")),
                onset = p.str("onset")?.let(::parseTime) ?: p.str("effective")?.let(::parseTime),
                expires = p.str("ends")?.let(::parseTime) ?: p.str("expires")?.let(::parseTime),
                source = p.str("senderName") ?: "National Weather Service",
            )
        }.sortedByDescending { it.severity.ordinalRank() }
    }

    /**
     * MeteoAlarm publishes a whole country's warnings in one feed; areas are named regions,
     * so we keep the warnings whose area names match the place's region, subregion or name.
     */
    fun parseMeteoAlarm(body: String, place: Place, now: Long): List<WeatherAlert> {
        val warnings = json.parseToJsonElement(body).jsonObject["warnings"]?.jsonArray ?: return emptyList()
        val keys = listOfNotNull(place.name, place.region, place.subregion).map(::normalize).filter { it.length >= 3 }
        val seen = HashSet<String>()
        return warnings.mapNotNull { w ->
            val alert = w.obj("alert") ?: return@mapNotNull null
            val infos = alert["info"] as? JsonArray ?: return@mapNotNull null
            val info = infos.firstOrNull { it.obj()?.str("language")?.startsWith("en") == true }?.obj()
                ?: infos.firstOrNull()?.obj() ?: return@mapNotNull null
            val areas = (info["area"] as? JsonArray).orEmpty().mapNotNull { it.obj()?.str("areaDesc") }
            if (areas.none { area -> matches(normalize(area), keys) }) return@mapNotNull null
            val expires = info.str("expires")?.let(::parseTime)
            if (expires != null && expires < now) return@mapNotNull null
            val level = (info["parameter"] as? JsonArray).orEmpty()
                .firstOrNull { it.obj()?.str("valueName") == "awareness_level" }?.obj()?.str("value")
            val event = info.str("event") ?: "Weather warning"
            val onset = info.str("onset")?.let(::parseTime)
            // The same warning is often repeated per area; collapse duplicates.
            if (!seen.add("$event|$onset|$expires")) return@mapNotNull null
            WeatherAlert(
                id = alert.str("identifier") ?: w.obj()?.str("uuid") ?: "$event-$onset",
                event = event.replaceFirstChar { it.uppercase() },
                headline = info.str("headline"),
                description = info.str("description"),
                instruction = info.str("instruction"),
                severity = levelSeverity(level) ?: severityOf(info.str("severity")),
                onset = onset,
                expires = expires,
                source = info.str("senderName") ?: "MeteoAlarm",
            )
        }.sortedByDescending { it.severity.ordinalRank() }
    }

    private fun matches(area: String, keys: List<String>): Boolean = keys.any { key ->
        area == key || area.contains(key) || key.contains(area) ||
            // Tolerate exonyms like "Lisbon" vs "Lisboa".
            (area.length >= 5 && key.length >= 5 && area.take(5) == key.take(5))
    }

    private fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).trim()

    private fun levelSeverity(level: String?): Severity? {
        val l = level?.lowercase() ?: return null
        return when {
            "red" in l -> Severity.Extreme
            "orange" in l -> Severity.Severe
            "yellow" in l -> Severity.Moderate
            "green" in l -> Severity.Minor
            else -> null
        }
    }

    private fun severityOf(s: String?): Severity = when (s?.lowercase()) {
        "minor" -> Severity.Minor
        "moderate" -> Severity.Moderate
        "severe" -> Severity.Severe
        "extreme" -> Severity.Extreme
        else -> Severity.Unknown
    }

    private fun Severity.ordinalRank() = if (this == Severity.Unknown) -1 else ordinal

    private fun parseTime(s: String): Long? = runCatching { OffsetDateTime.parse(s).toEpochSecond() }.getOrNull()

    private fun JsonElement.obj(key: String? = null): JsonObject? {
        val o = this as? JsonObject ?: return null
        return if (key == null) o else o[key] as? JsonObject
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    companion object {
        val meteoAlarmCountries = mapOf(
            "AT" to "austria", "BE" to "belgium", "BA" to "bosnia-herzegovina", "BG" to "bulgaria",
            "HR" to "croatia", "CY" to "cyprus", "CZ" to "czechia", "DK" to "denmark", "EE" to "estonia",
            "FI" to "finland", "FR" to "france", "DE" to "germany", "GR" to "greece", "HU" to "hungary",
            "IS" to "iceland", "IE" to "ireland", "IL" to "israel", "IT" to "italy", "LV" to "latvia",
            "LT" to "lithuania", "LU" to "luxembourg", "MT" to "malta", "MD" to "moldova",
            "ME" to "montenegro", "NL" to "netherlands", "MK" to "republic-of-north-macedonia",
            "NO" to "norway", "PL" to "poland", "PT" to "portugal", "RO" to "romania", "RS" to "serbia",
            "SK" to "slovakia", "SI" to "slovenia", "ES" to "spain", "SE" to "sweden",
            "CH" to "switzerland", "GB" to "united-kingdom", "UA" to "ukraine",
        )
    }
}
