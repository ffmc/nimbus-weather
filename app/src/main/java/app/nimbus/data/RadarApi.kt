package app.nimbus.data

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

/** Observed radar images, newest last. [path] is relative to [RadarFrames.host]. */
class RadarFrame(val time: Long, val path: String)

class RadarFrames(val host: String, val frames: List<RadarFrame>, val observed: Int)

/** Rain amounts on a grid of points: [values] is indexed by frame, then by point. */
class ForecastGrid(val times: List<Long>, val values: List<FloatArray>)

interface RadarSource {
    suspend fun frames(): RadarFrames
    suspend fun tile(url: String): ImageBitmap?
    suspend fun forecastGrid(lats: List<Double>, lons: List<Double>, daily: Boolean): ForecastGrid
}

/** Radar images from RainViewer, map tiles from CARTO, and a rain forecast sampled from Open-Meteo. */
class RadarApi(private val http: OkHttpClient, private val json: Json) : RadarSource {
    private val tiles = LruCache<String, ImageBitmap>(160)
    private var framesAt = 0L
    private var framesCache: RadarFrames? = null

    override suspend fun frames(): RadarFrames {
        val now = System.currentTimeMillis()
        framesCache?.takeIf { now - framesAt < 5 * 60_000 }?.let { return it }
        return parseFrames(http.getString("https://api.rainviewer.com/public/weather-maps.json".toHttpUrl())).also {
            framesCache = it
            framesAt = now
        }
    }

    fun parseFrames(body: String): RadarFrames {
        val dto = json.decodeFromString<MapsDto>(body)
        val all = (dto.radar.past + dto.radar.nowcast).map { RadarFrame(it.time, it.path) }
        return RadarFrames(dto.host, all, dto.radar.past.size)
    }

    override suspend fun tile(url: String): ImageBitmap? {
        tiles.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) return@use null
                    val bytes = r.body?.bytes() ?: return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            }.getOrNull()?.also { tiles.put(url, it) }
        }
    }

    override suspend fun forecastGrid(lats: List<Double>, lons: List<Double>, daily: Boolean): ForecastGrid {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", lats.joinToString(",") { "%.3f".format(Locale.US, it) })
            .addQueryParameter("longitude", lons.joinToString(",") { "%.3f".format(Locale.US, it) })
            .addQueryParameter("timeformat", "unixtime")
            .addQueryParameter("timezone", "GMT")
            .apply {
                if (daily) {
                    addQueryParameter("daily", "precipitation_sum")
                    addQueryParameter("forecast_days", "7")
                } else {
                    addQueryParameter("hourly", "precipitation")
                    addQueryParameter("forecast_hours", "48")
                }
            }
            .build()
        return parseGrid(http.getString(url), daily)
    }

    fun parseGrid(body: String, daily: Boolean): ForecastGrid {
        val points = json.decodeFromString(ListSerializer(GridPointDto.serializer()), body)
        val series = points.map { p -> if (daily) p.daily else p.hourly }
        val times = series.firstOrNull()?.time.orEmpty()
        val values = times.indices.map { i ->
            FloatArray(points.size) { p ->
                val s = series[p]
                ((if (daily) s?.precipitationSum else s?.precipitation)?.getOrNull(i) ?: 0.0).toFloat()
            }
        }
        return ForecastGrid(times, values)
    }
}

@Serializable
private class MapsDto(val host: String, val radar: RadarDto)

@Serializable
private class RadarDto(val past: List<FrameDto> = emptyList(), val nowcast: List<FrameDto> = emptyList())

@Serializable
private class FrameDto(val time: Long, val path: String)

@Serializable
private class GridPointDto(val hourly: GridSeriesDto? = null, val daily: GridSeriesDto? = null)

@Serializable
private class GridSeriesDto(
    val time: List<Long> = emptyList(),
    val precipitation: List<Double?>? = null,
    @SerialName("precipitation_sum") val precipitationSum: List<Double?>? = null,
)
