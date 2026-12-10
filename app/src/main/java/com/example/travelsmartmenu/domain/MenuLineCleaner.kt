package com.example.travelsmartmenu.domain

/** One dish candidate read from a menu. */
data class MenuLine(
    /** The text as printed (without price), for display. */
    val original: String,
    /** Normalised name used for matching (simplified, Chinese characters only). */
    val key: String,
    /** Price as printed, e.g. "¥38", "38元/份", "时价". */
    val price: String?,
)

/**
 * Turns raw text-recognition lines into dish candidates:
 * removes prices, item numbers, section headers, English-only lines and restaurant boilerplate,
 * and splits lines where two dishes were read as one ("宫保鸡丁 38 鱼香肉丝 32").
 */
class MenuLineCleaner(
    private val text: ChineseText,
    /** Normalised section headers (凉菜, 热菜, 主食 ...), from the name_part table. */
    private val headers: Set<String>,
) {
    fun clean(rawLines: List<String>): List<MenuLine> =
        rawLines.flatMap { CHECKBOX.split(it) }.flatMap(::splitLine).flatMap(::splitAtNotes).mapNotNull(::toMenuLine).distinctBy { it.key }

    /** "酸菜鱼(微辣)话梅骨": a note in brackets followed by more text ends one dish and starts the next. */
    private fun splitAtNotes(piece: Pair<String, String?>): List<Pair<String, String?>> {
        val (name, price) = piece
        val m = NOTE_THEN_DISH.find(name) ?: return listOf(piece)
        val first = name.substring(0, m.range.first + m.groupValues[1].length)
        return listOf(first to null) + splitAtNotes(name.substring(first.length) to price)
    }

    /** Splits a line at each price, keeping the price with the dish before it. */
    internal fun splitLine(raw: String): List<Pair<String, String?>> {
        val line = text.toSimplified(raw).trim()
        if (line.isEmpty()) return emptyList()
        val pieces = mutableListOf<Pair<String, String?>>()
        var start = 0
        for (match in PRICE.findAll(line)) {
            val before = line.substring(start, match.range.first)
            pieces += before to match.value.trim()
            start = match.range.last + 1
        }
        val rest = line.substring(start)
        if (rest.isNotBlank() || pieces.isEmpty()) pieces += rest to null
        // A price on its own (e.g. "38元" after a name on the same line) belongs to the previous name.
        return pieces.filter { ChineseText.hanCount(it.first) > 0 || it.second == null }
    }

    private fun toMenuLine(piece: Pair<String, String?>): MenuLine? {
        val (name, price) = piece
        val display = OcrFixes.apply(name)
            .replace(ITEM_NUMBER, "")
            .replace(PORTION, "")
            .replace(OPTION_NOTE, "")
            .replace(ADD_ON, "")
            .replace(LEADER_DOTS, " ")
            .trim(' ', '.', '-', '_', ':', '：', '·', '、', '|', '/')
        val key = text.normalise(display).filter(ChineseText::isHan)
        if (key.length < 2 || key.length > 20) return null
        if (key in headers || key in NOISE_EXACT || NOISE.any { key.contains(it) }) return null
        // Slogans and long notes: dish names are short, and a long line without a price is not a dish.
        if (price == null && key.length >= 12) return null
        // Section headers such as 面食类 / 炒饭类米线类 / 精品系列
        if (key.endsWith("类") || key.endsWith("系列")) return null
        if (ChineseText.hanCount(display) * 2 < display.count { it.isLetter() } / 3) return null
        return MenuLine(original = cleanDisplay(display), key = key, price = price?.let(::tidyPrice))
    }

    /** Keeps the Chinese part of bilingual lines for display. */
    private fun cleanDisplay(display: String): String {
        val han = display.filter { ChineseText.isHan(it) || it in "（）()·" }
        return if (han.isNotBlank()) han.trim() else display
    }

    private fun tidyPrice(price: String): String = price.replace(" ", "")

    companion object {
        /** 列 is a common misread of 例. */
        private const val UNITS = "半打|份|斤|两|位|只|例|列|碗|盘|串|个|打|瓶|罐|杯|壶|锅|条|根|笼|屉|g|克"

        /** Units glued to a price without a slash (5元份); 册 and 冊 are common misreads of 份. */
        private const val GLUED_UNITS = "半打|份|册|冊|例|列|位|只|碗|盘|串|个|斤|两|条|瓶|罐|杯|壶|打"

        /**
         * ¥38, ￥38.5, $58, 38元, 38元/份, 5元份, 38/斤, 时价, 38.00 (a number not followed by a Chinese character),
         * and prices whose digits were misread ("s元/例", "佛元/例", "元份").
         */
        val PRICE = Regex(
            """(?:(?:[¥￥$]|HK\$|MOP)\s*\d+(?:[.,]\d{1,2})?(?:\s*/\s*(?:$UNITS))?)""" +
                """|(?:\d+(?:[.,]\d{1,2})?\s*(?:元|块)(?:\s*/\s*(?:$UNITS)|(?:$GLUED_UNITS))?)""" +
                """|(?:[A-Za-z㐀-鿿]?元\s*/\s*(?:$UNITS)?)""" +
                """|(?:元(?:$GLUED_UNITS))""" +
                // A bare 元 between two names is a price whose digits were lost (not 元宵, 元贝, 状元 ...).
                """|(?:(?<=\p{IsHan})(?<![状汤三])元(?=\p{IsHan})(?![宵贝蹄气帅]))""" +
                """|(?:(?<![A-Za-z])[sS]\d{2,4}(?![\d.A-Za-z]))""" +
                """|(?:\d+(?:[.,]\d{1,2})?\s*/\s*(?:$UNITS))""" +
                """|(?:时价|另议)""" +
                """|(?:(?<![A-Za-z\d])\d{1,4}(?:[.,]\d{1,2})?(?![\d㐀-鿿]))"""
        )

        /** "1.", "12、", "A3", "①", "No.5" at the start of a line. */
        private val ITEM_NUMBER = Regex("""^\s*(?:No\.?\s*)?(?:[A-Za-z]?\d{1,3}[.、:：)\s]*|[①-⑳]\s*)""")
        private val LEADER_DOTS = Regex("""[.…·]{3,}""")

        /** Portion sizes around a name: 一两 / 二两 (noodles by weight), 大份, 小份, (例), 半只. */
        private val PORTION = Regex("""(?:[一二三四五半]|-|^)?两(?=\s|$)|[大中小]份|[（(]?[大中小]?例[)）]?$|半只|一只""")

        /** Size, unit, spice level or season in brackets: 加青菜(份), 虾仁烧卖(个), 蚵仔汤(季节限定), 酸菜鱼(微辣). */
        private val OPTION_NOTE = Regex("""[（(]\s*(?:[大中小]?(?:份|个|件|碗|只|杯|例|位|客|碟|盅|笼)|[大中小]|素|荤|冻|热|凍|季节限定|限量|[微中特重免不]辣|走[葱青冰糖辣]|少[冰糖辣])\s*[)）]""")

        /** Add-ons are dishes too: 加青菜 -> 青菜, 加肉 -> 肉 (加大 / 加底 alone are dropped as noise). */
        private val ADD_ON = Regex("""^\s*(?:另)?加(?=\p{IsHan}{2})|^\s*净(?=\p{IsHan}{2})""")

        /** A closed bracket note followed by at least two more Chinese characters. */
        private val NOTE_THEN_DISH = Regex("""^(.*?[\p{IsHan}].*?[（(][^）)]{1,8}[)）])\s*(?=\p{IsHan}{2})""")

        /**
         * Tick boxes printed before each dish (read as 口 or □), which also separate dishes on one line.
         * Not before 口水 (口水鸡), 口蘑, 口味, 口条 (tongue), 口袋.
         */
        private val CHECKBOX = Regex("""(?:^|(?<=[\s|元瓶位例份打罐个]))\s*[口□☐■](?![水蘑味条袋])(?=\s*[\p{IsHan}\d])""")

        /** Pieces of prices or order rules read as separate lines. */
        private val NOISE_EXACT = setOf("半打", "打", "起", "个起", "位", "份", "位口", "口位", "加大", "加底", "加饭", "加面", "一套", "一客", "微辣", "中辣", "特辣", "免辣", "加辣", "大份", "小份", "中份")

        /** Restaurant boilerplate that is never a dish. */
        private val NOISE = listOf(
            "电话", "地址", "营业时间", "欢迎光临", "谢谢", "微信", "扫码", "买单", "服务费", "茶位",
            "开票", "发票", "预订", "外卖", "价格", "人民币", "单位", "备注", "以上", "敬请",
            "温馨提示", "图片仅供参考", "最低消费", "包间", "营业", "支付",
            "食品安全", "等级", "公示", "监督", "管理局", "卫生", "吸烟", "商家", "免费", "价目", "供应",
            "执照", "检查", "招聘", "有限公司", "实际", "投诉", "解释权", "所有权", "限一人", "均配", "包括",
            "个起", "密码", "客服", "公众号", "优惠", "仅供参考", "以实物", "由话",
            "图片只", "服务小费", "收钱吧", "付款", "执行标准", "许可", "统一编号", "台号", "星期六日", "假期",
            "总计", "推介", "任选", "自选", "每款加", "以下", "单价", "数量", "小计", "推荐", "招牌菜", "特价", "空调", "顾客", "芳名", "记录",
        )
    }
}
