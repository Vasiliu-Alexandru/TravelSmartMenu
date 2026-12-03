package com.example.travelsmartmenu.domain

/**
 * Text normalisation shared by the database and the scanner.
 * Must stay in sync with normalise() in tools/build_dishes_db.py.
 */
class ChineseText(private val traditionalToSimplified: Map<Char, Char>) {

    /** Simplified characters, no bracketed notes, only Chinese characters and lowercase ASCII letters/digits. */
    fun normalise(text: String): String {
        val withoutBrackets = BRACKETS.replace(text, "")
        val out = StringBuilder(withoutBrackets.length)
        for (raw in withoutBrackets) {
            val ch = traditionalToSimplified[raw] ?: raw
            when {
                isHan(ch) -> out.append(ch)
                ch.code < 128 && ch.isLetterOrDigit() -> out.append(ch.lowercaseChar())
            }
        }
        return out.toString()
    }

    fun toSimplified(text: String): String =
        buildString(text.length) { for (c in text) append(traditionalToSimplified[c] ?: c) }

    companion object {
        private val BRACKETS = Regex("[（(【\\[〔][^）)】\\]〕]*[）)】\\]〕]")

        fun isHan(ch: Char): Boolean = ch in '㐀'..'鿿'

        fun hanCount(text: String): Int = text.count(::isHan)

        /** The asset t2s.txt is a flat string of pairs: traditional, simplified, traditional, ... */
        fun fromPairs(pairs: String): ChineseText {
            val map = HashMap<Char, Char>(pairs.length / 2)
            var i = 0
            while (i + 1 < pairs.length) {
                map[pairs[i]] = pairs[i + 1]
                i += 2
            }
            return ChineseText(map)
        }

        val NO_CONVERSION = ChineseText(emptyMap())
    }
}
