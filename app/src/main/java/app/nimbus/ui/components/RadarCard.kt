package app.nimbus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.nimbus.R
import app.nimbus.data.ForecastGrid
import app.nimbus.data.RadarFrames
import app.nimbus.data.RadarSource
import app.nimbus.domain.WeatherBundle
import app.nimbus.domain.WebMercator
import app.nimbus.domain.rainColor
import app.nimbus.ui.theme.Nimbus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

/** Where the radar card gets its data; absent in previews and tests, where the card shows a placeholder. */
val LocalRadar = compositionLocalOf<RadarSource?> { null }

private enum class RadarMode(val label: String) { Radar("Radar"), Hours("Next hours"), Days("Next days") }

private const val ZOOM = 6
private val TILE_DP = 192.dp
private val MAP_HEIGHT = 240.dp
private const val COLS = 12
private const val ROWS = 8

/** A rain map around the place: recent radar, or the forecast for the coming hours or days, with play and scrub. */
@Composable
fun RadarCard(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val source = LocalRadar.current
    val time = LocalFormats.current.time(bundle)
    var mode by remember { mutableStateOf(RadarMode.Radar) }
    var frame by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }

    NimbusCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Radar", Modifier.weight(1f))
            RadarMode.entries.forEach { m ->
                Text(
                    m.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (m == mode) c.text else c.textTertiary,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .clip(CircleShape)
                        .background(if (m == mode) c.text.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { mode = m; playing = false; frame = -1 }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (source == null) {
            Text("Radar isn't available here.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            return@NimbusCard
        }
        RadarMap(bundle, source, mode, frame, { frame = it }, playing, { playing = it }, now, time)
    }
}

@Composable
private fun RadarMap(
    bundle: WeatherBundle, source: RadarSource, mode: RadarMode, frameIn: Int, setFrame: (Int) -> Unit,
    playing: Boolean, setPlaying: (Boolean) -> Unit, now: Long, time: app.nimbus.domain.TimeFormat,
) {
    val c = Nimbus.colors
    val lat = bundle.place.latitude
    val lon = bundle.place.longitude
    val dark = c.isDark
    val tiles = remember(dark) { mutableStateMapOf<String, ImageBitmap?>() }
    var frames by remember { mutableStateOf<RadarFrames?>(null) }
    var failed by remember { mutableStateOf(false) }
    var hours by remember(lat, lon) { mutableStateOf<List<ImageBitmap>?>(null) }
    var hourTimes by remember(lat, lon) { mutableStateOf<List<Long>>(emptyList()) }
    var days by remember(lat, lon) { mutableStateOf<List<ImageBitmap>?>(null) }
    var dayTimes by remember(lat, lon) { mutableStateOf<List<Long>>(emptyList()) }

    val images = when (mode) { RadarMode.Radar -> null; RadarMode.Hours -> hours; RadarMode.Days -> days }
    val count = if (mode == RadarMode.Radar) frames?.frames?.size ?: 0 else images?.size ?: 0
    val frame = when {
        count == 0 -> 0
        frameIn in 0 until count -> frameIn
        mode == RadarMode.Radar -> ((frames?.observed ?: 1) - 1).coerceIn(0, count - 1)
        else -> 0
    }
    LaunchedEffect(playing, mode, count) {
        if (!playing || count < 2) return@LaunchedEffect
        var f = frame
        while (true) {
            delay(if (mode == RadarMode.Days) 800 else 450)
            f = (f + 1) % count
            setFrame(f)
        }
    }
    val n = 2.0.pow(ZOOM).toInt()
    fun baseUrl(x: Int, y: Int) = "https://a.basemaps.cartocdn.com/${if (dark) "dark_all" else "light_all"}/$ZOOM/${Math.floorMod(x, n)}/$y.png"
    fun radarUrl(host: String, path: String, x: Int, y: Int) = "$host$path/256/$ZOOM/${Math.floorMod(x, n)}/$y/2/1_1.png"

    BoxWithConstraints(Modifier.fillMaxWidth().height(MAP_HEIGHT).clip(RoundedCornerShape(16.dp)).background(c.surfaceRaised)) {
        val w = maxWidth
        val scale = TILE_DP.value / WebMercator.TILE
        val cx = WebMercator.x(lon, ZOOM)
        val cy = WebMercator.y(lat, ZOOM)
        val halfW = w.value / 2.0 / scale
        val halfH = MAP_HEIGHT.value / 2.0 / scale
        val tileRange = remember(lat, lon, w) {
            val xs = floor((cx - halfW) / WebMercator.TILE).toInt()..floor((cx + halfW) / WebMercator.TILE).toInt()
            val ys = floor((cy - halfH) / WebMercator.TILE).toInt().coerceAtLeast(0)..floor((cy + halfH) / WebMercator.TILE).toInt().coerceAtMost(n - 1)
            xs to ys
        }
        LaunchedEffect(lat, lon, dark, w) {
            for (x in tileRange.first) for (y in tileRange.second) {
                val u = baseUrl(x, y)
                if (u !in tiles) tiles[u] = source.tile(u)
            }
        }
        LaunchedEffect(lat, lon, dark, w) {
            runCatching { source.frames() }.onSuccess { f ->
                frames = f
                coroutineScope {
                    f.frames.map { fr ->
                        async {
                            for (x in tileRange.first) for (y in tileRange.second) {
                                val u = radarUrl(f.host, fr.path, x, y)
                                if (u !in tiles) tiles[u] = source.tile(u)
                            }
                        }
                    }.forEach { it.await() }
                }
            }.onFailure { failed = true }
        }
        val points = remember(lat, lon, w) {
            val lats = ArrayList<Double>()
            val lons = ArrayList<Double>()
            for (r in 0 until ROWS) for (col in 0 until COLS) {
                val sx = (col + 0.5) / COLS * w.value
                val sy = (r + 0.5) / ROWS * MAP_HEIGHT.value
                lons += WebMercator.lon(cx + (sx - w.value / 2) / scale, ZOOM)
                lats += WebMercator.lat(cy + (sy - MAP_HEIGHT.value / 2) / scale, ZOOM)
            }
            lats to lons
        }
        LaunchedEffect(mode, lat, lon, w) {
            val daily = mode == RadarMode.Days
            if (mode == RadarMode.Radar || (if (daily) days else hours) != null) return@LaunchedEffect
            runCatching { source.forecastGrid(points.first, points.second, daily) }.onSuccess { g ->
                val list = g.values.indices.map { gridImage(g, it, daily) }
                if (daily) { days = list; dayTimes = g.times } else { hours = list; hourTimes = g.times }
            }.onFailure { failed = true }
        }

        Canvas(Modifier.fillMaxWidth().height(MAP_HEIGHT)) {
            val tile = TILE_DP.toPx()
            val s = (tile / WebMercator.TILE).toFloat()
            val ox = size.width / 2 - (cx * s).toFloat()
            val oy = size.height / 2 - (cy * s).toFloat()
            fun drawTile(img: ImageBitmap?, x: Int, y: Int, alpha: Float) {
                img ?: return
                drawImage(
                    img, dstOffset = IntOffset((ox + x * tile).roundToInt(), (oy + y * tile).roundToInt()),
                    dstSize = IntSize(tile.roundToInt() + 1, tile.roundToInt() + 1), alpha = alpha,
                    filterQuality = FilterQuality.Medium,
                )
            }
            for (x in tileRange.first) for (y in tileRange.second) drawTile(tiles[baseUrl(x, y)], x, y, 1f)
            if (mode == RadarMode.Radar) {
                val f = frames
                if (f != null) f.frames.getOrNull(frame)?.let { fr ->
                    for (x in tileRange.first) for (y in tileRange.second) drawTile(tiles[radarUrl(f.host, fr.path, x, y)], x, y, 0.85f)
                }
            } else images?.getOrNull(frame)?.let {
                drawImage(it, srcSize = IntSize(COLS, ROWS), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.High)
            }
            val pin = Offset(size.width / 2, size.height / 2)
            drawCircle(Color.White, 7.dp.toPx(), pin)
            drawCircle(c.precip, 4.5.dp.toPx(), pin)
        }
        val status = when {
            failed && count == 0 -> "Couldn't load the map. Check your connection."
            count == 0 -> "Loading..."
            else -> null
        }
        status?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.align(Alignment.Center))
        }
        Text(
            if (mode == RadarMode.Radar) "© OpenStreetMap © CARTO · RainViewer" else "© OpenStreetMap © CARTO · Open-Meteo",
            style = MaterialTheme.typography.labelSmall, color = c.textTertiary,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 4.dp),
        )
    }

    val at = when (mode) {
        RadarMode.Radar -> frames?.frames?.getOrNull(frame)?.time
        RadarMode.Hours -> hourTimes.getOrNull(frame)
        RadarMode.Days -> dayTimes.getOrNull(frame)
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { setPlaying(!playing) }, enabled = count > 1) {
            Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play), contentDescription = if (playing) "Pause" else "Play", tint = c.text, modifier = Modifier.size(22.dp))
        }
        androidx.compose.runtime.key(count) { Slider(
            value = frame.toFloat(),
            onValueChange = { setPlaying(false); setFrame(it.roundToInt()) },
            valueRange = 0f..(count - 1).coerceAtLeast(1).toFloat(),
            enabled = count > 1,
            colors = SliderDefaults.colors(thumbColor = c.precip, activeTrackColor = c.precip, inactiveTrackColor = c.divider),
            modifier = Modifier.weight(1f),
        ) }
        Text(
            at?.let { label(mode, it, now, time) }.orEmpty(),
            style = MaterialTheme.typography.labelMedium, color = c.textSecondary,
            modifier = Modifier.width(92.dp).padding(start = 6.dp),
        )
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (mode == RadarMode.Radar) "Light" else "Dry", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
        Box(
            Modifier.weight(1f).padding(horizontal = 8.dp).height(6.dp).clip(CircleShape).background(
                Brush.horizontalGradient(listOf(0x8C7FC8FF, 0xB33C9BFF, 0xCC2B5CE6, 0xD97B3FE4, 0xE6D63AA8).map { Color(it.toInt()) }),
            ),
        )
        Text("Heavy", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
    }
}

private fun label(mode: RadarMode, at: Long, now: Long, time: app.nimbus.domain.TimeFormat): String = when (mode) {
    RadarMode.Radar -> if (kotlin.math.abs(at - now) < 5 * 60) "Now" else time.clock(at)
    RadarMode.Hours -> time.relativeDay(at, now) + " " + time.clock(at)
    RadarMode.Days -> time.relativeDay(at + 12 * 3600, now) + " " + time.dayOfMonth(at + 12 * 3600)
}

/** One frame of the forecast grid as a small image, scaled up smoothly when drawn. */
private fun gridImage(g: ForecastGrid, frame: Int, daily: Boolean): ImageBitmap {
    val bmp = android.graphics.Bitmap.createBitmap(COLS, ROWS, android.graphics.Bitmap.Config.ARGB_8888)
    val v = g.values[frame]
    for (r in 0 until ROWS) for (col in 0 until COLS) bmp.setPixel(col, r, rainColor(v[r * COLS + col].toDouble(), daily))
    return bmp.asImageBitmap()
}
