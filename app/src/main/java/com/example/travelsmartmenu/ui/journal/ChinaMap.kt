package com.example.travelsmartmenu.ui.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.travelsmartmenu.data.journal.JournalEntry
import com.example.travelsmartmenu.domain.ProvinceShape
import com.example.travelsmartmenu.ui.theme.Chili
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/**
 * Offline map of China drawn from the bundled province outlines: provinces you ate in are
 * coloured by number of meals, and each journal entry with a GPS position is a pin.
 * Pinch to zoom, drag to move, tap a pin to open the entry.
 */
@Composable
fun ChinaMap(
    shapes: List<ProvinceShape>,
    mealsPerProvince: Map<String, Int>,
    entries: List<JournalEntry>,
    regionLabel: (String) -> String,
    onPinClick: (JournalEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (shapes.isEmpty()) return
    // Equirectangular projection, x scaled by cos(35°) so China keeps its familiar shape.
    val lonScale = cos(Math.toRadians(35.0)).toFloat()
    val minLon = shapes.minOf { it.minLon }
    val maxLon = shapes.maxOf { it.maxLon }
    val minLat = shapes.minOf { it.minLat }
    val maxLat = shapes.maxOf { it.maxLat }
    val worldW = (maxLon - minLon) * lonScale
    val worldH = maxLat - minLat

    val paths = remember(shapes) {
        shapes.associate { shape ->
            shape.code to Path().apply {
                fillType = PathFillType.EvenOdd
                for (ring in shape.rings) {
                    moveTo((ring[0] - minLon) * lonScale, maxLat - ring[1])
                    var i = 2
                    while (i < ring.size) {
                        lineTo((ring[i] - minLon) * lonScale, maxLat - ring[i + 1])
                        i += 2
                    }
                    close()
                }
            }
        }
    }
    val maxMeals = max(1, mealsPerProvince.values.maxOrNull() ?: 1)
    val pins = entries.filter { it.latitude != null && it.longitude != null }
    val textMeasurer = rememberTextMeasurer()

    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(Size.Zero) }

    fun baseScale(size: Size) = min(size.width / worldW, size.height / worldH) * 0.95f
    fun toScreen(lon: Double, lat: Double, size: Size): Offset {
        val s = baseScale(size) * zoom
        val ox = (size.width - worldW * baseScale(size)) / 2f
        val oy = (size.height - worldH * baseScale(size)) / 2f
        return Offset(
            ((lon - minLon) * lonScale).toFloat() * s + ox * zoom + pan.x - (zoom - 1) * size.width / 2f,
            (maxLat - lat).toFloat() * s + oy * zoom + pan.y - (zoom - 1) * size.height / 2f,
        )
    }

    Canvas(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    zoom = (zoom * zoomChange).coerceIn(1f, 8f)
                    pan += panChange
                }
            }
            .pointerInput(pins) {
                detectTapGestures { tap ->
                    pins.minByOrNull { (toScreen(it.longitude!!, it.latitude!!, canvasSize) - tap).getDistance() }
                        ?.takeIf { (toScreen(it.longitude!!, it.latitude!!, canvasSize) - tap).getDistance() < 60f }
                        ?.let(onPinClick)
                }
            }
    ) {
        canvasSize = size
        val s = baseScale(size)
        val ox = (size.width - worldW * s) / 2f
        val oy = (size.height - worldH * s) / 2f

        withTransform({
            translate(pan.x - (zoom - 1) * size.width / 2f, pan.y - (zoom - 1) * size.height / 2f)
            scale(zoom, zoom, pivot = Offset.Zero)
            translate(ox, oy)
            scale(s, s, pivot = Offset.Zero)
        }) {
            for (shape in shapes) {
                val meals = mealsPerProvince[shape.code] ?: 0
                val fill = if (meals == 0) Color.White else lerp(Sage, DarkGreen, 0.35f + 0.65f * meals / maxMeals)
                val path = paths.getValue(shape.code)
                drawPath(path, fill)
                drawPath(path, Color(0xFF9AA79F), style = Stroke(width = 1.2f / (s * zoom)))
            }
        }

        // Labels of provinces with meals, then pins on top.
        for (shape in shapes) {
            val meals = mealsPerProvince[shape.code] ?: continue
            val p = toScreen(shape.labelLon.toDouble(), shape.labelLat.toDouble(), size)
            val layout = textMeasurer.measure(
                "${regionLabel(shape.code)} $meals",
                TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White),
            )
            drawText(layout, topLeft = p - Offset(layout.size.width / 2f, layout.size.height * 1.6f))
        }
        for (entry in pins) {
            val p = toScreen(entry.longitude!!, entry.latitude!!, size)
            drawCircle(Color.White, radius = 11f, center = p)
            drawCircle(Chili, radius = 8f, center = p)
        }
    }
}
