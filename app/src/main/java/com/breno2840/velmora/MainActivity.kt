package com.breno2840.velmora

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.button.MaterialButton

class MainActivity : Activity() {
    private val screenBackground = Color.rgb(17, 18, 20)
    private val surface = Color.rgb(27, 29, 32)
    private val primary = Color.rgb(199, 169, 138)
    private val muted = Color.rgb(167, 162, 156)
    private val textColor = Color.rgb(242, 238, 233)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = screenBackground
        window.navigationBarColor = screenBackground
        setContentView(buildHome())
    }

    private fun buildHome(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(screenBackground)
        }
        val content = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(18))
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(label("VELMORA", 18, textColor, true), LinearLayout.LayoutParams(0, dp(42), 1f))
        top.addView(label("BIBLIOTECA", 10, muted, true).apply {
            letterSpacing = 0.16f
            gravity = Gravity.CENTER_VERTICAL
        })
        column.addView(top)

        column.addView(label("Sua próxima\nleitura começa aqui.", 29, textColor, true).apply {
            setPadding(0, dp(25), 0, dp(8))
            letterSpacing = -0.025f
        })
        column.addView(label("Sua coleção, em um só lugar.", 14, muted, false))

        column.addView(sectionTitle("EM DESTAQUE", "01 / 01"), LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(22)
        })

        val carousel = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val covers = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        covers.addView(spacer(14))
        covers.addView(coverCard("VELMORA\nCOLLECTION", "Sua biblioteca começa aqui", intArrayOf(Color.rgb(72, 61, 57), Color.rgb(31, 34, 39)), 224, true))
        covers.addView(coverCard("MANGÁ\nEM DESTAQUE", "Importe um capítulo para começar", intArrayOf(Color.rgb(58, 65, 76), Color.rgb(28, 31, 37)), 174, false))
        covers.addView(spacer(14))
        carousel.addView(covers)
        column.addView(carousel, LinearLayout.LayoutParams(-1, dp(310)))

        column.addView(label("Sua biblioteca ainda está vazia", 19, textColor, true).apply {
            setPadding(0, dp(22), 0, dp(6))
        })
        column.addView(label("Adicione seus arquivos para ver suas capas e continuar de onde parou.", 14, muted, false))

        val importButton = MaterialButton(this).apply {
            text = "Importar mangá"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.rgb(36, 26, 18))
            backgroundTintList = android.content.res.ColorStateList.valueOf(primary)
            cornerRadius = dp(16)
            setOnClickListener {
                Toast.makeText(
                    this@MainActivity,
                    "O importador será ativado na próxima etapa da beta.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        column.addView(importButton, LinearLayout.LayoutParams(-1, dp(54)).apply {
            topMargin = dp(20)
        })

        column.addView(label("LEITURA RECENTE", 11, muted, true).apply {
            letterSpacing = 0.14f
            setPadding(0, dp(30), 0, dp(10))
        })
        column.addView(label("Nada por aqui ainda. Seus capítulos recentes aparecerão aqui.", 13, muted, false))

        content.addView(column)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(12))
            setBackgroundColor(surface)
        }
        nav.addView(navItem("⌂", "Início", true), LinearLayout.LayoutParams(0, dp(54), 1f))
        nav.addView(navItem("▤", "Coleção", false), LinearLayout.LayoutParams(0, dp(54), 1f))
        nav.addView(navItem("⚙", "Ajustes", false), LinearLayout.LayoutParams(0, dp(54), 1f))
        root.addView(nav)
        return root
    }

    private fun coverCard(title: String, subtitle: String, colors: IntArray, width: Int, featured: Boolean): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR, colors
            ).apply { cornerRadius = dp(22).toFloat() }
            elevation = if (featured) dp(8).toFloat() else dp(2).toFloat()
        }
        card.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        card.addView(label("V", 42, Color.rgb(232, 215, 195), true).apply {
            gravity = Gravity.CENTER
            alpha = 0.85f
        }, LinearLayout.LayoutParams(-1, dp(70)))
        card.addView(label(title, if (featured) 17 else 14, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.06f
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(0, dp(12), 0, dp(5))
        })
        card.addView(label(subtitle, 10, Color.rgb(220, 215, 210), false).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        })
        val params = LinearLayout.LayoutParams(dp(width), dp(if (featured) 276 else 236))
        params.marginEnd = dp(14)
        params.topMargin = dp(8)
        params.bottomMargin = dp(8)
        return card.also { it.layoutParams = params }
    }

    private fun sectionTitle(title: String, trailing: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(label(title, 11, muted, true), LinearLayout.LayoutParams(0, -1, 1f))
        row.addView(label(trailing, 10, muted, false))
        return row
    }

    private fun navItem(symbol: String, title: String, selected: Boolean): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        box.addView(label(symbol, 19, if (selected) primary else muted, true).apply { gravity = Gravity.CENTER })
        box.addView(label(title, 10, if (selected) textColor else muted, selected).apply { gravity = Gravity.CENTER })
        return box
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
        }

    private fun spacer(widthDp: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(widthDp), 1)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
