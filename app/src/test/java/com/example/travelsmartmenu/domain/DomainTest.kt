package com.example.travelsmartmenu.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MenuLineCleanerTest {
    private val cleaner = TestData.knowledge.cleaner

    @Test fun `removes prices in many formats`() {
        val lines = cleaner.clean(listOf("宫保鸡丁 ¥38", "鱼香肉丝 32元/份", "清蒸鲈鱼 时价", "酸菜鱼……68", "麻婆豆腐 28.00"))
        assertEquals(listOf("宫保鸡丁", "鱼香肉丝", "清蒸鲈鱼", "酸菜鱼", "麻婆豆腐"), lines.map { it.key })
        assertEquals(listOf("¥38", "32元/份", "时价", "68", "28.00"), lines.map { it.price })
    }

    @Test fun `splits two dishes read as one line`() {
        val lines = cleaner.clean(listOf("宫保鸡丁 38  鱼香肉丝 32"))
        assertEquals(listOf("宫保鸡丁", "鱼香肉丝"), lines.map { it.key })
        assertEquals(listOf("38", "32"), lines.map { it.price })
    }

    @Test fun `drops headers, numbers, english-only and boilerplate`() {
        val lines = cleaner.clean(
            listOf("凉菜", "热菜 Hot Dishes", "Kung Pao Chicken", "电话：028-1234567", "38", "1. 回锅肉 42", "② 夫妻肺片")
        )
        assertEquals(listOf("回锅肉", "夫妻肺片"), lines.map { it.key })
    }

    @Test fun `converts traditional characters and keeps chinese part of bilingual lines`() {
        val lines = cleaner.clean(listOf("宮保雞丁 Kung Pao Chicken HK$98"))
        assertEquals("宫保鸡丁", lines.single().key)
    }

    @Test fun `removes portion notes in brackets`() {
        assertEquals("水煮鱼", cleaner.clean(listOf("水煮鱼（大份） 88")).single().key)
    }
}

class DishMatcherTest {
    private val k = TestData.knowledge

    private fun match(name: String) = k.understandName(name)!!.match

    @Test fun `exact names and aliases`() {
        assertEquals(MatchType.EXACT, match("宫保鸡丁").type)
        assertEquals(match("宫保鸡丁").dishId, match("宫爆鸡丁").dishId)
        assertEquals(match("馄饨").dishId, match("抄手").dishId)
    }

    @Test fun `marketing words are ignored`() {
        val m = match("招牌回锅肉")
        assertEquals(MatchType.EXACT, m.type)
        assertEquals("回锅肉", TestData.dishName(m.dishId!!))
    }

    @Test fun `known dish inside a longer name`() {
        val m = match("宫保鸡丁盖饭")
        assertEquals(MatchType.CONTAINS, m.type)
        assertEquals("宫保鸡丁", TestData.dishName(m.dishId!!))
    }

    @Test fun `one misread character still finds the dish`() {
        val m = match("鱼香肉坐") // 丝 misread as 坐
        assertEquals(MatchType.CLOSE, m.type)
        assertEquals("鱼香肉丝", TestData.dishName(m.dishId!!))
    }

    @Test fun `unknown names are explained from parts`() {
        val m = match("干煸牛肉丝")
        assertTrue(m.type == MatchType.BREAKDOWN || m.dishId != null)
        val b = m.breakdown
        assertTrue(b.coverage > 0.99f)
        assertTrue(DietTag.BEEF in b.diet)
        assertTrue(b.flavours[Flavour.SPICY] >= 3)
        assertTrue(b.summary, b.summary.startsWith("Shredded beef"))
    }

    @Test fun `fish-fragrant is not fish`() {
        val b = k.breakdown.explain("鱼香茄子")
        assertTrue(DietTag.FISH !in b.diet)
        assertTrue(Allergen.FISH !in b.allergens)
    }

    @Test fun `kung pao implies peanuts`() {
        assertTrue(Allergen.PEANUTS in k.breakdown.explain("宫保虾球").allergens)
    }

    @Test fun `gibberish is unknown`() {
        assertEquals(MatchType.UNKNOWN, match("欢乐时光").type)
    }
}

class TasteScorerTest {
    private val spicyNumbing = DishFacts(
        FlavourProfile(mapOf(Flavour.SPICY to 5, Flavour.NUMBING to 4, Flavour.RICH to 4)),
        setOf(Allergen.SOY, Allergen.FISH), setOf(DietTag.FISH), confidence = 1f, curated = true,
    )
    private val sweetSour = DishFacts(
        FlavourProfile(mapOf(Flavour.SWEET to 4, Flavour.SOUR to 3)), emptySet(), setOf(DietTag.PORK), 1f, true,
    )

    @Test fun `spice lover scores spicy dish high`() {
        val lover = TasteProfile(mapOf(Flavour.SPICY to 2f, Flavour.NUMBING to 2f), spiceLimit = 5, numbingLimit = 5)
        val r = TasteScorer.score(spicyNumbing, lover)
        assertTrue("was ${r.score}", r.score!! >= 85)
        assertTrue(r.reasons.first() is Reason.Likes)
    }

    @Test fun `dish far above the spice limit scores low`() {
        val mild = TasteProfile(mapOf(Flavour.SPICY to 1f), spiceLimit = 1, numbingLimit = 1)
        val r = TasteScorer.score(spicyNumbing, mild)
        assertTrue("was ${r.score}", r.score!! <= 10)
        assertTrue(r.reasons.any { it is Reason.OverLimit })
    }

    @Test fun `allergens and diet block without changing the score`() {
        val profile = TasteProfile(allergens = setOf(Allergen.FISH), dietRules = setOf(DietRule.VEGETARIAN))
        val r = TasteScorer.score(spicyNumbing, profile.copy(spiceLimit = 5, numbingLimit = 5))
        assertTrue(r.blocked)
        assertEquals(setOf(Allergen.FISH), r.allergenHits)
        assertEquals(setOf(DietRule.VEGETARIAN), r.dietHits)
    }

    @Test fun `uncertain dishes are pulled towards the middle`() {
        val profile = TasteProfile(mapOf(Flavour.SWEET to 2f, Flavour.SOUR to 2f))
        val sure = TasteScorer.score(sweetSour, profile).score!!
        val unsure = TasteScorer.score(sweetSour.copy(confidence = 0.4f), profile).score!!
        assertTrue(sure > unsure && unsure > 50)
    }

    @Test fun `no flavour data gives no score`() {
        assertNull(TasteScorer.score(sweetSour.copy(flavours = FlavourProfile.EMPTY), TasteProfile()).score)
    }

    @Test fun `good rating moves likes towards the dish`() {
        val learned = TasteScorer.learnFromRating(TasteProfile(), sweetSour.flavours, rating = 5)
        assertTrue(learned.like(Flavour.SWEET) > 0f)
        assertEquals(0f, learned.like(Flavour.SPICY))
    }
}

class ProvinceLocatorTest {
    private val locator = ProvinceLocator(ProvinceShapesParser.parse(File("src/main/assets/provinces.json").readText()))

    @Test fun `all 34 regions are loaded`() = assertEquals(34, locator.shapes.size)

    @Test fun `finds provinces of major cities`() {
        val cities = mapOf(
            "SC" to (30.66 to 104.06),  // Chengdu
            "BJ" to (39.90 to 116.40),  // Beijing
            "SH" to (31.23 to 121.47),  // Shanghai
            "GD" to (23.13 to 113.26),  // Guangzhou
            "CQ" to (29.56 to 106.55),  // Chongqing
            "XJ" to (43.83 to 87.62),   // Urumqi
            "HK" to (22.28 to 114.16),  // Hong Kong Central
            "MO" to (22.19 to 113.54),  // Macau
            "GX" to (25.27 to 110.29),  // Guilin
            "HL" to (45.80 to 126.53),  // Harbin
        )
        for ((code, pos) in cities) assertEquals(code, code, locator.locate(pos.first, pos.second))
    }

    @Test fun `outside china is null`() {
        assertNull(locator.locate(44.43, 26.10)) // Bucharest
        assertNotNull(locator.locate(30.66, 104.06))
    }
}

class OcrLayoutTest {
    private fun box(text: String, left: Int, top: Int, w: Int = 40, h: Int = 40) = OcrBox(text, left, top, left + w, top + h)

    @Test
    fun spacedCharactersBecomeOneRowWithPrice() {
        // Each character came back as its own box, listed out of order.
        val boxes = listOf(
            box("鸡", 500, 102), box("沙", 100, 100), box("68元/例", 800, 101, w = 160),
            box("撕", 400, 99), box("姜", 200, 101), box("手", 300, 100),
            box("凉", 100, 200), box("瓜", 250, 201), box("38元/例", 800, 199, w = 160),
        )
        assertEquals(listOf("沙 姜 手 撕 鸡 68元/例", "凉 瓜 38元/例"), OcrLayout.rows(boxes))
    }

    @Test
    fun tiltedPhotoStillChainsRows() {
        val boxes = (0 until 8).map { i -> box("菜$i", 100 + i * 60, 100 + i * 6) } + box("汤", 100, 200)
        assertEquals("菜0 菜1 菜2 菜3 菜4 菜5 菜6 菜7", OcrLayout.rows(boxes).first())
    }

    @Test
    fun columnMisreadDownwardsIsSplitBackIntoRows() {
        // Recogniser read the last column (鸡, 瓜) as one tall box.
        val boxes = listOf(box("沙姜手撕", 100, 100, w = 300), box("凉拌黄", 100, 200, w = 250), box("鸡瓜", 450, 100, h = 140))
        assertEquals(listOf("沙姜手撕 鸡", "凉拌黄 瓜"), OcrLayout.rows(boxes))
    }

    @Test
    fun genuineVerticalColumnsStayWhole_readRightToLeft() {
        val boxes = listOf(box("菜肉云吞", 100, 100, w = 30, h = 120), box("鱼皮饺", 150, 100, w = 30, h = 90))
        assertEquals(listOf("鱼皮饺", "菜肉云吞"), OcrLayout.rows(boxes))
    }
}

class PriceEdgeCasesTest {
    private val cleaner get() = TestData.knowledge.cleaner

    @Test
    fun bareYuanBetweenNamesSplitsButNamesWithYuanSurvive() {
        assertEquals(listOf("回锅肉", "虎皮海椒"), cleaner.clean(listOf("回锅肉元虎皮海椒 5元")).map { it.key })
        assertEquals(listOf("酒酿元宵"), cleaner.clean(listOf("酒酿元宵 12元")).map { it.key })
        assertEquals(listOf("元贝蒸蛋"), cleaner.clean(listOf("元贝蒸蛋")).map { it.key })
    }

    @Test
    fun misreadAndForeignPrices() {
        assertEquals("$58", cleaner.clean(listOf("麻婆豆腐 $58")).single().price)
        assertEquals("s68", cleaner.clean(listOf("水煮鱼 s68")).single().price)
        assertEquals(listOf("番茄蛋炒饭", "扬州炒饭"), cleaner.clean(listOf("番茄蛋炒饭 5元份 扬州炒饭 6元册")).map { it.key })
    }
}
