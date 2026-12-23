package com.zipgallery.app.data.model

import androidx.compose.runtime.Immutable

enum class AppLanguage(val code: String) {
    BENGALI("bn"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: BENGALI
    }
}

enum class SectionSortOrder {
    IMPORT_DATE_DESC,
    IMPORT_DATE_ASC,
    NAME_ASC,
    NAME_DESC;

    companion object {
        fun fromName(name: String?): SectionSortOrder =
            entries.firstOrNull { it.name == name } ?: IMPORT_DATE_DESC
    }
}

@Immutable
data class GalleryImage(
    val id: Long,
    val sectionId: Long,
    val fileName: String,
    val relativePath: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val importedAtMillis: Long,
)

@Immutable
data class GallerySection(
    val id: Long,
    val displayName: String,
    val folderName: String,
    val sourceUri: String?,
    val sourceSizeBytes: Long,
    val imageCount: Int,
    val importedAtMillis: Long,
    val images: List<GalleryImage>,
)

@Immutable
data class ExtractionProgress(
    val currentArchiveIndex: Int,
    val totalArchives: Int,
    val currentArchiveName: String,
    val currentEntryName: String,
    val processedEntries: Int,
    val totalEntries: Int,
    val extractedImages: Int,
) {
    val fraction: Float
        get() = if (totalEntries <= 0) {
            0f
        } else {
            (processedEntries.toFloat() / totalEntries.toFloat()).coerceIn(0f, 1f)
        }
}

@Immutable
data class ScannedZipFile(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
    val alreadyImported: Boolean,
)

sealed interface UiToastEvent {
    data class ImportComplete(
        val importedArchives: Int,
        val totalImages: Int,
        val emptyArchives: Int,
        val failedArchives: Int,
    ) : UiToastEvent

    data class SavedToGallery(val savedCount: Int, val failedCount: Int) : UiToastEvent
    data class DeletedImages(val count: Int) : UiToastEvent
    data class DeletedSection(val name: String) : UiToastEvent
    data class Error(val detail: String) : UiToastEvent
    data object NoImagesToSave : UiToastEvent
    data object NoImagesToShare : UiToastEvent
}
