package com.example.travelsmartmenu.domain

/** How a menu line was understood. */
enum class MatchType {
    /** The name is a known dish. */
    EXACT,

    /** A known dish name appears inside the line (e.g. 招牌宫保鸡丁饭 -> 宫保鸡丁). */
    CONTAINS,

    /** A known dish with nearly the same name (usually a misread character). */
    CLOSE,

    /** Not a known dish, explained from the parts of its name. */
    BREAKDOWN,

    /** Not enough of the name could be explained. */
    UNKNOWN,
}

data class Match(
    val type: MatchType,
    val dishId: Int?,
    /** The alias that matched, for CONTAINS / CLOSE. */
    val matchedName: String?,
    /** Explanation of the whole line from its parts (always computed). */
    val breakdown: Breakdown,
) {
    /** How much the dish information can be trusted for this line, 0..1. */
    val confidence: Float
        get() = when (type) {
            MatchType.EXACT -> 1f
            MatchType.CONTAINS -> 0.85f
            MatchType.CLOSE -> 0.7f
            MatchType.BREAKDOWN -> (0.3f + 0.4f * breakdown.coverage).coerceAtMost(0.65f)
            MatchType.UNKNOWN -> 0.15f
        }
}

/**
 * Finds the dish for a normalised menu line. Everything is in memory: a few thousand names
 * plus a character-bigram index, so a whole menu is matched in milliseconds.
 */
class DishMatcher(
    /** Normalised name -> dish id. */
    private val aliases: Map<String, Int>,
    /** Dishes with full, reviewed content (short names of these may match inside longer lines). */
    private val curatedIds: Set<Int>,
    private val breakdown: NameBreakdown,
    /** Normalised STYLE terms (招牌, 大份 ...) that can be stripped before looking up a name. */
    private val decorations: Set<String>,
) {
    private val byLength: List<Pair<String, Int>> =
        aliases.entries.map { it.key to it.value }.sortedByDescending { it.first.length }

    private val bigramIndex: Map<String, List<String>> = buildMap<String, MutableList<String>> {
        for (name in aliases.keys) for (bg in bigrams(name)) getOrPut(bg) { mutableListOf() }.add(name)
    }

    fun match(rawKey: String): Match {
        val key = canonical(rawKey)
        val explanation = breakdown.explain(key)

        aliases[key]?.let { return Match(MatchType.EXACT, it, key, explanation) }

        val stripped = stripDecorations(key)
        if (stripped != key) aliases[stripped]?.let { return Match(MatchType.EXACT, it, stripped, explanation) }

        containedDish(stripped)?.let { (name, id) -> return Match(MatchType.CONTAINS, id, name, explanation) }

        // A near miss is only taken for names the dictionary cannot fully explain (a misread character).
        // A name that makes complete sense (牛肉炒饭) is a different dish, not a typo of 腊肉炒饭.
        if (explanation.coverage < 1f) {
            closestDish(stripped)?.let { (name, id) -> return Match(MatchType.CLOSE, id, name, explanation) }
        }

        val type = if (explanation.coverage >= 0.5f && explanation.parts.any { it.kind != PartKind.STYLE }) {
            MatchType.BREAKDOWN
        } else {
            MatchType.UNKNOWN
        }
        return Match(type, null, null, explanation)
    }

    /** Removes marketing words and portion sizes at the start or end: 招牌, 秘制, 大份, (例) ... */
    internal fun stripDecorations(key: String): String {
        var s = key
        var changed = true
        while (changed && s.length > 2) {
            changed = false
            for (d in decorations) {
                if (s.length - d.length < 2) continue
                if (s.startsWith(d)) { s = s.removePrefix(d); changed = true }
                else if (s.endsWith(d)) { s = s.removeSuffix(d); changed = true }
            }
        }
        return s
    }

    private fun containedDish(key: String): Pair<String, Int>? {
        for ((name, id) in byLength) {
            if (name.length >= key.length) continue
            val longEnough = name.length >= 3 || (name.length == 2 && id in curatedIds)
            if (longEnough && key.contains(name)) return name to id
        }
        return null
    }

    /** Dice similarity on character bigrams; tolerates one or two misread characters. */
    private fun closestDish(key: String): Pair<String, Int>? {
        if (key.length < 3) return null
        val mine = bigrams(key)
        val candidates = mine.flatMap { bigramIndex[it].orEmpty() }.toSet()
        var best: String? = null
        var bestScore = 0f
        for (name in candidates) {
            if (kotlin.math.abs(name.length - key.length) > 1) continue
            if (editDistance(key, name) > if (key.length <= 6) 1 else 2) continue
            val theirs = bigrams(name)
            val shared = mine.count { it in theirs }
            val score = 2f * shared / (mine.size + theirs.size)
            if (score > bestScore) {
                bestScore = score
                best = name
            }
        }
        return best?.takeIf { bestScore >= MIN_SIMILARITY }?.let { it to aliases.getValue(it) }
    }

    companion object {
        const val MIN_SIMILARITY = 0.6f

        /** Common menu spellings of the same thing (官保 is everywhere; 旦 is shorthand for 蛋). */
        private val VARIANTS = listOf(
            "官保" to "宫保", "蕃茄" to "番茄", "什景" to "什锦", "旦" to "蛋", "汶" to "炆",
            "鸡翼" to "鸡翅", "粟米" to "玉米", "薯仔" to "土豆",
        )

        fun canonical(key: String): String = VARIANTS.fold(key) { s, (from, to) -> s.replace(from, to) }

        fun editDistance(a: String, b: String): Int {
            var prev = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val cur = IntArray(b.length + 1)
                cur[0] = i
                for (j in 1..b.length) {
                    cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                }
                prev = cur
            }
            return prev[b.length]
        }

        fun bigrams(s: String): List<String> =
            if (s.length < 2) listOf(s) else (0 until s.length - 1).map { s.substring(it, it + 2) }
    }
}
