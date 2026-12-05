package com.lazzy.gallery.data

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object MotionPhotoHelper {

    // Magic bytes for MP4 'ftyp' box: 0x66, 0x74, 0x79, 0x70
    private val FTYP_BYTES = byteArrayOf(0x66.toByte(), 0x74.toByte(), 0x79.toByte(), 0x70.toByte())

    /**
     * Checks if the given Uri points to a JPEG containing a Motion Photo (Google or Samsung format).
     */
    suspend fun isMotionPhoto(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            // Check cache first
            val cachedFile = getCachedVideoFile(context, uri)
            if (cachedFile.exists() && cachedFile.length() > 0) {
                return@withContext true
            }

            // Check ExifInterface XMP / MotionPhoto tags
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val exifInterface = ExifInterface(inputStream)
                val isMotionPhotoXmp = exifInterface.getAttribute(ExifInterface.TAG_XMP)
                    ?.contains("MotionPhoto", ignoreCase = true) == true ||
                        exifInterface.getAttribute("MotionPhoto") == "1"
                if (isMotionPhotoXmp) {
                    return@withContext true
                }
            }

            // Fallback: Check if file has embedded MP4 ftyp box near end of file
            val offset = findMp4FtypOffset(context, uri)
            return@withContext offset > 0L
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Extracts the embedded MP4 video stream from a Motion Photo into a cached temporary file.
     * Returns null if not a Motion Photo or extraction failed.
     */
    suspend fun getMotionVideoFile(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
        try {
            val cachedFile = getCachedVideoFile(context, uri)
            if (cachedFile.exists() && cachedFile.length() > 0) {
                return@withContext cachedFile
            }

            val offset = findMp4FtypOffset(context, uri)
            if (offset <= 0L) return@withContext null

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val skipped = inputStream.skip(offset)
                if (skipped < offset) {
                    var remaining = offset - skipped
                    val buffer = ByteArray(8192)
                    while (remaining > 0) {
                        val read = inputStream.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (read <= 0) break
                        remaining -= read
                    }
                }

                cachedFile.parentFile?.mkdirs()
                FileOutputStream(cachedFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }

            if (cachedFile.exists() && cachedFile.length() > 0) {
                cachedFile
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getCachedVideoFile(context: Context, uri: Uri): File {
        val cacheDir = File(context.cacheDir, "motion_photos")
        val filename = "motion_${uri.toString().hashCode()}.mp4"
        return File(cacheDir, filename)
    }

    /**
     * Scans for the last embedded MP4 'ftyp' header box in the file using FileChannel.
     * An MP4 atom box starts with a 4-byte size followed by 4-byte type 'ftyp'.
     * Returns the start offset of the MP4 atom box (ftyp_offset - 4), or -1 if not found.
     */
    private fun findMp4FtypOffset(context: Context, uri: Uri): Long {
        return try {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return -1L
            pfd.use { descriptor ->
                val fileLength = descriptor.statSize
                if (fileLength < 1024) return -1L

                FileInputStream(descriptor.fileDescriptor).use { fis ->
                    val channel = fis.channel
                    val maxScanBytes = minOf(fileLength, 15_000_000L)
                    val startScanOffset = fileLength - maxScanBytes
                    channel.position(startScanOffset)

                    val bufferSize = 64 * 1024
                    val buffer = java.nio.ByteBuffer.allocate(bufferSize)
                    var lastFtypFoundOffset = -1L

                    var currentOffset = startScanOffset
                    var bytesRead = channel.read(buffer)

                    while (bytesRead > 0) {
                        buffer.flip()
                        val array = buffer.array()
                        val limit = buffer.limit()
                        for (i in 0 until (limit - 4)) {
                            if (array[i] == FTYP_BYTES[0] &&
                                array[i + 1] == FTYP_BYTES[1] &&
                                array[i + 2] == FTYP_BYTES[2] &&
                                array[i + 3] == FTYP_BYTES[3]
                            ) {
                                val boxStartOffset = currentOffset + i - 4
                                if (boxStartOffset >= 0) {
                                    lastFtypFoundOffset = boxStartOffset
                                }
                            }
                        }
                        buffer.clear()
                        currentOffset = channel.position() - 4
                        if (currentOffset > startScanOffset) {
                            channel.position(currentOffset)
                        }
                        bytesRead = channel.read(buffer)
                    }

                    lastFtypFoundOffset
                }
            }
        } catch (_: Exception) {
            -1L
        }
    }
}
