package com.lazzy.gallery.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [MediaEntity::class], version = 8, exportSchema = false)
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

        // Face recognition (People & Faces) is removed; drop its tables.
        private val MIGRATION_6_8 = object : Migration(6, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS media_faces")
                db.execSQL("DROP TABLE IF EXISTS persons")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS media_faces")
                db.execSQL("DROP TABLE IF EXISTS persons")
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
                .addMigrations(MIGRATION_5_6, MIGRATION_6_8, MIGRATION_7_8)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
