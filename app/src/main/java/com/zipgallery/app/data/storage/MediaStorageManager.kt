package com.zipgallery.app.data.storage

import android.content.ClipData
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.zipgallery.app.data.model.GalleryImage
import com.zipgallery.app.data.model.ScannedZipFile
import com.zipgallery.app.util.NaturalSortComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale

data class SaveResult(
    val savedCount: Int,
    val failedCount: Int,
)

class MediaStorageManager(private val context: Context) {

    /**
     * Builds an initial URI hint pointing directly to the phone's Downloads directory
     * for [DocumentsContract.EXTRA_INITIAL_URI] in OpenDocumentTree.
     */
    fun getDownloadsInitialUri(): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents",
                    "primary:Download",
                )
            }.getOrNull()
        } else {
            null
        }
    }

    /**
     * Scans visible ZIP files using scoped storage only:
     * 1. Queries MediaStore.Downloads (API 29+) for any ZIPs visible to this app.
     * 2. If the user previously granted a Downloads SAF tree URI, scans that tree too.
     */
    suspend fun scanDownloadsForZips(
        savedTreeUri: Uri?,
        importedSourceUris: Set<String>,
    ): List<ScannedZipFile> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, ScannedZipFile>()

        // 1. Scan persisted SAF tree URI (gives full access to user-chosen Downloads folder)
        if (savedTreeUri != null) {
            runCatching {
                val root = DocumentFile.fromTreeUri(context, savedTreeUri)
                if (root != null && root.canRead()) {
                    collectZipsFromDocumentTree(root, importedSourceUris, found, depth = 0)
                }
            }
        }

        // 2. Also query MediaStore.Downloads on API 29+ (scoped storage safe, no permissions needed)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val projection = arrayOf(
                    MediaStore.Downloads._ID,
                    MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE,
                    MediaStore.Downloads.DATE_MODIFIED,
                    MediaStore.Downloads.MIME_TYPE,
                )
                val selection = "(${MediaStore.Downloads.MIME_TYPE} = ? OR ${MediaStore.Downloads.MIME_TYPE} = ? OR LOWER(${MediaStore.Downloads.DISPLAY_NAME}) LIKE ?)"
                val selectionArgs = arrayOf("application/zip", "application/x-zip-compressed", "%.zip")

                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    selectionArgs,
                    "${MediaStore.Downloads.DATE_MODIFIED} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: continue
                        val size = cursor.getLong(sizeCol)
                        val modifiedMillis = cursor.getLong(dateCol) * 1000L
                        val uri = ContentUris.withAppendedId(collection, id).toString()
                        if (!found.values.any { it.displayName.equals(name, ignoreCase = true) && it.sizeBytes == size }) {
                            found[uri] = ScannedZipFile(
                                uriString = uri,
                                displayName = name,
                                sizeBytes = size,
                                modifiedAtMillis = modifiedMillis,
                                alreadyImported = uri in importedSourceUris,
                            )
                        }
                    }
                }
            }
        }

        found.values.sortedWith { a, b ->
            val cmp = b.modifiedAtMillis.compareTo(a.modifiedAtMillis)
            if (cmp != 0) cmp else NaturalSortComparator.compare(a.displayName, b.displayName)
        }
    }

    private fun collectZipsFromDocumentTree(
        folder: DocumentFile,
        importedSourceUris: Set<String>,
        out: MutableMap<String, ScannedZipFile>,
        depth: Int,
    ) {
        if (depth > 2) return
        val children = folder.listFiles()
        for (doc in children) {
            if (doc.isDirectory) {
                if (depth < 2 && doc.name?.startsWith('.') != true) {
                    collectZipsFromDocumentTree(doc, importedSourceUris, out, depth + 1)
                }
            } else {
                val name = doc.name ?: continue
                val mime = doc.type?.lowercase(Locale.ROOT) ?: ""
                val isZip = name.lowercase(Locale.ROOT).endsWith(".zip") ||
                    mime == "application/zip" ||
                    mime == "application/x-zip-compressed"
                if (isZip) {
                    val uriStr = doc.uri.toString()
                    out[uriStr] = ScannedZipFile(
                        uriString = uriStr,
                        displayName = name,
                        sizeBytes = doc.length(),
                        modifiedAtMillis = doc.lastModified(),
                        alreadyImported = uriStr in importedSourceUris,
                    )
                }
            }
        }
    }

    /**
     * Saves images to the phone's public Gallery inside Pictures/Zip Gallery/<albumName>.
     * Uses MediaStore with RELATIVE_PATH + IS_PENDING on Android 10+ (Scoped Storage compliant).
     */
    suspend fun saveImagesToGallery(
        images: List<GalleryImage>,
        albumNamesBySectionId: Map<Long, String>,
    ): SaveResult = withContext(Dispatchers.IO) {
        var saved = 0
        var failed = 0

        for (image in images) {
            val file = File(image.absolutePath)
            if (!file.exists()) {
                failed++
                continue
            }

            val rawAlbum = albumNamesBySectionId[image.sectionId] ?: "Imported"
            val safeAlbum = rawAlbum
                .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
                .trim()
                .take(48)
                .ifBlank { "Imported" }

            val ok = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, image.fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, image.mimeType)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/Zip Gallery/$safeAlbum",
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }

                val resolver = context.contentResolver
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }

                val targetUri = resolver.insert(collection, values)
                    ?: error("MediaStore insert returned null")

                try {
                    resolver.openOutputStream(targetUri)?.use { output ->
                        FileInputStream(file).use { input ->
                            input.copyTo(output, bufferSize = 16 * 1024)
                        }
                    } ?: error("Unable to open MediaStore output stream")

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val publishValues = ContentValues().apply {
                            put(MediaStore.Images.Media.IS_PENDING, 0)
                        }
                        resolver.update(targetUri, publishValues, null, null)
                    }
                    true
                } catch (e: Exception) {
                    resolver.delete(targetUri, null, null)
                    throw e
                }
            }.getOrDefault(false)

            if (ok) saved++ else failed++
        }

        SaveResult(savedCount = saved, failedCount = failed)
    }

    /**
     * Creates a share Intent using FileProvider URIs with temporary read grants.
     */
    fun createShareIntent(images: List<GalleryImage>, chooserTitle: String): Intent? {
        val uris = images.mapNotNull { image ->
            val file = File(image.absolutePath)
            if (!file.exists()) return@mapNotNull null
            runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
            }.getOrNull()
        }
        if (uris.isEmpty()) return null

        val shareIntent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = images.firstOrNull()?.mimeType ?: "image/*"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                clipData = ClipData.newRawUri("image", uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val commonMime = images.map { it.mimeType }.toSet().let { mimes ->
                if (mimes.size == 1) mimes.first() else "image/*"
            }
            val clip = ClipData.newRawUri("images", uris.first()).apply {
                for (i in 1 until uris.size) {
                    addItem(ClipData.Item(uris[i]))
                }
            }
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = commonMime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        return Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
