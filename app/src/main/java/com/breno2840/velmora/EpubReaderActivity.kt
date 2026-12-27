package com.breno2840.velmora

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ReaderSettings
import com.breno2840.velmora.data.ReadingTracker
import com.breno2840.velmora.epub.EpubPublication

class EpubReaderActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var pageContainer: FrameLayout
    private lateinit var publication: EpubPublication
    private lateinit var bookId: String
    private lateinit var counter: TextView
    private var chapter = 0
    private var fontSize = ReaderSettings.DEFAULT_FONT_SIZE
    private var theme = 0
    private var lineHeight = 1.72f
    private var pageAnimation = true
    private var pageTurnInProgress = false
    private var keepScreenOn = false
    private var pendingScrollPosition = 0f
    private val prefs by lazy { getSharedPreferences("velmora_epub_$bookId", MODE_PRIVATE) }
    private val globalPrefs by lazy { getSharedPreferences(ReaderSettings.PREFS, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bookId = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        val item = MangaLibraryStore.find(this, bookId) ?: run { finish(); return }
        if (item.contentType != "epub" || item.contentPath.isBlank()) { finish(); return }
        try {
            publication = EpubPublication.open(java.io.File(item.contentPath))
        } catch (error: Exception) {
            Toast.makeText(this, error.message ?: "Não foi possível abrir este EPUB.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        MangaLibraryStore.updateContentCount(this, bookId, publication.chapters.size)
        chapter = item.lastPage.coerceIn(0, publication.chapters.lastIndex)
        fontSize = prefs.getInt(
            "font_size",
            globalPrefs.getInt(ReaderSettings.EPUB_FONT_SIZE, ReaderSettings.DEFAULT_FONT_SIZE)
        ).coerceIn(12, 32)
        theme = prefs.getInt("theme", globalPrefs.getInt(ReaderSettings.EPUB_THEME, 0)).coerceIn(0, 2)
        lineHeight = prefs.getFloat(
            "line_height",
            globalPrefs.getFloat(ReaderSettings.EPUB_LINE_HEIGHT, 1.72f)
        ).coerceIn(1.3f, 2.2f)
        pageAnimation = prefs.getBoolean(
            "page_animation",
            globalPrefs.getBoolean(ReaderSettings.PAGE_ANIMATION, true)
        )
        keepScreenOn = prefs.getBoolean(
            "keep_screen_on",
            globalPrefs.getBoolean(ReaderSettings.KEEP_SCREEN_ON, false)
        )
        applyKeepScreenOn()
        window.statusBarColor = Color.rgb(20, 20, 20)
        window.navigationBarColor = Color.rgb(250, 245, 232)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(20, 20, 20))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.rgb(20, 20, 20))
        }
        top.addView(action("←", 22) { finish() }, LinearLayout.LayoutParams(dp(44), dp(46)))
        top.addView(TextView(this).apply {
            text = item.title
            textSize = 16f
            setTextColor(Color.rgb(245, 243, 238))
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(0, -2, 1f))
        lateinit var favBtn: TextView
        favBtn = action(if (item.favorite) "★" else "☆", 20) {
            MangaLibraryStore.toggleFavorite(this, bookId)
            val updated = MangaLibraryStore.find(this, bookId)
            favBtn.text = if (updated?.favorite == true) "★" else "☆"
            Toast.makeText(
                this,
                if (updated?.favorite == true) "Adicionado aos favoritos" else "Removido dos favoritos",
                Toast.LENGTH_SHORT
            ).show()
        }
        top.addView(favBtn, LinearLayout.LayoutParams(dp(44), dp(46)))
        top.addView(action("⋮", 20) { showAppearance() }, LinearLayout.LayoutParams(dp(40), dp(46)))
        root.addView(top)

        web = WebView(this).apply {
            setBackgroundColor(Color.rgb(250, 245, 232))
            settings.javaScriptEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.domStorageEnabled = false
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    applyReadingStyle()
                    updateCounter()
                    restoreScrollPosition()
                }
            }
            setOnScrollChangeListener { view, _, scrollY, _, _ ->
                saveScrollPosition(view as WebView, scrollY)
            }
        }
        pageContainer = FrameLayout(this)
        pageContainer.addView(web, FrameLayout.LayoutParams(-1, -1))
        root.addView(pageContainer, LinearLayout.LayoutParams(-1, 0, 1f))

        // Seamless cream paper bottom control bar
        val bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(250, 245, 232))
            setPadding(dp(18), dp(10), dp(18), dp(10))
        }
        val seek = SeekBar(this).apply {
            max = (publication.chapters.size - 1).coerceAtLeast(1)
            progress = chapter
            progressTintList = ColorStateList.valueOf(Color.rgb(212, 168, 42))
            thumbTintList = ColorStateList.valueOf(Color.rgb(212, 168, 42))
            progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(225, 218, 200))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val pct = (((value + 1) * 100f) / publication.chapters.size.coerceAtLeast(1)).toInt()
                        counter.text = "$pct%   •   Capítulo ${value + 1} de ${publication.chapters.size}"
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val target = seekBar?.progress ?: chapter
                    if (target != chapter) {
                        chapter = target
                        loadChapter()
                    }
                }
            })
        }
        bottomPanel.addView(seek, LinearLayout.LayoutParams(-1, -2))

        val metaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(8))
        }
        counter = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.rgb(110, 102, 88))
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        metaRow.addView(counter, LinearLayout.LayoutParams(0, -2, 1f))
        val clock = TextView(this).apply {
            text = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
            textSize = 12f
            setTextColor(Color.rgb(110, 102, 88))
        }
        metaRow.addView(clock)
        bottomPanel.addView(metaRow)

        val iconBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val paperIconColor = Color.rgb(65, 58, 48)
        fun paperAction(symbol: String, sizeSp: Int, onClick: () -> Unit): TextView =
            TextView(this).apply {
                text = symbol
                textSize = sizeSp.toFloat()
                gravity = Gravity.CENTER
                setTextColor(paperIconColor)
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
            }
        iconBar.addView(paperAction("‹", 24) { move(-1); seek.progress = chapter })
        iconBar.addView(paperAction("☰", 19) { showContents() })
        iconBar.addView(paperAction("Aa", 16) { showAppearance() })
        iconBar.addView(paperAction("☼", 20) {
            theme = (theme + 1) % 3
            prefs.edit().putInt("theme", theme).apply()
            globalPrefs.edit().putInt(ReaderSettings.EPUB_THEME, theme).apply()
            applyReadingStyle()
        })
        iconBar.addView(paperAction("›", 24) { move(1); seek.progress = chapter })
        bottomPanel.addView(iconBar)

        root.addView(bottomPanel)
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        loadChapter()
    }

    private fun loadChapter() {
        if (!::publication.isInitialized || publication.chapters.isEmpty()) return
        chapter = chapter.coerceIn(0, publication.chapters.lastIndex)
        pendingScrollPosition = prefs.getFloat("scroll_$chapter", 0f)
        val file = publication.chapters[chapter].file
        web.loadUrl(android.net.Uri.fromFile(file).toString())
        MangaLibraryStore.updateProgress(this, bookId, chapter)
        updateCounter()
    }

    private fun applyReadingStyle() {
        if (!::web.isInitialized) return
        val colors = when (theme) {
            1 -> Triple("#141414", "#EAE6DE", "#F2C94C")
            2 -> Triple("#F3E8D0", "#3B3123", "#A47B28")
            else -> Triple("#FAF5E8", "#1D1A15", "#B0892A")
        }
        val imgFilter = if (theme == 1) "filter:brightness(0.9);" else ""
        val css = "(function(){var s=document.getElementById('velmora-reader-style');if(!s){s=document.createElement('style');s.id='velmora-reader-style';document.head.appendChild(s);}s.textContent='html,body{background:${colors.first}!important;color:${colors.second}!important;font-size:${fontSize}px!important;line-height:${lineHeight}!important;}body{max-width:740px!important;margin:0 auto!important;padding:${dp(20)}px ${dp(22)}px ${dp(44)}px!important;font-family:serif!important;}p,div,section,blockquote,li{font-size:inherit!important;line-height:inherit!important;color:inherit!important;}img,svg{max-width:100%!important;height:auto!important;border-radius:8px;margin:12px auto;display:block;${imgFilter}}a{color:${colors.third}!important;}h1,h2,h3,h4{line-height:1.3!important;color:inherit!important;margin-top:0.8em!important;}';})();"
        web.evaluateJavascript(css, null)
        web.setBackgroundColor(Color.parseColor(colors.first))
    }

    private fun move(delta: Int) {
        val next = chapter + delta
        if (next !in publication.chapters.indices || pageTurnInProgress) return
        if (!pageAnimation || !::web.isInitialized || web.width <= 0 || web.height <= 0) {
            chapter = next
            ReadingTracker.recordPageTurn(this, bookId)
            loadChapter()
            return
        }
        val snapshot = capturePage() ?: run {
            chapter = next
            ReadingTracker.recordPageTurn(this, bookId)
            loadChapter()
            return
        }
        pageTurnInProgress = true
        val direction = if (delta > 0) 1 else -1
        chapter = next
        ReadingTracker.recordPageTurn(this, bookId)
        loadChapter()
        val page = ImageView(this).apply {
            setImageBitmap(snapshot)
            scaleType = ImageView.ScaleType.FIT_XY
            elevation = dp(4).toFloat()
        }
        pageContainer.addView(page, FrameLayout.LayoutParams(-1, -1))
        page.post {
            if (isFinishing || isDestroyed) {
                pageContainer.removeView(page)
                snapshot.recycle()
                pageTurnInProgress = false
                return@post
            }
            page.pivotX = if (direction > 0) 0f else page.width.toFloat()
            page.pivotY = page.height / 2f
            page.cameraDistance = 12000f * resources.displayMetrics.density
            page.animate()
                .rotationY(if (direction > 0) -180f else 180f)
                .alpha(0f)
                .setDuration(420L)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .withEndAction {
                    pageContainer.removeView(page)
                    page.setImageBitmap(null)
                    snapshot.recycle()
                    pageTurnInProgress = false
                }
                .start()
        }
    }

    private fun capturePage(): Bitmap? {
        if (web.width <= 0 || web.height <= 0) return null
        return try {
            val bitmap = Bitmap.createBitmap(web.width, web.height, Bitmap.Config.ARGB_8888)
            web.draw(Canvas(bitmap))
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun showContents() {
        AlertDialog.Builder(this).setTitle("Sumário")
            .setSingleChoiceItems(publication.chapters.mapIndexed { index, item ->
                "${index + 1}. ${item.title}"
            }.toTypedArray(), chapter) { dialog, which ->
                chapter = which
                ReadingTracker.recordPageTurn(this, bookId)
                loadChapter()
                dialog.dismiss()
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun showAppearance() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(12))
        }
        val scroll = ScrollView(this).apply {
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(content)
        }

        content.addView(sectionTitle("TEXTO"))
        val fontLabel = TextView(this).apply {
            text = "Tamanho da fonte: $fontSize"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        content.addView(fontLabel)
        content.addView(SeekBar(this).apply {
            max = 20
            progress = fontSize - 12
            progressTintList = ColorStateList.valueOf(0xFFD8BFA5.toInt())
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    fontSize = progress + 12
                    fontLabel.text = "Tamanho da fonte: $fontSize"
                    prefs.edit().putInt("font_size", fontSize).apply()
                    applyReadingStyle()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        }, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(8) })

        content.addView(sectionTitle("TEMA"))
        val themes = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val light = radio("Claro", theme == 0)
        val sepia = radio("Sépia", theme == 2)
        val dark = radio("Escuro", theme == 1)
        themes.addView(light)
        themes.addView(sepia)
        themes.addView(dark)
        themes.setOnCheckedChangeListener { _, checkedId ->
            theme = when (checkedId) {
                sepia.id -> 2
                dark.id -> 1
                else -> 0
            }
            prefs.edit().putInt("theme", theme).apply()
            applyReadingStyle()
        }
        content.addView(themes, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        content.addView(sectionTitle("ESPAÇAMENTO"))
        val spacingLabel = TextView(this).apply {
            text = "Altura da linha: ${(lineHeight * 100).toInt()}%"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        content.addView(spacingLabel)
        content.addView(SeekBar(this).apply {
            max = 90
            progress = ((lineHeight * 100).toInt() - 130).coerceIn(0, 90)
            progressTintList = ColorStateList.valueOf(0xFFD8BFA5.toInt())
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    lineHeight = (130 + progress) / 100f
                    spacingLabel.text = "Altura da linha: ${(lineHeight * 100).toInt()}%"
                    prefs.edit().putFloat("line_height", lineHeight).apply()
                    applyReadingStyle()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        }, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(8) })

        content.addView(sectionTitle("COMPORTAMENTO"))
        val behavior = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(4))
            background = readerPanel()
        }
        behavior.addView(Switch(this).apply {
            text = "Animação de virar página"
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = pageAnimation
            setOnCheckedChangeListener { _, checked ->
                pageAnimation = checked
                prefs.edit().putBoolean("page_animation", checked).apply()
            }
        })
        behavior.addView(dividerLine())
        behavior.addView(Switch(this).apply {
            text = "Manter tela ligada"
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = keepScreenOn
            setOnCheckedChangeListener { _, checked ->
                keepScreenOn = checked
                prefs.edit().putBoolean("keep_screen_on", checked).apply()
                applyKeepScreenOn()
            }
        })
        content.addView(behavior, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        val dialog = AlertDialog.Builder(this)
            .setTitle("Aparência da leitura")
            .setView(scroll)
            .setPositiveButton("Concluir", null)
            .create()
        dialog.show()
        dialog.window?.setBackgroundDrawable(readerPanel())
        dialog.window?.setDimAmount(0.72f)
        dialog.window?.setLayout(
            minOf(resources.displayMetrics.widthPixels - dp(36), dp(460)),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun restoreScrollPosition() {
        web.postDelayed({
            val maximum = (web.contentHeight - web.height).coerceAtLeast(0)
            if (maximum > 0 && pendingScrollPosition > 0f) {
                web.scrollTo(0, (maximum * pendingScrollPosition).toInt())
            }
        }, 120L)
    }

    private fun saveScrollPosition(view: WebView, scrollY: Int) {
        val maximum = (view.contentHeight - view.height).coerceAtLeast(0)
        if (maximum <= 0) return
        prefs.edit().putFloat("scroll_$chapter", (scrollY.toFloat() / maximum).coerceIn(0f, 1f)).apply()
    }

    private fun updateCounter() {
        if (::counter.isInitialized && ::publication.isInitialized && publication.chapters.isNotEmpty()) {
            val total = publication.chapters.size
            val pct = (((chapter + 1) * 100f) / total).toInt().coerceIn(0, 100)
            counter.text = "$pct%  •  Capítulo ${chapter + 1} de $total"
        }
    }

    private fun applyKeepScreenOn() {
        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun radio(value: String, checked: Boolean) = RadioButton(this).apply {
        id = View.generateViewId()
        text = value
        textSize = 13f
        setTextColor(Color.WHITE)
        isChecked = checked
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 11f
        letterSpacing = 0.08f
        setTextColor(0xFFBFA58C.toInt())
        setPadding(0, dp(18), 0, dp(8))
    }

    private fun dividerLine() = View(this).apply {
        setBackgroundColor(0x263B403B)
        layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply {
            leftMargin = dp(4)
            rightMargin = dp(4)
        }
    }

    private fun readerPanel() = android.graphics.drawable.GradientDrawable().apply {
        setColor(0xFF202321.toInt())
        cornerRadius = dp(17).toFloat()
        setStroke(dp(1), 0xFF343936.toInt())
    }

    private fun action(label: String, size: Int, click: () -> Unit) = TextView(this).apply {
        text = label
        textSize = size.toFloat()
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setOnClickListener { click() }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        if (::bookId.isInitialized && ::publication.isInitialized) ReadingTracker.start(this, bookId)
    }

    override fun onPause() {
        if (::bookId.isInitialized && ::publication.isInitialized) ReadingTracker.stop(this)
        super.onPause()
    }

    override fun onDestroy() {
        if (::bookId.isInitialized && ::publication.isInitialized) ReadingTracker.stop(this)
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ID = "epub_id"
    }
}
