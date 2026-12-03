package com.example.travelsmartmenu.domain

import kotlin.math.roundToInt

/** Diet rules the user wants enforced. */
enum class DietRule(val en: String, val ro: String, val forbidden: Set<DietTag>) {
    VEGETARIAN(
        "Vegetarian", "Vegetarian",
        setOf(DietTag.PORK, DietTag.BEEF, DietTag.LAMB, DietTag.POULTRY, DietTag.FISH, DietTag.SEAFOOD,
            DietTag.OFFAL, DietTag.OTHER_MEAT),
    ),
    NO_PORK("No pork", "Fără porc", setOf(DietTag.PORK)),
    NO_BEEF("No beef", "Fără vită", setOf(DietTag.BEEF)),
    NO_SEAFOOD("No fish or seafood", "Fără pește / fructe de mare", setOf(DietTag.FISH, DietTag.SEAFOOD)),
    NO_OFFAL("No offal", "Fără organe", setOf(DietTag.OFFAL)),
    NO_ALCOHOL("No alcohol", "Fără alcool", setOf(DietTag.ALCOHOL)),
}

/** The user's tastes. Likes are -2 (avoid) .. +2 (love); limits are the most they enjoy, 0..5. */
data class TasteProfile(
    val likes: Map<Flavour, Float> = emptyMap(),
    val spiceLimit: Int = 3,
    val numbingLimit: Int = 3,
    val allergens: Set<Allergen> = emptySet(),
    val dietRules: Set<DietRule> = emptySet(),
) {
    fun like(f: Flavour): Float = likes[f] ?: 0f
}

/** Everything the scorer needs to know about one dish (or one regional version of it). */
data class DishFacts(
    val flavours: FlavourProfile,
    val allergens: Set<Allergen>,
    val diet: Set<DietTag>,
    /** 0..1: 1 for reviewed dishes, lower for names explained from their parts. */
    val confidence: Float,
    /** True when the dish has reviewed content (diet/allergen data can be relied on more). */
    val curated: Boolean,
)

sealed interface Reason {
    data class Likes(val flavour: Flavour, val love: Boolean) : Reason
    data class Dislikes(val flavour: Flavour) : Reason
    data class OverLimit(val flavour: Flavour, val level: Int, val limit: Int) : Reason
    data object Uncertain : Reason
}

data class Recommendation(
    /** 0..100, or null when there is not enough flavour information to judge. */
    val score: Int?,
    /** Why, most important first. */
    val reasons: List<Reason>,
    /** User allergens the dish usually contains. */
    val allergenHits: Set<Allergen>,
    /** Diet rules the dish breaks. */
    val dietHits: Set<DietRule>,
    /** Vegetarian was asked for, the dish is not known to contain meat, but that is not confirmed. */
    val vegetarianUnconfirmed: Boolean,
) {
    /** The dish must not be recommended: it breaks an allergen or diet rule. */
    val blocked: Boolean get() = allergenHits.isNotEmpty() || dietHits.isNotEmpty()
}

/**
 * Scores how well a dish suits the user's taste.
 *
 * score = 50 + 4 * sum(like[f] * level[f])            likes push up, "avoid" pushes down
 *            - penalty for spicy / numbing above the user's limit (grows quickly)
 * then pulled towards 50 by (1 - confidence), and clamped to 0..100.
 * Allergens and diet rules never change the score: they block the dish instead.
 */
object TasteScorer {

    fun score(facts: DishFacts, profile: TasteProfile): Recommendation {
        val allergenHits = facts.allergens intersect profile.allergens
        val dietHits = profile.dietRules.filter { rule -> facts.diet.any { it in rule.forbidden } }.toSet()
        val vegetarianUnconfirmed = DietRule.VEGETARIAN in profile.dietRules &&
            DietRule.VEGETARIAN !in dietHits && !facts.curated

        if (facts.flavours.isEmpty) {
            return Recommendation(null, listOf(Reason.Uncertain), allergenHits, dietHits, vegetarianUnconfirmed)
        }

        var raw = 0f
        val contributions = mutableListOf<Pair<Reason, Float>>()
        for (f in Flavour.entries) {
            val level = facts.flavours[f]
            if (level == 0) continue
            val like = profile.like(f)
            val c = like * level
            raw += c
            if (level >= 2 && like >= 1f) contributions += Reason.Likes(f, love = like >= 1.75f) to c
            if (level >= 2 && like <= -1f) contributions += Reason.Dislikes(f) to c
        }

        var penalty = 0f
        for ((flavour, limit) in listOf(Flavour.SPICY to profile.spiceLimit, Flavour.NUMBING to profile.numbingLimit)) {
            val over = facts.flavours[flavour] - limit
            if (over > 0) {
                val p = 12f * over + 8f * over * over // 1 over: -20, 2 over: -56, 3 over: -108
                penalty += p
                contributions += Reason.OverLimit(flavour, facts.flavours[flavour], limit) to -p
            }
        }

        val unclamped = 50f + 4f * raw - penalty
        val confidence = facts.confidence.coerceIn(0f, 1f)
        val score = (50f + (unclamped - 50f) * confidence).coerceIn(0f, 100f).roundToInt()

        val reasons = contributions
            .sortedByDescending { kotlin.math.abs(it.second) }
            .map { it.first }
            .toMutableList()
        if (confidence < 0.7f) reasons += Reason.Uncertain

        return Recommendation(score, reasons, allergenHits, dietHits, vegetarianUnconfirmed)
    }

    /**
     * Learns from a journal rating: nudges likes towards (rating 4-5) or away from (rating 1-2)
     * the dish's strongest flavours. Small steps, so one meal never flips a preference.
     */
    fun learnFromRating(profile: TasteProfile, flavours: FlavourProfile, rating: Int): TasteProfile {
        val direction = (rating - 3) / 2f // -1 .. +1
        if (direction == 0f || flavours.isEmpty) return profile
        val likes = profile.likes.toMutableMap()
        for (f in Flavour.entries) {
            val level = flavours[f]
            if (level < 2) continue
            val step = 0.25f * direction * (level / 5f)
            likes[f] = ((likes[f] ?: 0f) + step).coerceIn(-2f, 2f)
        }
        return profile.copy(likes = likes)
    }
}
