package com.lazzy.gallery.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val personId: Long = 0L,
    val name: String,
    val coverUriString: String,
    val faceCount: Int = 1
)

@Entity(tableName = "media_faces")
data class MediaFaceEntity(
    @PrimaryKey(autoGenerate = true) val faceId: Long = 0L,
    val mediaId: Long,
    val personId: Long,
    val boundingBox: String
)
