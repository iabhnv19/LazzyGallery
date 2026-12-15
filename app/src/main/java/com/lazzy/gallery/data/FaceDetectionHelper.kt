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

    private val PETS_REGEX = Regex("""\b(dog|dogs|cat|cats|pet|pets|puppy|puppies|kitten|kittens|animal|animals)\b""", RegexOption.IGNORE_CASE)
    private val FOOD_REGEX = Regex("""\b(food|restaurant|menu|cafe|dish|dishes|meal|meals|lunch|dinner|breakfast|coffee|pizza|burger)\b""", RegexOption.IGNORE_CASE)
    private val DOCS_REGEX = Regex("""\b(receipt|receipts|invoice|invoices|bill|bills|total|document|documents|id|passport|tax|exam|test|question|answer|marks)\b""", RegexOption.IGNORE_CASE)
    private val NATURE_REGEX = Regex("""\b(nature|sunset|sunrises|mountain|mountains|beach|beaches|forest|flower|flowers|sky|tree|trees)\b""", RegexOption.IGNORE_CASE)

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
     * Categorizes a media item into an intelligent smart category using precise checks.
     */
    fun categorizeMedia(media: MediaModel): String {
        val text = (media.ocrText ?: "") + " " + media.displayName + " " + media.albumName
        val album = media.albumName.lowercase()
        val name = media.displayName.lowercase()

        return when {
            album.contains("screenshot") || name.contains("screenshot") -> "Screenshots"
            DOCS_REGEX.containsMatchIn(text) && !album.contains("camera") -> "Documents & Receipts"
            PETS_REGEX.containsMatchIn(text) -> "Pets"
            FOOD_REGEX.containsMatchIn(text) -> "Food"
            NATURE_REGEX.containsMatchIn(text) -> "Nature"
            media.width > 0 && media.height > 0 && media.height > (media.width * 1.3f) -> "Selfies"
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
