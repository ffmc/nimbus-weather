package app.nimbus

import android.app.Application
import android.content.Context
import app.nimbus.data.AlertsApi
import app.nimbus.data.AppJson
import app.nimbus.data.LocationProvider
import app.nimbus.data.OpenMeteoApi
import app.nimbus.data.RadarApi
import app.nimbus.data.SettingsStore
import app.nimbus.data.WeatherRepository
import app.nimbus.data.buildHttpClient
import app.nimbus.widget.WidgetScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Hand-rolled dependency graph: small enough not to need a DI framework. */
class AppGraph(context: Context) {
    val http = buildHttpClient()
    val api = OpenMeteoApi(http, AppJson)
    val radar = RadarApi(http, AppJson)
    val alertsApi = AlertsApi(http, AppJson)
    val settings = SettingsStore(context)
    val location = LocationProvider(context)
    val repository = WeatherRepository(context, api, alertsApi, settings, location)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

class NimbusApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        Notifications.createChannels(this)
        graph.scope.launch {
            runCatching { WidgetScheduler.schedule(this@NimbusApp, graph.settings.current().refreshMinutes) }
        }
    }
}

val Context.graph: AppGraph get() = (applicationContext as NimbusApp).graph
