package app.nimbus.data

import android.content.Context
import app.nimbus.domain.ForecastModel
import app.nimbus.domain.Place
import app.nimbus.domain.WeatherAlert
import app.nimbus.domain.WeatherBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class WeatherRepository(
    context: Context,
    private val api: OpenMeteoApi,
    private val alertsApi: AlertsApi,
    private val settings: SettingsStore,
    private val location: LocationProvider,
) {
    private val cacheDir = File(context.filesDir, "weather").apply { mkdirs() }
    private val memory = ConcurrentHashMap<String, WeatherBundle>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    /** Returns weather for [place], using a cached copy younger than 15 minutes unless [force]. */
    suspend fun weather(place: Place, force: Boolean = false): WeatherBundle {
        val model = settings.current().forecastModel
        val key = cacheKey(place, model)
        return locks.getOrPut(key) { Mutex() }.withLock {
            val now = System.currentTimeMillis() / 1000
            val cached = cached(place, model)
            if (!force && cached != null && now - cached.fetchedAt < 15 * 60 && cached.sameSpot(place) && cached.air?.hourly?.isEmpty() != true) {
                return@withLock cached.copy(place = place)
            }
            fetch(place, now, model).also { save(key, it) }
        }
    }

    private suspend fun fetch(place: Place, now: Long, model: ForecastModel): WeatherBundle = coroutineScope {
        val air = async { runCatching { api.airQuality(place.latitude, place.longitude) }.getOrNull() }
        val supported = alertsApi.supports(place)
        val alerts = async {
            if (supported) runCatching { alertsApi.alerts(place, now) }.getOrNull() else emptyList<WeatherAlert>()
        }
        val forecast = api.forecast(place.latitude, place.longitude, model)
        val alertList = alerts.await()
        WeatherBundle(
            place = place,
            fetchedAt = now,
            utcOffsetSeconds = forecast.utcOffsetSeconds,
            current = forecast.current,
            minutely = forecast.minutely,
            hourly = forecast.hourly,
            daily = forecast.daily,
            yesterdayTemp = forecast.yesterdayTemp,
            past = forecast.past,
            air = air.await(),
            alerts = alertList.orEmpty(),
            alertsSupported = supported && alertList != null,
        )
    }

    /** Last stored bundle for [place], however old. */
    suspend fun cached(place: Place, model: ForecastModel? = null): WeatherBundle? {
        val key = cacheKey(place, model ?: settings.current().forecastModel)
        memory[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = File(cacheDir, "$key.json")
            if (!file.exists()) return@withContext null
            runCatching { AppJson.decodeFromString(WeatherBundle.serializer(), file.readText()) }.getOrNull()
        }?.also { memory[key] = it }
    }

    private suspend fun save(key: String, bundle: WeatherBundle) {
        memory[key] = bundle
        withContext(Dispatchers.IO) {
            val tmp = File(cacheDir, "$key.json.tmp")
            tmp.writeText(AppJson.encodeToString(WeatherBundle.serializer(), bundle))
            tmp.renameTo(File(cacheDir, "$key.json"))
        }
    }

    /** Current location is cached under one key; saved cities by id; one entry per forecast model. */
    private fun cacheKey(place: Place, model: ForecastModel): String {
        val digest = MessageDigest.getInstance("SHA-1").digest((place.id + model.name).toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    private fun WeatherBundle.sameSpot(p: Place): Boolean =
        kotlin.math.abs(place.latitude - p.latitude) < 0.02 && kotlin.math.abs(place.longitude - p.longitude) < 0.02

    /**
     * The device location when available, otherwise the last known location, otherwise the
     * first saved city. Widgets show it unless a city is chosen for them.
     */
    suspend fun locationPlace(): Place? {
        location.currentPlace()?.let {
            settings.setLastLocation(it)
            return it
        }
        return settings.lastLocation.first() ?: settings.savedPlaces.first().firstOrNull()
    }

    suspend fun search(query: String): List<Place> = api.search(query)
}
