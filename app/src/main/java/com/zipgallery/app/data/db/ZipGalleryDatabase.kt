package com.zipgallery.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ZipSectionEntity::class,
        GalleryImageEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class ZipGalleryDatabase : RoomDatabase() {
    abstract fun dao(): ZipGalleryDao

    companion object {
        @Volatile
        private var INSTANCE: ZipGalleryDatabase? = null

        fun getInstance(context: Context): ZipGalleryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZipGalleryDatabase::class.java,
                    "zip_gallery.db",
                ).fallbackToDestructiveMigrationOnDowngrade().build().also {
                    INSTANCE = it
                }
            }
        }
    }
}
