package com.example.travelsmartmenu

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.travelsmartmenu.data.TravelSmartMenuApp
import com.example.travelsmartmenu.domain.OcrLayout
import com.example.travelsmartmenu.ui.scan.MenuTextRecognizer
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Runs real menu photos through the on-device pipeline (ML Kit OCR -> cleaner -> matcher).
 *
 * Push photos first (test-only, not shipped):
 *   adb push tools/downloads/menus/. /sdcard/Android/data/com.example.travelsmartmenu/files/menus/
 * Raw OCR boxes go to files/menus/ocr/<photo>.tsv (rows rebuilt from them in <photo>.txt) and a summary to files/menus/report.tsv,
 * so the text side can then be tuned on the JVM (see MenuRegressionTest).
 */
@RunWith(AndroidJUnit4::class)
class MenuPhotoOcrTest {
    @Test
    fun ocrAllMenuPhotos() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as TravelSmartMenuApp
        // Photos pushed by adb into external storage are not always readable by the app (newer Android);
        // then copy them with: adb shell run-as com.example.travelsmartmenu cp /data/local/tmp/x.jpg files/menus/
        val dir = listOf(File(app.getExternalFilesDir(null), "menus"), File(app.filesDir, "menus"))
            .firstOrNull { d -> d.listFiles()?.isNotEmpty() == true } ?: File(app.getExternalFilesDir(null), "menus")
        val photos = dir.listFiles { f -> f.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp") }?.sorted().orEmpty()
        assumeTrue("no photos in $dir", photos.isNotEmpty())

        val knowledge = app.container.dishes.knowledge()
        val ocrDir = File(dir, "ocr").apply { mkdirs() }
        val report = StringBuilder("photo\tocr_lines\tdishes\tEXACT\tCONTAINS\tCLOSE\tBREAKDOWN\tUNKNOWN\n")
        MenuTextRecognizer().use { recognizer ->
            for (photo in photos) {
                val bitmap = BitmapFactory.decodeFile(photo.path) ?: continue
                val boxes = recognizer.readBoxes(bitmap)
                File(ocrDir, photo.nameWithoutExtension + ".tsv").writeText(
                    boxes.joinToString("\n") { "${it.text.replace('\t', ' ')}\t${it.left}\t${it.top}\t${it.right}\t${it.bottom}" }
                )
                val lines = OcrLayout.rows(boxes)
                File(ocrDir, photo.nameWithoutExtension + ".txt").writeText(lines.joinToString("\n"))
                val understood = knowledge.understand(lines)
                val counts = understood.groupingBy { it.match.type.name }.eachCount()
                report.append(photo.name).append('\t').append(lines.size).append('\t').append(understood.size)
                for (t in listOf("EXACT", "CONTAINS", "CLOSE", "BREAKDOWN", "UNKNOWN")) report.append('\t').append(counts[t] ?: 0)
                report.append('\n')
            }
        }
        File(dir, "report.tsv").writeText(report.toString())
    }
}
