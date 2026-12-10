package com.example.travelsmartmenu.domain

/** A building block of dish names, loaded from the name_part table. */
data class NamePart(
    val term: String,
    val kind: PartKind,
    val meaning: String,
    val flavours: FlavourProfile,
    val allergens: Set<Allergen>,
    val diet: Set<DietTag>,
    val regionHint: String?,
    val category: DishCategory?,
    /** Romanian meaning, when translated. */
    val meaningRo: String? = null,
)

/** Explanation of a dish name built from its parts. */
data class Breakdown(
    /** Segments in reading order: a part, or a character the dictionary does not know. */
    val segments: List<Segment>,
    /** Share of the name's characters that were explained, 0..1. */
    val coverage: Float,
    /** Short English description, e.g. "Shredded beef, dry-fried until slightly crisp, with chilies". */
    val summary: String,
    /** The same description in Romanian. */
    val summaryRo: String = summary,
    val flavours: FlavourProfile,
    val allergens: Set<Allergen>,
    val diet: Set<DietTag>,
    val regionHint: String?,
    val category: DishCategory?,
) {
    sealed interface Segment {
        data class Known(val part: NamePart) : Segment
        data class Unknown(val text: String) : Segment
    }

    val parts: List<NamePart> get() = segments.filterIsInstance<Segment.Known>().map { it.part }
}

/**
 * Explains any dish name from a dictionary of parts (cooking method, flavour, ingredient, cut, dish form...).
 * Segmentation picks the split that explains the most characters, then the one with the fewest (longest) parts.
 */
class NameBreakdown(parts: Collection<NamePart>) {
    private val byTerm: Map<String, NamePart> = parts.associateBy { it.term }
    private val maxLen = parts.maxOfOrNull { it.term.length } ?: 1

    fun explain(key: String): Breakdown {
        val segments = segment(key)
        val known = segments.filterIsInstance<Breakdown.Segment.Known>().map { it.part }
        val coveredChars = known.sumOf { it.term.length }
        val meaningful = known.filter { it.kind != PartKind.STYLE && it.kind != PartKind.HEADER }

        return Breakdown(
            segments = segments,
            coverage = if (key.isEmpty()) 0f else coveredChars.toFloat() / key.length,
            summary = summarise(meaningful, romanian = false),
            summaryRo = summarise(meaningful, romanian = true),
            flavours = FlavourProfile.sum(meaningful.map { it.flavours }),
            allergens = meaningful.flatMap { it.allergens }.toSet(),
            diet = meaningful.flatMap { it.diet }.toSet(),
            regionHint = meaningful.firstOrNull { it.kind == PartKind.REGION }?.regionHint
                ?: meaningful.firstNotNullOfOrNull { it.regionHint },
            category = categoryOf(meaningful),
        )
    }

    /** Dynamic programming over positions: best[i] = (chars covered, -parts used) for key[i..]. */
    internal fun segment(key: String): List<Breakdown.Segment> {
        val n = key.length
        val covered = IntArray(n + 1)
        val count = IntArray(n + 1)
        val take = IntArray(n + 1) // length of the part taken at i, 0 = skip one unknown character
        for (i in n - 1 downTo 0) {
            covered[i] = covered[i + 1]
            count[i] = count[i + 1] + 1
            take[i] = 0
            for (len in minOf(maxLen, n - i) downTo 1) {
                if (key.substring(i, i + len) !in byTerm) continue
                val c = covered[i + len] + len
                val k = count[i + len] + 1
                if (c > covered[i] || (c == covered[i] && k < count[i])) {
                    covered[i] = c
                    count[i] = k
                    take[i] = len
                }
            }
        }
        val segments = mutableListOf<Breakdown.Segment>()
        val unknown = StringBuilder()
        var i = 0
        while (i < n) {
            val len = take[i]
            if (len == 0) {
                unknown.append(key[i])
                i++
            } else {
                if (unknown.isNotEmpty()) {
                    segments += Breakdown.Segment.Unknown(unknown.toString())
                    unknown.clear()
                }
                segments += Breakdown.Segment.Known(byTerm.getValue(key.substring(i, i + len)))
                i += len
            }
        }
        if (unknown.isNotEmpty()) segments += Breakdown.Segment.Unknown(unknown.toString())
        return segments
    }

    private fun categoryOf(parts: List<NamePart>): DishCategory? {
        parts.lastOrNull { it.kind == PartKind.FORM && it.category != null }?.let { return it.category }
        val fromIngredients = parts.filter { it.kind == PartKind.INGREDIENT }.mapNotNull { it.category }
        for (preferred in INGREDIENT_PRIORITY) if (preferred in fromIngredients) return preferred
        return parts.firstNotNullOfOrNull { it.category }
    }

    /** "Shredded beef with green peppers · dry-fried until slightly crisp" */
    /** Romanian puts the cut after the ingredients ("vită în fâșii"), English before ("Shredded beef"). */
    private fun summarise(parts: List<NamePart>, romanian: Boolean): String {
        fun NamePart.text() = if (romanian) meaningRo ?: meaning else meaning
        val cut = parts.lastOrNull { it.kind == PartKind.CUT }?.text()
        val ingredients = parts.filter { it.kind == PartKind.INGREDIENT }.map { it.text() }.distinct()
        val form = parts.lastOrNull { it.kind == PartKind.FORM }?.text()
        val how = parts.filter { it.kind == PartKind.METHOD || it.kind == PartKind.FLAVOUR }.map { it.text() }
        val region = parts.firstOrNull { it.kind == PartKind.REGION }?.text()

        val main = buildString {
            if (!romanian && cut != null && ingredients.isNotEmpty()) append(cut).append(' ')
            when (ingredients.size) {
                0 -> {}
                1 -> append(ingredients[0])
                else -> append(ingredients.dropLast(1).joinToString(", "))
                    .append(if (romanian) " și " else " and ").append(ingredients.last())
            }
            if (romanian && cut != null && ingredients.isNotEmpty()) append(' ').append(cut)
            if (form != null) {
                if (isNotEmpty()) append(" · ")
                append(form)
            }
        }
        return listOfNotNull(main.ifBlank { null }, *how.toTypedArray(), region)
            .joinToString(" · ")
            .replaceFirstChar { it.uppercase() }
    }

    companion object {
        private val INGREDIENT_PRIORITY = listOf(
            DishCategory.SEAFOOD, DishCategory.MEAT, DishCategory.POULTRY, DishCategory.TOFU,
            DishCategory.VEGETABLE, DishCategory.NOODLES, DishCategory.RICE,
        )
    }
}
