package com.example.travelsmartmenu.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.travelsmartmenu.data.AppContainer
import com.example.travelsmartmenu.data.Dish
import com.example.travelsmartmenu.data.Region
import com.example.travelsmartmenu.domain.UnderstoodLine
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val results: List<Dish> = emptyList(),
    /** Explanation of a typed Chinese name that is not (exactly) in the database. */
    val explained: UnderstoodLine? = null,
    val regions: List<Region> = emptyList(),
    val selectedRegion: Region? = null,
    val regionDishes: List<Dish> = emptyList(),
)

/** Search by Chinese (typed or handwritten), pinyin or English, or browse by region. Works offline. */
@OptIn(FlowPreview::class)
class SearchViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private val queries = MutableStateFlow("")

    init {
        viewModelScope.launch {
            _state.update { it.copy(regions = container.dishes.regions().values.sortedBy { r -> r.nameEn }) }
        }
        viewModelScope.launch {
            queries.debounce(200).collect { q -> runSearch(q) }
        }
    }

    fun onQuery(q: String) {
        _state.update { it.copy(query = q) }
        queries.value = q
    }

    fun selectRegion(region: Region?) {
        _state.update { it.copy(selectedRegion = region, regionDishes = emptyList()) }
        if (region != null) viewModelScope.launch {
            _state.update { it.copy(regionDishes = container.dishes.dishesOfRegion(region.code)) }
        }
    }

    private suspend fun runSearch(q: String) {
        if (q.isBlank()) {
            _state.update { it.copy(results = emptyList(), explained = null) }
            return
        }
        val results = container.dishes.search(q)
        val understood = container.dishes.knowledge().understandName(q)
        val exactHit = understood?.match?.dishId != null && results.any { it.id == understood.match.dishId }
        _state.update {
            it.copy(results = results, explained = understood?.takeIf { u -> !exactHit && u.match.breakdown.parts.isNotEmpty() })
        }
    }
}
