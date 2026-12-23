package com.zipgallery.app.data.repository

import android.net.Uri
import com.zipgallery.app.data.db.GalleryImageEntity
import com.zipgallery.app.data.db.ZipGalleryDao
import com.zipgallery.app.data.db.ZipSectionEntity
import com.zipgallery.app.data.model.ExtractionProgress
import com.zipgallery.app.data.model.GalleryImage
import com.zipgallery.app.data.model.GallerySection
import com.zipgallery.app.data.model.ScannedZipFile
import com.zipgallery.app.data.model.SectionSortOrder
import com.zipgallery.app.data.storage.MediaStorageManager
import com.zipgallery.app.data.storage.SaveResult
import com.zipgallery.app.data.zip.ArchiveExtractionResult
import com.zipgallery.app.data.zip.ZipExtractor
import com.zipgallery.app.util.NaturalSortComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File

data class BatchImportResult(
    val importedArchives: Int,
    val totalImages: Int,
    val emptyArchives: Int,
    val failedArchives: Int,
    val lastError: String?,
)

class ZipGalleryRepository(
    private val dao: ZipGalleryDao,
    private val zipExtractor: ZipExtractor,
    private val storageManager: MediaStorageManager,
) {

    fun observeGallerySections(sortOrderFlow: Flow<SectionSortOrder>): Flow<List<GallerySection>> {
        return combine(
            dao.observeSections(),
            dao.observeAllImages(),
            sortOrderFlow,
        ) { sectionEntities, imageEntities, sortOrder ->
            val imagesBySection = imageEntities
                .groupBy { it.sectionId }
                .mapValues { (_, list) ->
                    list.map { it.toDomain() }
                        .sortedWith { a, b ->
                            NaturalSortComparator.compare(a.relativePath, b.relativePath)
                        }
                }

            val sections = sectionEntities.map { entity ->
                val images = imagesBySection[entity.id].orEmpty()
                entity.toDomain(images)
            }

            when (sortOrder) {
                SectionSortOrder.IMPORT_DATE_DESC ->
                    sections.sortedByDescending { it.importedAtMillis }
                SectionSortOrder.IMPORT_DATE_ASC ->
                    sections.sortedBy { it.importedAtMillis }
                SectionSortOrder.NAME_ASC ->
                    sections.sortedWith { a, b ->
                        NaturalSortComparator.compare(a.displayName, b.displayName)
                    }
                SectionSortOrder.NAME_DESC ->
                    sections.sortedWith { a, b ->
                        NaturalSortComparator.compare(b.displayName, a.displayName)
                    }
            }
        }
    }

    suspend fun importZipUris(
        uris: List<Uri>,
        onProgress: (ExtractionProgress) -> Unit,
    ): BatchImportResult = withContext(Dispatchers.IO) {
        var imported = 0
        var totalImages = 0
        var emptyCount = 0
        var failedCount = 0
        var lastError: String? = null

        uris.forEachIndexed { index, uri ->
            when (val result = zipExtractor.extractArchive(uri, index + 1, uris.size, onProgress)) {
                is ArchiveExtractionResult.Success -> {
                    dao.insertSectionWithImages(result.section) { sectionId ->
                        result.images.map { it.copy(sectionId = sectionId) }
                    }
                    imported++
                    totalImages += result.images.size
                }
                is ArchiveExtractionResult.EmptyArchive -> emptyCount++
                is ArchiveExtractionResult.Failure -> {
                    failedCount++
                    lastError = "${result.displayName}: ${result.reason}"
                }
            }
        }

        BatchImportResult(
            importedArchives = imported,
            totalImages = totalImages,
            emptyArchives = emptyCount,
            failedArchives = failedCount,
            lastError = lastError,
        )
    }

    suspend fun deleteImages(imageIds: Collection<Long>): Int = withContext(Dispatchers.IO) {
        if (imageIds.isEmpty()) return@withContext 0
        val idList = imageIds.toList()
        val entities = dao.getImagesByIds(idList)
        val affectedSectionIds = entities.map { it.sectionId }.toSet()

        entities.forEach { entity ->
            runCatching { File(entity.absolutePath).delete() }
        }
        dao.deleteImagesByIds(idList)

        for (sectionId in affectedSectionIds) {
            val remaining = dao.countImagesInSection(sectionId)
            if (remaining <= 0) {
                val section = dao.getSectionById(sectionId)
                if (section != null) {
                    zipExtractor.deleteArchiveFolder(section.folderName)
                }
                dao.deleteSectionById(sectionId)
            } else {
                dao.updateSectionImageCount(sectionId, remaining)
            }
        }

        entities.size
    }

    suspend fun deleteSection(sectionId: Long): String? = withContext(Dispatchers.IO) {
        val section = dao.getSectionById(sectionId) ?: return@withContext null
        zipExtractor.deleteArchiveFolder(section.folderName)
        dao.deleteSectionById(sectionId)
        section.displayName
    }

    suspend fun scanDownloadsForZips(savedTreeUri: Uri?): List<ScannedZipFile> =
        withContext(Dispatchers.IO) {
            val importedUris = dao.getAllSourceUris().toSet()
            storageManager.scanDownloadsForZips(savedTreeUri, importedUris)
        }

    suspend fun saveImagesToGallery(
        images: List<GalleryImage>,
        albumNamesBySectionId: Map<Long, String>,
    ): SaveResult = storageManager.saveImagesToGallery(images, albumNamesBySectionId)

    /**
     * Cleans up any database entries whose backing files were externally removed.
     */
    suspend fun reconcileMissingFiles() = withContext(Dispatchers.IO) {
        val sections = dao.getAllSections()
        for (section in sections) {
            val images = dao.getImagesBySectionId(section.id)
            val missingIds = images.filter { !File(it.absolutePath).exists() }.map { it.id }
            if (missingIds.isNotEmpty()) {
                dao.deleteImagesByIds(missingIds)
            }
            val remaining = images.size - missingIds.size
            if (remaining <= 0) {
                zipExtractor.deleteArchiveFolder(section.folderName)
                dao.deleteSectionById(section.id)
            } else if (remaining != section.imageCount) {
                dao.updateSectionImageCount(section.id, remaining)
            }
        }
    }

    private fun ZipSectionEntity.toDomain(images: List<GalleryImage>) = GallerySection(
        id = id,
        displayName = displayName,
        folderName = folderName,
        sourceUri = sourceUri,
        sourceSizeBytes = sourceSizeBytes,
        imageCount = images.size,
        importedAtMillis = importedAtMillis,
        images = images,
    )

    private fun GalleryImageEntity.toDomain() = GalleryImage(
        id = id,
        sectionId = sectionId,
        fileName = fileName,
        relativePath = relativePath,
        absolutePath = absolutePath,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        importedAtMillis = importedAtMillis,
    )
}
