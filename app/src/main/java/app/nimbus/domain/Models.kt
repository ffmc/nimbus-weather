package app.nimbus.domain

import kotlinx.serialization.Serializable

/** A place the app shows weather for. [id] is "current" for the device location. */
@Serializable
data class Place(
    val id: String,
    val name: String,
    val region: String? = null,
    val subregion: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val latitude: Double,
    val longitude: Double,
) {
    val isCurrentLocation: Boolean get() = id == CURRENT_ID

    companion object {
        const val CURRENT_ID = "current"
    }
}

/** Everything the UI and widgets need for one place. Units: °C, km/h, hPa, mm, metres. Times: epoch seconds. */
@Serializable
data class WeatherBundle(
    val place: Place,
    val fetchedAt: Long,
    val utcOffsetSeconds: Int,
    val current: CurrentConditions,
    val minutely: List<MinutePoint>,
    val hourly: List<HourPoint>,
    val daily: List<DayPoint>,
    val air: AirQuality? = null,
    val alerts: List<WeatherAlert> = emptyList(),
    val alertsSupported: Boolean = false,
    val yesterdayTemp: Double? = null,
    val past: List<HourPoint> = emptyList(),
)

@Serializable
data class CurrentConditions(
    val time: Long,
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val dewPoint: Double,
    val precipitation: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val cloudCover: Int,
    val pressure: Double,
    val windSpeed: Double,
    val windDirection: Int,
    val windGust: Double,
    val visibility: Double,
    val uvIndex: Double,
) {
    val condition: Condition get() = Condition.fromWmo(weatherCode)
}

/** Precipitation in mm over a 15-minute slot starting at [time]. */
@Serializable
data class MinutePoint(val time: Long, val precipitation: Double) {
    /** Intensity in mm/h. */
    val intensity: Double get() = precipitation * 4
}

@Serializable
data class HourPoint(
    val time: Long,
    val temperature: Double,
    val feelsLike: Double,
    val precipProbability: Int,
    val precipitation: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val windSpeed: Double,
    val uvIndex: Double,
    val windDirection: Int = 0,
    val cloudCover: Int = 0,
    val humidity: Int = 0,
    val dewPoint: Double = 0.0,
    val pressure: Double = 0.0,
    val visibility: Double = 0.0,
) {
    val condition: Condition get() = Condition.fromWmo(weatherCode)
}

@Serializable
data class DayPoint(
    val date: Long,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double,
    val precipProbability: Int,
    val precipSum: Double,
    val sunrise: Long,
    val sunset: Long,
    val uvMax: Double,
    val windMax: Double,
    val windDirection: Int,
) {
    val condition: Condition get() = Condition.fromWmo(weatherCode)
}

@Serializable
data class AirQuality(
    val europeanAqi: Int? = null,
    val usAqi: Int? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val ozone: Double? = null,
    val no2: Double? = null,
    val pollen: Map<String, Double> = emptyMap(),
    val hourly: List<AirHour> = emptyList(),
)

@Serializable
data class AirHour(val time: Long, val europeanAqi: Int)

@Serializable
enum class Severity { Minor, Moderate, Severe, Extreme, Unknown }

@Serializable
data class WeatherAlert(
    val id: String,
    val event: String,
    val headline: String? = null,
    val description: String? = null,
    val instruction: String? = null,
    val severity: Severity = Severity.Unknown,
    val onset: Long? = null,
    val expires: Long? = null,
    val source: String,
)
