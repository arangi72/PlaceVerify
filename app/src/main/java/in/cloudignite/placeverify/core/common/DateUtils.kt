package `in`.cloudignite.placeverify.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class DeadlineStatus(
    val label: String,
    val isUrgent: Boolean,
    val isClosed: Boolean
)

object DateUtils {
    private const val URGENT_THRESHOLD_HOURS = 48L

    fun computeDeadlineStatus(deadlineMillis: Long?, nowMillis: Long = System.currentTimeMillis()): DeadlineStatus {
        if (deadlineMillis == null) {
            return DeadlineStatus(label = "Rolling / Open", isUrgent = false, isClosed = false)
        }
        val diffMillis = deadlineMillis - nowMillis
        if (diffMillis <= 0L) {
            return DeadlineStatus(label = "Closed", isUrgent = false, isClosed = true)
        }

        val hoursLeft = TimeUnit.MILLISECONDS.toHours(diffMillis)
        val daysLeft = TimeUnit.MILLISECONDS.toDays(diffMillis)

        return when {
            hoursLeft < 1L -> {
                val mins = TimeUnit.MILLISECONDS.toMinutes(diffMillis).coerceAtLeast(1L)
                DeadlineStatus(label = "${mins}m left", isUrgent = true, isClosed = false)
            }
            hoursLeft < URGENT_THRESHOLD_HOURS -> {
                DeadlineStatus(label = "${hoursLeft}h left", isUrgent = true, isClosed = false)
            }
            daysLeft == 1L -> {
                DeadlineStatus(label = "1 day left", isUrgent = true, isClosed = false)
            }
            else -> {
                DeadlineStatus(label = "$daysLeft days left", isUrgent = false, isClosed = false)
            }
        }
    }

    fun formatDeadline(deadlineMillis: Long?, hasTime: Boolean = false): String {
        if (deadlineMillis == null) return "Not specified"
        val pattern = if (hasTime) "dd MMM yyyy, hh:mm a" else "dd MMM yyyy"
        val sdf = SimpleDateFormat(pattern, Locale.US)
        return sdf.format(Date(deadlineMillis))
    }

    fun formatShortDate(millis: Long?): String {
        if (millis == null) return ""
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US)
        return sdf.format(Date(millis))
    }

    fun todayIsoString(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(nowMillis))
    }

    /**
     * Parses yyyy-MM-dd and optional HH:mm (24h) into epoch milliseconds.
     * Returns null if dateStr is invalid or not a real calendar date.
     */
    fun parseIsoDeadline(dateStr: String?, timeStr: String?): Pair<Long, Boolean>? {
        val cleanDate = dateStr?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(cleanDate)) return null

        return try {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
            }
            val parsedDate = dateFormat.parse(cleanDate) ?: return null
            val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
                time = parsedDate
            }

            val cleanTime = timeStr?.trim()?.takeIf { it.matches(Regex("""^([01]\d|2[0-3]):[0-5]\d$""")) }
            if (cleanTime != null) {
                val parts = cleanTime.split(":")
                cal.set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                cal.set(Calendar.MINUTE, parts[1].toInt())
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, true)
            } else {
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, false)
            }
        } catch (e: Exception) {
            null
        }
    }

    fun toIsoDateString(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun toIsoTimeString(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }
}
