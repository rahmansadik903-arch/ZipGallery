package com.zipgallery.app.data.zip

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipEntry

/**
 * Pure JVM helpers for safe ZIP extraction:
 * - Info-ZIP Unicode Path Extra Field (0x7075) decoding for Bengali / Unicode file names
 * - Unicode NFC normalization (consistent ordering for macOS NFD archives)
 * - Strict zip-slip canonical path checking
 * - Image extension filtering and junk entry skipping
 * - Safe filesystem folder name generation
 */
object ZipPathSecurity {

    private const val UNICODE_PATH_EXTRA_HEADER_ID = 0x7075
    private const val BUFFER_LIMIT_SANITY_BYTES = 250L * 1024L * 1024L // 250 MB per image hard cap

    val SUPPORTED_IMAGE_EXTENSIONS: Map<String, String> = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "bmp" to "image/bmp",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "avif" to "image/avif",
        "tif" to "image/tiff",
        "tiff" to "image/tiff",
    )

    fun maxSingleImageBytes(): Long = BUFFER_LIMIT_SANITY_BYTES

    /**
     * Resolves the best Unicode display/path name for a [ZipEntry], preferring the
     * Info-ZIP Unicode Path Extra Field (0x7075) when present.
     */
    fun resolveEntryName(entry: ZipEntry): String {
        val extraName = decodeUnicodePathExtraField(entry.extra)
        val raw = if (!extraName.isNullOrBlank()) extraName else entry.name
        return Normalizer.normalize(raw, Normalizer.Form.NFC)
    }

    /**
     * Decodes Info-ZIP Unicode Path Extra Field (header ID 0x7075):
     * [2B headerId][2B dataSize][1B version=1][4B crc32][UTF-8 name bytes...]
     */
    fun decodeUnicodePathExtraField(extra: ByteArray?): String? {
        if (extra == null || extra.size < 9) return null
        val buffer = ByteBuffer.wrap(extra).order(ByteOrder.LITTLE_ENDIAN)
        while (buffer.remaining() >= 4) {
            val headerId = buffer.short.toInt() and 0xFFFF
            val dataSize = buffer.short.toInt() and 0xFFFF
            if (dataSize < 0 || buffer.remaining() < dataSize) return null
            if (headerId == UNICODE_PATH_EXTRA_HEADER_ID && dataSize >= 6) {
                val version = buffer.get().toInt() and 0xFF
                if (version == 1) {
                    buffer.int // skip name CRC32
                    val nameLen = dataSize - 5
                    val nameBytes = ByteArray(nameLen)
                    buffer.get(nameBytes)
                    val decoded = String(nameBytes, StandardCharsets.UTF_8)
                    if (decoded.isNotEmpty() && !decoded.contains('\u0000')) {
                        return decoded
                    }
                } else {
                    buffer.position(buffer.position() + (dataSize - 1))
                }
            } else {
                buffer.position(buffer.position() + dataSize)
            }
        }
        return null
    }

    /**
     * Returns true if the normalized entry path should be extracted as an image.
     */
    fun isExtractableImageEntry(entryName: String, isDirectory: Boolean): Boolean {
        if (isDirectory) return false
        val normalized = normalizeRelativeSlashes(entryName) ?: return false
        if (normalized.isEmpty()) return false

        val segments = normalized.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return false

        // Skip macOS metadata and hidden dot-underscore resource forks
        if (segments.any { it.equals("__MACOSX", ignoreCase = true) }) return false
        val fileName = segments.last()
        if (fileName.startsWith("._") || fileName.equals(".DS_Store", ignoreCase = true)) {
            return false
        }

        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return extension in SUPPORTED_IMAGE_EXTENSIONS
    }

    fun mimeTypeForFileName(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return SUPPORTED_IMAGE_EXTENSIONS[extension] ?: "image/*"
    }

    /**
     * Normalizes slashes and rejects unsafe paths (null bytes, traversal "..", drive letters,
     * leading slashes). Returns null if unsafe.
     */
    fun normalizeRelativeSlashes(rawPath: String): String? {
        if (rawPath.contains('\u0000')) return null
        val unified = Normalizer.normalize(rawPath, Normalizer.Form.NFC)
            .replace('\\', '/')
            .trim()
        if (unified.isEmpty()) return null
        if (unified.startsWith("/")) return null
        // Reject Windows drive prefix like "C:/..."
        if (unified.length >= 2 && unified[0].isLetter() && unified[1] == ':') return null

        val segments = unified.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return null
        for (segment in segments) {
            if (segment == "." || segment == "..") return null
        }
        return segments.joinToString("/")
    }

    /**
     * Resolves an entry path safely inside [targetDir]. Throws [SecurityException] if the
     * resolved canonical path escapes [targetDir] (zip-slip attack).
     */
    fun resolveSafeDestination(targetDir: File, relativePath: String): File {
        val safeRelative = normalizeRelativeSlashes(relativePath)
            ?: throw SecurityException("Unsafe ZIP entry path rejected: $relativePath")

        val canonicalTarget = targetDir.canonicalFile
        val candidate = File(canonicalTarget, safeRelative)
        val canonicalCandidate = candidate.canonicalFile

        val targetPrefix = if (canonicalTarget.path.endsWith(File.separator)) {
            canonicalTarget.path
        } else {
            canonicalTarget.path + File.separator
        }

        if (!canonicalCandidate.path.startsWith(targetPrefix)) {
            throw SecurityException("Zip-slip entry blocked: $relativePath")
        }
        return canonicalCandidate
    }

    /**
     * Strips trailing ".zip" extension while preserving Bengali / Unicode characters.
     */
    fun displayNameFromZipFileName(zipFileName: String): String {
        val normalized = Normalizer.normalize(zipFileName.trim(), Normalizer.Form.NFC)
        val stripped = if (normalized.lowercase(Locale.ROOT).endsWith(".zip")) {
            normalized.dropLast(4).trim()
        } else {
            normalized
        }
        return stripped.ifBlank { "ZIP Archive" }
    }

    /**
     * Builds a collision-resistant, filesystem-safe folder name while keeping readable Unicode
     * characters when possible.
     */
    fun buildUniqueFolderName(displayName: String, suffix: Long): String {
        val cleaned = Normalizer.normalize(displayName, Normalizer.Form.NFC)
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .trim()
            .trim('.')
            .take(64)
            .ifBlank { "archive" }
        return "${cleaned}_$suffix"
    }

    /**
     * Quick magic byte check for ZIP archives (`PK\x03\x04`, `PK\x05\x06`, or `PK\x07\x08`).
     */
    fun hasZipMagicBytes(header: ByteArray, bytesRead: Int): Boolean {
        if (bytesRead < 4) return false
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF
        if (b0 != 0x50 || b1 != 0x4B) return false
        return (b2 == 0x03 && b3 == 0x04) ||
            (b2 == 0x05 && b3 == 0x06) ||
            (b2 == 0x07 && b3 == 0x08)
    }
}
