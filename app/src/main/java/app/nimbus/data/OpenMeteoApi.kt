package app.nimbus.data

import app.nimbus.domain.AirHour
import app.nimbus.domain.AirQuality
import app.nimbus.domain.Condition
import app.nimbus.domain.CurrentConditions
import app.nimbus.domain.DayPoint
import app.nimbus.domain.ForecastModel
import app.nimbus.domain.HourPoint
import app.nimbus.domain.MinutePoint
import app.nimbus.domain.Place
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.util.Locale

/** Parsed forecast without air quality or alerts. */
data class Forecast(
    val utcOffsetSeconds: Int,
    val current: CurrentConditions,
    val minutely: List<MinutePoint>,
    val hourly: List<HourPoint>,
    val daily: List<DayPoint>,
    val yesterdayTemp: Double? = null,
    val past: List<HourPoint> = emptyList(),
)

class OpenMeteoApi(private val http: OkHttpClient, private val json: Json) {

    suspend fun forecast(lat: Double, lon: Double, model: ForecastModel = ForecastModel.Best): Forecast {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .apply { model.apiId?.let { addQueryParameter("models", it) } }
            .addQueryParameter("latitude", "%.4f".format(Locale.US, lat))
            .addQueryParameter("longitude", "%.4f".format(Locale.US, lon))
            .addQueryParameter("timezone", "auto")
            .addQueryParameter("timeformat", "unixtime")
            .addQueryParameter("forecast_days", "10")
            .addQueryParameter("forecast_hours", "49")
            .addQueryParameter("past_hours", "24")
            .addQueryParameter("forecast_minutely_15", "9")
            .addQueryParameter("current", CURRENT)
            .addQueryParameter("minutely_15", "precipitation")
            .addQueryParameter("hourly", HOURLY)
            .addQueryParameter("daily", DAILY)
            .build()
        return parseForecast(http.getString(url))
    }

    fun parseForecast(body: String): Forecast = json.decodeFromString<ForecastDto>(body).toForecast()

    suspend fun airQuality(lat: Double, lon: Double): AirQuality {
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", "%.4f".format(Locale.US, lat))
            .addQueryParameter("longitude", "%.4f".format(Locale.US, lon))
            .addQueryParameter("timeformat", "unixtime")
            .addQueryParameter("forecast_hours", "48")
            .addQueryParameter("current", "european_aqi,us_aqi,pm2_5,pm10,ozone,nitrogen_dioxide,$POLLEN")
            .addQueryParameter("hourly", "european_aqi,$POLLEN")
            .build()
        return parseAirQuality(http.getString(url))
    }

    fun parseAirQuality(body: String): AirQuality {
        val dto = json.decodeFromString<AirDto>(body)
        val c = dto.current ?: return AirQuality()
        val times = dto.hourly?.time.orEmpty()
        val aqis = dto.hourly?.europeanAqi.orEmpty()
        return AirQuality(
            hourly = times.indices.mapNotNull { i ->
                aqis.getOrNull(i)?.let { AirHour(times[i], it.toInt(), dto.hourly?.pollenAt(i) ?: 0.0) }
            },
            europeanAqi = c.europeanAqi?.toInt(),
            usAqi = c.usAqi?.toInt(),
            pm25 = c.pm25,
            pm10 = c.pm10,
            ozone = c.ozone,
            no2 = c.no2,
            pollen = mapOf(
                "Alder" to c.alder, "Birch" to c.birch, "Grass" to c.grass,
                "Mugwort" to c.mugwort, "Olive" to c.olive, "Ragweed" to c.ragweed,
            ).mapNotNull { (k, v) -> v?.let { k to it } }.toMap(),
        )
    }

    suspend fun search(query: String): List<Place> {
        if (query.isBlank()) return emptyList()
        val url = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", query.trim())
            .addQueryParameter("count", "12")
            .addQueryParameter("language", Locale.getDefault().language)
            .addQueryParameter("format", "json")
            .build()
        return parseSearch(http.getString(url))
    }

    fun parseSearch(body: String): List<Place> =
        json.decodeFromString<GeoDto>(body).results.orEmpty().map {
            Place(
                id = "geo:${it.id}",
                name = it.name,
                region = it.admin1,
                subregion = it.admin2,
                country = it.country,
                countryCode = it.countryCode?.uppercase(),
                latitude = it.latitude,
                longitude = it.longitude,
            )
        }

    private companion object {
        const val CURRENT = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
            "weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m," +
            "visibility,dew_point_2m,uv_index"
        const val HOURLY = "temperature_2m,apparent_temperature,precipitation_probability,precipitation," +
            "weather_code,is_day,cloud_cover,wind_speed_10m,wind_direction_10m,uv_index,relative_humidity_2m,pressure_msl,visibility,wind_gusts_10m"
        const val POLLEN = "alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen"
        const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max," +
            "precipitation_sum,sunrise,sunset,uv_index_max,wind_speed_10m_max,wind_direction_10m_dominant"
    }
}

// ---- DTOs ----

@Serializable
private class ForecastDto(
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Int = 0,
    val current: CurrentDto? = null,
    @SerialName("minutely_15") val minutely: MinutelyDto? = null,
    val hourly: HourlyDto? = null,
    val daily: DailyDto? = null,
) {
    fun toForecast(): Forecast {
        val c = requireNotNull(current) { "Forecast has no current conditions" }
        val h = hourly
        val d = daily
        val m = minutely
        val hourStart = c.time - c.time % 3600
        return Forecast(
            utcOffsetSeconds = utcOffsetSeconds,
            current = CurrentConditions(
                temperature = c.temperature ?: 0.0,
                feelsLike = c.apparent ?: c.temperature ?: 0.0,
                humidity = c.humidity?.toInt() ?: 0,
                dewPoint = c.dewPoint ?: 0.0,
                precipitation = c.precipitation ?: 0.0,
                weatherCode = c.weatherCode?.toInt() ?: 0,
                isDay = (c.isDay ?: 1.0) > 0.5,
                pressure = c.pressure ?: 0.0,
                windSpeed = c.windSpeed ?: 0.0,
                windDirection = c.windDirection?.toInt() ?: 0,
                windGust = c.windGust ?: 0.0,
                visibility = c.visibility ?: 0.0,
                uvIndex = c.uvIndex ?: 0.0,
            ),
            // Each timestamp ends its 15 minutes; the first one is already over.
            minutely = m?.time.orEmpty().mapIndexed { i, t ->
                MinutePoint(t - 900, m?.precipitation?.getOrNull(i) ?: 0.0)
            }.filter { it.time >= c.time },
            // Open-Meteo gives rain, chance, gusts and UV for the hour before each timestamp, so an hour takes them from the next one.
            // A shorter-range model returns nulls past its horizon; drop those hours and days.
            hourly = h?.time.orEmpty().withIndex().filter { (i, _) -> h!!.temperature.at(i, Double.NaN).isFinite() && h.temperature.at(i + 1, Double.NaN).isFinite() }.map { (i, t) ->
                HourPoint(
                    time = t,
                    temperature = h!!.temperature.at(i),
                    feelsLike = h.apparent.at(i),
                    precipProbability = h.precipProbability.at(i + 1).toInt(),
                    precipitation = h.precipitation.at(i + 1),
                    weatherCode = h.codeFrom(i),
                    isDay = h.isDay.at(i, 1.0) > 0.5,
                    cloudCover = h.cloudCover.at(i).toInt(),
                    windSpeed = h.windSpeed.at(i),
                    uvIndex = h.uvIndex.at(i + 1),
                    windDirection = h.windDirection.at(i).toInt(),
                    humidity = h.humidity.at(i).toInt(),
                    pressure = h.pressure.at(i),
                    visibility = h.visibility.at(i),
                    windGust = h.windGust.at(i + 1),
                )
            }.let { all -> all.filter { it.time >= hourStart } },
            past = h?.time.orEmpty().indices.filter { h!!.time!![it] < hourStart }.map { i ->
                HourPoint(
                    time = h!!.time!![i],
                    temperature = h.temperature.at(i),
                    feelsLike = h.apparent.at(i),
                    precipProbability = 0,
                    precipitation = h.precipitation.at(i + 1),
                    weatherCode = h.codeFrom(i),
                    isDay = true,
                    windSpeed = h.windSpeed.at(i),
                    uvIndex = 0.0,
                    pressure = h.pressure.at(i),
                )
            },
            yesterdayTemp = h?.time.orEmpty().indexOf(hourStart - 86_400).takeIf { it >= 0 }?.let { h!!.temperature?.getOrNull(it) },

            daily = d?.time.orEmpty().withIndex().filter { (i, _) -> d!!.tempMax.at(i, Double.NaN).isFinite() }.map { (i, t) ->
                DayPoint(
                    date = t,
                    weatherCode = d!!.weatherCode.at(i).toInt(),
                    tempMax = d.tempMax.at(i),
                    tempMin = d.tempMin.at(i),
                    precipProbability = d.precipProbability.at(i).toInt(),
                    precipSum = d.precipSum.at(i),
                    sunrise = d.sunrise?.getOrNull(i) ?: 0,
                    sunset = d.sunset?.getOrNull(i) ?: 0,
                    uvMax = d.uvMax.at(i),
                    windMax = d.windMax.at(i),
                    windDirection = d.windDirection.at(i).toInt(),
                )
            },
        )
    }
}

/** The weather in the hour from index [i]. Rain codes cover the hour before their timestamp, the others are for that moment. */
private fun HourlyDto.codeFrom(i: Int): Int {
    val code = weatherCode.at(i).toInt()
    val next = weatherCode.at(i + 1).toInt()
    return if (Condition.fromWmo(next).isPrecip || Condition.fromWmo(code).isPrecip) next else code
}

private fun List<Double?>?.at(i: Int, fallback: Double = 0.0): Double = this?.getOrNull(i) ?: fallback

@Serializable
private class CurrentDto(
    val time: Long = 0,
    @SerialName("temperature_2m") val temperature: Double? = null,
    @SerialName("relative_humidity_2m") val humidity: Double? = null,
    @SerialName("apparent_temperature") val apparent: Double? = null,
    @SerialName("is_day") val isDay: Double? = null,
    val precipitation: Double? = null,
    @SerialName("weather_code") val weatherCode: Double? = null,
    @SerialName("pressure_msl") val pressure: Double? = null,
    @SerialName("wind_speed_10m") val windSpeed: Double? = null,
    @SerialName("wind_direction_10m") val windDirection: Double? = null,
    @SerialName("wind_gusts_10m") val windGust: Double? = null,
    val visibility: Double? = null,
    @SerialName("dew_point_2m") val dewPoint: Double? = null,
    @SerialName("uv_index") val uvIndex: Double? = null,
)

@Serializable
private class MinutelyDto(
    val time: List<Long>? = null,
    val precipitation: List<Double?>? = null,
)

@Serializable
private class HourlyDto(
    val time: List<Long>? = null,
    @SerialName("temperature_2m") val temperature: List<Double?>? = null,
    @SerialName("apparent_temperature") val apparent: List<Double?>? = null,
    @SerialName("precipitation_probability") val precipProbability: List<Double?>? = null,
    val precipitation: List<Double?>? = null,
    @SerialName("weather_code") val weatherCode: List<Double?>? = null,
    @SerialName("is_day") val isDay: List<Double?>? = null,
    @SerialName("cloud_cover") val cloudCover: List<Double?>? = null,
    @SerialName("wind_speed_10m") val windSpeed: List<Double?>? = null,
    @SerialName("wind_direction_10m") val windDirection: List<Double?>? = null,
    @SerialName("uv_index") val uvIndex: List<Double?>? = null,
    @SerialName("relative_humidity_2m") val humidity: List<Double?>? = null,
    @SerialName("pressure_msl") val pressure: List<Double?>? = null,
    val visibility: List<Double?>? = null,
    @SerialName("wind_gusts_10m") val windGust: List<Double?>? = null,
)

@Serializable
private class DailyDto(
    val time: List<Long>? = null,
    @SerialName("weather_code") val weatherCode: List<Double?>? = null,
    @SerialName("temperature_2m_max") val tempMax: List<Double?>? = null,
    @SerialName("temperature_2m_min") val tempMin: List<Double?>? = null,
    @SerialName("precipitation_probability_max") val precipProbability: List<Double?>? = null,
    @SerialName("precipitation_sum") val precipSum: List<Double?>? = null,
    val sunrise: List<Long?>? = null,
    val sunset: List<Long?>? = null,
    @SerialName("uv_index_max") val uvMax: List<Double?>? = null,
    @SerialName("wind_speed_10m_max") val windMax: List<Double?>? = null,
    @SerialName("wind_direction_10m_dominant") val windDirection: List<Double?>? = null,
)

@Serializable
private class AirDto(val current: AirCurrentDto? = null, val hourly: AirHourlyDto? = null)

@Serializable
private class AirHourlyDto(
    val time: List<Long>? = null,
    @SerialName("european_aqi") val europeanAqi: List<Double?>? = null,
    @SerialName("alder_pollen") val alder: List<Double?>? = null,
    @SerialName("birch_pollen") val birch: List<Double?>? = null,
    @SerialName("grass_pollen") val grass: List<Double?>? = null,
    @SerialName("mugwort_pollen") val mugwort: List<Double?>? = null,
    @SerialName("olive_pollen") val olive: List<Double?>? = null,
    @SerialName("ragweed_pollen") val ragweed: List<Double?>? = null,
) {
    fun pollenAt(i: Int): Double = listOf(alder, birch, grass, mugwort, olive, ragweed).sumOf { it?.getOrNull(i) ?: 0.0 }
}

@Serializable
private class AirCurrentDto(
    @SerialName("european_aqi") val europeanAqi: Double? = null,
    @SerialName("us_aqi") val usAqi: Double? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    val pm10: Double? = null,
    val ozone: Double? = null,
    @SerialName("nitrogen_dioxide") val no2: Double? = null,
    @SerialName("alder_pollen") val alder: Double? = null,
    @SerialName("birch_pollen") val birch: Double? = null,
    @SerialName("grass_pollen") val grass: Double? = null,
    @SerialName("mugwort_pollen") val mugwort: Double? = null,
    @SerialName("olive_pollen") val olive: Double? = null,
    @SerialName("ragweed_pollen") val ragweed: Double? = null,
)

@Serializable
private class GeoDto(val results: List<GeoResultDto>? = null)

@Serializable
private class GeoResultDto(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    @SerialName("country_code") val countryCode: String? = null,
    val admin1: String? = null,
    val admin2: String? = null,
)
