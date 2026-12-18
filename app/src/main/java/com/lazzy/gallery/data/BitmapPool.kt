package com.lazzy.gallery.data

import android.graphics.Bitmap
import java.util.concurrent.ConcurrentLinkedQueue

object BitmapPool {
    private val pool = ConcurrentLinkedQueue<Bitmap>()
    private const val MAX_POOL_SIZE = 24

    fun obtain(width: Int, height: Int, config: Bitmap.Config = Bitmap.Config.ARGB_8888): Bitmap {
        val iterator = pool.iterator()
        while (iterator.hasNext()) {
            val bmp = iterator.next()
            if (bmp.width == width && bmp.height == height && bmp.config == config && !bmp.isRecycled) {
                iterator.remove()
                try {
                    bmp.eraseColor(0)
                    return bmp
                } catch (_: Exception) { }
            }
        }
        return try {
            Bitmap.createBitmap(width, height, config)
        } catch (_: Exception) {
            Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        }
    }

    fun recycle(bitmap: Bitmap?) {
        if (bitmap == null || bitmap.isRecycled) return
        if (pool.size < MAX_POOL_SIZE && !bitmap.isRecycled) {
            try {
                pool.offer(bitmap)
            } catch (_: Exception) { }
        } else {
            try {
                bitmap.recycle()
            } catch (_: Exception) { }
        }
    }
}
