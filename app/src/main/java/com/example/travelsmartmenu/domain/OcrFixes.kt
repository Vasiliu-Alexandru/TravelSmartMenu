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
        "螺蜘" to "螺蛳", "螺奶" to "螺蛳", "螺饰" to "螺蛳", "螺师" to "螺蛳", "馆饨" to "馄饨", "炒河盼" to "炒河粉",
        "柯杞" to "枸杞", "萝萄" to "萝卜", "马铃馨" to "马铃薯", "龙蔓" to "龙趸", "啤洒" to "啤酒", "烧费" to "烧卖",
        "娩卖" to "烧卖", "柱候" to "柱侯", "威蛋" to "咸蛋", "杨技" to "杨枝", "小责桔" to "小青桔", "责桔" to "青桔", "破泉水" to "矿泉水", "栗米" to "粟米", 
        "奈菌" to "杂菌", "竹苏" to "竹荪", "五特饮" to "五谷特饮", "窩" to "窝",
    )

    fun apply(text: String): String = PAIRS.fold(text) { s, (from, to) -> s.replace(from, to) }
}
