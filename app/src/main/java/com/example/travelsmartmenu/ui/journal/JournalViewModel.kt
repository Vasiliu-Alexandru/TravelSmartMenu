package com.example.travelsmartmenu.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.travelsmartmenu.data.AppContainer
import com.example.travelsmartmenu.data.Region
import com.example.travelsmartmenu.data.journal.JournalEntry
import com.example.travelsmartmenu.domain.ProvinceShape
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JournalUiState(
    val loading: Boolean = true,
    val entries: List<JournalEntry> = emptyList(),
    val regions: Map<String, Region> = emptyMap(),
    val shapes: List<ProvinceShape> = emptyList(),
    /** Meals per province code, for colouring the map. */
    val mealsPerProvince: Map<String, Int> = emptyMap(),
    val showMap: Boolean = false,
)

class JournalViewModel(private val container: AppContainer) : ViewModel() {
    private val static = MutableStateFlow(JournalUiState())

    val state: StateFlow<JournalUiState> = combine(static, container.journal.entries) { s, entries ->
        s.copy(
            loading = s.shapes.isEmpty(),
            entries = entries,
            mealsPerProvince = entries.mapNotNull { it.provinceCode }.groupingBy { it }.eachCount(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JournalUiState())

    init {
        viewModelScope.launch {
            val regions = container.dishes.regions()
            val shapes = container.location.shapes()
            static.update { it.copy(regions = regions, shapes = shapes) }
        }
    }

    fun showMap(show: Boolean) = static.update { it.copy(showMap = show) }

    fun delete(entry: JournalEntry) {
        viewModelScope.launch { container.journal.delete(entry) }
    }

    fun undoDelete(entry: JournalEntry) {
        viewModelScope.launch { container.journal.restore(entry) }
    }
}
