package com.zipgallery.app.data.zip

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.zipgallery.app.data.db.GalleryImageEntity
import com.zipgallery.app.data.db.ZipSectionEntity
import com.zipgallery.app.data.model.ExtractionProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile

sealed interface ArchiveExtractionResult {
    data class Success(
        val section: ZipSectionEntity,
        val images: List<GalleryImageEntity>,
    ) : ArchiveExtractionResult

    data class EmptyArchive(val displayName: String) : ArchiveExtractionResult
    data class Failure(val displayName: String, val reason: String) : ArchiveExtractionResult
}

class ZipExtractor(private val context: Context) {

    private val archivesRootDir: File
        get() = File(context.filesDir, "archives").also { it.mkdirs() }

    suspend fun extractArchive(
        uri: Uri,
        archiveIndex: Int,
        totalArchives: Int,
        onProgress: (ExtractionProgress) -> Unit,
    ): ArchiveExtractionResult = withContext(Dispatchers.IO) {
        val (rawFileName, reportedSize) = queryDisplayNameAndSize(uri)
        val displayName = ZipPathSecurity.displayNameFromZipFileName(rawFileName)
        val timestamp = System.currentTimeMillis()
        val tempZipFile = File(context.cacheDir, "import_${timestamp}_${archiveIndex}.zip")
        val folderName = ZipPathSecurity.buildUniqueFolderName(displayName, timestamp + archiveIndex)
        val targetDir = File(archivesRootDir, folderName)

        try {
            onProgress(
                ExtractionProgress(
                    currentArchiveIndex = archiveIndex,
                    totalArchives = totalArchives,
                    currentArchiveName = displayName,
                    currentEntryName = rawFileName,
                    processedEntries = 0,
                    totalEntries = 0,
                    extractedImages = 0,
                )
            )

            // Copy SAF stream into cache file so ZipFile gives exact entry count, random access & Unicode support
            val copiedBytes = copyUriToFile(uri, tempZipFile)
            if (!verifyZipFile(tempZipFile)) {
                return@withContext ArchiveExtractionResult.Failure(
                    displayName = displayName,
                    reason = "Not a valid ZIP archive",
                )
            }

            targetDir.mkdirs()
            val extractedEntities = mutableListOf<GalleryImageEntity>()

            ZipFile(tempZipFile, StandardCharsets.UTF_8).use { zipFile ->
                val allEntries = zipFile.entries().toList()
                val totalEntries = allEntries.size.coerceAtLeast(1)
                var processedEntries = 0

                for (entry in allEntries) {
                    currentCoroutineContext().ensureActive()
                    processedEntries++

                    val entryName = ZipPathSecurity.resolveEntryName(entry)
                    val isImage = ZipPathSecurity.isExtractableImageEntry(entryName, entry.isDirectory)

                    if (!isImage) {
                        if (processedEntries == totalEntries || processedEntries % 10 == 0) {
                            onProgress(
                                ExtractionProgress(
                                    currentArchiveIndex = archiveIndex,
                                    totalArchives = totalArchives,
                                    currentArchiveName = displayName,
                                    currentEntryName = entryName.substringAfterLast('/'),
                                    processedEntries = processedEntries,
                                    totalEntries = totalEntries,
                                    extractedImages = extractedEntities.size,
                                )
                            )
                        }
                        continue
                    }

                    val safeRelativePath = ZipPathSecurity.normalizeRelativeSlashes(entryName)
                        ?: continue
                    val destinationFile = try {
                        ZipPathSecurity.resolveSafeDestination(targetDir, safeRelativePath)
                    } catch (_: SecurityException) {
                        // Skip unsafe zip-slip entry silently while protecting device storage
                        continue
                    }

                    destinationFile.parentFile?.mkdirs()

                    val bytesWritten = copyEntrySafely(zipFile, entry, destinationFile)
                    if (bytesWritten <= 0L) {
                        destinationFile.delete()
                        continue
                    }

                    val fileName = destinationFile.name
                    val mimeType = ZipPathSecurity.mimeTypeForFileName(fileName)
                    extractedEntities.add(
                        GalleryImageEntity(
                            sectionId = 0L, // Filled inside Room transaction
                            fileName = fileName,
                            relativePath = safeRelativePath,
                            absolutePath = destinationFile.absolutePath,
                            sizeBytes = bytesWritten,
                            mimeType = mimeType,
                            importedAtMillis = timestamp,
                        )
                    )

                    onProgress(
                        ExtractionProgress(
                            currentArchiveIndex = archiveIndex,
                            totalArchives = totalArchives,
                            currentArchiveName = displayName,
                            currentEntryName = fileName,
                            processedEntries = processedEntries,
                            totalEntries = totalEntries,
                            extractedImages = extractedEntities.size,
                        )
                    )
                }
            }

            if (extractedEntities.isEmpty()) {
                targetDir.deleteRecursively()
                return@withContext ArchiveExtractionResult.EmptyArchive(displayName)
            }

            val section = ZipSectionEntity(
                displayName = displayName,
                folderName = folderName,
                sourceUri = uri.toString(),
                sourceSizeBytes = if (reportedSize > 0L) reportedSize else copiedBytes,
                imageCount = extractedEntities.size,
                importedAtMillis = timestamp,
            )

            ArchiveExtractionResult.Success(
                section = section,
                images = extractedEntities,
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            targetDir.deleteRecursively()
            throw e
        } catch (e: Exception) {
            targetDir.deleteRecursively()
            ArchiveExtractionResult.Failure(
                displayName = displayName,
                reason = e.localizedMessage ?: "Extraction failed",
            )
        } finally {
            tempZipFile.delete()
        }
    }

    fun deleteArchiveFolder(folderName: String) {
        val canonicalRoot = archivesRootDir.canonicalFile
        val folder = File(canonicalRoot, folderName).canonicalFile
        if (folder.path.startsWith(canonicalRoot.path + File.separator) && folder.exists()) {
            folder.deleteRecursively()
        }
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long> {
        var displayName: String? = null
        var size = -1L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "archive.zip"
        return (displayName?.takeIf { it.isNotBlank() } ?: fallbackName) to size
    }

    private suspend fun copyUriToFile(uri: Uri, destination: File): Long {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open selected ZIP file")
        input.use { stream ->
            BufferedInputStream(stream, 16 * 1024).use { bis ->
                BufferedOutputStream(FileOutputStream(destination), 16 * 1024).use { bos ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = bis.read(buffer)
                        if (read == -1) break
                        bos.write(buffer, 0, read)
                        total += read
                    }
                    bos.flush()
                    return total
                }
            }
        }
    }

    private fun verifyZipFile(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        val header = ByteArray(4)
        val read = FileInputStream(file).use { it.read(header) }
        return ZipPathSecurity.hasZipMagicBytes(header, read)
    }

    private suspend fun copyEntrySafely(
        zipFile: ZipFile,
        entry: java.util.zip.ZipEntry,
        destination: File,
    ): Long {
        val maxBytes = ZipPathSecurity.maxSingleImageBytes()
        var total = 0L
        zipFile.getInputStream(entry).use { input ->
            BufferedOutputStream(FileOutputStream(destination), 16 * 1024).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) {
                        throw IOException("Image entry exceeded safety size limit")
                    }
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }
        return total
    }
}
