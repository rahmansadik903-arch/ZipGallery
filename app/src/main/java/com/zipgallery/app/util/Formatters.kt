package com.zipgallery.app.util

import com.zipgallery.app.data.model.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun localizeDigits(value: String, language: AppLanguage): String {
        if (language != AppLanguage.BENGALI) return value
        return buildString(value.length) {
            for (c in value) {
                if (c in '0'..'9') append(BENGALI_DIGITS[c - '0']) else append(c)
            }
        }
    }

    fun formatNumber(number: Int, language: AppLanguage): String =
        localizeDigits(number.toString(), language)

    fun formatFileSize(bytes: Long, language: AppLanguage): String {
        val (value, unit) = when {
            bytes < 1024L -> bytes.toDouble() to if (language == AppLanguage.BENGALI) "বাইট" else "B"
            bytes < 1024L * 1024L -> (bytes / 1024.0) to if (language == AppLanguage.BENGALI) "KB" else "KB"
            bytes < 1024L * 1024L * 1024L -> (bytes / (1024.0 * 1024.0)) to "MB"
            else -> (bytes / (1024.0 * 1024.0 * 1024.0)) to "GB"
        }
        val raw = if (bytes < 1024L) {
            bytes.toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
        return "${localizeDigits(raw, language)} $unit"
    }

    fun formatDate(timestampMillis: Long, language: AppLanguage): String {
        val locale = if (language == AppLanguage.BENGALI) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
        val pattern = if (language == AppLanguage.BENGALI) "d MMM yyyy, hh:mm a" else "MMM d, yyyy · hh:mm a"
        val formatted = SimpleDateFormat(pattern, locale).format(Date(timestampMillis))
        return localizeDigits(formatted, language)
    }
}
