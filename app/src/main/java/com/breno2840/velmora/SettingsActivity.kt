package com.breno2840.velmora

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.breno2840.velmora.ui.ExpressiveSettingsScreen
import com.breno2840.velmora.ui.VelmoraExpressiveTheme
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.breno2840.velmora.data.ReaderSettings
import com.breno2840.velmora.ui.VelmoraUi

class SettingsActivity : ComponentActivity() {
    private var fontSizeDetail: TextView? = null
    private val readingPrefs by lazy { getSharedPreferences(ReaderSettings.PREFS, MODE_PRIVATE) }
    private var dynamicColors by mutableStateOf(true)
    private var bookAnimation by mutableStateOf(true)
    private var fontSize by mutableStateOf(ReaderSettings.DEFAULT_FONT_SIZE)
    private var pageAnimation by mutableStateOf(true)
    private var keepScreenOn by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VelmoraUi.configure(this)
        dynamicColors = getSharedPreferences("velmora_ui", MODE_PRIVATE).getBoolean("dynamic_colors", true)
        bookAnimation = getSharedPreferences("velmora_ui", MODE_PRIVATE).getBoolean("book_open_animation", true)
        fontSize = readingPrefs.getInt(ReaderSettings.EPUB_FONT_SIZE, ReaderSettings.DEFAULT_FONT_SIZE).coerceIn(12, 32)
        pageAnimation = readingPrefs.getBoolean(ReaderSettings.PAGE_ANIMATION, true)
        keepScreenOn = readingPrefs.getBoolean(ReaderSettings.KEEP_SCREEN_ON, false)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = VelmoraUi.Background
        window.navigationBarColor = VelmoraUi.Background
        setContent {
            VelmoraExpressiveTheme {
                ExpressiveSettingsScreen(
                    dynamicColors = dynamicColors,
                    bookAnimation = bookAnimation,
                    fontSize = fontSize,
                    pageAnimation = pageAnimation,
                    keepScreenOn = keepScreenOn,
                    onDynamicColors = { enabled ->
                        getSharedPreferences("velmora_ui", MODE_PRIVATE).edit().putBoolean("dynamic_colors", enabled).apply()
                        dynamicColors = enabled
                        VelmoraUi.configure(this)
                        VelmoraUi.paletteChanged = true
                        recreate()
                    },
                    onBookAnimation = { enabled ->
                        bookAnimation = enabled
                        getSharedPreferences("velmora_ui", MODE_PRIVATE).edit().putBoolean("book_open_animation", enabled).apply()
                    },
                    onFontSize = { size ->
                        fontSize = size
                        readingPrefs.edit().putInt(ReaderSettings.EPUB_FONT_SIZE, size).apply()
                    },
                    onPageAnimation = { enabled ->
                        pageAnimation = enabled
                        readingPrefs.edit().putBoolean(ReaderSettings.PAGE_ANIMATION, enabled).apply()
                    },
                    onKeepScreenOn = { enabled ->
                        keepScreenOn = enabled
                        readingPrefs.edit().putBoolean(ReaderSettings.KEEP_SCREEN_ON, enabled).apply()
                    },
                    onStatistics = { startActivity(Intent(this, ReadingStatsActivity::class.java)) },
                    onAbout = { startActivity(Intent(this, AboutActivity::class.java)) },
                    onBack = ::finish
                )
            }
        }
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
        toolbar.addView(VelmoraUi.text(this, "Configurações", 20, VelmoraUi.Text, true))
        root.addView(toolbar)

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(17), dp(22), dp(34))
        }
        body.addView(VelmoraUi.text(this, "Seu espaço de leitura", 27, VelmoraUi.Text, true))
        body.addView(VelmoraUi.text(
            this,
            "Ajuste a experiência do Velmora ao seu jeito.",
            13,
            VelmoraUi.Muted
        ).apply { setPadding(0, dp(7), 0, dp(25)) })

        body.addView(VelmoraUi.section(this, "APARÊNCIA"))
        val themeCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = VelmoraUi.card(this@SettingsActivity, VelmoraUi.Surface, 19, true)
        }
        themeCard.addView(VelmoraUi.text(this, "◐", 25, VelmoraUi.Primary, true).apply {
            gravity = Gravity.CENTER
            background = VelmoraUi.card(this@SettingsActivity, VelmoraUi.Raised, 13)
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        val themeInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
        }
        themeInfo.addView(VelmoraUi.text(this, "Temas", 15, VelmoraUi.Text, true))
        val dynamicEnabled = getSharedPreferences("velmora_ui", MODE_PRIVATE)
            .getBoolean("dynamic_colors", true)
        themeInfo.addView(VelmoraUi.text(this,
            if (dynamicEnabled) "Acompanhar as cores do papel de parede." else "Usar a paleta expressiva padrão do Velmora.", 11, VelmoraUi.Muted
        ).apply { setPadding(0, dp(5), 0, 0) })
        themeCard.addView(themeInfo, LinearLayout.LayoutParams(0, -2, 1f))
        themeCard.addView(Switch(this).apply {
            isChecked = dynamicEnabled
            contentDescription = "Usar cores dinâmicas do sistema"
            buttonTintList = ColorStateList.valueOf(VelmoraUi.Primary)
            setOnCheckedChangeListener { _, checked ->
                getSharedPreferences("velmora_ui", MODE_PRIVATE).edit()
                    .putBoolean("dynamic_colors", checked).apply()
                VelmoraUi.paletteChanged = true
                VelmoraUi.configure(this@SettingsActivity)
                recreate()
            }
        })
        body.addView(themeCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        body.addView(VelmoraUi.section(this, "ANIMAÇÃO").apply {
            setPadding(0, dp(28), 0, dp(10))
        })
        val motion = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(13), dp(14))
            background = VelmoraUi.card(this@SettingsActivity, VelmoraUi.Surface, 17)
        }
        val motionInfo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        motionInfo.addView(VelmoraUi.text(this, "Abertura dos livros", 14, VelmoraUi.Text, true))
        motionInfo.addView(VelmoraUi.text(
            this,
            "Efeito ao tocar em um livro da estante.",
            11,
            VelmoraUi.Muted
        ).apply { setPadding(0, dp(5), 0, 0) })
        motion.addView(motionInfo, LinearLayout.LayoutParams(0, -2, 1f))
        motion.addView(Switch(this).apply {
            isChecked = getSharedPreferences("velmora_ui", MODE_PRIVATE)
                .getBoolean("book_open_animation", true)
            setOnCheckedChangeListener { _, checked ->
                getSharedPreferences("velmora_ui", MODE_PRIVATE).edit()
                    .putBoolean("book_open_animation", checked).apply()
            }
            buttonTintList = ColorStateList.valueOf(VelmoraUi.Primary)
        })
        body.addView(motion)

        body.addView(VelmoraUi.section(this, "LEITURA PADRÃO").apply {
            setPadding(0, dp(28), 0, dp(10))
        })
        val reading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(4))
            background = VelmoraUi.card(this@SettingsActivity, VelmoraUi.Surface, 17)
        }
        val fontRow = row("Fonte EPUB", "Tamanho padrão: ${readingPrefs.getInt(ReaderSettings.EPUB_FONT_SIZE, ReaderSettings.DEFAULT_FONT_SIZE)}")
        fontSizeDetail = fontRow.getChildAt(1) as TextView
        fontRow.isClickable = true
        fontRow.isFocusable = true
        fontRow.setOnClickListener { showFontSizeDialog() }
        reading.addView(fontRow)
        reading.addView(VelmoraUi.divider(this))
        reading.addView(settingSwitch("Animação de virar página", readingPrefs.getBoolean(ReaderSettings.PAGE_ANIMATION, true)) { checked ->
            readingPrefs.edit().putBoolean(ReaderSettings.PAGE_ANIMATION, checked).apply()
        })
        reading.addView(VelmoraUi.divider(this))
        reading.addView(settingSwitch("Manter tela ligada ao ler", readingPrefs.getBoolean(ReaderSettings.KEEP_SCREEN_ON, false)) { checked ->
            readingPrefs.edit().putBoolean(ReaderSettings.KEEP_SCREEN_ON, checked).apply()
        })
        body.addView(reading)

        body.addView(VelmoraUi.section(this, "SEU RITMO").apply {
            setPadding(0, dp(28), 0, dp(10))
        })
        val stats = row("Estatísticas e conquistas", "Tempo de leitura, sessões e recompensas")
        stats.isClickable = true
        stats.isFocusable = true
        stats.setOnClickListener { startActivity(Intent(this, ReadingStatsActivity::class.java)) }
        body.addView(stats)

        body.addView(VelmoraUi.section(this, "SOBRE").apply {
            setPadding(0, dp(28), 0, dp(10))
        })
        val about = row("Sobre o Velmora", "Créditos, bibliotecas utilizadas e licenças")
        about.isClickable = true
        about.isFocusable = true
        about.setOnClickListener { startActivity(Intent(this@SettingsActivity, AboutActivity::class.java)) }
        body.addView(about)
        body.addView(VelmoraUi.text(this, "VELMORA  ·  ${BuildConfig.VERSION_NAME}", 10, VelmoraUi.Muted, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            setPadding(0, dp(30), 0, 0)
        })
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun row(title: String, detail: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = VelmoraUi.card(this@SettingsActivity, VelmoraUi.Surface, 17)
        addView(VelmoraUi.text(this@SettingsActivity, title, 14, VelmoraUi.Text, true))
        addView(VelmoraUi.text(this@SettingsActivity, detail, 11, VelmoraUi.Muted).apply {
            setPadding(0, dp(5), 0, 0)
        })
    }

    private fun settingSwitch(value: String, checked: Boolean, onChange: (Boolean) -> Unit) = Switch(this).apply {
        text = value
        textSize = 14f
        setTextColor(VelmoraUi.Text)
        isChecked = checked
        setPadding(dp(2), dp(7), dp(2), dp(7))
        buttonTintList = ColorStateList.valueOf(VelmoraUi.Primary)
        setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
    }

    private fun showFontSizeDialog() {
        val current = readingPrefs.getInt(ReaderSettings.EPUB_FONT_SIZE, ReaderSettings.DEFAULT_FONT_SIZE).coerceIn(12, 32)
        val label = VelmoraUi.text(this, "Tamanho da fonte: $current", 14, VelmoraUi.Text, true)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
            addView(label)
            addView(SeekBar(this@SettingsActivity).apply {
                max = 20
                progress = current - 12
                progressTintList = ColorStateList.valueOf(VelmoraUi.Primary)
                thumbTintList = ColorStateList.valueOf(VelmoraUi.Text)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                        if (!fromUser) return
                        val size = progress + 12
                        label.text = "Tamanho da fonte: $size"
                        readingPrefs.edit().putInt(ReaderSettings.EPUB_FONT_SIZE, size).apply()
                        fontSizeDetail?.text = "Tamanho padrão: $size"
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                    override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
                })
            }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(12) })
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Fonte EPUB")
            .setView(container)
            .setPositiveButton("Concluir", null)
            .create()
        dialog.show()
        dialog.window?.setBackgroundDrawable(VelmoraUi.card(this, VelmoraUi.Surface, 20, true))
        dialog.window?.setLayout(
            minOf(resources.displayMetrics.widthPixels - dp(36), dp(440)),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun dp(value: Int) = VelmoraUi.dp(this, value)
}
