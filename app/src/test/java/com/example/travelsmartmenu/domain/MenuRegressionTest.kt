package com.example.travelsmartmenu.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Real menus photographed in China (Wikimedia Commons, see src/test/resources/menus/SOURCES.tsv).
 * Each fixture is what ML Kit returned on the emulator (text + box per word), so the whole text side of the
 * pipeline (row rebuilding -> cleaning -> matching) is checked against real photos without a device.
 * Writes a line-by-line report to build/reports/menus.txt.
 */
class MenuRegressionTest {
    private val dir = File("src/test/resources/menus")

    private fun boxes(name: String): List<OcrBox> =
        File(dir, "$name.tsv").readLines().filter { it.isNotBlank() }.map { line ->
            val c = line.split('\t')
            OcrBox(c[0], c[1].toInt(), c[2].toInt(), c[3].toInt(), c[4].toInt())
        }

    private fun understand(name: String): List<UnderstoodLine> =
        TestData.knowledge.understand(OcrLayout.rows(boxes(name)))

    private fun keysOf(name: String) = understand(name).map { it.line.key }

    private fun dishOf(name: String, key: String): String? =
        understand(name).firstOrNull { it.line.key == key }?.match?.dishId?.let(TestData::dishName)

    @Test
    fun report() {
        val out = StringBuilder()
        var total = 0
        var understood = 0
        for (f in dir.listFiles { f -> f.extension == "tsv" && f.name != "SOURCES.tsv" }!!.sortedBy { it.name }) {
            val lines = understand(f.nameWithoutExtension)
            out.append("== ${f.nameWithoutExtension}\n")
            for (u in lines) {
                val m = u.match
                val dish = m.dishId?.let(TestData::dishName)
                out.append(String.format("%-10s %-16s %-8s %-14s %s\n",
                    m.type, u.line.original.take(16), u.line.price ?: "", dish ?: "", m.breakdown.summary.take(70)))
            }
            total += lines.size
            understood += lines.count { it.match.type != MatchType.UNKNOWN }
        }
        out.append("understood $understood / $total\n")
        File("build/reports").mkdirs()
        File("build/reports/menus.txt").writeText(out.toString())
    }

    private fun line(name: String, key: String): UnderstoodLine =
        understand(name).firstOrNull { it.line.key == key }
            ?: throw AssertionError("$name: no line '$key' in ${keysOf(name)}")

    @Test
    fun tickBoxMenu_boxesSlogansAndPriceBitsAreNotDishes() {
        val keys = keysOf("u01")
        // Tick boxes (read as 口 or □) are removed and split two dishes read as one line.
        assertTrue(keys.contains("清炒菜心") && keys.contains("意大利粉"))
        assertEquals("22元/例", line("u01", "清炒菜心").line.price)
        // Pieces of prices, order rules and the slogan are not dishes.
        for (junk in listOf("半打", "个起", "位口")) assertTrue(junk, junk !in keys)
        assertTrue(keys.none { it.startsWith("说好话") })
        // Fixed misreads: 妙饭 -> 炒饭, 主豆 -> 土豆, 牛莠 -> 牛蒡.
        assertTrue(keys.containsAll(listOf("福田炒饭", "清炒土豆丝", "牛蒡茶")))
        // 银丝 (fine strands) is not "corrected" to 鸡丝 (chicken): the line is the plain fried-noodle dish.
        assertEquals("炒面", dishOf("u01", "银丝炒面"))
    }

    @Test
    fun sichuanNoodleShop_knownDishesAndNoFalseNearMatches() {
        assertEquals("鱼香肉丝", dishOf("m01", "鱼香肉丝"))
        // 牛肉炒饭 (beef fried rice) makes complete sense; it must not be "corrected" to 腊肉炒饭.
        assertNotEquals("腊肉炒饭", dishOf("m01", "牛肉炒饭"))
        // Noodle portions (一两 / 二两) are sizes, not part of the dish name.
        assertTrue(keysOf("m01").contains("牛肉米线"))
    }

    @Test
    fun spacedOutCantoneseMenu_rowsKeepTheirPrices() {
        assertEquals("88元/条", line("m04", "黄椒酱蒸黄鱼").line.price)
        assertEquals(MatchType.BREAKDOWN, line("m04", "海味粉丝煮节瓜").match.type)
    }

    @Test
    fun commonMisspellingAndSetMeals() {
        assertEquals("宫保鸡丁", understand("m16").first { it.line.key.startsWith("官保鸡丁") }.match.dishId?.let(TestData::dishName))
        assertEquals("水煮牛肉", dishOf("m16", "水煮牛肉套餐"))
    }

    @Test
    fun hongKongPricesAndTwoColumns() {
        assertEquals("$158", line("m19", "清炒虾仁").line.price)
        assertEquals("麻婆豆腐", dishOf("m20", "麻婆豆腐"))
        val keys = keysOf("m20")
        assertTrue(keys.contains("水煮鱼"))
        assertTrue(keys.any { it.startsWith("凉瓜煎蛋") })
    }

    @Test
    fun ingredientIsNeverSwappedByANearMatch() {
        // 鸡粒 (chicken) vs 茄粒 (aubergine): one character, different dish.
        assertNotEquals("咸鱼茄粒炒饭", dishOf("m09", "咸鱼鸡粒炒饭"))
    }

    @Test
    fun noticesAreNotDishes() {
        val keys = (understand("m03") + understand("m14")).map { it.line.key }
        assertFalse(keys.any { "食品安全" in it || "供应" in it || "等级" in it })
    }

    @Test
    fun mostLinesOfRealMenusAreUnderstood() {
        val all = dir.listFiles { f -> f.extension == "tsv" && f.name != "SOURCES.tsv" }!!.flatMap { understand(it.nameWithoutExtension) }
        val share = all.count { it.match.type != MatchType.UNKNOWN }.toFloat() / all.size
        assertTrue("understood share $share", share >= 0.65f)
    }
}
