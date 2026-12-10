package com.example.travelsmartmenu.domain

/**
 * Characters text recognition often confuses on menus, fixed only in the context where the right word is clear
 * (妙 alone is a real character; 妙饭 is always a misread 炒饭). Applied to the name shown and the one matched.
 * Add a pair whenever a test menu shows a new misread.
 */
object OcrFixes {
    private val PAIRS = listOf(
        "妙饭" to "炒饭", "妙面" to "炒面", "妙粉" to "炒粉", "妙河" to "炒河",
        "主豆" to "土豆", "时蔗" to "时蔬", "南瓜讲" to "南瓜饼", "金银设头" to "金银馒头", "设头" to "馒头",
        "烙设" to "烙馍", "同南烙" to "河南烙", "莽麦" to "荞麦", "牛莠" to "牛蒡", "山植" to "山楂",
        "奈菌" to "杂菌", "竹苏" to "竹荪", "五特饮" to "五谷特饮", "窩" to "窝",
    )

    fun apply(text: String): String = PAIRS.fold(text) { s, (from, to) -> s.replace(from, to) }
}
