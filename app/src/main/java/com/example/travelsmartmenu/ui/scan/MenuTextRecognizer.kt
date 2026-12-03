package com.example.travelsmartmenu.ui.scan

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.travelsmartmenu.domain.OcrBox
import com.example.travelsmartmenu.domain.OcrLayout
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * On-device Chinese text recognition (ML Kit, model bundled in the APK, works offline).
 * Returns text lines in reading order; making sense of them is MenuLineCleaner's job.
 */
class MenuTextRecognizer : AutoCloseable {
    private val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

    suspend fun read(bitmap: Bitmap): List<String> = process(InputImage.fromBitmap(bitmap, 0))

    /** Raw boxes, for tests that record what the recogniser saw. */
    suspend fun readBoxes(bitmap: Bitmap): List<OcrBox> = suspendCancellableCoroutine { cont ->
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { cont.resume(boxes(it)) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    suspend fun read(context: Context, uri: Uri): List<String> = process(InputImage.fromFilePath(context, uri))

    private suspend fun process(image: InputImage): List<String> = suspendCancellableCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { cont.resume(readingOrder(it)) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    /** Every recognised word with its box; rows are rebuilt by [OcrLayout]. */
    private fun readingOrder(text: Text): List<String> = OcrLayout.rows(boxes(text))

    companion object {
        fun boxes(text: Text): List<OcrBox> =
            text.textBlocks.flatMap { it.lines }.flatMap { line ->
                line.elements.mapNotNull { e ->
                    e.boundingBox?.let { OcrBox(e.text, it.left, it.top, it.right, it.bottom) }
                }
            }
    }

    override fun close() = recognizer.close()
}
