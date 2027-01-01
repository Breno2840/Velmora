package com.breno2840.velmora

import android.app.Activity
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

class SettingsActivity : Activity() {
    private var fontSizeDetail: TextView? = null
    private val readingPrefs by lazy { getSharedPreferences(ReaderSettings.PREFS, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = VelmoraUi.Background
        window.navigationBarColor = VelmoraUi.Background
        setContentView(buildScreen())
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
            setPadding(dp(18), dp(18), dp(18), dp(38))
        }
        body.addView(VelmoraUi.text(this, "Seu espaço de leitura", 27, VelmoraUi.Text, true))
        body.addView(VelmoraUi.text(
            this,
            "Ajuste a experiência do Velmora ao seu jeito.",
            14,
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
        themeInfo.addView(VelmoraUi.text(this, "Temas", 17, VelmoraUi.Text, true))
        themeInfo.addView(VelmoraUi.text(this,
            "Personalização visual em breve.", 13, VelmoraUi.Muted
        ).apply { setPadding(0, dp(5), 0, 0) })
        themeCard.addView(themeInfo, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(themeCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        body.addView(VelmoraUi.section(this, "ANIMAÇÃO").apply {
            setPadding(0, dp(26), 0, dp(12))
        })
        val motion = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(13), dp(14))
            background = VelmoraUi.card(this@SettingsActivity, VelmoraUi.Surface, 17)
        }
        val motionInfo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        motionInfo.addView(VelmoraUi.text(this, "Abertura dos livros", 16, VelmoraUi.Text, true))
        motionInfo.addView(VelmoraUi.text(
            this,
            "Efeito ao tocar em um livro da estante.",
            13,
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
            setPadding(0, dp(26), 0, dp(12))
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
        val bookmarkColor = row("Cor do marcador", bookmarkColorDescription())
        bookmarkColor.isClickable = true
        bookmarkColor.isFocusable = true
        bookmarkColor.setOnClickListener { showBookmarkColorDialog(bookmarkColor) }
        reading.addView(bookmarkColor)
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
            setPadding(0, dp(26), 0, dp(12))
        })
        val stats = row("Estatísticas e conquistas", "Tempo de leitura, sessões e recompensas")
        stats.isClickable = true
        stats.isFocusable = true
        stats.setOnClickListener { startActivity(Intent(this, ReadingStatsActivity::class.java)) }
        body.addView(stats)

        body.addView(VelmoraUi.section(this, "SOBRE").apply {
            setPadding(0, dp(26), 0, dp(12))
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
        setPadding(dp(18), dp(18), dp(18), dp(18))
        background = VelmoraUi.card(this@SettingsActivity, VelmoraUi.Surface, 19, true)
        addView(VelmoraUi.text(this@SettingsActivity, title, 16, VelmoraUi.Text, true))
        addView(VelmoraUi.text(this@SettingsActivity, detail, 13, VelmoraUi.Muted).apply {
            setPadding(0, dp(5), 0, 0)
        })
    }

    private fun settingSwitch(value: String, checked: Boolean, onChange: (Boolean) -> Unit) = Switch(this).apply {
        text = value
        textSize = 15f
        setTextColor(VelmoraUi.Text)
        isChecked = checked
        setPadding(dp(4), dp(11), dp(4), dp(11))
        buttonTintList = ColorStateList.valueOf(VelmoraUi.Primary)
        setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
    }


    private fun bookmarkColorDescription(): String {
        val names = listOf("Automática (cor do tema)", "Vermelho", "Laranja", "Dourado", "Verde", "Azul")
        return names.getOrElse(readingPrefs.getInt("epub_bookmark_color", -1) + 1) { names[0] }
    }

    private fun showBookmarkColorDialog(target: View) {
        val names = arrayOf("Automática — acompanha o tema", "Vermelho", "Laranja", "Dourado", "Verde", "Azul")
        val selected = readingPrefs.getInt("epub_bookmark_color", -1) + 1
        AlertDialog.Builder(this).setTitle("Cor do marcador")
            .setSingleChoiceItems(names, selected) { dialog, which ->
                readingPrefs.edit().putInt("epub_bookmark_color", which - 1).apply()
                (target as? LinearLayout)?.let { (it.getChildAt(1) as? TextView)?.text = bookmarkColorDescription() }
                dialog.dismiss()
            }.setNegativeButton("Cancelar", null).show()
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
