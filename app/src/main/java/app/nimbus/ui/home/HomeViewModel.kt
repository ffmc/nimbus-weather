package app.nimbus.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.nimbus.data.Settings
import app.nimbus.domain.Place
import app.nimbus.domain.WeatherBundle
import app.nimbus.graph
import app.nimbus.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class PageState(
    val bundle: WeatherBundle? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

sealed interface CurrentLocation {
    data object Unknown : CurrentLocation
    data object NoPermission : CurrentLocation
    data object Locating : CurrentLocation
    data object Unavailable : CurrentLocation
    data class Found(val place: Place) : CurrentLocation
}

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val graph = app.graph
    private val repo = graph.repository

    val settings: StateFlow<Settings> = graph.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val saved: StateFlow<List<Place>> = graph.settings.savedPlaces
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _current = MutableStateFlow<CurrentLocation>(CurrentLocation.Unknown)
    val current: StateFlow<CurrentLocation> = _current.asStateFlow()

    private val _pages = MutableStateFlow<Map<String, PageState>>(emptyMap())
    val pages: StateFlow<Map<String, PageState>> = _pages.asStateFlow()

    init {
        viewModelScope.launch {
            settings.map { it.forecastModel }.distinctUntilChanged().drop(1).collect {
                _pages.value = emptyMap()
                onPermission(graph.location.hasPermission(), force = true)
                saved.value.forEach { load(it, force = true) }
            }
        }
    }

    /** Call on start and whenever the permission result changes. */
    fun onPermission(granted: Boolean, force: Boolean = false) {
        if (!granted) {
            _current.value = CurrentLocation.NoPermission
            return
        }
        val existing = _current.value
        if (!force && (existing is CurrentLocation.Found || existing is CurrentLocation.Locating)) return
        viewModelScope.launch {
            // Show the last known place straight away while a fresh fix is found.
            val last = graph.settings.lastLocation.first()
            if (existing !is CurrentLocation.Found && last != null) {
                _current.value = CurrentLocation.Found(last)
                repo.cached(last)?.let { setPage(last.id) { s -> s.copy(bundle = it) } }
            } else if (existing !is CurrentLocation.Found) {
                _current.value = CurrentLocation.Locating
            }
            val place = graph.location.currentPlace()
            if (place == null) {
                if (_current.value !is CurrentLocation.Found) _current.value = CurrentLocation.Unavailable
                return@launch
            }
            graph.settings.setLastLocation(place)
            _current.value = CurrentLocation.Found(place)
            load(place, force = force)
        }
    }

    fun load(place: Place, force: Boolean = false) {
        val state = _pages.value[place.id]
        if (state?.loading == true) return
        viewModelScope.launch {
            if (state?.bundle == null) repo.cached(place)?.let { cached -> setPage(place.id) { it.copy(bundle = cached) } }
            setPage(place.id) { it.copy(loading = true, error = null) }
            try {
                val bundle = repo.weather(place, force = force)
                setPage(place.id) { PageState(bundle = bundle) }
                WidgetUpdater.updateAll(getApplication())
            } catch (e: Exception) {
                val msg = if (e is IOException) "Couldn't reach the weather service." else "Something went wrong loading the forecast."
                setPage(place.id) { it.copy(loading = false, error = msg) }
            }
        }
    }

    fun refresh(place: Place?) {
        if (place == null || place.isCurrentLocation) onPermission(graph.location.hasPermission(), force = true)
        else load(place, force = true)
    }

    private fun setPage(id: String, f: (PageState) -> PageState) =
        _pages.update { it + (id to f(it[id] ?: PageState())) }
}
