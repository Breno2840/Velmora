package com.breno2840.velmora

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class SettingsActivity : Activity() {
    private val bg = Color.rgb(18, 19, 21)
    private val card = Color.rgb(29, 30, 32)
    private val raised = Color.rgb(39, 39, 40)
    private val accent = Color.rgb(199, 169, 138)
    private val ink = Color.rgb(242, 238, 233)
    private val muted = Color.rgb(164, 160, 154)
    private lateinit var options: LinearLayout
    private var selectedStyle = "covers"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        selectedStyle = getSharedPreferences("velmora_ui", MODE_PRIVATE).getString("library_style", "covers") ?: "covers"
        setContentView(buildScreen())
    }

    private fun buildScreen(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(20), dp(10))
        }
        toolbar.addView(text("‹", 31, ink, false).apply {
            gravity = Gravity.CENTER; contentDescription = "Voltar"; setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(42), dp(44)))
        toolbar.addView(text("Configurações", 18, ink, true).apply { setPadding(dp(12), 0, 0, 0) })
        root.addView(toolbar)

        val scroll = ScrollView(this).apply { clipToPadding = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(17), dp(22), dp(34))
        }
        body.addView(text("Personalize sua estante", 27, ink, true))
        body.addView(text("Escolha como seus livros aparecem e como o Velmora se comporta.", 13, muted, false).apply {
            setPadding(0, dp(7), 0, dp(25))
        })
        body.addView(section("APARÊNCIA DA BIBLIOTECA"))
        options = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(10), dp(10), dp(10)); background = shape(card, 20)
        }
        body.addView(options, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        renderStyleOptions()

        body.addView(section("ANIMAÇÃO"), LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(28); bottomMargin = dp(10)
        })
        val motion = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(13), dp(14)); background = shape(card, 17)
        }
        val motionInfo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        motionInfo.addView(text("Abertura dos livros", 14, ink, true))
        motionInfo.addView(text("Efeito ao tocar em um livro da estante.", 11, muted, false).apply { setPadding(0, dp(5), 0, 0) })
        motion.addView(motionInfo, LinearLayout.LayoutParams(0, -2, 1f))
        motion.addView(Switch(this).apply {
            isChecked = getSharedPreferences("velmora_ui", MODE_PRIVATE).getBoolean("book_open_animation", true)
            setOnCheckedChangeListener { _, checked ->
                getSharedPreferences("velmora_ui", MODE_PRIVATE).edit().putBoolean("book_open_animation", checked).apply()
            }
            buttonTintList = android.content.res.ColorStateList.valueOf(accent)
        })
        body.addView(motion)

        body.addView(section("SOBRE"), LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(28); bottomMargin = dp(10)
        })
        val about = row("Sobre o Velmora", "Créditos, bibliotecas utilizadas e licenças")
        about.setOnClickListener { startActivity(Intent(this@SettingsActivity, AboutActivity::class.java)) }
        body.addView(about)
        val releases = row("Versões e atualizações", "Consultar as versões publicadas do aplicativo")
        releases.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Breno2840/Velmora/releases"))) }
        body.addView(releases, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        body.addView(text("VELMORA  ·  ${BuildConfig.VERSION_NAME}", 10, muted, true).apply {
            gravity = Gravity.CENTER; letterSpacing = .12f; setPadding(0, dp(30), 0, 0)
        })
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom); insets
        }
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun renderStyleOptions() {
        options.removeAllViews()
        styleOption("Capas de frente", "Veja as capas como em uma biblioteca digital.", "covers", "▤")
        options.addView(View(this).apply { setBackgroundColor(Color.rgb(54, 53, 51)) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(7); bottomMargin = dp(7) })
        styleOption("Lombadas na estante", "Livros lado a lado, como em uma estante física.", "spines", "▥")
    }

    private fun styleOption(title: String, detail: String, value: String, symbol: String) {
        val chosen = selectedStyle == value
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(12), dp(10), dp(12)); background = shape(if (chosen) raised else card, 14)
            isClickable = true; isFocusable = true
            setOnClickListener {
                selectedStyle = value
                getSharedPreferences("velmora_ui", MODE_PRIVATE).edit().putString("library_style", value).apply()
                renderStyleOptions()
            }
        }
        item.addView(text(symbol, 26, if (chosen) accent else muted, true).apply {
            gravity = Gravity.CENTER; background = shape(Color.rgb(48, 45, 41), 12)
        }, LinearLayout.LayoutParams(dp(54), dp(58)))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(7), 0) }
        info.addView(text(title, 14, ink, true))
        info.addView(text(detail, 11, muted, false).apply { setPadding(0, dp(5), 0, 0) })
        item.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        item.addView(text(if (chosen) "✓" else "○", 19, if (chosen) accent else muted, true))
        options.addView(item, LinearLayout.LayoutParams(-1, -2))
    }

    private fun section(value: String) = text(value, 10, accent, true).apply { letterSpacing = .15f }
    private fun row(title: String, detail: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(15), dp(16), dp(15)); background = shape(card, 17)
        addView(text(title, 14, ink, true))
        addView(text(detail, 11, muted, false).apply { setPadding(0, dp(5), 0, 0) })
    }
    private fun text(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL); includeFontPadding = false
    }
    private fun shape(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
