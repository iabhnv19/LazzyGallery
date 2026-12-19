package com.lazzy.gallery.data

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

object FaceEmbedding {

    const val MATCH_THRESHOLD = 0.9f

    fun toFloatArray(bytes: ByteArray): FloatArray? {
        if (bytes.isEmpty()) return null
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
        val floatBuffer = buffer.asFloatBuffer()
        val result = FloatArray(floatBuffer.remaining())
        floatBuffer.get(result)
        return result
    }

    fun toBytes(values: FloatArray): ByteArray {
        require(values.isNotEmpty()) { "Embedding cannot be empty" }
        val buffer = ByteBuffer.allocate(values.size * 4).order(ByteOrder.nativeOrder())
        for (value in values) {
            buffer.putFloat(value)
        }
        return buffer.array()
    }

    fun normalize(values: FloatArray?): FloatArray? {
        if (values == null || values.isEmpty()) return null
        var sum = 0f
        for (value in values) sum += value * value
        if (sum <= 0f) return null
        val inv = 1f / sqrt(sum)
        val result = FloatArray(values.size)
        for (i in values.indices) result[i] = values[i] * inv
        return result
    }

    fun euclideanDistance(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        val size = minOf(a.size, b.size)
        for (i in 0 until size) {
            val diff = a[i] - b[i]
            sum += diff * diff
        }
        return sqrt(sum)
    }

    fun average(existing: FloatArray, incoming: FloatArray): FloatArray {
        val size = maxOf(existing.size, incoming.size)
        val result = FloatArray(size)
        for (i in 0 until size) {
            result[i] = if (i < existing.size && i < incoming.size) {
                (existing[i] + incoming[i]) / 2f
            } else if (i < existing.size) {
                existing[i]
            } else {
                incoming[i]
            }
        }
        return result
    }
}
