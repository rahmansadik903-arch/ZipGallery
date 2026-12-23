package com.zipgallery.app.util

import java.text.Normalizer

/**
 * Natural (human / file-manager style) comparator for file names and archive names.
 *
 * Ensures "image2.jpg" comes before "image10.jpg" and also handles Bengali digits
 * ("ছবি২.jpg" before "ছবি১০.jpg"), arbitrary-length numbers without overflow,
 * and Unicode NFC normalization (helpful for macOS/Linux-created ZIPs).
 */
object NaturalSortComparator : Comparator<String> {

    private val BENGALI_ZERO = '০'
    private val BENGALI_NINE = '৯'

    override fun compare(aRaw: String, bRaw: String): Int {
        val a = Normalizer.normalize(aRaw, Normalizer.Form.NFC)
        val b = Normalizer.normalize(bRaw, Normalizer.Form.NFC)

        var ia = 0
        var ib = 0
        val lenA = a.length
        val lenB = b.length

        while (ia < lenA && ib < lenB) {
            val ca = a[ia]
            val cb = b[ib]

            val isDigitA = isAsciiOrBengaliDigit(ca)
            val isDigitB = isAsciiOrBengaliDigit(cb)

            if (isDigitA && isDigitB) {
                // Consume full numeric runs
                val startA = ia
                while (ia < lenA && isAsciiOrBengaliDigit(a[ia])) ia++
                val startB = ib
                while (ib < lenB && isAsciiOrBengaliDigit(b[ib])) ib++

                val numCmp = compareNumericRuns(a, startA, ia, b, startB, ib)
                if (numCmp != 0) return numCmp
            } else if (isDigitA != isDigitB) {
                // Digits sort before letters for consistent file-manager ordering
                return if (isDigitA) -1 else 1
            } else {
                val la = ca.lowercaseChar()
                val lb = cb.lowercaseChar()
                if (la != lb) return la.compareTo(lb)
                ia++
                ib++
            }
        }

        val lengthDiff = (lenA - ia) - (lenB - ib)
        if (lengthDiff != 0) return lengthDiff

        // Final deterministic tie-breaker preserving original case/digit script
        return a.compareTo(b)
    }

    private fun isAsciiOrBengaliDigit(c: Char): Boolean {
        return c in '0'..'9' || c in BENGALI_ZERO..BENGALI_NINE
    }

    private fun digitValue(c: Char): Int {
        return if (c in '0'..'9') c - '0' else c - BENGALI_ZERO
    }

    private fun compareNumericRuns(
        a: String,
        startA: Int,
        endA: Int,
        b: String,
        startB: Int,
        endB: Int,
    ): Int {
        var firstNonZeroA = startA
        while (firstNonZeroA < endA && digitValue(a[firstNonZeroA]) == 0) {
            firstNonZeroA++
        }
        var firstNonZeroB = startB
        while (firstNonZeroB < endB && digitValue(b[firstNonZeroB]) == 0) {
            firstNonZeroB++
        }

        val sigLenA = endA - firstNonZeroA
        val sigLenB = endB - firstNonZeroB

        // Different significant digit lengths means one number is strictly larger
        if (sigLenA != sigLenB) return sigLenA.compareTo(sigLenB)

        // Compare significant digits left-to-right
        for (offset in 0 until sigLenA) {
            val da = digitValue(a[firstNonZeroA + offset])
            val db = digitValue(b[firstNonZeroB + offset])
            if (da != db) return da.compareTo(db)
        }

        // Numerically equal: fewer leading zeros comes first (e.g., "2" before "02")
        val rawLenA = endA - startA
        val rawLenB = endB - startB
        return rawLenA.compareTo(rawLenB)
    }
}
