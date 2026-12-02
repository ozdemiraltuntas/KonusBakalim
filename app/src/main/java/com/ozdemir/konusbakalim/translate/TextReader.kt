package com.ozdemir.konusbakalim.translate

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Fotoğraftaki bir yazı bloğu ve resimdeki yeri. */
data class TextBlock(val text: String, val box: Rect, val lines: Int)

/**
 * Kameradan / galeriden gelen fotoğraftaki yazıları okur (internetsiz, Latin alfabesi).
 */
class TextReader {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** Fotoğrafı doğru yöne çevirip küçülterek yükler. */
    fun loadBitmap(context: Context, uri: Uri, maxSide: Int = 2000): Bitmap? {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > maxSide * 2 || bounds.outHeight / sample > maxSide * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null

            val rotation = resolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            val scale = minOf(1f, maxSide.toFloat() / maxOf(raw.width, raw.height))
            val m = Matrix().apply {
                postScale(scale, scale)
                postRotate(rotation)
            }
            if (scale == 1f && rotation == 0f) raw
            else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        } catch (_: Exception) {
            null
        }
    }

    fun read(bitmap: Bitmap, onResult: (List<TextBlock>) -> Unit, onError: (String) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val blocks = result.textBlocks.mapNotNull { b ->
                    val box = b.boundingBox ?: return@mapNotNull null
                    val text = b.lines.joinToString(" ") { it.text }.trim()
                    if (text.isBlank()) null else TextBlock(text, box, b.lines.size.coerceAtLeast(1))
                }
                onResult(blocks)
            }
            .addOnFailureListener { onError("Fotoğraftaki yazı okunamadı.") }
    }

    fun close() {
        recognizer.close()
    }
}
