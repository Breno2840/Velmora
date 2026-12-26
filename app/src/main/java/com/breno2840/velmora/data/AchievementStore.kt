package com.breno2840.velmora.data

import android.content.Context

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val symbol: String,
    val current: Long,
    val target: Long
) {
    val unlocked: Boolean get() = current >= target
    val fraction: Float get() = if (target <= 0L) 1f else (current.toFloat() / target).coerceIn(0f, 1f)
}

object AchievementStore {
    fun all(context: Context): List<Achievement> {
        val items = MangaLibraryStore.all(context)
        val totalTime = ReadingTracker.totalTime(context)
        val sessions = ReadingTracker.totalSessions(context).toLong()
        val pages = ReadingTracker.totalPages(context).toLong()
        val finished = items.count { item ->
            val count = if (item.contentType == "epub") item.contentCount else item.pageFiles.size
            count > 0 && item.hasProgress && item.lastPage >= count - 1
        }
        return listOf(
            Achievement("first_minute", "Primeiros minutos", "Leite por 1 minuto de leitura", "✧", totalTime, 60_000L),
            Achievement("reading_hour", "Uma hora de história", "Acumule 1 hora de leitura", "◷", totalTime, 3_600_000L),
            Achievement("marathon", "Maratona Velmora", "Acumule 10 horas de leitura", "♛", totalTime, 36_000_000L),
            Achievement("collector", "Colecionador", "Tenha 5 publicações na biblioteca", "▤", items.size.toLong(), 5L),
            Achievement("pages", "Leitor assíduo", "Vire 100 páginas ou capítulos", "↻", pages, 100L),
            Achievement("sessions", "Constância", "Complete 10 sessões de leitura", "✓", sessions, 10L),
            Achievement("finisher", "Última página", "Conclua uma publicação", "✓", if (finished > 0) 1L else 0L, 1L)
        )
    }

    fun unlockedCount(context: Context): Int = all(context).count { it.unlocked }
}
