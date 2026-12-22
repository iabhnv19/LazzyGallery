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

    /** Removes rows for media no longer present in MediaStore. */
    @Query("DELETE FROM media_index WHERE id NOT IN (:activeIds)")
    suspend fun deleteStaleIds(activeIds: List<Long>)

    @Query("DELETE FROM media_index")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(entities: List<MediaEntity>) {
        clearAll()
        insertAll(entities)
    }

    @Transaction
    suspend fun syncIncremental(entities: List<MediaEntity>) {
        if (entities.isEmpty()) return
        insertAll(entities)
        deleteStaleIds(entities.map { it.id })
    }

    @Query("UPDATE media_index SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE media_index SET isHidden = :isHidden WHERE id = :id")
    suspend fun updateHidden(id: Long, isHidden: Boolean)

    @Query("UPDATE media_index SET isTrashed = :isTrashed WHERE id IN (:ids)")
    suspend fun updateTrashed(ids: List<Long>, isTrashed: Boolean)

    @Query("UPDATE media_index SET ocrText = :text WHERE id = :id")
    suspend fun updateOcrText(id: Long, text: String)

    @Query("UPDATE media_index SET pHash = :hash WHERE id = :id")
    suspend fun updatePHash(id: Long, hash: Long)

    @Query("""
        SELECT id, uriString FROM media_index
        WHERE isVideo = 0 AND cameraModel IS NULL
        ORDER BY dateAdded DESC
        LIMIT :limit
    """)
    suspend fun getMediaMissingExif(limit: Int): List<MediaExifCandidate>

    @Query("""
        SELECT * FROM media_index
        WHERE isVideo = 0 AND isTrashed = 0 AND isHidden = 0 AND facesScanned = 0
        ORDER BY dateAdded DESC
        LIMIT :limit
    """)
    suspend fun getMediaPendingFaceScan(limit: Int): List<MediaEntity>

    @Query("SELECT COUNT(*) FROM media_index WHERE isVideo = 0 AND isTrashed = 0 AND isHidden = 0 AND facesScanned = 0")
    suspend fun getPendingFaceScanCount(): Int

    @Query("UPDATE media_index SET facesScanned = 1 WHERE id = :id")
    suspend fun markFaceScanned(id: Long)

    @Query("UPDATE persons SET faceCount = (SELECT COUNT(*) FROM media_faces f WHERE f.personId = persons.personId)")
    suspend fun recalculatePersonFaceCounts()

    @Query("UPDATE persons SET coverUriString = (SELECT m.uriString FROM media_index m JOIN media_faces f ON m.id = f.mediaId WHERE f.personId = persons.personId AND m.isTrashed = 0 AND m.isHidden = 0 ORDER BY m.dateAdded DESC LIMIT 1) WHERE EXISTS (SELECT 1 FROM media_faces f WHERE f.personId = persons.personId)")
    suspend fun recalculatePersonCovers()

    @Query("UPDATE persons SET faceEmbedding = :faceEmbedding WHERE personId = :personId")
    suspend fun updatePersonEmbedding(personId: Long, faceEmbedding: ByteArray?)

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

    @Query("SELECT COUNT(*) FROM media_index WHERE ocrText IS NOT NULL AND ocrText != ''")
    suspend fun getOcrIndexedCount(): Int

    @Query("UPDATE media_index SET ocrText = NULL")
    suspend fun clearAllOcrData()

    @Query("SELECT * FROM persons ORDER BY faceCount DESC")
    fun getAllPersonsFlow(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM persons ORDER BY faceCount DESC")
    suspend fun getAllPersons(): List<PersonEntity>

    @Query("SELECT * FROM persons WHERE personId = :personId")
    suspend fun getPersonById(personId: Long): PersonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPerson(person: PersonEntity): Long

    @Query("UPDATE persons SET name = :name WHERE personId = :personId")
    suspend fun updatePersonName(personId: Long, name: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaFaces(faces: List<MediaFaceEntity>)

    @Query("""
        SELECT DISTINCT m.* FROM media_index m
        JOIN media_faces f ON m.id = f.mediaId
        WHERE f.personId = :personId AND m.isTrashed = 0 AND m.isHidden = 0
        ORDER BY m.dateAdded DESC
    """)
    suspend fun getMediaByPersonId(personId: Long): List<MediaEntity>
}
