package com.example.travelsmartmenu.data

import android.content.Context
import com.example.travelsmartmenu.data.dishes.DishDao
import com.example.travelsmartmenu.data.dishes.DishEntity
import com.example.travelsmartmenu.data.dishes.RegionEntity
import com.example.travelsmartmenu.data.dishes.VariationEntity
import com.example.travelsmartmenu.domain.Allergen
import com.example.travelsmartmenu.domain.Breakdown
import com.example.travelsmartmenu.domain.ChineseText
import com.example.travelsmartmenu.domain.DietTag
import com.example.travelsmartmenu.domain.DishCategory
import com.example.travelsmartmenu.domain.DishFacts
import com.example.travelsmartmenu.domain.DishKnowledge
import com.example.travelsmartmenu.domain.FlavourProfile
import com.example.travelsmartmenu.domain.Match
import com.example.travelsmartmenu.domain.NamePart
import com.example.travelsmartmenu.domain.PartKind
import com.example.travelsmartmenu.domain.parseCodes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A dish from the database with what the UI needs. */
data class Dish(
    val id: Int,
    val nameZh: String,
    val nameEn: String,
    val pinyin: String,
    val category: DishCategory?,
    val curated: Boolean,
    val overview: String?,
    val history: String?,
    val ingredients: List<String>,
    val flavours: FlavourProfile,
    val allergens: Set<Allergen>,
    val diet: Set<DietTag>,
    val originRegion: String?,
    val source: String,
    /** Romanian text for reviewed dishes; null when not translated. */
    val ro: DishRo? = null,
) {
    fun facts(confidence: Float = if (curated) 1f else 0.6f) =
        DishFacts(flavours, allergens, diet, confidence, curated)
}

data class Variation(
    val regionCode: String,
    val localNameZh: String?,
    val title: String,
    val description: String,
    val flavours: FlavourProfile,
    /** Null = same as the dish. */
    val allergens: Set<Allergen>?,
    val diet: Set<DietTag>?,
    val titleRo: String? = null,
    val descriptionRo: String? = null,
) {
    fun facts(dish: Dish) = DishFacts(flavours, allergens ?: dish.allergens, diet ?: dish.diet, 1f, true)
}

data class DishRo(val name: String, val overview: String?, val history: String?, val ingredients: List<String>)

data class Region(val code: String, val nameEn: String, val nameZh: String, val cuisine: String)

/**
 * Read access to the bundled dish database (the app's offline backend for dish knowledge).
 * The name index used for matching menus is loaded into memory once, on a background thread.
 */
class DishRepository(private val context: Context, private val dao: DishDao) {
    private val mutex = Mutex()
    private var knowledge: DishKnowledge? = null
    private var regions: Map<String, Region>? = null

    /** Romanian text (assets/ro.json, built by tools/build_ro_json.py). Read on first use, on a background thread. */
    private val romanian: RomanianText by lazy {
        RomanianText.parse(context.assets.open("ro.json").bufferedReader().readText())
    }

    suspend fun knowledge(): DishKnowledge = mutex.withLock {
        knowledge ?: withContext(Dispatchers.IO) {
            val text = ChineseText.fromPairs(context.assets.open("t2s.txt").bufferedReader().readText())
            val aliases = dao.allAliases().associate { it.name to it.dishId }
            val parts = dao.allNameParts().map {
                NamePart(
                    term = it.term,
                    kind = PartKind.valueOf(it.kind),
                    meaning = it.meaning,
                    meaningRo = romanian.parts[it.term],
                    flavours = FlavourProfile.parse(it.flavours),
                    allergens = parseCodes(it.allergens),
                    diet = parseCodes(it.diet),
                    regionHint = it.regionHint,
                    category = DishCategory.of(it.category),
                )
            }
            val curated = dao.curatedIds().toSet()
            DishKnowledge(text, aliases, curated, parts)
        }.also { knowledge = it }
    }

    suspend fun regions(): Map<String, Region> = regions ?: withContext(Dispatchers.IO) {
        dao.allRegions().associate { it.code to it.toRegion() }
    }.also { regions = it }

    suspend fun dish(id: Int): Dish? = withContext(Dispatchers.IO) { dao.dish(id)?.toDish() }

    suspend fun dishes(ids: Collection<Int>): Map<Int, Dish> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) emptyMap() else dao.dishes(ids.toList()).associate { it.id to it.toDish() }
    }

    suspend fun variations(dishId: Int): List<Variation> = withContext(Dispatchers.IO) {
        val dishZh = dao.dish(dishId)?.nameZh
        val seen = HashMap<String, Int>()
        dao.variations(dishId).sortedBy { it.id }.map { entity ->
            val n = seen.merge(entity.regionCode, 1, Int::plus)!! - 1
            val ro = dishZh?.let { romanian.dishes[it]?.variations?.get("${entity.regionCode}#$n") }
            entity.toVariation().copy(titleRo = ro?.first, descriptionRo = ro?.second)
        }
    }

    suspend fun search(query: String): List<Dish> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return@withContext emptyList()
        val simplified = knowledge().text.toSimplified(q)
        dao.search(simplified, simplified.replace(" ", "")).map { it.toDish() }
    }

    /** Dishes from a region: reviewed dishes from there, plus dishes with a regional version there. */
    suspend fun dishesOfRegion(code: String): List<Dish> = withContext(Dispatchers.IO) {
        (dao.curatedFromRegion(code) + dao.dishesWithVariationIn(code)).distinctBy { it.id }.map { it.toDish() }
    }

    /** Facts for scoring a scanned line: the matched dish (or its local version), else the name breakdown. */
    fun factsFor(match: Match, dish: Dish?, localVariation: Variation?): DishFacts {
        if (dish != null && (dish.curated || match.breakdown.flavours.isEmpty)) {
            val base = localVariation?.facts(dish) ?: dish.facts()
            return base.copy(confidence = base.confidence * match.confidence.coerceAtLeast(0.7f))
        }
        val b: Breakdown = match.breakdown
        return DishFacts(b.flavours, b.allergens, b.diet, match.confidence, curated = false)
    }

    private fun DishEntity.toDish() = Dish(
        ro = romanian.dishes[nameZh]?.let { DishRo(it.name, it.overview, it.history, it.ingredients) },
        id = id,
        nameZh = nameZh,
        nameEn = nameEn,
        pinyin = pinyin,
        category = DishCategory.of(category),
        curated = curated,
        overview = overview,
        history = history,
        ingredients = ingredients?.split(", ")?.filter { it.isNotBlank() }.orEmpty(),
        flavours = FlavourProfile.parse(flavours),
        allergens = parseCodes(allergens),
        diet = parseCodes(diet),
        originRegion = originRegion,
        source = source,
    )

    private fun VariationEntity.toVariation() = Variation(
        regionCode = regionCode,
        localNameZh = localNameZh,
        title = title,
        description = description,
        flavours = FlavourProfile.parse(flavours),
        allergens = allergens?.let { parseCodes<Allergen>(it) },
        diet = diet?.let { parseCodes<DietTag>(it) },
    )

    private fun RegionEntity.toRegion() = Region(code, nameEn, nameZh, cuisineEn)
}
