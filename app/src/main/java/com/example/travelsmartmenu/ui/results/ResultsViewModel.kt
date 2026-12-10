package com.example.travelsmartmenu.ui.results

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.travelsmartmenu.data.AppContainer
import com.example.travelsmartmenu.data.Dish
import com.example.travelsmartmenu.data.Region
import com.example.travelsmartmenu.data.Variation
import com.example.travelsmartmenu.domain.DishCategory
import com.example.travelsmartmenu.domain.FlavourProfile
import com.example.travelsmartmenu.domain.MatchType
import com.example.travelsmartmenu.domain.Reason
import com.example.travelsmartmenu.domain.Recommendation
import com.example.travelsmartmenu.domain.TasteScorer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class ResultItem(
    /** Position of the line in the scanned menu (used for navigation). */
    val index: Int,
    val dishId: Int?,
    /** Best English name: the dish's, or a description built from the name's parts. */
    val title: String,
    val titleRo: String,
    /** As printed on the menu. */
    val printed: String,
    val price: String?,
    val category: DishCategory?,
    val matchType: MatchType,
    val flavours: FlavourProfile,
    val recommendation: Recommendation,
    /** "Sichuan version" when the dish has a regional version for where the user is. */
    val localVersion: com.example.travelsmartmenu.data.Region?,
    /** How the local version tastes compared with the usual dish, biggest differences first. */
    val localChanges: List<Pair<com.example.travelsmartmenu.domain.Flavour, Int>> = emptyList(),
)

data class ResultsFilters(
    val sortByScore: Boolean = true,
    val hideUnsuitable: Boolean = false,
    val withinLimits: Boolean = false,
    val knownOnly: Boolean = false,
)

data class ResultsUiState(
    val loading: Boolean = true,
    val items: List<ResultItem> = emptyList(),
    val totalLines: Int = 0,
    val filters: ResultsFilters = ResultsFilters(),
    val province: Region? = null,
    val tailored: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ResultsViewModel(private val container: AppContainer) : ViewModel() {
    private val filters = MutableStateFlow(ResultsFilters())

    /** Dishes and their regional versions for the current scan, loaded once per scan. */
    private var cacheKey: Any? = null
    private var dishCache: Map<Int, Dish> = emptyMap()
    private var variationCache: Map<Int, List<Variation>> = emptyMap()

    val state: StateFlow<ResultsUiState> = combine(
        container.scanSession.result,
        container.preferences.taste,
        container.preferences.settings,
        filters,
    ) { scan, taste, settings, filters -> Inputs(scan, taste, settings, filters) }
        .mapLatest { (scan, taste, settings, filters) ->
            if (scan == null) return@mapLatest ResultsUiState(loading = false, filters = filters)
            if (cacheKey !== scan) {
                val ids = scan.lines.mapNotNull { it.match.dishId }.toSet()
                dishCache = container.dishes.dishes(ids)
                variationCache = dishCache.values.filter { it.curated }.associate { it.id to container.dishes.variations(it.id) }
                cacheKey = scan
            }
            val regions = container.dishes.regions()
            val province = scan.provinceCode?.takeIf { settings.tailorToProvince }

            val all = scan.lines.mapIndexed { index, understood ->
                val match = understood.match
                val dish = match.dishId?.let { dishCache[it] }
                val local = province?.let { code -> variationCache[dish?.id].orEmpty().firstOrNull { it.regionCode == code } }
                val facts = container.dishes.factsFor(match, dish, local)
                ResultItem(
                    index = index,
                    dishId = dish?.id,
                    title = dish?.nameEn ?: match.breakdown.summary.ifBlank { understood.line.original },
                    titleRo = dish?.let { it.ro?.name ?: it.nameEn } ?: match.breakdown.summaryRo.ifBlank { understood.line.original },
                    printed = understood.line.original,
                    price = understood.line.price,
                    category = dish?.category ?: match.breakdown.category,
                    matchType = match.type,
                    flavours = facts.flavours,
                    recommendation = TasteScorer.score(facts, taste),
                    localVersion = local?.let { regions[it.regionCode] },
                    localChanges = if (local != null && dish != null) local.flavours.changesFrom(dish.flavours) else emptyList(),
                )
            }
            val shown = all
                .filter { !filters.hideUnsuitable || !it.recommendation.blocked }
                .filter { !filters.withinLimits || it.recommendation.reasons.none { r -> r is Reason.OverLimit } }
                .filter { !filters.knownOnly || it.dishId != null }
                .let { list ->
                    if (filters.sortByScore) list.sortedWith(
                        compareBy<ResultItem> { it.recommendation.blocked }
                            .thenByDescending { it.recommendation.score ?: -1 }
                    ) else list
                }
            ResultsUiState(
                loading = false,
                items = shown,
                totalLines = all.size,
                filters = filters,
                province = scan.provinceCode?.let { regions[it] },
                tailored = province != null,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ResultsUiState())

    fun setFilters(transform: (ResultsFilters) -> ResultsFilters) = filters.update(transform)

    private data class Inputs(
        val scan: com.example.travelsmartmenu.data.ScanSession.Result?,
        val taste: com.example.travelsmartmenu.domain.TasteProfile,
        val settings: com.example.travelsmartmenu.data.prefs.UserSettings,
        val filters: ResultsFilters,
    )
}
