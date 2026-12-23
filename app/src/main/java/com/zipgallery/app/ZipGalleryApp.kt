package com.zipgallery.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.zipgallery.app.data.db.ZipGalleryDatabase
import com.zipgallery.app.data.preferences.AppPreferences
import com.zipgallery.app.data.repository.ZipGalleryRepository
import com.zipgallery.app.data.storage.MediaStorageManager
import com.zipgallery.app.data.zip.ZipExtractor
import java.io.File

class ZipGalleryApp : Application(), ImageLoaderFactory {

    lateinit var preferences: AppPreferences
        private set

    lateinit var storageManager: MediaStorageManager
        private set

    lateinit var repository: ZipGalleryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        storageManager = MediaStorageManager(this)
        val database = ZipGalleryDatabase.getInstance(this)
        val extractor = ZipExtractor(this)
        repository = ZipGalleryRepository(
            dao = database.dao(),
            zipExtractor = extractor,
            storageManager = storageManager,
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .allowHardware(true)
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
