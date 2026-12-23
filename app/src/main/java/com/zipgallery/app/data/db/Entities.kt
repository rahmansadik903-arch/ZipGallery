package com.zipgallery.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "zip_sections",
    indices = [
        Index(value = ["folder_name"], unique = true),
        Index(value = ["imported_at_millis"]),
    ],
)
data class ZipSectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "folder_name")
    val folderName: String,
    @ColumnInfo(name = "source_uri")
    val sourceUri: String?,
    @ColumnInfo(name = "source_size_bytes")
    val sourceSizeBytes: Long,
    @ColumnInfo(name = "image_count")
    val imageCount: Int,
    @ColumnInfo(name = "imported_at_millis")
    val importedAtMillis: Long,
)

@Entity(
    tableName = "gallery_images",
    foreignKeys = [
        ForeignKey(
            entity = ZipSectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["section_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["section_id"]),
    ],
)
data class GalleryImageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "section_id")
    val sectionId: Long,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "relative_path")
    val relativePath: String,
    @ColumnInfo(name = "absolute_path")
    val absolutePath: String,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "imported_at_millis")
    val importedAtMillis: Long,
)
