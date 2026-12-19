package com.lazzy.gallery.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

data class DetectedFace(
    val boundingBox: Rect,
    val embedding: FloatArray?,
    val quality: Float
)

object FaceDetectionHelper {

    private const val MAX_DETECTION_DIMENSION = 1024
    private const val EMBEDDING_DIMENSION = 112
    private const val MODEL_NAME = "mobilefacenet.tflite"

    private val PETS_REGEX = Regex("""\b(dog|dogs|cat|cats|pet|pets|puppy|puppies|kitten|kittens|animal|animals)\b""", RegexOption.IGNORE_CASE)
    private val FOOD_REGEX = Regex("""\b(food|restaurant|menu|cafe|dish|dishes|meal|meals|lunch|dinner|breakfast|coffee|pizza|burger)\b""", RegexOption.IGNORE_CASE)
    private val DOCS_REGEX = Regex("""\b(receipt|receipts|invoice|invoices|bill|bills|total|document|documents|id|passport|tax|exam|test|question|answer|marks)\b""", RegexOption.IGNORE_CASE)
    private val NATURE_REGEX = Regex("""\b(nature|sunset|sunrises|mountain|mountains|beach|beaches|forest|flower|flowers|sky|tree|trees)\b""", RegexOption.IGNORE_CASE)

    @Volatile
    private var interpreter: Interpreter? = null
    private var modelBuffer: ByteBuffer? = null

    /**
     * Detects faces and produces a normalized face embedding for each one.
     * An embedding is what allows different photos of the same person to be
     * grouped together instead of grouping faces by their position in the frame.
     */
    suspend fun detectFaceSamples(context: Context, uri: Uri): List<DetectedFace> = withContext(Dispatchers.IO) {
        try {
            val bitmap = loadBitmap(context, uri, MAX_DETECTION_DIMENSION)
                ?: return@withContext emptyList()

            val image = InputImage.fromBitmap(bitmap, 0)
            val options = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .setMinFaceSize(0.08f)
                .build()

            val detector = FaceDetection.getClient(options)
            val faces = try {
                Tasks.await(detector.process(image))
            } catch (_: Exception) {
                emptyList()
            } finally {
                detector.close()
            }

            val embedder = getInterpreter(context)
            val result = faces.mapNotNull { face ->
                val box = face.boundingBox
                val crop = cropFace(bitmap, box) ?: return@mapNotNull null
                val embedding = if (embedder != null) embedFace(embedder, crop) else null
                val quality = (box.width().toFloat() * box.height().toFloat()) /
                    (bitmap.width.toFloat() * bitmap.height.toFloat()).coerceAtLeast(1f)
                val normalizedEmbedding = FaceEmbedding.normalize(embedding)
                DetectedFace(box, normalizedEmbedding, quality)
            }

            bitmap.recycle()
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Kept for callers that only need bounding boxes. */
    suspend fun detectFaces(context: Context, uri: Uri): List<Rect> =
        detectFaceSamples(context, uri).map { it.boundingBox }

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

    @Synchronized
    private fun getInterpreter(context: Context): Interpreter? {
        interpreter?.let { return it }

        return try {
            val bytes = context.assets.open(MODEL_NAME).use { it.readBytes() }
            val buffer = ByteBuffer.allocateDirect(bytes.size)
                .order(ByteOrder.nativeOrder())
                .put(bytes)
            buffer.rewind()
            modelBuffer = buffer

            val options = Interpreter.Options()
            options.setNumThreads(2)
            val instance = Interpreter(buffer, options)
            interpreter = instance
            instance
        } catch (_: Exception) {
            null
        }
    }

    private fun embedFace(interpreter: Interpreter, crop: Bitmap): FloatArray? {
        val scaled = if (crop.width == EMBEDDING_DIMENSION && crop.height == EMBEDDING_DIMENSION) {
            crop
        } else {
            Bitmap.createScaledBitmap(crop, EMBEDDING_DIMENSION, EMBEDDING_DIMENSION, true)
        }

        return try {
            val input = FloatArray(EMBEDDING_DIMENSION * EMBEDDING_DIMENSION * 3)
            var index = 0
            for (y in 0 until EMBEDDING_DIMENSION) {
                for (x in 0 until EMBEDDING_DIMENSION) {
                    val pixel = scaled.getPixel(x, y)
                    input[index++] = (android.graphics.Color.red(pixel) - 128) / 128f
                    input[index++] = (android.graphics.Color.green(pixel) - 128) / 128f
                    input[index++] = (android.graphics.Color.blue(pixel) - 128) / 128f
                }
            }

            val shape = interpreter.getOutputTensor(0).shape()
            val outputCount = shape[0]
            val outputSize = shape[shape.size - 1]
            val output = Array(outputCount) { FloatArray(outputSize) }
            synchronized(interpreter) {
                interpreter.run(input, output)
            }
            output[0]
        } catch (_: Exception) {
            null
        } finally {
            if (scaled !== crop) scaled.recycle()
            crop.recycle()
        }
    }

    private fun cropFace(bitmap: Bitmap, box: Rect): Bitmap? {
        if (bitmap.isRecycled || box.width() <= 0 || box.height() <= 0) return null

        val cx = box.centerX().toFloat()
        val cy = box.centerY().toFloat()
        val half = max(box.width(), box.height()) * 0.62f

        var left = floor(cx - half).toInt().coerceAtLeast(0)
        var top = floor(cy - half).toInt().coerceAtLeast(0)
        var right = ceil(cx + half).toInt().coerceAtMost(bitmap.width - 1)
        var bottom = ceil(cy + half).toInt().coerceAtMost(bitmap.height - 1)

        val size = minOf(right - left + 1, bottom - top + 1)
        if (size < 16) return null

        left = (cx - size / 2f).toInt().coerceIn(0, bitmap.width - size)
        top = (cy - size / 2f).toInt().coerceIn(0, bitmap.height - size)
        right = left + size - 1
        bottom = top + size - 1

        return try {
            Bitmap.createBitmap(bitmap, left, top, size, size)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return null

            var sampleSize = 1
            while (w / sampleSize > maxDimension || h / sampleSize > maxDimension) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            applyExifRotation(decoded, getRotationDegrees(context, uri))
        } catch (_: Exception) {
            null
        }
    }

    private fun getRotationDegrees(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }

        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                .also { rotated ->
                    if (rotated !== bitmap) bitmap.recycle()
                }
        } catch (_: Exception) {
            bitmap
        }
    }
}
