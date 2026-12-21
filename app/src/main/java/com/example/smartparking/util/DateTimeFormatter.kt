package com.example.smartparking.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object DateTimeFormatter {

    private val dateFormatter = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
    private val timeFormatter = SimpleDateFormat("hh:mm a", Locale.getDefault())
    private val dateTimeFormatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    private val shortDateFormatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    fun formatDate(timestamp: Long): String = dateFormatter.format(Date(timestamp))

    fun formatTime(timestamp: Long): String = timeFormatter.format(Date(timestamp))

    fun formatDateTime(timestamp: Long): String = dateTimeFormatter.format(Date(timestamp))

    fun formatShortDate(timestamp: Long): String = shortDateFormatter.format(Date(timestamp))

    fun calculateDays(entryTimestamp: Long, endTimestamp: Long = System.currentTimeMillis()): Long {
        val diffMillis = endTimestamp - entryTimestamp
        if (diffMillis < 0) return 0
        return TimeUnit.MILLISECONDS.toDays(diffMillis)
    }

    fun formatDuration(entryTimestamp: Long, endTimestamp: Long = System.currentTimeMillis()): String {
        val diffMillis = endTimestamp - entryTimestamp
        if (diffMillis < 0) return "0 Mins"

        val days = TimeUnit.MILLISECONDS.toDays(diffMillis)
        val hours = TimeUnit.MILLISECONDS.toHours(diffMillis) % 24
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMillis) % 60

        return when {
            days > 0 -> if (days == 1L) "1 Day ($hours hrs)" else "$days Days ($hours hrs)"
            hours > 0 -> if (hours == 1L) "1 Hour" else "$hours Hours"
            minutes > 0 -> "$minutes Mins"
            else -> "Just now"
        }
    }

    fun isOverdue(entryTimestamp: Long, overdueThresholdDays: Int, endTimestamp: Long = System.currentTimeMillis()): Boolean {
        val days = calculateDays(entryTimestamp, endTimestamp)
        return days >= overdueThresholdDays
    }
}