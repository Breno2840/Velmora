package com.breno2840.velmora

import android.app.Activity
import android.content.res.ColorStateList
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
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ReadingTracker
import com.breno2840.velmora.ui.VelmoraUi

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
            setPadding(dp(22), dp(18), dp(22), dp(36))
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
        val publications = MangaLibraryStore.all(this).size
        val achievements = AchievementStore.all(this)
        val unlocked = achievements.count { it.unlocked }

        content.addView(VelmoraUi.text(this, "SEU HISTÓRICO", 10, VelmoraUi.Primary, true).apply {
            letterSpacing = 0.16f
            setPadding(0, 0, 0, dp(12))
        })

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(19), dp(20), dp(19))
            background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Raised, 22, true)
        }
        hero.addView(VelmoraUi.text(this, "Tempo dedicado à leitura", 14, VelmoraUi.Muted, true))
        hero.addView(VelmoraUi.text(this, ReadingTracker.formatDuration(totalTime), 36, VelmoraUi.Text, true).apply {
            setPadding(0, dp(9), 0, dp(5))
        })
        hero.addView(VelmoraUi.text(
            this,
            if (sessions == 1) "Em 1 sessão de leitura" else "Ao longo de $sessions sessões de leitura",
            12,
            VelmoraUi.Muted
        ))
        content.addView(hero)

        content.addView(VelmoraUi.text(this, "VISÃO GERAL", 10, VelmoraUi.Primary, true).apply {
            letterSpacing = 0.14f
            setPadding(0, dp(25), 0, dp(12))
        })
        val metrics = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val firstRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        firstRow.addView(metric("PÁGINAS LIDAS", pages.toString(), "▤"), metricParams(0))
        firstRow.addView(metric("PUBLICAÇÕES", publications.toString(), "▧"), metricParams(1))
        val secondRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        secondRow.addView(metric("SESSÕES", sessions.toString(), "◷"), metricParams(0))
        secondRow.addView(metric("CONQUISTAS", "$unlocked/" + achievements.size, "✧"), metricParams(1))
        metrics.addView(firstRow)
        metrics.addView(secondRow)
        content.addView(metrics)

        val sectionHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(29), 0, dp(5))
        }
        val titleGroup = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(VelmoraUi.text(this@ReadingStatsActivity, "Conquistas", 19, VelmoraUi.Text, true))
            addView(VelmoraUi.text(this@ReadingStatsActivity, "Cada leitura conta uma história.", 12, VelmoraUi.Muted).apply {
                setPadding(0, dp(4), 0, 0)
            })
        }
        sectionHeader.addView(titleGroup, LinearLayout.LayoutParams(0, -2, 1f))
        sectionHeader.addView(VelmoraUi.text(this, "$unlocked de " + achievements.size, 12, VelmoraUi.Primary, true))
        content.addView(sectionHeader)

        val overall = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = achievements.size.coerceAtLeast(1)
            progress = unlocked
            progressTintList = ColorStateList.valueOf(VelmoraUi.Primary)
            progressBackgroundTintList = ColorStateList.valueOf(VelmoraUi.Track)
        }
        content.addView(overall, LinearLayout.LayoutParams(-1, dp(3)).apply {
            topMargin = dp(13)
            bottomMargin = dp(15)
        })

        achievements.forEachIndexed { index, achievement ->
            content.addView(achievementRow(achievement))
            if (index != achievements.lastIndex) {
                content.addView(VelmoraUi.divider(this, 2), LinearLayout.LayoutParams(-1, dp(1)).apply {
                    topMargin = dp(13)
                    bottomMargin = dp(13)
                })
            }
        }

        content.addView(VelmoraUi.text(
            this,
            "O tempo é contado enquanto uma publicação está aberta no leitor.",
            11,
            VelmoraUi.Muted
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(24), dp(8), 0)
        })
    }

    private fun metricParams(index: Int) = LinearLayout.LayoutParams(0, -2, 1f).apply {
        if (index == 0) rightMargin = dp(10)
    }

    private fun metric(label: String, value: String, symbol: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(14), dp(14), dp(15))
        background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Surface, 17, true)
        addView(VelmoraUi.text(this@ReadingStatsActivity, symbol, 18, VelmoraUi.Primary, true))
        addView(VelmoraUi.text(this@ReadingStatsActivity, value, 25, VelmoraUi.Text, true).apply {
            setPadding(0, dp(9), 0, dp(3))
        })
        addView(VelmoraUi.text(this@ReadingStatsActivity, label, 9, VelmoraUi.Muted, true).apply {
            letterSpacing = 0.06f
        })
    }

    private fun achievementRow(achievement: Achievement) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(7), 0, dp(7))
        val mark = VelmoraUi.text(
            this@ReadingStatsActivity, achievement.symbol, 22,
            if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.Muted, true
        ).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (achievement.unlocked) VelmoraUi.Raised else VelmoraUi.Surface)
            }
        }
        addView(mark, LinearLayout.LayoutParams(dp(48), dp(48)))
        val info = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
        }
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity, achievement.title, 14,
            if (achievement.unlocked) VelmoraUi.Text else VelmoraUi.Muted, true
        ))
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity, achievement.description, 11, VelmoraUi.Muted
        ).apply { setPadding(0, dp(3), 0, 0) })
        val progress = ProgressBar(this@ReadingStatsActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            this.progress = (achievement.fraction * 100).toInt().coerceIn(0, 100)
            progressTintList = ColorStateList.valueOf(if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.Muted)
            progressBackgroundTintList = ColorStateList.valueOf(VelmoraUi.Track)
        }
        info.addView(progress, LinearLayout.LayoutParams(-1, dp(3)).apply { topMargin = dp(9) })
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity, progressLabel(achievement), 9,
            if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.Muted, true
        ).apply { setPadding(0, dp(6), 0, 0) })
        addView(info, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun progressLabel(achievement: Achievement): String {
        val timeAchievement = achievement.id in setOf("first_minute", "reading_hour", "marathon")
        val current = if (timeAchievement) ReadingTracker.formatDuration(achievement.current) else achievement.current.toString()
        val target = if (timeAchievement) ReadingTracker.formatDuration(achievement.target) else achievement.target.toString()
        val status = if (achievement.unlocked) "CONCLUÍDA" else "EM ANDAMENTO"
        return "$status  •  $current / $target"
    }

    private fun dp(value: Int) = VelmoraUi.dp(this, value)
}
