package com.zipgallery.app

import com.zipgallery.app.data.model.AppLanguage
import com.zipgallery.app.data.zip.ZipPathSecurity
import com.zipgallery.app.util.Formatters
import com.zipgallery.app.util.NaturalSortComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

class ZipGalleryCoreTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun naturalSortOrdersNumbersNumerically() {
        val input = listOf(
            "image10.jpg",
            "image2.jpg",
            "image1.jpg",
            "image20.jpg",
            "image3.jpg",
            "image02.jpg",
        )
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(
            listOf(
                "image1.jpg",
                "image2.jpg",
                "image02.jpg",
                "image3.jpg",
                "image10.jpg",
                "image20.jpg",
            ),
            sorted,
        )
    }

    @Test
    fun naturalSortOrdersBengaliFilenamesAndDigits() {
        val input = listOf("ছবি১০.png", "ছবি২.png", "ছবি১.png", "ছবি২০.png", "ছবি৩.png")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(
            listOf("ছবি১.png", "ছবি২.png", "ছবি৩.png", "ছবি১০.png", "ছবি২০.png"),
            sorted,
        )
    }

    @Test
    fun naturalSortHandlesNestedPathsAndHugeNumbers() {
        val input = listOf(
            "ch10/page1.jpg",
            "ch2/page10.jpg",
            "ch2/page2.jpg",
            "99999999999999999999999999.jpg",
            "100000000000000000000000000.jpg",
        )
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(
            listOf(
                "99999999999999999999999999.jpg",
                "100000000000000000000000000.jpg",
                "ch2/page2.jpg",
                "ch2/page10.jpg",
                "ch10/page1.jpg",
            ),
            sorted,
        )
    }

    @Test
    fun imageFilterSkipsNonImagesAndMacMetadata() {
        assertTrue(ZipPathSecurity.isExtractableImageEntry("album/photo_1.JPG", false))
        assertTrue(ZipPathSecurity.isExtractableImageEntry("বাংলা/ছবি১.webp", false))
        assertFalse(ZipPathSecurity.isExtractableImageEntry("album/", true))
        assertFalse(ZipPathSecurity.isExtractableImageEntry("album/notes.txt", false))
        assertFalse(ZipPathSecurity.isExtractableImageEntry("__MACOSX/._photo.jpg", false))
        assertFalse(ZipPathSecurity.isExtractableImageEntry("album/._hidden.png", false))
        assertFalse(ZipPathSecurity.isExtractableImageEntry("album/.DS_Store", false))
    }

    @Test(expected = SecurityException::class)
    fun zipSlipParentTraversalIsBlocked() {
        val target = tempDir.newFolder("archive")
        ZipPathSecurity.resolveSafeDestination(target, "../evil.jpg")
    }

    @Test(expected = SecurityException::class)
    fun zipSlipNestedTraversalIsBlocked() {
        val target = tempDir.newFolder("archive2")
        ZipPathSecurity.resolveSafeDestination(target, "a/b/../../../evil.png")
    }

    @Test
    fun zipSlipAbsoluteAndDrivePathsRejected() {
        assertNull(ZipPathSecurity.normalizeRelativeSlashes("/etc/passwd.jpg"))
        assertNull(ZipPathSecurity.normalizeRelativeSlashes("C:\\Windows\\img.png"))
        assertNull(ZipPathSecurity.normalizeRelativeSlashes("bad\u0000name.jpg"))
    }

    @Test
    fun safeDestinationAllowsNestedUnicodePath() {
        val target = tempDir.newFolder("archive3")
        val resolved = ZipPathSecurity.resolveSafeDestination(target, "ভ্রমণ/ছবি ১.jpg")
        assertTrue(resolved.canonicalPath.startsWith(target.canonicalPath))
    }

    @Test
    fun decodesInfoZipUnicodePathExtraField() {
        val utf8Name = "ঢাকা_ভ্রমণ/ছবি_১.jpg".toByteArray(StandardCharsets.UTF_8)
        val dataSize = 1 + 4 + utf8Name.size
        val extra = ByteBuffer.allocate(4 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        extra.putShort(0x7075.toShort())
        extra.putShort(dataSize.toShort())
        extra.put(1.toByte()) // version
        extra.putInt(0x12345678) // crc32 placeholder
        extra.put(utf8Name)

        val decoded = ZipPathSecurity.decodeUnicodePathExtraField(extra.array())
        assertEquals("ঢাকা_ভ্রমণ/ছবি_১.jpg", decoded)
    }

    @Test
    fun formattersLocalizeBengaliDigits() {
        assertEquals("১২৩", Formatters.formatNumber(123, AppLanguage.BENGALI))
        assertEquals("123", Formatters.formatNumber(123, AppLanguage.ENGLISH))
        assertEquals("আমার ছবি", ZipPathSecurity.displayNameFromZipFileName("আমার ছবি.zip"))
    }

    @Test
    fun magicBytesValidationWorks() {
        assertTrue(ZipPathSecurity.hasZipMagicBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04), 4))
        assertFalse(ZipPathSecurity.hasZipMagicBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47), 4))
        assertFalse(ZipPathSecurity.hasZipMagicBytes(byteArrayOf(0x50, 0x4B), 2))
    }
}
