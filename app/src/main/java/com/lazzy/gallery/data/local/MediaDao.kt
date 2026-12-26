package com.lazzy.gallery.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

data class MediaIdModified(val id: Long, val dateModified: Long)

data class MediaSyncState(val id: Long, val dateModified: Long, val isTrashed: Boolean)

data class MediaExifCandidate(val id: Long, val uriString: String)

data class ExifUpdate(
    val id: Long,
    val cameraModel: String?,
    val lensModel: String?,
    val aperture: String?,
    val iso: String?,
    val exposureTime: String?,
    val focalLength: String?
)

data class AlbumSummaryRow(
    val albumName: String,
    val coverUriString: String,
    val mediaCount: Int
)

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_index WHERE isTrashed = 0 AND isHidden = 0 ORDER BY dateAdded DESC")
    fun getAllMediaFlow(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_index WHERE isTrashed = 0 AND isHidden = 0 ORDER BY dateAdded DESC")
    suspend fun getAllMedia(): List<MediaEntity>

    @Query("SELECT * FROM media_index WHERE isTrashed = 0 AND isHidden = 0 AND isFavorite = 1 ORDER BY dateAdded DESC")
    suspend fun getFavoriteMedia(): List<MediaEntity>

    @Query("""
        SELECT * FROM media_index
        WHERE isTrashed = 0 AND isHidden = 0
          AND (:includeVideos = 1 OR isVideo = 0)
          AND (:videosOnly = 0 OR isVideo = 1)
          AND (
            :query = '' OR
            displayName LIKE '%' || :query || '%' ESCAPE '\' OR
            albumName LIKE '%' || :query || '%' ESCAPE '\' OR
            COALESCE(ocrText, '') LIKE '%' || :query || '%' ESCAPE '\'
          )
        ORDER BY dateAdded DESC
        LIMIT :limit
    """)
    suspend fun searchMedia(query: String, includeVideos: Int, videosOnly: Int, limit: Int): List<MediaEntity>

    @Query("SELECT * FROM media_index WHERE isTrashed = 0 AND isHidden = 0 ORDER BY dateAdded DESC")
    fun getAllMediaBlocking(): List<MediaEntity>

    @Query("SELECT * FROM media_index WHERE isTrashed = 0 AND isHidden = 0 ORDER BY dateAdded DESC LIMIT :limit")
    fun getRecentMediaBlocking(limit: Int): List<MediaEntity>

    @Query("SELECT * FROM media_index WHERE isTrashed = 0 AND isHidden = 0 ORDER BY dateAdded DESC")
    fun pagingSource(): androidx.paging.PagingSource<Int, MediaEntity>

    @RawQuery(observedEntities = [MediaEntity::class])
    fun pagingSourceRaw(query: SupportSQLiteQuery): androidx.paging.PagingSource<Int, MediaEntity>

    @Query("""
        SELECT albumName,
               (SELECT uriString FROM media_index m2
                WHERE m2.albumName = m1.albumName AND m2.isTrashed = 0 AND m2.isHidden = 0
                ORDER BY m2.dateAdded DESC LIMIT 1) AS coverUriString,
               COUNT(*) AS mediaCount
        FROM media_index m1
        WHERE isTrashed = 0 AND isHidden = 0
        GROUP BY albumName
        ORDER BY mediaCount DESC
    """)
    fun getAlbumSummariesFlow(): Flow<List<AlbumSummaryRow>>

    @Query("SELECT id, dateModified FROM media_index")
    suspend fun getExistingIdAndModified(): List<MediaIdModified>

    @Query("SELECT id, dateModified, isTrashed FROM media_index")
    suspend fun getExistingSyncState(): List<MediaSyncState>

    @Query("SELECT COUNT(*) FROM media_index WHERE isTrashed = 0")
    suspend fun getCount(): Int

    @Query("SELECT id FROM media_index WHERE isTrashed = 0 AND isHidden = 0 ORDER BY dateAdded DESC")
    suspend fun getAllActiveIds(): List<Long>

    @Query("SELECT uriString FROM media_index WHERE id IN (:ids)")
    suspend fun getUriStringsByIds(ids: List<Long>): List<String>

    @Query("SELECT * FROM media_index WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: Long): MediaEntity?

    @Query("SELECT * FROM media_index WHERE isTrashed = 1 ORDER BY dateAdded DESC")
    suspend fun getTrashedMedia(): List<MediaEntity>

    @Query("SELECT * FROM media_index WHERE albumName = :albumName AND isTrashed = 0 AND isHidden = 0 ORDER BY dateAdded DESC")
    suspend fun getMediaByAlbum(albumName: String): List<MediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(mediaList: List<MediaEntity>)

    @Query("DELETE FROM media_index WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM media_index")
    suspend fun clearAll()

    @Query("UPDATE media_index SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE media_index SET isHidden = :isHidden WHERE id = :id")
    suspend fun updateHidden(id: Long, isHidden: Boolean)

    @Query("UPDATE media_index SET isTrashed = :isTrashed WHERE id IN (:ids)")
    suspend fun updateTrashed(ids: List<Long>, isTrashed: Boolean)

    @Query("UPDATE media_index SET ocrText = :text WHERE id = :id")
    suspend fun updateOcrText(id: Long, text: String)

    @Transaction
    suspend fun updateOcrTexts(entries: List<Pair<Long, String>>) {
        for ((id, text) in entries) {
            updateOcrText(id, text)
        }
    }

    @Transaction
    suspend fun updateExifBatch(entries: List<ExifUpdate>) {
        for (entry in entries) {
            updateExif(
                id = entry.id,
                cameraModel = entry.cameraModel,
                lensModel = entry.lensModel,
                aperture = entry.aperture,
                iso = entry.iso,
                exposureTime = entry.exposureTime,
                focalLength = entry.focalLength
            )
        }
    }

    @Query("UPDATE media_index SET pHash = :hash WHERE id = :id")
    suspend fun updatePHash(id: Long, hash: Long)

    @Transaction
    suspend fun updatePHashes(entries: List<Pair<Long, Long>>) {
        for ((id, hash) in entries) {
            updatePHash(id, hash)
        }
    }

    @Query("""
        SELECT id, uriString FROM media_index
        WHERE isVideo = 0 AND cameraModel IS NULL
        ORDER BY dateAdded DESC
        LIMIT :limit
    """)
    suspend fun getMediaMissingExif(limit: Int): List<MediaExifCandidate>

    @Query("""
        UPDATE media_index SET
            cameraModel = :cameraModel,
            lensModel = :lensModel,
            aperture = :aperture,
            iso = :iso,
            exposureTime = :exposureTime,
            focalLength = :focalLength
        WHERE id = :id
    """)
    suspend fun updateExif(
        id: Long,
        cameraModel: String?,
        lensModel: String?,
        aperture: String?,
        iso: String?,
        exposureTime: String?,
        focalLength: String?
    )

    @Query("""
        SELECT * FROM media_index
        WHERE isTrashed = 0 AND isHidden = 0 AND isVideo = 0
          AND strftime('%m-%d', dateAdded, 'unixepoch', 'localtime') = :monthDay
          AND dateAdded < :todayStartSec
        ORDER BY dateAdded DESC
        LIMIT :limit
    """)
    suspend fun getMediaOnThisDay(monthDay: String, todayStartSec: Long, limit: Int): List<MediaEntity>

    @Query("""
        SELECT * FROM media_index
        WHERE isTrashed = 0 AND isHidden = 0 AND isVideo = 0
        ORDER BY RANDOM()
        LIMIT :limit
    """)
    suspend fun getRandomMedia(limit: Int): List<MediaEntity>

    @Query("SELECT COUNT(*) FROM media_index WHERE ocrText IS NOT NULL AND ocrText != ''")
    suspend fun getOcrIndexedCount(): Int

    @Query("UPDATE media_index SET ocrText = NULL")
    suspend fun clearAllOcrData()
}
