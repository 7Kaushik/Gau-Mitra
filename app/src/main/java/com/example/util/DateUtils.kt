package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.data.model.VaccinationDueBucket

object DateUtils {
    private fun isoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

    private fun displayFormat(): SimpleDateFormat =
        SimpleDateFormat("dd MMM yyyy", Locale.US)

    private fun shortDayFormat(): SimpleDateFormat =
        SimpleDateFormat("dd MMM", Locale.US)

    private fun monthLabelFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM yy", Locale.US)

    fun todayIso(): String = isoFormat().format(Date())

    fun currentMonthPrefix(): String = todayIso().take(7)

    fun currentYearPrefix(): String = todayIso().take(4)

    fun parseIso(isoDate: String): Date? = try {
        if (isoDate.isBlank()) null else isoFormat().parse(isoDate.trim())
    } catch (_: Exception) {
        null
    }

    fun addDaysIso(isoDate: String, days: Int): String {
        val base = parseIso(isoDate) ?: Date()
        val cal = Calendar.getInstance().apply {
            time = base
            add(Calendar.DAY_OF_YEAR, days)
        }
        return isoFormat().format(cal.time)
    }

    fun daysBetween(fromIso: String, toIso: String): Long? {
        val from = parseIso(fromIso) ?: return null
        val to = parseIso(toIso) ?: return null
        val c1 = Calendar.getInstance().apply {
            time = from
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val c2 = Calendar.getInstance().apply {
            time = to
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        return (c2.timeInMillis - c1.timeInMillis) / 86_400_000L
    }

    fun formatDisplay(isoDate: String?): String {
        if (isoDate.isNullOrBlank()) return "—"
        val parsed = parseIso(isoDate) ?: return isoDate
        return displayFormat().format(parsed)
    }

    fun formatShortDay(isoDate: String): String {
        val parsed = parseIso(isoDate) ?: return isoDate
        return shortDayFormat().format(parsed)
    }

    fun formatMonthLabel(yearMonth: String): String {
        val parsed = parseIso("$yearMonth-01") ?: return yearMonth
        return monthLabelFormat().format(parsed)
    }

    fun lastNDaysIso(days: Int): List<String> {
        val today = todayIso()
        return (-(days - 1)..0).map { offset -> addDaysIso(today, offset) }
    }

    fun lastNMonthsPrefix(months: Int): List<String> {
        val cal = Calendar.getInstance()
        val list = mutableListOf<String>()
        val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
        cal.add(Calendar.MONTH, -(months - 1))
        repeat(months) {
            list.add(fmt.format(cal.time))
            cal.add(Calendar.MONTH, 1)
        }
        return list
    }

    fun classifyVaccination(
        nextDueDate: String,
        completed: Boolean,
        leadDays: List<Int>
    ): VaccinationDueBucket {
        if (completed) return VaccinationDueBucket.COMPLETED
        val today = todayIso()
        val diff = daysBetween(today, nextDueDate) ?: return VaccinationDueBucket.SCHEDULED_LATER
        val maxLead = (leadDays.maxOrNull() ?: 7).toLong()
        return when {
            diff < 0L -> VaccinationDueBucket.OVERDUE
            diff == 0L -> VaccinationDueBucket.DUE_TODAY
            diff <= maxLead -> VaccinationDueBucket.UPCOMING
            else -> VaccinationDueBucket.SCHEDULED_LATER
        }
    }

    fun formatInr(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            maximumFractionDigits = 2
        }
        return "₹${nf.format(amount)}"
    }

    fun formatLitres(litres: Double): String {
        return if (litres % 1.0 == 0.0) "${litres.toInt()} L" else String.format(Locale.US, "%.1f L", litres)
    }

    const val DEVICE_ONLINE_WINDOW_MS: Long = 120_000L

    fun isDeviceOnline(lastSeenMs: Long?, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lastSeenMs == null || lastSeenMs <= 0L) return false
        return (nowMs - lastSeenMs) <= DEVICE_ONLINE_WINDOW_MS
    }

    fun formatDateTime(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return "Never"
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatShortTime(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return "—"
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatRelativeLastSeen(epochMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
        if (epochMs == null || epochMs <= 0L) return "No readings received"
        val diffSec = ((nowMs - epochMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 10L -> "Just now"
            diffSec < 60L -> "${diffSec}s ago"
            diffSec < 3600L -> "${diffSec / 60L}m ago"
            diffSec < 86_400L -> "${diffSec / 3600L}h ago"
            else -> "${diffSec / 86_400L}d ago"
        }
    }

    fun parseIsoTimestampMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }
}
