package com.example.travelsmartmenu.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** One piece of recognised text with its position in the photo (pixels). */
data class OcrBox(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val height: Int get() = bottom - top
    val width: Int get() = right - left
    val centerY: Float get() = (top + bottom) / 2f

    /** A column of characters written top-to-bottom (traditional menus). */
    val isVertical: Boolean get() = height > width * 1.8f && (text.length >= 2 || height > width * 3)
}

/**
 * Rebuilds menu rows from text-recognition boxes.
 *
 * Text recognition groups text into blocks, which breaks on menus that space out each character
 * ("沙　姜　手　撕　鸡    68元/例"): every character becomes its own block and the order is lost.
 * Here boxes are chained left to right into rows by vertical position (tolerating a slightly tilted
 * photo), so each printed row comes back as one line with its price.
 */
object OcrLayout {
    fun rows(boxes: List<OcrBox>): List<String> {
        val usable = boxes.filter { it.text.isNotBlank() && it.height > 0 && it.width > 0 }
        val horizontal = usable.filterNot { it.isVertical }
        // Spaced-out grids sometimes come back as a tall box reading one column downwards
        // (the last character of six rows). Split those back into characters when they line up with rows.
        val firstPass = chain(horizontal)
        val (split, vertical) = usable.filter { it.isVertical }.partition { linesUpWithRows(it, firstPass) }
        val rows = if (split.isEmpty()) firstPass else chain(horizontal + split.flatMap(::characters))

        val lines = rows.flatMap { splitAtWideGaps(it) }.map { it.first to join(it.second) }
        return lines.sortedWith(compareBy({ it.first })).map { it.second } + columns(vertical)
    }

    /**
     * Vertical text: pieces of the same column (a dish name and the price under it) are joined top to bottom,
     * and columns are read right to left, as traditional menus are written.
     */
    internal fun columns(vertical: List<OcrBox>): List<String> {
        val cols = mutableListOf<MutableList<OcrBox>>()
        for (box in vertical.sortedBy { it.top }) {
            val col = cols.firstOrNull { c ->
                val last = c.last()
                val overlapX = min(last.right, box.right) - max(last.left, box.left)
                overlapX > min(last.width, box.width) * 0.5f && box.top - last.bottom < max(last.width, box.width) * 1.5f
            }
            if (col != null) col += box else cols += mutableListOf(box)
        }
        return cols.sortedByDescending { c -> c.maxOf { it.right } }
            .map { c -> c.joinToString(" ") { it.text } }
    }

    private fun chain(boxes: List<OcrBox>): List<List<OcrBox>> {
        val rows = mutableListOf<MutableList<OcrBox>>()
        for (box in boxes.sortedBy { it.left }) {
            val row = rows
                .filter { fits(it.last(), box) }
                .minByOrNull { abs(it.last().centerY - box.centerY) }
            if (row != null) row += box else rows += mutableListOf(box)
        }
        return rows
    }

    /** A vertical box cut into one box per character, evenly spaced. */
    private fun characters(box: OcrBox): List<OcrBox> {
        val chars = box.text.filterNot { it.isWhitespace() || it == '|' }
        val step = box.height.toFloat() / chars.length
        return chars.mapIndexed { i, c ->
            val top = box.top + (i * step).toInt()
            OcrBox(c.toString(), box.left, top, box.right, (top + step).toInt().coerceAtLeast(top + 1))
        }
    }

    private fun linesUpWithRows(box: OcrBox, rows: List<List<OcrBox>>): Boolean {
        val chars = characters(box)
        if (chars.size < 2) return false
        val matched = chars.count { c ->
            rows.any { row ->
                val last = row.lastOrNull { it.right <= c.left + c.width / 2 } ?: return@any false
                abs(last.centerY - c.centerY) < max(last.height, c.height) * 0.45f
            }
        }
        return matched * 2 >= chars.size
    }

    /** Same row: vertically aligned with the row's last box and not overlapping it much. */
    private fun fits(last: OcrBox, box: OcrBox): Boolean {
        val h = max(last.height, box.height).toFloat()
        val overlap = min(last.bottom, box.bottom) - max(last.top, box.top)
        val similarSize = min(last.height, box.height) * 2.2f >= max(last.height, box.height)
        return similarSize &&
            abs(last.centerY - box.centerY) < h * 0.45f &&
            overlap > 0 &&
            box.left > last.right - h * 0.5f &&
            box.left - last.right < h * MAX_GAP
    }

    /** A very wide gap means a second column, which is read as its own line. */
    private fun splitAtWideGaps(row: List<OcrBox>): List<Pair<Float, List<OcrBox>>> {
        val h = row.map { it.height }.sorted()[row.size / 2].toFloat()
        val parts = mutableListOf(mutableListOf(row.first()))
        for ((a, b) in row.zipWithNext()) {
            if (b.left - a.right > h * COLUMN_GAP) parts += mutableListOf(b) else parts.last() += b
        }
        // A piece without any Chinese (a price in its own column) stays with the name before it.
        val merged = mutableListOf<MutableList<OcrBox>>()
        for (part in parts) {
            val hasHan = part.any { b -> b.text.any { ChineseText.isHan(it) && it !in PRICE_CHARS } }
            if (!hasHan && merged.isNotEmpty()) merged.last() += part else merged += part
        }
        return merged.map { part -> part.map { it.centerY }.average().toFloat() - h / 2 to part }
    }

    private fun join(row: List<OcrBox>): String = row.joinToString(" ") { it.text.trim() }

    /** Gaps (in character heights) between boxes of one row. */
    private const val MAX_GAP = 14f
    private const val COLUMN_GAP = 6f

    /** Characters that appear in prices ("38元/例", "时价") rather than in dish names. */
    private const val PRICE_CHARS = "元块例份位只条斤两碗盘个串时价"
}
