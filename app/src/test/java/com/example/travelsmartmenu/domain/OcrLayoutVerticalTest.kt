package com.example.travelsmartmenu.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLayoutVerticalTest {
    /** Two columns, written right to left; the right one has its price read as a separate box below the name. */
    @Test
    fun verticalColumns_joinNameAndPrice_andReadRightToLeft() {
        val boxes = listOf(
            OcrBox("麻婆豆腐", 300, 100, 340, 300),
            OcrBox("28元", 300, 320, 340, 400),
            OcrBox("回锅肉", 200, 100, 240, 260),
            OcrBox("38元", 200, 280, 240, 360),
        )
        assertEquals(listOf("麻婆豆腐 28元", "回锅肉 38元"), OcrLayout.rows(boxes))
    }

    @Test
    fun verticalMenu_isUnderstood() {
        val lines = TestData.knowledge.understand(OcrLayout.rows(listOf(
            OcrBox("宫保鸡丁", 500, 50, 540, 250), OcrBox("32元", 500, 260, 540, 340),
            OcrBox("鱼香肉丝", 420, 50, 460, 250), OcrBox("28元", 420, 260, 460, 340),
        )))
        assertEquals(listOf("宫保鸡丁", "鱼香肉丝"), lines.map { it.line.key })
        assertEquals(listOf("32元", "28元"), lines.map { it.line.price })
    }
}
