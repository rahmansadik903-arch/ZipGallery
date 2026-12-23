package com.zipgallery.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ZipGalleryDao {

    @Query("SELECT * FROM zip_sections ORDER BY imported_at_millis DESC")
    fun observeSections(): Flow<List<ZipSectionEntity>>

    @Query("SELECT * FROM gallery_images")
    fun observeAllImages(): Flow<List<GalleryImageEntity>>

    @Query("SELECT * FROM zip_sections")
    suspend fun getAllSections(): List<ZipSectionEntity>

    @Query("SELECT * FROM gallery_images WHERE id IN (:imageIds)")
    suspend fun getImagesByIds(imageIds: List<Long>): List<GalleryImageEntity>

    @Query("SELECT * FROM gallery_images WHERE section_id = :sectionId")
    suspend fun getImagesBySectionId(sectionId: Long): List<GalleryImageEntity>

    @Query("SELECT * FROM zip_sections WHERE id = :sectionId LIMIT 1")
    suspend fun getSectionById(sectionId: Long): ZipSectionEntity?

    @Query("SELECT source_uri FROM zip_sections WHERE source_uri IS NOT NULL")
    suspend fun getAllSourceUris(): List<String>

    @Query("SELECT display_name FROM zip_sections")
    suspend fun getAllDisplayNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSection(section: ZipSectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImages(images: List<GalleryImageEntity>)

    @Transaction
    suspend fun insertSectionWithImages(
        section: ZipSectionEntity,
        imagesBuilder: (sectionId: Long) -> List<GalleryImageEntity>,
    ): Long {
        val sectionId = insertSection(section)
        insertImages(imagesBuilder(sectionId))
        return sectionId
    }

    @Query("DELETE FROM gallery_images WHERE id IN (:imageIds)")
    suspend fun deleteImagesByIds(imageIds: List<Long>)

    @Query("DELETE FROM zip_sections WHERE id = :sectionId")
    suspend fun deleteSectionById(sectionId: Long)

    @Query("SELECT COUNT(*) FROM gallery_images WHERE section_id = :sectionId")
    suspend fun countImagesInSection(sectionId: Long): Int

    @Query("UPDATE zip_sections SET image_count = :count WHERE id = :sectionId")
    suspend fun updateSectionImageCount(sectionId: Long, count: Int)
}
