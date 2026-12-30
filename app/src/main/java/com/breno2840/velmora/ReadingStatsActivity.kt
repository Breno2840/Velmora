package com.breno2840.velmora

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.breno2840.velmora.ui.ExpressiveStatsScreen
import com.breno2840.velmora.ui.VelmoraExpressiveTheme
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

class ReadingStatsActivity : ComponentActivity() {
    private lateinit var content: LinearLayout
    private var totalTimeText by mutableStateOf("0 min")
    private var publicationCount by mutableStateOf(0)
    private var sessionCount by mutableStateOf(0)
    private var pageCount by mutableStateOf(0)
    private var composeAchievements by mutableStateOf<List<Achievement>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VelmoraUi.configure(this)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = VelmoraUi.Background
        window.navigationBarColor = VelmoraUi.Background
        setContent {
            VelmoraExpressiveTheme {
                ExpressiveStatsScreen(
                    totalTime = totalTimeText,
                    publications = publicationCount,
                    sessions = sessionCount,
                    pages = pageCount,
                    achievements = composeAchievements,
                    onBack = { finish() }
                )
            }
        }
        refreshComposeStats()
    }

    override fun onResume() {
        super.onResume()
        refreshComposeStats()
    }

    private fun refreshComposeStats() {
        totalTimeText = ReadingTracker.formatDuration(ReadingTracker.totalTime(this))
        publicationCount = MangaLibraryStore.all(this).size
        sessionCount = ReadingTracker.totalSessions(this)
        pageCount = ReadingTracker.totalPages(this)
        composeAchievements = AchievementStore.all(this)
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
        val achievements = AchievementStore.all(this)
        val unlocked = achievements.count { it.unlocked }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Raised, 24, true)
        }
        hero.addView(VelmoraUi.section(this, "TEMPO TOTAL DE LEITURA"))
        hero.addView(VelmoraUi.text(this, ReadingTracker.formatDuration(totalTime), 38, VelmoraUi.Text, true).apply {
            setPadding(0, dp(12), 0, dp(5))
        })
        hero.addView(VelmoraUi.text(
            this,
            "Seu tempo acumulado dentro das histórias.",
            12,
            VelmoraUi.Muted
        ))
        content.addView(hero)

        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14), 0, dp(26))
        }
        stats.addView(statCard("PUBLICAÇÕES", MangaLibraryStore.all(this).size.toString(), VelmoraUi.Secondary), statsParams(0))
        stats.addView(statCard("SESSÕES", sessions.toString(), VelmoraUi.Tertiary), statsParams(1))
        stats.addView(statCard("CONQUISTAS", "$unlocked/${achievements.size}", VelmoraUi.Primary), statsParams(2))
        content.addView(stats)

        val achievementHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(VelmoraUi.section(this@ReadingStatsActivity, "CONQUISTAS"))
            addView(VelmoraUi.text(this@ReadingStatsActivity, "Pequenos marcos da sua jornada.", 12, VelmoraUi.Muted).apply {
                setPadding(0, dp(6), 0, 0)
            })
        }
        achievementHeader.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        achievementHeader.addView(VelmoraUi.text(this, "$unlocked/${achievements.size}", 13, VelmoraUi.Primary, true))
        content.addView(achievementHeader)
        content.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = achievements.size.coerceAtLeast(1)
            progress = unlocked
            progressTintList = ColorStateList.valueOf(VelmoraUi.Primary)
            progressBackgroundTintList = ColorStateList.valueOf(VelmoraUi.Track)
        }, LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(13); bottomMargin = dp(15) })
        achievements.forEach { achievement ->
            content.addView(achievementCard(achievement), LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            })
        }
        content.addView(VelmoraUi.text(
            this,
            "O tempo é contabilizado enquanto uma publicação está aberta no leitor.",
            11,
            VelmoraUi.Muted
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })
    }

    private fun statsParams(index: Int) = LinearLayout.LayoutParams(0, -2, 1f).apply {
        if (index < 2) rightMargin = dp(10)
    }

    private fun statCard(label: String, value: String, accent: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(15), dp(12), dp(15))
        background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Surface, 17)
        addView(VelmoraUi.text(this@ReadingStatsActivity, label, 8, VelmoraUi.Muted, true).apply {
            letterSpacing = 0.1f
        })
        addView(VelmoraUi.text(this@ReadingStatsActivity, value, 23, accent, true).apply {
            setPadding(0, dp(8), 0, 0)
        })
    }

    private fun achievementCard(achievement: Achievement) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(13), dp(13), dp(15), dp(13))
        background = VelmoraUi.card(
            this@ReadingStatsActivity,
            if (achievement.unlocked) VelmoraUi.Raised else VelmoraUi.Surface,
            18,
            true
        )
        addView(VelmoraUi.text(
            this@ReadingStatsActivity,
            achievement.symbol,
            24,
            if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.Muted,
            true
        ).apply {
            gravity = Gravity.CENTER
            background = VelmoraUi.card(this@ReadingStatsActivity, VelmoraUi.Background, 15)
        }, LinearLayout.LayoutParams(dp(54), dp(58)))
        val info = LinearLayout(this@ReadingStatsActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
        }
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity,
            achievement.title,
            15,
            VelmoraUi.Text,
            true
        ))
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity,
            achievement.description,
            11,
            VelmoraUi.Muted
        ).apply { setPadding(0, dp(4), 0, 0) })
        info.addView(ProgressBar(this@ReadingStatsActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            this.progress = (achievement.fraction * 100).toInt()
            progressTintList = ColorStateList.valueOf(
                if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.Muted
            )
        }, LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(11) })
        info.addView(VelmoraUi.text(
            this@ReadingStatsActivity,
            progressLabel(achievement),
            10,
            if (achievement.unlocked) VelmoraUi.Primary else VelmoraUi.Muted,
            true
        ).apply { setPadding(0, dp(7), 0, 0) })
        addView(info, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun progressLabel(achievement: Achievement): String {
        val timeAchievement = achievement.id in setOf("first_minute", "reading_hour", "marathon")
        val current = if (timeAchievement) ReadingTracker.formatDuration(achievement.current) else achievement.current.toString()
        val target = if (timeAchievement) ReadingTracker.formatDuration(achievement.target) else achievement.target.toString()
        val status = if (achievement.unlocked) "DESBLOQUEADA" else "EM PROGRESSO"
        return "$status  •  $current de $target"
    }

    private fun dp(value: Int) = VelmoraUi.dp(this, value)
}
