package com.example.travelsmartmenu.ui.dish

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.travelsmartmenu.data.AppContainer
import com.example.travelsmartmenu.data.Dish
import com.example.travelsmartmenu.data.Region
import com.example.travelsmartmenu.data.Variation
import com.example.travelsmartmenu.domain.Breakdown
import com.example.travelsmartmenu.domain.DishFacts
import com.example.travelsmartmenu.domain.Match
import com.example.travelsmartmenu.domain.MenuLine
import com.example.travelsmartmenu.domain.Recommendation
import com.example.travelsmartmenu.domain.TasteScorer
import com.example.travelsmartmenu.ui.common.effectiveProvince
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DishDetailUiState(
    val loading: Boolean = true,
    val dish: Dish? = null,
    /** The menu line this page was opened from, if any. */
    val line: MenuLine? = null,
    val match: Match? = null,
    val variations: List<Variation> = emptyList(),
    val regions: Map<String, Region> = emptyMap(),
    /** Province the user is in (GPS / chosen / where the menu was scanned). */
    val province: String? = null,
    /** Regional version currently shown; null = the general description. */
    val selected: Variation? = null,
    val facts: DishFacts? = null,
    val recommendation: Recommendation? = null,
    /** Score of the usual dish (no regional version), to show how much a version changes it. */
    val usualScore: Int? = null,
) {
    val breakdown: Breakdown? get() = match?.breakdown
    val title: String get() = dish?.nameEn ?: breakdown?.summary?.ifBlank { null } ?: line?.original.orEmpty()
    val titleRo: String get() = dish?.let { it.ro?.name ?: it.nameEn } ?: breakdown?.summaryRo?.ifBlank { null } ?: line?.original.orEmpty()
}

class DishDetailViewModel(handle: SavedStateHandle, private val container: AppContainer) : ViewModel() {
    private val dishId: Int? = handle.get<Int>("dishId")?.takeIf { it >= 0 }
    private val lineIndex: Int? = handle.get<Int>("line")?.takeIf { it >= 0 }

    private val base = MutableStateFlow(DishDetailUiState())
    private val selectedKey = MutableStateFlow<String?>(null)
    private var userPicked = false

    val state: StateFlow<DishDetailUiState> = combine(base, selectedKey, container.preferences.taste) { s, key, taste ->
        if (s.loading) return@combine s
        val selected = s.variations.firstOrNull { it.key == key }
        val facts = when {
            s.dish != null && s.match != null -> container.dishes.factsFor(s.match, s.dish, selected)
            s.dish != null -> selected?.facts(s.dish) ?: s.dish.facts()
            s.match != null -> container.dishes.factsFor(s.match, null, null)
            else -> null
        }
        val usual = when {
            s.dish != null && s.match != null -> container.dishes.factsFor(s.match, s.dish, null)
            s.dish != null -> s.dish.facts()
            else -> null
        }
        s.copy(
            selected = selected, facts = facts, recommendation = facts?.let { TasteScorer.score(it, taste) },
            usualScore = usual?.let { TasteScorer.score(it, taste).score },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DishDetailUiState())

    init {
        viewModelScope.launch {
            val scan = container.scanSession.result.value
            val understood = lineIndex?.let { scan?.lines?.getOrNull(it) }
            val id = dishId ?: understood?.match?.dishId
            val dish = id?.let { container.dishes.dish(it) }
            val variations = dish?.let { container.dishes.variations(it.id) }.orEmpty()
            val settings = container.preferences.settings.first()
            val province = scan?.provinceCode.takeIf { understood != null }
                ?: effectiveProvince(container.location.state.value, settings.manualProvince)
            // Local version first, when "tailor to province" is on.
            val sorted = variations.sortedByDescending { it.regionCode == province }
            base.value = DishDetailUiState(
                loading = false,
                dish = dish,
                line = understood?.line,
                match = understood?.match,
                variations = sorted,
                regions = container.dishes.regions(),
                province = province,
            )
            if (!userPicked && settings.tailorToProvince) {
                selectedKey.value = sorted.firstOrNull { it.regionCode == province }?.key
            }
        }
    }

    /** The scanned-menu line this page shows, for "I ate this". */
    fun lineIndexArg(): Int? = lineIndex

    /** Shows a regional version (tap again to go back to the general description). */
    fun select(variation: Variation?) {
        userPicked = true
        selectedKey.value = if (selectedKey.value == variation?.key) null else variation?.key
    }
}

/** Identifies a variation (a region can have several, e.g. two Beijing roast-duck styles). */
val Variation.key: String get() = "$regionCode:$title"
