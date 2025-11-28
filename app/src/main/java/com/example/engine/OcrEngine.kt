package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

data class OcrResult(
    val fullText: String,
    val confidence: Float,
    val wordCount: Int,
    val lines: List<String>,
    val success: Boolean
)

object OcrEngine {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun recognizeFromBitmap(bitmap: Bitmap): OcrResult {
        return suspendCancellableCoroutine { continuation ->
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val text = visionText.text.trim()
                    val lines = visionText.textBlocks.flatMap { it.lines.map { line -> line.text } }
                    val words = text.split("\\s+".toRegex()).filter { it.isNotBlank() }
                    continuation.resume(
                        OcrResult(
                            fullText = text,
                            confidence = if (words.isNotEmpty()) 0.92f else 0.4f,
                            wordCount = words.size,
                            lines = lines,
                            success = words.size >= 3
                        )
                    )
                }
                .addOnFailureListener {
                    continuation.resume(
                        OcrResult(
                            fullText = "",
                            confidence = 0f,
                            wordCount = 0,
                            lines = emptyList(),
                            success = false
                        )
                    )
                }
        }
    }

    suspend fun recognizeFromFile(context: Context, file: File): OcrResult {
        return suspendCancellableCoroutine { continuation ->
            try {
                val image = InputImage.fromFilePath(context, Uri.fromFile(file))
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        val text = visionText.text.trim()
                        val lines = visionText.textBlocks.flatMap { it.lines.map { line -> line.text } }
                        val words = text.split("\\s+".toRegex()).filter { it.isNotBlank() }
                        continuation.resume(
                            OcrResult(
                                fullText = text,
                                confidence = if (words.isNotEmpty()) 0.92f else 0.4f,
                                wordCount = words.size,
                                lines = lines,
                                success = words.size >= 3
                            )
                        )
                    }
                    .addOnFailureListener {
                        continuation.resume(
                            OcrResult(
                                fullText = "",
                                confidence = 0f,
                                wordCount = 0,
                                lines = emptyList(),
                                success = false
                            )
                        )
                    }
            } catch (e: Exception) {
                continuation.resume(
                    OcrResult(
                        fullText = "",
                        confidence = 0f,
                        wordCount = 0,
                        lines = emptyList(),
                        success = false
                    )
                )
            }
        }
    }
}
