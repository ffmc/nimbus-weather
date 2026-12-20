package app.nimbus.ui.locations

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.nimbus.domain.Place
import app.nimbus.domain.WeatherBundle
import app.nimbus.graph
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchState(
    val query: String = "",
    val results: List<Place> = emptyList(),
    val searching: Boolean = false,
    val error: Boolean = false,
)

@OptIn(FlowPreview::class)
class LocationsViewModel(app: Application) : AndroidViewModel(app) {
    private val graph = app.graph

    val saved: StateFlow<List<Place>> = graph.settings.savedPlaces
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val lastLocation: StateFlow<Place?> = graph.settings.lastLocation
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private val _previews = MutableStateFlow<Map<String, WeatherBundle>>(emptyMap())
    /** Latest known weather per place id, for the temperature shown in each row. */
    val previews: StateFlow<Map<String, WeatherBundle>> = _previews.asStateFlow()

    private val query = MutableStateFlow("")

    init {
        viewModelScope.launch {
            query.debounce(300).distinctUntilChanged().collectLatest { q ->
                if (q.length < 2) {
                    _search.update { it.copy(results = emptyList(), searching = false, error = false) }
                    return@collectLatest
                }
                _search.update { it.copy(searching = true, error = false) }
                val result = runCatching { graph.repository.search(q) }
                _search.update {
                    it.copy(results = result.getOrDefault(emptyList()), searching = false, error = result.isFailure)
                }
            }
        }
        viewModelScope.launch {
            saved.collectLatest { places ->
                val last = lastLocation.value
                (listOfNotNull(last) + places).forEach { p ->
                    if (_previews.value[p.id] == null) {
                        val b = graph.repository.cached(p)
                            ?: runCatching { graph.repository.weather(p) }.getOrNull()
                        if (b != null) _previews.update { it + (p.id to b) }
                    }
                }
            }
        }
    }

    fun onQuery(q: String) {
        _search.update { it.copy(query = q) }
        query.value = q.trim()
    }

    fun add(place: Place) = viewModelScope.launch {
        graph.settings.addPlace(place)
        onQuery("")
    }

    fun remove(place: Place) = viewModelScope.launch { graph.settings.removePlace(place.id) }

    fun move(from: Int, to: Int) {
        val list = saved.value.toMutableList()
        if (from !in list.indices || to !in list.indices) return
        list.add(to, list.removeAt(from))
        viewModelScope.launch { graph.settings.setSavedPlaces(list) }
    }

    fun persistOrder(list: List<Place>) = viewModelScope.launch { graph.settings.setSavedPlaces(list) }
}
