package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {
    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val utcOffset = cal.timeZone.getOffset(cal.timeInMillis)
        return (cal.timeInMillis + utcOffset) / 86_400_000L
    }

    fun millisToEpochDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val utcOffset = cal.timeZone.getOffset(cal.timeInMillis)
        return (cal.timeInMillis + utcOffset) / 86_400_000L
    }

    fun epochDayToStartMillis(epochDay: Long): Long {
        val cal = Calendar.getInstance()
        // Approximate UTC day then normalize to local midnight
        val approxUtc = epochDay * 86_400_000L
        val offset = cal.timeZone.getOffset(approxUtc)
        cal.timeInMillis = approxUtc - offset
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Returns 1 = Monday .. 7 = Sunday */
    fun todayDayOfWeek(): Int {
        val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun dayOfWeekFromEpochDay(epochDay: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochDayToStartMillis(epochDay)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun dayOfWeekName(dayOfWeek: Int, short: Boolean = false): String = when (dayOfWeek) {
        1 -> if (short) "Mon" else "Monday"
        2 -> if (short) "Tue" else "Tuesday"
        3 -> if (short) "Wed" else "Wednesday"
        4 -> if (short) "Thu" else "Thursday"
        5 -> if (short) "Fri" else "Friday"
        6 -> if (short) "Sat" else "Saturday"
        7 -> if (short) "Sun" else "Sunday"
        else -> if (short) "Mon" else "Monday"
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 1439)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.getDefault(), "%02d:%02d", h, m)
    }

    fun formatDate(millis: Long): String {
        val fmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun formatEpochDay(epochDay: Long): String = formatDate(epochDayToStartMillis(epochDay))

    fun formatShortEpochDay(epochDay: Long): String = formatShortDate(epochDayToStartMillis(epochDay))

    fun formatDurationSeconds(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val hrs = mins / 60
        val remMins = mins % 60
        return when {
            hrs > 0 && remMins > 0 -> "${hrs}h ${remMins}m"
            hrs > 0 -> "${hrs}h"
            mins > 0 -> "${mins}m"
            totalSeconds > 0 -> "${totalSeconds}s"
            else -> "0m"
        }
    }

    fun formatCountdownTimer(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
    }

    fun daysUntil(targetMillis: Long): Long {
        val targetDay = millisToEpochDay(targetMillis)
        return targetDay - todayEpochDay()
    }

    fun greetingForCurrentHour(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late-night study"
        }
    }
}
