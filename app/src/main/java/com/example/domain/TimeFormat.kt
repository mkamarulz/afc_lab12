package com.example.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormat {
    fun dateKey(timestampMillis: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date(timestampMillis))
    }

    fun shortDate(dateKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            SimpleDateFormat("d MMM", Locale.US).format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun timeOnly(timestampMillis: Long): String {
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.US)
        return formatter.format(Date(timestampMillis))
    }

    fun dateTime(timestampMillis: Long): String {
        val formatter = SimpleDateFormat("d MMM, HH:mm", Locale.US)
        return formatter.format(Date(timestampMillis))
    }
}
