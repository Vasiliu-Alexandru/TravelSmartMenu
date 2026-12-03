package com.example.travelsmartmenu.domain

/** A menu line and what the app understood from it. */
data class UnderstoodLine(val line: MenuLine, val match: Match)

/**
 * The in-memory part of the offline backend: everything needed to turn recognised menu text
 * into dishes. Built once from the bundled database (see DishRepository).
 */
class DishKnowledge(
    val text: ChineseText,
    aliases: Map<String, Int>,
    curatedIds: Set<Int>,
    parts: List<NamePart>,
) {
    val breakdown = NameBreakdown(parts.filter { it.kind != PartKind.HEADER })

    val cleaner = MenuLineCleaner(
        text = text,
        headers = parts.filter { it.kind == PartKind.HEADER }.map { it.term }.toSet(),
    )

    val matcher = DishMatcher(
        aliases = aliases,
        curatedIds = curatedIds,
        breakdown = breakdown,
        decorations = parts
            .filter { it.kind == PartKind.STYLE && it.term.length >= 2 && it.term !in MEANINGFUL_STYLES }
            .map { it.term }
            .toSet(),
    )

    /** Recognised text lines -> dish candidates with matches, in menu order. */
    fun understand(rawLines: List<String>): List<UnderstoodLine> =
        cleaner.clean(rawLines).map { UnderstoodLine(it, matcher.match(it.key)) }

    /** For typed or handwritten search: match a single name. */
    fun understandName(name: String): UnderstoodLine? {
        val key = text.normalise(name).filter(ChineseText::isHan)
        if (key.isEmpty()) return null
        return UnderstoodLine(MenuLine(name.trim(), key, null), matcher.match(key))
    }

    private companion object {
        /** STYLE words that change what the dish is, so they are never stripped. */
        val MEANINGFUL_STYLES = setOf("八宝", "三鲜", "什锦", "鸳鸯", "一品", "时令")
    }
}
