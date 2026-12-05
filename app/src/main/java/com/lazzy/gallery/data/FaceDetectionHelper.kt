package com.lazzy.gallery.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

object FaceDetectionHelper {

    /**
     * Detects faces in the given media image Uri using ML Kit Face Detection.
     * Returns a list of bounding boxes for detected faces.
     */
    suspend fun detectFaces(context: Context, uri: Uri): List<Rect> = withContext(Dispatchers.IO) {
        try {
            val bitmap = loadBitmap(context, uri, 1024) ?: return@withContext emptyList()
            val image = InputImage.fromBitmap(bitmap, 0)

            val options = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .build()

            val detector = FaceDetection.getClient(options)

            suspendCancellableCoroutine { continuation ->
                detector.process(image)
                    .addOnSuccessListener { faces ->
                        val rects = faces.map { it.boundingBox }
                        continuation.resume(rects)
                    }
                    .addOnFailureListener {
                        continuation.resume(emptyList())
                    }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Categorizes a media item into an intelligent smart category.
     */
    fun categorizeMedia(media: MediaModel): String {
        val text = ((media.ocrText ?: "") + " " + media.displayName + " " + media.albumName).lowercase()

        return when {
            text.contains("receipt") || text.contains("invoice") || text.contains("bill") ||
            text.contains("total") || text.contains("document") || text.contains("id") ||
            text.contains("card") || text.contains("tax") -> "Documents & Receipts"

            text.contains("screenshot") -> "Screenshots"

            text.contains("dog") || text.contains("cat") || text.contains("pet") ||
            text.contains("animal") || text.contains("puppy") || text.contains("kitten") -> "Pets"

            text.contains("food") || text.contains("restaurant") || text.contains("menu") ||
            text.contains("cafe") || text.contains("dish") || text.contains("meal") ||
            text.contains("lunch") || text.contains("dinner") || text.contains("coffee") -> "Food"

            text.contains("nature") || text.contains("sunset") || text.contains("mountain") ||
            text.contains("beach") || text.contains("forest") || text.contains("flower") ||
            text.contains("sky") -> "Nature"

            media.width > 0 && media.height > 0 && media.height > media.width * 1.3 -> "Selfies"

            else -> "Other"
        }
    }

    private fun loadBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            val w = options.outWidth
            val h = options.outHeight
            if (w <= 0 || h <= 0) return null

            var sampleSize = 1
            while (w / sampleSize > maxDimension || h / sampleSize > maxDimension) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: Exception) {
            null
        }
    }
}
