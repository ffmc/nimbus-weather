package app.nimbus.data

import app.nimbus.domain.ForecastModel
import app.nimbus.domain.IconSet
import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.nimbus.domain.GlanceChart
import app.nimbus.domain.HomeCard
import app.nimbus.domain.Place
import app.nimbus.domain.Signal
import app.nimbus.domain.TempPalette
import app.nimbus.domain.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer

enum class ThemeMode { System, Light, Dark }

enum class DarkStyle { Black, Grey }

data class Settings(
    val units: UnitSystem = UnitSystem.Metric,
    val theme: ThemeMode = ThemeMode.System,
    val refreshMinutes: Int = 30,
    val alertNotifications: Boolean = true,
    val cardOrder: List<HomeCard> = HomeCard.default,
    val tenDays: Boolean = false,
    val tempPalette: TempPalette = TempPalette.Current,
    val iconSet: IconSet = IconSet.Soft,
    val forecastModel: ForecastModel = ForecastModel.Best,
    val weatherBackground: Boolean = true,
    val widgetWeatherBackground: Boolean = true,
    val darkStyle: DarkStyle = DarkStyle.Black,
    val hiddenCards: Set<HomeCard> = emptySet(),
    val dismissedAlerts: Set<String> = emptySet(),
    val hiddenSignals: Set<Signal> = emptySet(),
    val glanceChart: GlanceChart = GlanceChart.Auto,
    /** The saved city widgets show; null for the current location. */
    val widgetPlaceId: String? = null,
)

private val Context.dataStore by preferencesDataStore(name = "nimbus")

class SettingsStore(private val context: Context) {
    private val store get() = context.dataStore

    private object Keys {
        val units = stringPreferencesKey("units")
        val theme = stringPreferencesKey("theme")
        val refresh = intPreferencesKey("refresh_minutes")
        val alertNotifications = booleanPreferencesKey("alert_notifications")
        val cardOrder = stringPreferencesKey("card_order")
        val tenDays = booleanPreferencesKey("ten_days")
        val tempPalette = stringPreferencesKey("temp_palette")
        val iconSet = stringPreferencesKey("icon_set")
        val forecastModel = stringPreferencesKey("forecast_model")
        val weatherBackground = booleanPreferencesKey("weather_background")
        val widgetWeatherBackground = booleanPreferencesKey("widget_weather_background")
        val darkStyle = stringPreferencesKey("dark_style")
        val hiddenCards = stringSetPreferencesKey("hidden_cards")
        val dismissedAlerts = stringSetPreferencesKey("dismissed_alerts")
        val hiddenSignals = stringSetPreferencesKey("hidden_signals")
        val glanceChart = stringPreferencesKey("glance_chart")
        val widgetPlace = stringPreferencesKey("widget_place")
        val places = stringPreferencesKey("saved_places")
        val lastLocation = stringPreferencesKey("last_location")
        val notifiedAlerts = stringSetPreferencesKey("notified_alerts")
    }

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            units = p[Keys.units]?.let { runCatching { UnitSystem.valueOf(it) }.getOrNull() } ?: UnitSystem.Metric,
            theme = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.System,
            refreshMinutes = p[Keys.refresh] ?: 30,
            alertNotifications = p[Keys.alertNotifications] ?: true,
            cardOrder = HomeCard.parse(p[Keys.cardOrder]),
            tenDays = p[Keys.tenDays] ?: false,
            tempPalette = p[Keys.tempPalette]?.let { runCatching { TempPalette.valueOf(it) }.getOrNull() } ?: TempPalette.Current,
            iconSet = p[Keys.iconSet]?.let { runCatching { IconSet.valueOf(it) }.getOrNull() } ?: IconSet.Soft,
            forecastModel = p[Keys.forecastModel]?.let { runCatching { ForecastModel.valueOf(it) }.getOrNull() } ?: ForecastModel.Best,
            weatherBackground = p[Keys.weatherBackground] ?: true,
            widgetWeatherBackground = p[Keys.widgetWeatherBackground] ?: true,
            darkStyle = p[Keys.darkStyle]?.let { runCatching { DarkStyle.valueOf(it) }.getOrNull() } ?: DarkStyle.Black,
            hiddenCards = HomeCard.parseSet(p[Keys.hiddenCards]),
            dismissedAlerts = p[Keys.dismissedAlerts].orEmpty(),
            hiddenSignals = Signal.alerts.filter { it.name in p[Keys.hiddenSignals].orEmpty() }.toSet(),
            glanceChart = p[Keys.glanceChart]?.let { runCatching { GlanceChart.valueOf(it) }.getOrNull() } ?: GlanceChart.Auto,
            widgetPlaceId = p[Keys.widgetPlace],
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setUnits(units: UnitSystem) = store.edit { it[Keys.units] = units.name }
    suspend fun setTheme(theme: ThemeMode) = store.edit { it[Keys.theme] = theme.name }
    suspend fun setRefreshMinutes(minutes: Int) = store.edit { it[Keys.refresh] = minutes }
    suspend fun setAlertNotifications(on: Boolean) = store.edit { it[Keys.alertNotifications] = on }

    suspend fun setCardOrder(order: List<HomeCard>) = store.edit { it[Keys.cardOrder] = order.joinToString(",") { c -> c.name } }

    suspend fun setTempPalette(palette: TempPalette) = store.edit { it[Keys.tempPalette] = palette.name }
    suspend fun setIconSet(set: IconSet) = store.edit { it[Keys.iconSet] = set.name }
    suspend fun setWeatherBackground(on: Boolean) = store.edit { it[Keys.weatherBackground] = on }
    suspend fun setWidgetWeatherBackground(on: Boolean) = store.edit { it[Keys.widgetWeatherBackground] = on }
    suspend fun setDarkStyle(style: DarkStyle) = store.edit { it[Keys.darkStyle] = style.name }
    suspend fun setForecastModel(model: ForecastModel) = store.edit { it[Keys.forecastModel] = model.name }
    suspend fun setTenDays(on: Boolean) = store.edit { it[Keys.tenDays] = on }

    suspend fun setCardHidden(card: HomeCard, hidden: Boolean) = store.edit { p ->
        val old = p[Keys.hiddenCards].orEmpty()
        p[Keys.hiddenCards] = if (hidden) old + card.name else old - card.name
    }

    suspend fun setHiddenSignals(signals: Set<Signal>) = store.edit { it[Keys.hiddenSignals] = signals.map { s -> s.name }.toSet() }

    suspend fun setGlanceChart(chart: GlanceChart) = store.edit { it[Keys.glanceChart] = chart.name }

    suspend fun setWidgetPlace(id: String?) = store.edit { if (id == null) it.remove(Keys.widgetPlace) else it[Keys.widgetPlace] = id }

    suspend fun dismissAlerts(ids: Collection<String>) = store.edit { p ->
        p[Keys.dismissedAlerts] = (p[Keys.dismissedAlerts].orEmpty() + ids).toList().takeLast(100).toSet()
    }

    suspend fun restoreAlerts(ids: Collection<String>) = store.edit { p ->
        p[Keys.dismissedAlerts] = p[Keys.dismissedAlerts].orEmpty() - ids.toSet()
    }

    private val placeList = ListSerializer(Place.serializer())

    private fun decodePlaces(p: Preferences): List<Place> =
        p[Keys.places]?.let { runCatching { AppJson.decodeFromString(placeList, it) }.getOrNull() }.orEmpty()

    val savedPlaces: Flow<List<Place>> = store.data.map(::decodePlaces)

    suspend fun setSavedPlaces(places: List<Place>) =
        store.edit { it[Keys.places] = AppJson.encodeToString(placeList, places) }

    suspend fun addPlace(place: Place) = store.edit { p ->
        val list = decodePlaces(p)
        if (list.none { it.id == place.id }) p[Keys.places] = AppJson.encodeToString(placeList, list + place)
    }

    suspend fun removePlace(id: String) = store.edit { p ->
        p[Keys.places] = AppJson.encodeToString(placeList, decodePlaces(p).filterNot { it.id == id })
    }

    /** The last resolved device location, used by widgets when a fresh fix is not available. */
    val lastLocation: Flow<Place?> = store.data.map { p ->
        p[Keys.lastLocation]?.let { runCatching { AppJson.decodeFromString(Place.serializer(), it) }.getOrNull() }
    }

    /** The city chosen for widgets, or null when they follow the location or the city was deleted. */
    suspend fun chosenWidgetPlace(): Place? = current().widgetPlaceId?.let { id -> savedPlaces.first().find { it.id == id } }

    suspend fun setLastLocation(place: Place) =
        store.edit { it[Keys.lastLocation] = AppJson.encodeToString(Place.serializer(), place) }

    /** Marks alerts as notified; returns the ones that were new. */
    suspend fun markNotified(ids: Collection<String>): Set<String> {
        var fresh = emptySet<String>()
        store.edit { p ->
            val old = p[Keys.notifiedAlerts].orEmpty()
            fresh = ids.toSet() - old
            // Keep the set bounded: remember only currently active alerts plus the new ones.
            p[Keys.notifiedAlerts] = (old.intersect(ids.toSet()) + fresh).take(200).toSet()
        }
        return fresh
    }
}
