package com.breno2840.velmora.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ReadingDay(
    val key: String,
    val label: String,
    val weekday: String,
    val timeMs: Long,
    val pages: Int,
    val sessions: Int
) {
    val hasActivity: Boolean get() = timeMs > 0L || pages > 0 || sessions > 0
}

object ReadingTracker {
    private const val PREFS = "velmora_reading_stats"
    private const val ACTIVE_ID = "active_id"
    private const val ACTIVE_SINCE = "active_since"
    private const val TOTAL_PREFIX = "total_ms_"
    private const val PAGES_PREFIX = "pages_"
    private const val SESSIONS = "sessions"
    private const val LAST_READ = "last_read"
    private const val DAY_TIME_PREFIX = "day_time_"
    private const val DAY_PAGES_PREFIX = "day_pages_"
    private const val DAY_SESSIONS_PREFIX = "day_sessions_"
    private const val MAX_SESSION_MS = 30 * 60 * 1000L

    @Volatile private var activeId: String? = null
    @Volatile private var activeSince: Long = 0L

    fun start(context: Context, id: String) {
        if (id.isBlank()) return
        val prefs = preferences(context)
        val storedId = prefs.getString(ACTIVE_ID, null)
        if (activeId == id && storedId == id) return
        if (storedId != null) stop(context)
        activeId = id
        activeSince = System.currentTimeMillis()
        prefs.edit()
            .putString(ACTIVE_ID, id)
            .putLong(ACTIVE_SINCE, activeSince)
            .apply()
    }

    fun stop(context: Context) {
        val prefs = preferences(context)
        val id = activeId ?: prefs.getString(ACTIVE_ID, null) ?: return
        val since = if (activeId == id) activeSince else prefs.getLong(ACTIVE_SINCE, 0L)
        val now = System.currentTimeMillis()
        val elapsed = if (since <= 0L) 0L else (now - since).coerceIn(0L, MAX_SESSION_MS)
        if (elapsed > 0L) {
            val day = dayKey(now)
            val editor = prefs.edit()
                .putLong(TOTAL_PREFIX + id, prefs.getLong(TOTAL_PREFIX + id, 0L) + elapsed)
                .putLong(LAST_READ, now)
                .putLong(DAY_TIME_PREFIX + day, prefs.getLong(DAY_TIME_PREFIX + day, 0L) + elapsed)
            if (elapsed >= 1000L) {
                editor.putInt(SESSIONS, prefs.getInt(SESSIONS, 0) + 1)
                editor.putInt(DAY_SESSIONS_PREFIX + day, prefs.getInt(DAY_SESSIONS_PREFIX + day, 0) + 1)
            }
            editor.apply()
        }
        activeId = null
        activeSince = 0L
        prefs.edit().remove(ACTIVE_ID).remove(ACTIVE_SINCE).apply()
    }

    fun totalTime(context: Context): Long {
        val prefs = preferences(context)
        val stored = prefs.all.keys
            .filter { it.startsWith(TOTAL_PREFIX) }
            .fold(0L) { sum, key -> sum + prefs.getLong(key, 0L) }
        return stored + activeElapsed(context)
    }

    fun totalForBook(context: Context, id: String): Long =
        preferences(context).getLong(TOTAL_PREFIX + id, 0L) +
            if (activeId == id) activeElapsed(context) else 0L

    fun totalSessions(context: Context): Int = preferences(context).getInt(SESSIONS, 0)

    fun recordPageTurn(context: Context, id: String) {
        if (id.isBlank()) return
        val prefs = preferences(context)
        val day = dayKey(System.currentTimeMillis())
        prefs.edit()
            .putInt(PAGES_PREFIX + id, prefs.getInt(PAGES_PREFIX + id, 0) + 1)
            .putInt(DAY_PAGES_PREFIX + day, prefs.getInt(DAY_PAGES_PREFIX + day, 0) + 1)
            .apply()
    }

    fun totalPages(context: Context): Int {
        val prefs = preferences(context)
        return prefs.all.keys
            .filter { it.startsWith(PAGES_PREFIX) }
            .fold(0) { sum, key -> sum + prefs.getInt(key, 0) }
    }

    fun dailyActivity(context: Context, days: Int = 7): List<ReadingDay> {
        val prefs = preferences(context)
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val dateFormat = SimpleDateFormat("dd/MM", Locale("pt", "BR"))
        val weekdayFormat = SimpleDateFormat("EE", Locale("pt", "BR"))
        val result = ArrayList<ReadingDay>(days.coerceIn(1, 90))
        repeat(days.coerceIn(1, 90)) {
            val date = calendar.time
            val key = dayKey(date.time)
            result.add(
                ReadingDay(
                    key = key,
                    label = dateFormat.format(date),
                    weekday = weekdayFormat.format(date).replaceFirstChar { it.uppercase() },
                    timeMs = prefs.getLong(DAY_TIME_PREFIX + key, 0L) +
                        if (key == dayKey(System.currentTimeMillis())) activeElapsed(context) else 0L,
                    pages = prefs.getInt(DAY_PAGES_PREFIX + key, 0),
                    sessions = prefs.getInt(DAY_SESSIONS_PREFIX + key, 0)
                )
            )
            calendar.add(Calendar.DAY_OF_YEAR, -1)
        }
        return result.asReversed()
    }

    fun readingStreak(context: Context): Int {
        val days = dailyActivity(context, 90).asReversed()
        var streak = 0
        for ((index, day) in days.withIndex()) {
            if (!day.hasActivity) {
                if (index == 0) continue
                break
            }
            streak++
        }
        return streak
    }

    fun activeDays(context: Context, days: Int = 30): Int =
        dailyActivity(context, days).count { it.hasActivity }

    fun formatDuration(milliseconds: Long): String {
        if (milliseconds <= 0L) return "0 min"
        if (milliseconds < 60_000L) {
            return "${TimeUnit.MILLISECONDS.toSeconds(milliseconds).coerceAtLeast(1)} s"
        }
        val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(milliseconds)
        if (totalMinutes < 60L) return "$totalMinutes min"
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (minutes == 0L) "${hours}h" else "${hours}h ${minutes}min"
    }

    private fun activeElapsed(context: Context): Long {
        val prefs = preferences(context)
        val id = activeId ?: prefs.getString(ACTIVE_ID, null) ?: return 0L
        val since = if (activeId == id) activeSince else prefs.getLong(ACTIVE_SINCE, 0L)
        if (since <= 0L) return 0L
        return (System.currentTimeMillis() - since).coerceIn(0L, MAX_SESSION_MS)
    }

    private fun dayKey(timestamp: Long): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(timestamp)

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
