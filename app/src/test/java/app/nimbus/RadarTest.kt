package app.nimbus

import app.nimbus.data.AppJson
import app.nimbus.data.RadarApi
import app.nimbus.domain.HomeCard
import app.nimbus.domain.WebMercator
import app.nimbus.domain.rainColor
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarTest {
    private val api = RadarApi(OkHttpClient(), AppJson)

    @Test fun mercatorRoundTrips() {
        val z = 6
        val x = WebMercator.x(-8.61, z)
        val y = WebMercator.y(41.15, z)
        assertEquals(-8.61, WebMercator.lon(x, z), 1e-9)
        assertEquals(41.15, WebMercator.lat(y, z), 1e-9)
        // -8.61 degrees is 171.39/360 of the way across 64 tiles at zoom 6.
        assertEquals(30, (x / WebMercator.TILE).toInt())
    }

    @Test fun parsesRadarFrames() {
        val body = """{"version":"2.0","host":"https://tilecache.example","radar":{"past":[{"time":100,"path":"/a"},{"time":700,"path":"/b"}],"nowcast":[{"time":1300,"path":"/c"}]}}"""
        val f = api.parseFrames(body)
        assertEquals(3, f.frames.size)
        assertEquals(2, f.observed)
        assertEquals("/c", f.frames.last().path)
    }

    @Test fun parsesForecastGridByFrameThenPoint() {
        val body = """[{"hourly":{"time":[0,3600],"precipitation":[0.0,1.5]}},{"hourly":{"time":[0,3600],"precipitation":[null,3.0]}}]"""
        val g = api.parseGrid(body, daily = false)
        assertEquals(listOf(0L, 3600L), g.times)
        assertEquals(1.5f, g.values[1][0], 0f)
        assertEquals(0f, g.values[0][1], 0f)
        assertEquals(3.0f, g.values[1][1], 0f)
        val d = api.parseGrid("""[{"daily":{"time":[0],"precipitation_sum":[12.0]}}]""", daily = true)
        assertEquals(12f, d.values[0][0], 0f)
    }

    @Test fun dryIsTransparentAndHeavierIsStronger() {
        assertEquals(0, rainColor(0.0, false) ushr 24)
        assertTrue((rainColor(12.0, false) ushr 24) > (rainColor(0.2, false) ushr 24))
        assertEquals(0, rainColor(0.3, true) ushr 24)
    }

    @Test fun radarCardIsAddedAfterDailyForExistingOrders() {
        val old = "NextHour,Hourly,Daily,Wind,Humidity"
        val order = HomeCard.parse(old)
        assertEquals(order.indexOf(HomeCard.Daily) + 1, order.indexOf(HomeCard.Radar))
        assertEquals(HomeCard.entries.toSet(), order.toSet())
        assertEquals(HomeCard.Daily.ordinal + 1, HomeCard.default.indexOf(HomeCard.Radar))
    }
}
