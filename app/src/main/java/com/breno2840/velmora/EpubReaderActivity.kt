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
import com.irurueta.android.gl.curl.CurlTextureView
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
    private lateinit var curlView: CurlTextureView
    private var pageProvider: EpubPageProvider? = null
    private var chapterPages: List<java.io.File> = emptyList()
    private var currentPage = 0
    private var paginationGeneration = 0
    private var chapterReady = false
    private var lastLayoutWidth = 0
    private var lastLayoutHeight = 0
    private lateinit var publication: EpubPublication
    private lateinit var bookId: String
    private lateinit var counter: TextView
    private lateinit var pageSeekBar: SeekBar
    private var chapter = 0
    private var fontSize = ReaderSettings.DEFAULT_FONT_SIZE
    private var theme = 0
    private var lineHeight = 1.72f
    private var pageAnimation = true
    private var pageTurnInProgress = false
    private var keepScreenOn = false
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
        window.statusBarColor = Color.rgb(240, 233, 220)
        window.navigationBarColor = Color.rgb(232, 223, 205)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(240, 233, 220))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.rgb(232, 223, 205))
        }
        top.addView(action("‹", 30) { finish() }, LinearLayout.LayoutParams(dp(42), dp(48)))
        top.addView(TextView(this).apply {
            text = item.title
            textSize = 14f
            setTextColor(Color.rgb(62, 53, 42))
            typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL)
            textSize = 16f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(action("Aa", 18) { showAppearance() }, LinearLayout.LayoutParams(dp(48), dp(48)))
        top.addView(action("☷", 22) { showContents() }, LinearLayout.LayoutParams(dp(42), dp(48)))
        root.addView(top)

        web = WebView(this).apply {
            setBackgroundColor(Color.rgb(244, 238, 221))
            settings.javaScriptEnabled = true
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.domStorageEnabled = false
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    chapterReady = true
                    applyReadingStyle { generateChapterPages() }
                    updateCounter()
                }
            }
        }
        pageContainer = FrameLayout(this)
        pageContainer.addView(web, FrameLayout.LayoutParams(-1, -1))
        curlView = CurlTextureView(this).apply {
            maxCurlSplitsInMesh = 64
            drawShadowInMesh = true
            shadowInnerColorInMesh = floatArrayOf(0f, 0f, 0f, 0.34f)
            shadowOuterColorInMesh = floatArrayOf(0f, 0f, 0f, 0f)
            colorFactorOffsetInMesh = 0.24f
            animationDurationTime = 300
            pageJumpDurationTime = 350L
            allowLastPageCurl = false
            setBackgroundColor(Color.TRANSPARENT)
            visibility = View.GONE
        }
        pageContainer.addView(curlView, FrameLayout.LayoutParams(-1, -1))
        pageContainer.addOnLayoutChangeListener { _, left, topEdge, right, bottomEdge, _, _, _, _ ->
            val width = right - left
            val height = bottomEdge - topEdge
            if (chapterReady && width > 0 && height > 0 &&
                (width != lastLayoutWidth || height != lastLayoutHeight)) {
                lastLayoutWidth = width
                lastLayoutHeight = height
                web.visibility = View.VISIBLE
                curlView.visibility = View.GONE
                applyReadingStyle { generateChapterPages() }
            }
        }
        curlView.currentIndexChangedListener = object : CurlTextureView.CurrentIndexChangedListener {
            override fun onCurrentIndexChanged(view: CurlTextureView, currentIndex: Int) {
                if (currentIndex !in chapterPages.indices) return
                this@EpubReaderActivity.currentPage = currentIndex
                prefs.edit().putInt("page_$chapter", currentIndex).apply()
                MangaLibraryStore.updateProgress(this@EpubReaderActivity, bookId, chapter)
                ReadingTracker.recordPageTurn(this@EpubReaderActivity, bookId)
                updateCounter()
            }
        }
        root.addView(pageContainer, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(3), dp(16), dp(7))
            setBackgroundColor(Color.rgb(232, 223, 205))
        }
        pageSeekBar = SeekBar(this).apply {
            max = 0
            progress = 0
            progressTintList = ColorStateList.valueOf(Color.rgb(151, 112, 67))
            progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(197, 184, 161))
            thumbTintList = ColorStateList.valueOf(Color.rgb(111, 82, 49))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) = Unit
                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    if (chapterPages.isNotEmpty()) {
                        currentPage = seekBar.progress.coerceIn(chapterPages.indices)
                        curlView.setSmoothCurrentIndex(currentPage)
                        updateCounter()
                    }
                }
            })
        }
        bottom.addView(pageSeekBar, LinearLayout.LayoutParams(-1, dp(25)))
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        controls.addView(action("‹", 28) { move(-1) }, LinearLayout.LayoutParams(dp(48), dp(42)))
        counter = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.rgb(91, 78, 60))
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        controls.addView(counter, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(action("›", 28) { move(1) }, LinearLayout.LayoutParams(dp(48), dp(42)))
        bottom.addView(controls, LinearLayout.LayoutParams(-1, dp(42)))
        root.addView(bottom)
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
        chapterReady = false
        currentPage = prefs.getInt("page_$chapter", 0).coerceAtLeast(0)
        pageProvider = null
        chapterPages = emptyList()
        curlView.pageProvider = null
        curlView.visibility = View.GONE
        web.visibility = View.VISIBLE
        web.scrollTo(0, 0)
        val file = publication.chapters[chapter].file
        web.loadUrl(android.net.Uri.fromFile(file).toString())
        MangaLibraryStore.updateProgress(this, bookId, chapter)
        updateCounter()
    }

    private fun applyReadingStyle(onApplied: (() -> Unit)? = null) {
        if (!::web.isInitialized) return
        val colors = when (theme) {
            1 -> Triple("#202124", "#e8e6e3", "#c7b59b")
            2 -> Triple("#e8dcc5", "#514332", "#9a754b")
            else -> Triple("#f4eedd", "#3a3329", "#8d6a43")
        }
        val css = """
            (function() {
              var s = document.getElementById('velmora-reader-style');
              if (!s) { s = document.createElement('style'); s.id = 'velmora-reader-style'; document.head.appendChild(s); }
              s.textContent = `
                html, body {
                  height: 100% !important; min-height: 100% !important;
                  overflow-x: auto !important; overflow-y: hidden !important;
                  background: ${colors.first} !important; color: ${colors.second} !important;
                  margin: 0 !important; padding: 0 !important;
                  font-size: ${fontSize}px !important; line-height: ${lineHeight} !important;
                }
                body {
                  box-sizing: border-box !important;
                  height: 100vh !important; max-width: none !important; width: auto !important;
                  padding: 32px 30px !important;
                  font-family: Georgia, "Times New Roman", serif !important;
                  column-width: calc(100vw - 60px) !important;
                  column-gap: 60px !important;
                  column-fill: auto !important;
                }
                p, div, section, blockquote, li { font-size: inherit !important; line-height: inherit !important; color: inherit !important; }
                img, svg { max-width: 100% !important; max-height: 82vh !important; object-fit: contain !important; }
                a { color: ${colors.third} !important; }
                h1, h2, h3, h4 { line-height: 1.3 !important; color: inherit !important; break-after: avoid !important; }
                p { orphans: 2 !important; widows: 2 !important; }
              `;
              window.scrollTo(0, 0);
              return true;
            })();
        """.trimIndent()
        web.evaluateJavascript(css) {
            web.setBackgroundColor(Color.parseColor(colors.first))
            onApplied?.invoke()
        }
    }

    /**
     * Reflows the current XHTML into fixed-width CSS columns, then snapshots
     * each column to disk. The OpenGL page-curl engine consumes these snapshots
     * as ordinary pages, so no vertical scroll is exposed during reading.
     */
    private fun generateChapterPages() {
        if (isFinishing || isDestroyed || web.width <= 0 || web.height <= 0) return
        web.visibility = View.VISIBLE
        curlView.visibility = View.GONE
        lastLayoutWidth = pageContainer.width
        lastLayoutHeight = pageContainer.height
        val generation = ++paginationGeneration
        web.evaluateJavascript(
            "(function(){return Math.max(1, Math.ceil(document.documentElement.scrollWidth / Math.max(1, window.innerWidth)));})()"
        ) { result ->
            if (generation != paginationGeneration || isFinishing || isDestroyed) return@evaluateJavascript
            val count = result?.trim('"')?.toIntOrNull()?.coerceIn(1, 2000) ?: 1
            val key = "${chapter}-${fontSize}-${theme}-${(lineHeight * 100).toInt()}-${web.width}x${web.height}"
            val directory = java.io.File(cacheDir, "epub-pages/$bookId/$key").apply {
                deleteRecursively()
                mkdirs()
            }
            val output = ArrayList<java.io.File>(count)
            captureChapterPage(generation, 0, count, directory, output)
        }
    }

    private fun captureChapterPage(
        generation: Int,
        index: Int,
        count: Int,
        directory: java.io.File,
        output: MutableList<java.io.File>
    ) {
        if (generation != paginationGeneration || isFinishing || isDestroyed) return
        if (index >= count) {
            if (output.isEmpty()) {
                Toast.makeText(this, "Não foi possível paginar este capítulo.", Toast.LENGTH_LONG).show()
                return
            }
            chapterPages = output
            pageProvider = EpubPageProvider(output, when (theme) {
                1 -> Color.rgb(32, 33, 36)
                2 -> Color.rgb(232, 220, 197)
                else -> Color.rgb(244, 238, 221)
            })
            curlView.pageProvider = pageProvider
            currentPage = currentPage.coerceIn(0, output.lastIndex)
            curlView.setCurrentIndex(currentPage)
            curlView.visibility = View.VISIBLE
            web.visibility = View.INVISIBLE
            updateCounter()
            return
        }

        web.evaluateJavascript("window.scrollTo($index * window.innerWidth, 0)", null)
        web.postDelayed({
            if (generation != paginationGeneration || isFinishing || isDestroyed) return@postDelayed
            try {
                val bitmap = Bitmap.createBitmap(web.width, web.height, Bitmap.Config.ARGB_8888)
                web.draw(Canvas(bitmap))
                val file = java.io.File(directory, "page_%04d.jpg".format(index + 1))
                java.io.FileOutputStream(file).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
                }
                bitmap.recycle()
                if (file.length() > 0L) output.add(file)
            } catch (_: Exception) {
                // Skip only the failed snapshot; other pages remain readable.
            }
            captureChapterPage(generation, index + 1, count, directory, output)
        }, 45L)
    }

    private fun move(delta: Int) {
        if (pageTurnInProgress || chapterPages.isEmpty()) return
        val target = currentPage + delta
        if (target in chapterPages.indices) {
            if (pageAnimation) curlView.setSmoothCurrentIndex(target)
            else {
                currentPage = target
                curlView.setCurrentIndex(target)
                prefs.edit().putInt("page_$chapter", target).apply()
                updateCounter()
            }
            return
        }
        val nextChapter = chapter + delta
        if (nextChapter !in publication.chapters.indices) return
        chapter = nextChapter
        currentPage = if (delta > 0) 0 else prefs.getInt("page_$chapter", 0).coerceAtLeast(0)
        ReadingTracker.recordPageTurn(this, bookId)
        loadChapter()
    }

    private fun showContents() {
        AlertDialog.Builder(this).setTitle("Sumário")
            .setSingleChoiceItems(publication.chapters.mapIndexed { index, item ->
                "${index + 1}. ${item.title}"
            }.toTypedArray(), chapter) { dialog, which ->
                chapter = which
                currentPage = 0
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
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    applyReadingStyle { generateChapterPages() }
                }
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
            applyReadingStyle { generateChapterPages() }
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
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    applyReadingStyle { generateChapterPages() }
                }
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

    private fun updateCounter() {
        if (::counter.isInitialized && ::publication.isInitialized) {
            val pageText = if (chapterPages.isEmpty()) "Preparando páginas…" else "${currentPage + 1} / ${chapterPages.size}"
            counter.text = "${chapter + 1} / ${publication.chapters.size}  ·  $pageText"
            if (::pageSeekBar.isInitialized && chapterPages.isNotEmpty()) {
                pageSeekBar.max = (chapterPages.size - 1).coerceAtLeast(0)
                pageSeekBar.progress = currentPage.coerceIn(0, pageSeekBar.max)
            }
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
        setTextColor(Color.rgb(75, 63, 47))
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
        paginationGeneration++
        pageProvider = null
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ID = "epub_id"
    }
}
