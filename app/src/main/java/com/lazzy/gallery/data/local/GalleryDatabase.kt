package com.lazzy.gallery.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [MediaEntity::class, PersonEntity::class, MediaFaceEntity::class], version = 7, exportSchema = false)
abstract class GalleryDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    companion object {
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_index ADD COLUMN cameraModel TEXT")
                db.execSQL("ALTER TABLE media_index ADD COLUMN lensModel TEXT")
                db.execSQL("ALTER TABLE media_index ADD COLUMN aperture TEXT")
                db.execSQL("ALTER TABLE media_index ADD COLUMN iso TEXT")
                db.execSQL("ALTER TABLE media_index ADD COLUMN exposureTime TEXT")
                db.execSQL("ALTER TABLE media_index ADD COLUMN focalLength TEXT")
            }
        }

        // The previous People & Faces grouping used a position-based heuristic.
        // It is replaced by embedding-based clustering, so stored groups are
        // rebuilt from scratch on the next face scan.
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_index ADD COLUMN facesScanned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE media_faces ADD COLUMN embedding BLOB")
                db.execSQL("ALTER TABLE media_faces ADD COLUMN quality REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE persons ADD COLUMN faceEmbedding BLOB")
                db.execSQL("DELETE FROM media_faces")
                db.execSQL("DELETE FROM persons")
            }
        }

        @Volatile
        private var INSTANCE: GalleryDatabase? = null

        fun getInstance(context: Context): GalleryDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    GalleryDatabase::class.java,
                    "gallery_local_db"
                )
                .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
