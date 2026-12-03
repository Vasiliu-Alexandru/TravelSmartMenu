package com.example.travelsmartmenu.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.travelsmartmenu.data.AppContainer
import com.example.travelsmartmenu.data.LocationState
import com.example.travelsmartmenu.data.Region
import com.example.travelsmartmenu.data.prefs.UserSettings
import com.example.travelsmartmenu.domain.Allergen
import com.example.travelsmartmenu.domain.DietRule
import com.example.travelsmartmenu.domain.Flavour
import com.example.travelsmartmenu.domain.TasteProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val taste: TasteProfile = TasteProfile(),
    val settings: UserSettings = UserSettings(),
    val regions: List<Region> = emptyList(),
    val location: LocationState = LocationState.Unknown,
)

class ProfileViewModel(private val container: AppContainer) : ViewModel() {
    private val regions = MutableStateFlow<List<Region>>(emptyList())

    val state: StateFlow<ProfileUiState> = combine(
        container.preferences.taste, container.preferences.settings, regions, container.location.state,
    ) { taste, settings, regions, location -> ProfileUiState(taste, settings, regions, location) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    init {
        viewModelScope.launch { regions.value = container.dishes.regions().values.sortedBy { it.nameEn } }
    }

    private fun updateTaste(transform: (TasteProfile) -> TasteProfile) {
        viewModelScope.launch { container.preferences.saveTaste(transform(container.preferences.currentTaste())) }
    }

    fun setLike(flavour: Flavour, value: Float) = updateTaste { it.copy(likes = it.likes + (flavour to value)) }
    fun setSpiceLimit(v: Int) = updateTaste { it.copy(spiceLimit = v) }
    fun setNumbingLimit(v: Int) = updateTaste { it.copy(numbingLimit = v) }
    fun toggleAllergen(a: Allergen) = updateTaste { it.copy(allergens = it.allergens.toggle(a)) }
    fun toggleDiet(d: DietRule) = updateTaste { it.copy(dietRules = it.dietRules.toggle(d)) }

    fun setLanguage(language: String) = viewModelScope.launch { container.preferences.setLanguage(language) }
    fun setTailor(on: Boolean) = viewModelScope.launch { container.preferences.setTailorToProvince(on) }
    fun setManualProvince(code: String?) = viewModelScope.launch { container.preferences.setManualProvince(code) }
    fun refreshLocation() = viewModelScope.launch { container.location.refresh() }

    private fun <T> Set<T>.toggle(item: T) = if (item in this) this - item else this + item
}
