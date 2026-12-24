package com.breno2840.velmora

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.epub.EpubPublication

class EpubReaderActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var publication: EpubPublication
    private lateinit var bookId: String
    private lateinit var counter: TextView
    private var chapter = 0
    private var fontSize = 18
    private var theme = 0
    private val prefs by lazy { getSharedPreferences("velmora_epub_$bookId", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bookId = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        val item = MangaLibraryStore.find(this, bookId) ?: run { finish(); return }
        if (item.contentType != "epub" || item.contentPath.isBlank()) { finish(); return }
        try { publication = EpubPublication.open(java.io.File(item.contentPath)) }
        catch (error: Exception) {
            Toast.makeText(this, error.message ?: "Não foi possível abrir este EPUB.", Toast.LENGTH_LONG).show()
            finish(); return
        }
        chapter = item.lastPage.coerceIn(0, publication.chapters.lastIndex)
        fontSize = prefs.getInt("font_size", 18).coerceIn(12, 32)
        theme = prefs.getInt("theme", 0).coerceIn(0, 2)
        window.statusBarColor = Color.rgb(20,20,20)
        window.navigationBarColor = Color.rgb(20,20,20)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(20,20,20)) }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8)); setBackgroundColor(Color.rgb(28,28,28))
        }
        top.addView(action("‹", 30) { finish() }, LinearLayout.LayoutParams(dp(42), dp(48)))
        top.addView(TextView(this).apply { text = item.title; textSize = 14f; setTextColor(Color.WHITE); maxLines = 1 },
            LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(action("Aa", 18) { showAppearance() }, LinearLayout.LayoutParams(dp(48), dp(48)))
        top.addView(action("☷", 22) { showContents() }, LinearLayout.LayoutParams(dp(42), dp(48)))
        root.addView(top)
        web = WebView(this).apply {
            setBackgroundColor(Color.rgb(250,248,244))
            settings.javaScriptEnabled = false
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.domStorageEnabled = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) { applyReadingStyle(); updateCounter() }
            }
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(6), dp(14), dp(6)); setBackgroundColor(Color.rgb(28,28,28))
        }
        bottom.addView(action("‹", 28) { move(-1) }, LinearLayout.LayoutParams(dp(54), dp(48)))
        counter = TextView(this).apply { textSize = 12f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER }
        bottom.addView(counter, LinearLayout.LayoutParams(0, -2, 1f))
        bottom.addView(action("›", 28) { move(1) }, LinearLayout.LayoutParams(dp(54), dp(48)))
        root.addView(bottom)
        setContentView(root)
        loadChapter()
    }

    private fun loadChapter() {
        val file = publication.chapters[chapter].file
        web.loadUrl(android.net.Uri.fromFile(file).toString())
        MangaLibraryStore.updateProgress(this, bookId, chapter)
        updateCounter()
    }

    private fun applyReadingStyle() {
        val colors = when (theme) {
            1 -> Triple("#202124", "#e8e6e3", "#c7b59b")
            2 -> Triple("#f3e8d0", "#453a2c", "#8a6545")
            else -> Triple("#faf8f4", "#292724", "#8b6d50")
        }
        val css = "(function(){var s=document.getElementById('velmora-reader-style');if(!s){s=document.createElement('style');s.id='velmora-reader-style';document.head.appendChild(s);}s.textContent='html,body{background:${colors.first}!important;color:${colors.second}!important;font-size:${fontSize}px!important;line-height:1.72!important;}body{max-width:760px!important;margin:0 auto!important;padding:24px 22px 48px!important;font-family:serif!important;}p,div,section,blockquote,li{font-size:inherit!important;line-height:inherit!important;color:inherit!important;}img,svg{max-width:100%!important;height:auto!important;}a{color:${colors.third}!important;}h1,h2,h3,h4{line-height:1.3!important;color:inherit!important;}';})();"
        web.evaluateJavascript(css, null)
        web.setBackgroundColor(Color.parseColor(colors.first))
    }

    private fun move(delta: Int) {
        val next = chapter + delta
        if (next !in publication.chapters.indices) return
        chapter = next
        loadChapter()
    }

    private fun showContents() {
        AlertDialog.Builder(this).setTitle("Sumário")
            .setSingleChoiceItems(publication.chapters.mapIndexed { i, item -> "${i + 1}. ${item.title}" }.toTypedArray(), chapter) { dialog, which ->
                chapter = which; loadChapter(); dialog.dismiss()
            }.setNegativeButton("Fechar", null).show()
    }

    private fun showAppearance() {
        val options = arrayOf("Diminuir texto", "Aumentar texto", "Tema claro", "Tema sépia", "Tema escuro")
        AlertDialog.Builder(this).setTitle("Aparência da leitura").setItems(options) { _, which ->
            when (which) {
                0 -> fontSize = (fontSize - 1).coerceAtLeast(12)
                1 -> fontSize = (fontSize + 1).coerceAtMost(32)
                2 -> theme = 0
                3 -> theme = 2
                4 -> theme = 1
            }
            prefs.edit().putInt("font_size", fontSize).putInt("theme", theme).apply()
            applyReadingStyle()
        }.show()
    }

    private fun updateCounter() {
        if (::counter.isInitialized) counter.text = "${chapter + 1} / ${publication.chapters.size}  •  ${publication.chapters[chapter].title}"
    }

    private fun action(label: String, size: Int, click: () -> Unit) = TextView(this).apply {
        text = label; textSize = size.toFloat(); gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        setOnClickListener { click() }
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    override fun onDestroy() { if (::web.isInitialized) web.destroy(); super.onDestroy() }
    companion object { const val EXTRA_ID = "epub_id" }
}
