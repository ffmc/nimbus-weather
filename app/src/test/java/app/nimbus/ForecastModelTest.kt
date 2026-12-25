package app.nimbus

import app.nimbus.data.AppJson
import app.nimbus.data.OpenMeteoApi
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test

class ForecastModelTest {
    private val meteo = OpenMeteoApi(OkHttpClient(), AppJson)

    @Test fun daysAndHoursPastAShortRangeModelAreDropped() {
        val body = """
            {"utc_offset_seconds":0,
             "current":{"time":1000,"temperature_2m":15.0,"weather_code":3},
             "hourly":{"time":[1000,4600,8200,11800],"temperature_2m":[15.0,16.0,17.0,null],"weather_code":[3,3,3,null]},
             "daily":{"time":[0,86400,172800],"temperature_2m_max":[18.0,17.0,null],"temperature_2m_min":[10.0,9.0,null],"weather_code":[3,3,null]}}
        """.trimIndent()
        val f = meteo.parseForecast(body)
        // The last hour with a temperature has no rain figure, which would come from the hour after it.
        assertEquals(listOf(15.0, 16.0), f.hourly.map { it.temperature })
        assertEquals(2, f.daily.size)
    }
}
