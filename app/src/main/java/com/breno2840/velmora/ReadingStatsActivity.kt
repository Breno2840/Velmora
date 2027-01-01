package com.breno2840.velmora

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.breno2840.velmora.data.Achievement
import com.breno2840.velmora.data.AchievementStore
import com.breno2840.velmora.data.MangaItem
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ReadingDay
import com.breno2840.velmora.data.ReadingTracker
import com.breno2840.velmora.ui.VelmoraUi
import kotlin.math.max

class ReadingStatsActivity : Activity() {
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = VelmoraUi.Background
        window.navigationBarColor = VelmoraUi.Background
        setContentView(buildScreen())
        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (::content.isInitialized) refresh()
    }

    private fun buildScreen(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(VelmoraUi.Background)
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(20), dp(8))
        }
        toolbar.addView(VelmoraUi.text(this, "‹", 32, VelmoraUi.Text).apply {
            gravity = Gravity.CENTER
            contentDescription = "Voltar"
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(44), dp(48)))
        toolbar.addView(VelmoraUi.text(this, "Sua jornada", 20, VelmoraUi.Text, true))
        root.addView(toolbar)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(15), dp(22), dp(38))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun refresh() {
        content.removeAllViews()
        val totalTime = ReadingTracker.totalTime(this)
        val sessions = ReadingTracker.totalSessions(this)
        val pages = ReadingTracker.totalPages(this)
        val items = MangaLibraryStore.all(this)
        val achievements = AchievementStore.all(this)
        val unlocked = achievements.count { it.unlocked }
        val week = ReadingTracker.dailyActivity(this, 7)
        val month = ReadingTracker.dailyActivity(this, 30)
        val weekTime = week.sumOf { it.timeMs }
        val weekPages = week.sumOf { it.pages }
        val activeDays = month.count { it.hasActivity }
        val average = if (activeDays > 0) month.sumOf { it.timeMs } / activeDays else 0L
        val streak = ReadingTracker.readingStreak(this)

        content.addView(VelmoraUi.text(this, "SEU RITMO DE LEITURA", 10, VelmoraUi.Primary, true).apply {
            letterSpacing = 0.16f
        })
        content.addView(VelmoraUi.text(this, "Uma história de cada vez.", 13, VelmoraUi.Muted).apply {
            setPadding(0, dp(7), 0, dp(17))
        })

        content.addView(heroCard(totalTime, sessions))
        addSectionTitle("Últimos 7 dias", "Sua atividade recente")
        content.addView(weekCard(week, weekTime, weekPages))

        addSectionTitle("Seu ritmo", "Pequenos hábitos também contam")
        val rhythm = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rhythm.addView(smallMetric("DIAS ATIVOS", "$activeDays", "nos últimos 30 dias"), metricParams(0))
        rhythm.addView(smallMetric("SEQUÊNCIA", "$streak", if (streak == 1) "dia seguido" else "dias seguidos"), metricParams(1))
        rhythm.addView(smallMetric("MÉDIA", ReadingTracker.formatDuration(average), "por dia ativo"), metricParams(2))
        content.addView(rhythm)

        addSectionTitle("Sua biblioteca", "${items.size} publicações acompanhadas")
        content.addView(libraryCard(items))

        addSectionTitle("Conquistas", "Cada marco representa um passo")
        content.addView(achievementCard(achievements, unlocked))

        content.addView(VelmoraUi.text(
            this,
            "O histórico diário começa a ser registrado nesta versão. Seus totais anteriores foram preservados.",
            11,
            VelmoraUi.Muted
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(23), dp(8), 0)
            setLineSpacing(dp(3).toFloat(), 1f)
        })
    }

    private fun heroCard(totalTime: Long, sessions: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(19), dp(20), dp(19))
        background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Raised, 23, true)
        addView(VelmoraUi.text(this@ReadingStatsActivity, "TEMPO DEDICADO À LEITURA", 10, VelmoraUi.Muted, true).apply {
            letterSpacing = 0.08f
        })
        addView(VelmoraUi.text(this@ReadingStatsActivity, ReadingTracker.formatDuration(totalTime), 36, VelmoraUi.Text, true).apply {
            setPadding(0, dp(10), 0, dp(5))
        })
        addView(VelmoraUi.text(
            this@ReadingStatsActivity,
            if (sessions == 1) "Distribuído em 1 sessão" else "Distribuído em $sessions sessões",
            12,
            VelmoraUi.Muted
        ))
        addView(View(this@ReadingStatsActivity).apply { setBackgroundColor(VelmoraUi.Border) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(17); bottomMargin = dp(13) })
        val footer = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        footer.addView(VelmoraUi.text(this@ReadingStatsActivity, "✦", 17, VelmoraUi.Primary, true))
        footer.addView(VelmoraUi.text(this@ReadingStatsActivity, "  Seu tempo acumulado no Velmora", 11, VelmoraUi.Muted))
        addView(footer)
    }

    private fun weekCard(days: List<ReadingDay>, total: Long, pages: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Surface, 20, true)
        val summary = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val left = LinearLayout(this@ReadingStatsActivity).apply { orientation = LinearLayout.VERTICAL }
        left.addView(VelmoraUi.text(this@ReadingStatsActivity, ReadingTracker.formatDuration(total), 22, VelmoraUi.Text, true))
        left.addView(VelmoraUi.text(this@ReadingStatsActivity, "tempo nesta semana", 10, VelmoraUi.Muted).apply {
            setPadding(0, dp(4), 0, 0)
        })
        summary.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        val right = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            addView(VelmoraUi.text(this@ReadingStatsActivity, "$pages", 19, VelmoraUi.Primary, true))
            addView(VelmoraUi.text(this@ReadingStatsActivity, "páginas", 10, VelmoraUi.Muted).apply {
                setPadding(0, dp(3), 0, 0)
            })
        }
        summary.addView(right)
        addView(summary)
        addView(WeekChartView(this@ReadingStatsActivity, days), LinearLayout.LayoutParams(-1, dp(126)).apply {
            topMargin = dp(15)
        })
    }

    private fun smallMetric(label: String, value: String, detail: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(13), dp(8), dp(13))
        background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Surface, 17, true)
        addView(VelmoraUi.text(this@ReadingStatsActivity, label, 8, VelmoraUi.Muted, true).apply {
            letterSpacing = 0.04f
        })
        addView(VelmoraUi.text(this@ReadingStatsActivity, value, 20, VelmoraUi.Text, true).apply {
            setPadding(0, dp(8), 0, dp(3))
            maxLines = 1
        })
        addView(VelmoraUi.text(this@ReadingStatsActivity, detail, 9, VelmoraUi.Muted).apply { maxLines = 2 })
    }

    private fun libraryCard(items: List<MangaItem>) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Surface, 20, true)
        if (items.isEmpty()) {
            addView(VelmoraUi.text(this@ReadingStatsActivity, "Sua biblioteca ainda está vazia.", 13, VelmoraUi.Muted))
            return@apply
        }
        val completed = items.count { progress(it) >= 1f }
        val overall = items.map { progress(it) }.average().toFloat().coerceIn(0f, 1f)
        val header = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(VelmoraUi.text(this@ReadingStatsActivity, "$completed de ${items.size} concluídas", 14, VelmoraUi.Text, true),
                LinearLayout.LayoutParams(0, -2, 1f))
            addView(VelmoraUi.text(this@ReadingStatsActivity, "${(overall * 100).toInt()}%", 13, VelmoraUi.Primary, true))
        }
        addView(header)
        addProgressBar(overall, 5, dp(13))
        val active = items.sortedByDescending { progress(it) }.take(3)
        active.forEachIndexed { index, item ->
            val fraction = progress(item)
            val row = LinearLayout(this@ReadingStatsActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(if (index == 0) 14 else 12), 0, 0)
            }
            val labels = LinearLayout(this@ReadingStatsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(VelmoraUi.text(this@ReadingStatsActivity, item.title, 12, VelmoraUi.Text, true).apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(VelmoraUi.text(this@ReadingStatsActivity, "${(fraction * 100).toInt()}%", 10, VelmoraUi.Muted, true))
            }
            row.addView(labels)
            row.addProgressBar(fraction, 3, dp(7))
            addView(row)
        }
    }

    private fun achievementCard(achievements: List<Achievement>, unlocked: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(13))
        background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Surface, 20, true)
        val header = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(VelmoraUi.text(this@ReadingStatsActivity, "$unlocked de ${achievements.size}", 15, VelmoraUi.Text, true),
                LinearLayout.LayoutParams(0, -2, 1f))
            addView(VelmoraUi.text(this@ReadingStatsActivity, "conquistadas", 10, VelmoraUi.Muted))
        }
        addView(header)
        addProgressBar(unlocked.toFloat() / achievements.size.coerceAtLeast(1), 4, dp(12))
        achievements.forEachIndexed { index, achievement ->
            addView(achievementRow(achievement))
            if (index != achievements.lastIndex) {
                addView(VelmoraUi.divider(this@ReadingStatsActivity, 0), LinearLayout.LayoutParams(-1, dp(1)).apply {
                    topMargin = dp(9)
                })
            }
        }
    }

    private fun achievementRow(achievement: Achievement) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(11), 0, dp(5))
        val mark = VelmoraUi.text(
            this@ReadingStatsActivity, achievement.symbol, 19,
            if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.Muted, true
        ).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (achievement.unlocked) VelmoraUi.Raised else VelmoraUi.Background)
            }
        }
        addView(mark, LinearLayout.LayoutParams(dp(42), dp(42)))
        val info = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity, achievement.title, 13,
            if (achievement.unlocked) VelmoraUi.Text else VelmoraUi.Muted, true
        ))
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity, achievement.description, 10, VelmoraUi.Muted
        ).apply { setPadding(0, dp(3), 0, 0) })
        val progress = ProgressBar(this@ReadingStatsActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            this.progress = (achievement.fraction * 100).toInt().coerceIn(0, 100)
            progressTintList = ColorStateList.valueOf(if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.PrimaryDark)
            progressBackgroundTintList = ColorStateList.valueOf(VelmoraUi.Track)
        }
        info.addView(progress, LinearLayout.LayoutParams(-1, dp(3)).apply { topMargin = dp(8) })
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity, progressLabel(achievement), 9,
            if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.Muted, true
        ).apply { setPadding(0, dp(5), 0, 0) })
        addView(info, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun progressLabel(achievement: Achievement): String {
        val timeAchievement = achievement.id in setOf("first_minute", "reading_hour", "marathon")
        val current = if (timeAchievement) ReadingTracker.formatDuration(achievement.current) else achievement.current.toString()
        val target = if (timeAchievement) ReadingTracker.formatDuration(achievement.target) else achievement.target.toString()
        val status = if (achievement.unlocked) "CONCLUÍDA" else "EM ANDAMENTO"
        return "$status  •  $current / $target"
    }

    private fun progress(item: MangaItem): Float {
        if (item.read) return 1f
        if (item.contentType == "epub") return (item.progression ?: 0.0).toFloat().coerceIn(0f, 1f)
        val count = item.contentCount.takeIf { it > 0 } ?: item.pageFiles.size
        if (count <= 0 || !item.hasProgress) return 0f
        return ((item.lastPage + 1).toFloat() / count).coerceIn(0f, 1f)
    }

    private fun addSectionTitle(title: String, subtitle: String) {
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(25), 0, dp(11))
            addView(VelmoraUi.text(this@ReadingStatsActivity, title, 18, VelmoraUi.Text, true))
            addView(VelmoraUi.text(this@ReadingStatsActivity, subtitle, 11, VelmoraUi.Muted).apply {
                setPadding(0, dp(4), 0, 0)
            })
        }
        content.addView(group)
    }

    private fun LinearLayout.addProgressBar(fraction: Float, height: Int, top: Int) {
        val bar = ProgressBar(this@ReadingStatsActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = (fraction * 100).toInt().coerceIn(0, 100)
            progressTintList = ColorStateList.valueOf(VelmoraUi.Primary)
            progressBackgroundTintList = ColorStateList.valueOf(VelmoraUi.Track)
        }
        addView(bar, LinearLayout.LayoutParams(-1, dp(height)).apply { topMargin = top })
    }

    private fun metricParams(index: Int) = LinearLayout.LayoutParams(0, -2, 1f).apply {
        if (index < 2) rightMargin = dp(7)
        if (index > 0) leftMargin = dp(3)
    }

    private fun dp(value: Int) = VelmoraUi.dp(this, value)

    private class WeekChartView(
        context: android.content.Context,
        private val days: List<ReadingDay>
    ) : View(context) {
        private val density = resources.displayMetrics.density
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = VelmoraUi.Primary }
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = VelmoraUi.Track }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = VelmoraUi.Muted
            textSize = 10f * density
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (days.isEmpty()) return
            val left = 8f * density
            val right = width - 8f * density
            val top = 7f * density
            val bottom = height - 23f * density
            val chartHeight = max(1f, bottom - top)
            val slot = (right - left) / days.size
            val barWidth = minOf(22f * density, slot * 0.48f)
            val maxValue = days.maxOfOrNull { it.timeMs }?.coerceAtLeast(1L) ?: 1L
            days.forEachIndexed { index, day ->
                val center = left + slot * (index + 0.5f)
                val barHeight = if (day.timeMs > 0L) {
                    max(5f * density, chartHeight * day.timeMs.toFloat() / maxValue.toFloat())
                } else 3f * density
                val track = RectF(center - barWidth / 2f, top, center + barWidth / 2f, bottom)
                canvas.drawRoundRect(track, barWidth / 2f, barWidth / 2f, trackPaint)
                val bar = RectF(center - barWidth / 2f, bottom - barHeight, center + barWidth / 2f, bottom)
                canvas.drawRoundRect(bar, barWidth / 2f, barWidth / 2f, barPaint)
                textPaint.color = VelmoraUi.Muted
                canvas.drawText(day.weekday.take(3), center, height - 5f * density, textPaint)
            }
        }
    }
}
