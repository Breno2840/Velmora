package com.breno2840.velmora

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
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


/**
 * Intercepts only deliberate horizontal swipes. Vertical scrolling, taps and
 * text selection remain owned by the WebView.
 */
private class EpubSwipeContainer(
    context: android.content.Context,
    private val onSwipe: (Int) -> Unit
) : FrameLayout(context) {
    private val touchSlop = android.view.ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var swipeDirection = 0

    override fun onInterceptTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                swipeDirection = 0
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (kotlin.math.abs(dx) > touchSlop * 2 &&
                    kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f
                ) {
                    swipeDirection = if (dx < 0) 1 else -1
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
            android.view.MotionEvent.ACTION_CANCEL,
            android.view.MotionEvent.ACTION_UP -> swipeDirection = 0
        }
        return false
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                val dy = event.y - downY
                val threshold = (48 * resources.displayMetrics.density)
                if (kotlin.math.abs(dx) >= threshold &&
                    kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.25f
                ) {
                    onSwipe(if (dx < 0) 1 else -1)
                }
                swipeDirection = 0
                performClick()
                return true
            }
            android.view.MotionEvent.ACTION_CANCEL -> {
                swipeDirection = 0
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

class EpubReaderActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var pageContainer: FrameLayout
    private lateinit var publication: EpubPublication
    private lateinit var bookId: String
    private lateinit var counter: TextView
    private lateinit var topBar: LinearLayout
    private lateinit var bottomPanel: LinearLayout
    private lateinit var rootLayout: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var bookmarkBtn: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var clockView: TextView
    private lateinit var bottomDivider: View
    private lateinit var backBtn: TextView
    private lateinit var moreBtn: TextView
    private val paperIcons = mutableListOf<TextView>()
    private val chromeHandler = Handler(Looper.getMainLooper())
    private val hideChromeRunnable = Runnable { setReaderChromeVisible(false) }
    private var readerChromeVisible = true
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var chapter = 0
    private var subPage = 0
    private var subPageCount = 1
    private var fontSize = ReaderSettings.DEFAULT_FONT_SIZE
    private var theme = 0
    private var lineHeight = 1.72f
    private var pageLayoutReady = false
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
        keepScreenOn = prefs.getBoolean(
            "keep_screen_on",
            globalPrefs.getBoolean(ReaderSettings.KEEP_SCREEN_ON, false)
        )
        applyKeepScreenOn()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        backBtn = action("‹", 28) { finish() }
        topBar.addView(backBtn, LinearLayout.LayoutParams(dp(44), dp(44)))
        titleView = TextView(this).apply {
            text = item.title
            textSize = 15f
            typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(titleView, LinearLayout.LayoutParams(0, -2, 1f))
        bookmarkBtn = action(if (isBookmarked(chapter)) "⚑" else "⚐", 19) {
            toggleBookmark(chapter)
        }
        topBar.addView(bookmarkBtn, LinearLayout.LayoutParams(dp(44), dp(44)))
        rootLayout.addView(topBar)

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.domStorageEnabled = false
            // EPUB pages must use the device viewport at 1:1 scale.
            // A wide viewport/overview or pinch zoom can shrink the page into
            // a desktop-style layout and expose several columns at once.
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            settings.useWideViewPort = false
            settings.loadWithOverviewMode = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    applyReadingStyle()
                    scheduleChromeHide()
                }
            }
        }
        pageContainer = EpubSwipeContainer(this) { delta ->
            move(delta)
            seekBar.progress = chapter
        }
        pageContainer.addView(web, FrameLayout.LayoutParams(-1, -1))
        web.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    touchDownX = event.x
                    touchDownY = event.y
                }
                android.view.MotionEvent.ACTION_UP -> {
                    val dx = kotlin.math.abs(event.x - touchDownX)
                    val dy = kotlin.math.abs(event.y - touchDownY)
                    val tapSlop = dp(18)
                    val inCenter = event.x in (web.width * 0.30f)..(web.width * 0.70f) &&
                        event.y in (web.height * 0.25f)..(web.height * 0.75f)
                    if (dx < tapSlop && dy < tapSlop && inCenter) {
                        toggleReaderChrome()
                    }
                }
            }
            false
        }
        web.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if ((right - left) != (oldRight - oldLeft) || (bottom - top) != (oldBottom - oldTop)) {
                if (pageLayoutReady) web.post { applyReadingStyle() }
            }
        }
        rootLayout.addView(pageContainer, LinearLayout.LayoutParams(-1, 0, 1f))

        // Subtle divider above bottom controls
        bottomDivider = View(this)
        rootLayout.addView(bottomDivider, LinearLayout.LayoutParams(-1, dp(1)))

        // Seamless bottom control bar matching the page theme
        bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }
        seekBar = SeekBar(this).apply {
            max = (publication.chapters.size - 1).coerceAtLeast(1)
            progress = chapter
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser && publication.chapters.isNotEmpty()) {
                        val total = publication.chapters.size
                        val pct = (((value + 1) * 100f) / total).toInt()
                        counter.text = "$pct%  •  Capítulo ${value + 1} de $total"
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
        bottomPanel.addView(seekBar, LinearLayout.LayoutParams(-1, -2))

        val metaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(0), dp(4), dp(6))
        }
        counter = TextView(this).apply {
            textSize = 11f
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        metaRow.addView(counter, LinearLayout.LayoutParams(0, -2, 1f))
        clockView = TextView(this).apply {
            text = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
            textSize = 11f
        }
        metaRow.addView(clockView)
        bottomPanel.addView(metaRow)

        val iconBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        paperIcons.clear()
        fun paperAction(symbol: String, sizeSp: Int, onClick: () -> Unit): TextView =
            TextView(this).apply {
                text = symbol
                textSize = sizeSp.toFloat()
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
                paperIcons.add(this)
            }
        iconBar.addView(paperAction("‹", 24) { move(-1); seekBar.progress = chapter })
        iconBar.addView(paperAction("≡", 21) { showContents() })
        iconBar.addView(paperAction("Aa", 15) { showAppearance() })
        iconBar.addView(paperAction("☼", 19) {
            theme = (theme + 1) % 3
            prefs.edit().putInt("theme", theme).apply()
            globalPrefs.edit().putInt(ReaderSettings.EPUB_THEME, theme).apply()
            applyReadingStyle()
        })
        iconBar.addView(paperAction("›", 24) { move(1); seekBar.progress = chapter })
        bottomPanel.addView(iconBar)

        rootLayout.addView(bottomPanel)
        setContentView(rootLayout)
        scheduleChromeHide()
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rootLayout)
        applyReadingStyle()
        loadChapter()
    }

    private fun setReaderChromeVisible(visible: Boolean) {
        if (!::topBar.isInitialized || !::bottomPanel.isInitialized || !::bottomDivider.isInitialized) return
        readerChromeVisible = visible
        val visibility = if (visible) View.VISIBLE else View.GONE
        topBar.visibility = visibility
        bottomPanel.visibility = visibility
        bottomDivider.visibility = visibility
        if (visible) {
            chromeHandler.removeCallbacks(hideChromeRunnable)
            chromeHandler.postDelayed(hideChromeRunnable, CHROME_HIDE_DELAY_MS)
        }
        if (::web.isInitialized) web.post { applyReadingStyle() }
    }

    private fun toggleReaderChrome() {
        if (readerChromeVisible) {
            chromeHandler.removeCallbacks(hideChromeRunnable)
            setReaderChromeVisible(false)
        } else {
            setReaderChromeVisible(true)
        }
    }

    private fun scheduleChromeHide() {
        chromeHandler.removeCallbacks(hideChromeRunnable)
        chromeHandler.postDelayed(hideChromeRunnable, CHROME_HIDE_DELAY_MS)
    }

    private fun loadChapter() {
        if (!::publication.isInitialized || publication.chapters.isEmpty()) return
        chapter = chapter.coerceIn(0, publication.chapters.lastIndex)
        subPage = prefs.getInt("page_$chapter", 0).coerceAtLeast(0)
        subPageCount = 1
        pageLayoutReady = false
        val file = publication.chapters[chapter].file
        web.loadUrl(android.net.Uri.fromFile(file).toString())
        MangaLibraryStore.updateProgress(this, bookId, chapter)
        if (::bookmarkBtn.isInitialized) {
            bookmarkBtn.text = if (isBookmarked(chapter)) "⚑" else "⚐"
        }
        updateCounter()
    }

    private fun applyReadingStyle() {
        if (!::web.isInitialized) return
        val colors = when (theme) {
            1 -> Triple("#141414", "#EAE6DE", "#F2C94C")
            2 -> Triple("#F3E8D0", "#3B3123", "#A47B28")
            else -> Triple("#FAF5E8", "#1D1A15", "#B0892A")
        }
        val bgColor = Color.parseColor(colors.first)
        val fgColor = Color.parseColor(colors.second)
        val accentColor = Color.parseColor(colors.third)
        val mutedColor = if (theme == 1) Color.rgb(160, 155, 146) else Color.rgb(112, 104, 90)
        val dividerColor = if (theme == 1) Color.rgb(38, 38, 38) else Color.rgb(228, 221, 204)
        val trackColor = if (theme == 1) Color.rgb(55, 55, 55) else Color.rgb(225, 218, 200)
        val isDark = theme == 1

        if (::rootLayout.isInitialized) {
            rootLayout.setBackgroundColor(bgColor)
            topBar.setBackgroundColor(bgColor)
            bottomPanel.setBackgroundColor(bgColor)
            bottomDivider.setBackgroundColor(dividerColor)
            titleView.setTextColor(fgColor)
            backBtn.setTextColor(fgColor)
            bookmarkBtn.setTextColor(if (isBookmarked(chapter)) accentColor else mutedColor)
            counter.setTextColor(mutedColor)
            clockView.setTextColor(mutedColor)
            seekBar.progressTintList = ColorStateList.valueOf(accentColor)
            seekBar.thumbTintList = ColorStateList.valueOf(accentColor)
            seekBar.progressBackgroundTintList = ColorStateList.valueOf(trackColor)
            paperIcons.forEach { it.setTextColor(fgColor) }
            window.statusBarColor = bgColor
            window.navigationBarColor = bgColor
            WindowCompat.getInsetsController(window, rootLayout).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }

        val imgFilter = if (isDark) "filter:brightness(0.9);" else ""
        // WebView CSS values are CSS pixels. dp() returns physical Android pixels,
        // which previously inflated the EPUB gutters and squeezed the text column.
        val horizontalGutterCssPx = 18
        val verticalGutterCssPx = 16
        val css = "(function(){" +
            "var s=document.getElementById('velmora-reader-style');" +
            "if(!s){s=document.createElement('style');s.id='velmora-reader-style';document.head.appendChild(s);}" +
            "var h=window.innerHeight||1;" +
            "s.textContent='html{box-sizing:border-box!important;width:100vw!important;height:100vh!important;" +
            "margin:0!important;padding:${verticalGutterCssPx}px ${horizontalGutterCssPx}px!important;" +
            "background:${colors.first}!important;color:${colors.second}!important;" +
            "column-width:calc(100vw - ${horizontalGutterCssPx * 2}px)!important;" +
            "column-gap:${horizontalGutterCssPx * 2}px!important;column-fill:auto!important;" +
            "overflow-x:auto!important;overflow-y:hidden!important;}" +
            "html,body{font-size:${fontSize}px!important;line-height:${lineHeight}!important;}" +
            "body{box-sizing:border-box!important;width:100%!important;height:calc(100vh - ${verticalGutterCssPx * 2}px)!important;" +
            "min-width:0!important;max-width:none!important;margin:0!important;padding:0!important;" +
            "overflow:visible!important;font-family:serif!important;background:transparent!important;color:inherit!important;}" +
            "p,div,section,blockquote,li{font-size:inherit!important;line-height:inherit!important;color:inherit!important;}" +
            "img,svg,figure{max-width:100%!important;max-height:'+(h-${verticalGutterCssPx * 2})+'px!important;" +
            "height:auto!important;object-fit:contain!important;break-inside:avoid!important;border-radius:8px;margin:8px auto;display:block;${imgFilter}}" +
            "a{color:${colors.third}!important;}" +
            "h1,h2,h3,h4{line-height:1.25!important;color:inherit!important;break-after:avoid!important;margin-top:0.4em!important;}';" +
            "return true;" +
            "})();"
        web.evaluateJavascript(css) {
            web.postDelayed({ measurePagination() }, 120)
        }
        web.setBackgroundColor(bgColor)
    }

    private fun measurePagination(attempt: Int = 0) {
        if (!::web.isInitialized) return
        val script = "(function(){" +
            "var imgs=[].slice.call(document.images||[]);" +
            "var ready=(!document.fonts||document.fonts.status==='loaded')&&imgs.every(function(i){return i.complete;});" +
            "if(!ready && " + attempt + "<24)return -1;" +
            "var w=window.innerWidth||1;" +
            "return Math.max(1,Math.ceil((document.documentElement.scrollWidth||w)/w));" +
            "})();"
        web.evaluateJavascript(script) { result ->
            val pages = result?.trim()?.toIntOrNull()
            if ((pages == null || pages < 1) && attempt < 24) {
                web.postDelayed({ measurePagination(attempt + 1) }, 125)
                return@evaluateJavascript
            }
            if (pages != null && pages > 0) {
                subPageCount = pages
                if (subPage >= subPageCount) subPage = subPageCount - 1
                pageLayoutReady = true
                web.evaluateJavascript("window.scrollTo(" + subPage + " * (window.innerWidth||1),0);", null)
                saveCurrentPage()
                updateCounter()
            }
        }
    }

    /**
     * EPUB uses WebView's horizontal CSS columns as its page source for this
     * first stable pagination pass. A single intercepted horizontal gesture
     * advances exactly one column; no snapshot animation competes with WebView.
     */
    private fun move(delta: Int) {
        if (!pageLayoutReady || !::publication.isInitialized) return
        val targetSub = subPage + delta
        if (targetSub in 0 until subPageCount) {
            subPage = targetSub
            web.evaluateJavascript("window.scrollTo(" + subPage + " * (window.innerWidth||1),0);", null)
            saveCurrentPage()
            ReadingTracker.recordPageTurn(this, bookId)
            updateCounter()
            return
        }

        val nextChapter = chapter + delta
        if (nextChapter !in publication.chapters.indices) return
        saveCurrentPage()
        chapter = nextChapter
        ReadingTracker.recordPageTurn(this, bookId)
        loadChapter()
    }

    private fun saveCurrentPage() {
        if (!::bookId.isInitialized) return
        prefs.edit().putInt("page_$chapter", subPage.coerceAtLeast(0)).apply()
    }

    private fun showMoreMenu(anchor: View) {
        val menu = android.widget.PopupMenu(this, anchor)
        menu.menu.add(0, 1, 1, "Sumário e Marcadores")
        menu.menu.add(0, 2, 2, if (isBookmarked(chapter)) "Remover marcador" else "Marcar este capítulo")
        menu.menu.add(0, 3, 3, "Alternar tema (Claro / Escuro / Sépia)")
        menu.menu.add(0, 4, 4, "Aparência e Fonte (Aa)")
        menu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> showContents()
                2 -> toggleBookmark(chapter)
                3 -> {
                    theme = (theme + 1) % 3
                    prefs.edit().putInt("theme", theme).apply()
                    globalPrefs.edit().putInt(ReaderSettings.EPUB_THEME, theme).apply()
                    applyReadingStyle()
                }
                4 -> showAppearance()
            }
            true
        }
        menu.show()
    }

    private fun bookmarkedChapters(): MutableSet<Int> {
        val raw = prefs.getStringSet("bookmarks", emptySet()) ?: emptySet()
        return raw.mapNotNull { it.toIntOrNull() }.toMutableSet()
    }

    private fun isBookmarked(index: Int): Boolean = bookmarkedChapters().contains(index)

    private fun toggleBookmark(index: Int) {
        val set = bookmarkedChapters()
        val added = if (set.contains(index)) {
            set.remove(index)
            false
        } else {
            set.add(index)
            true
        }
        prefs.edit().putStringSet("bookmarks", set.map { it.toString() }.toSet()).apply()
        if (::bookmarkBtn.isInitialized) {
            bookmarkBtn.text = if (added) "⚑" else "⚐"
            applyReadingStyle()
        }
        Toast.makeText(
            this,
            if (added) "Capítulo ${index + 1} marcado" else "Marcador removido",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun cleanChapterTitle(rawTitle: String, index: Int): String {
        val trimmed = rawTitle.trim()
        val looksLikeCode = trimmed.isEmpty() ||
            trimmed.length <= 4 && trimmed.none { it == ' ' } ||
            trimmed.contains("_") ||
            trimmed.endsWith(".xhtml", ignoreCase = true) ||
            trimmed.endsWith(".html", ignoreCase = true) ||
            trimmed.matches(Regex("^[a-zA-Z0-9_-]{1,8}$"))
        return if (looksLikeCode) "Capítulo ${index + 1}" else trimmed
    }

    private fun showContents() {
        val marks = bookmarkedChapters()
        val labels = publication.chapters.mapIndexed { index, item ->
            val mark = if (marks.contains(index)) "⚑  " else ""
            "$mark${index + 1}. ${cleanChapterTitle(item.title, index)}"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Sumário e Marcadores")
            .setSingleChoiceItems(labels, chapter) { dialog, which ->
                chapter = which
                if (::seekBar.isInitialized) seekBar.progress = chapter
                ReadingTracker.recordPageTurn(this, bookId)
                loadChapter()
                dialog.dismiss()
            }
            .setNeutralButton(if (isBookmarked(chapter)) "Remover marcador" else "Marcar página") { _, _ ->
                toggleBookmark(chapter)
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
        if (::counter.isInitialized && ::publication.isInitialized && publication.chapters.isNotEmpty()) {
            val total = publication.chapters.size
            val pct = (((chapter + 1) * 100f) / total).toInt().coerceIn(0, 100)
            counter.text = if (subPageCount > 1) {
                "$pct%  •  Cap. ${chapter + 1}/$total  •  Pág. ${subPage + 1}/$subPageCount"
            } else {
                "$pct%  •  Capítulo ${chapter + 1} de $total"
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
        setTextColor(Color.WHITE)
        setOnClickListener { click() }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        if (::bookId.isInitialized && ::publication.isInitialized) ReadingTracker.start(this, bookId)
    }

    override fun onPause() {
        if (::bookId.isInitialized && ::publication.isInitialized) {
            saveCurrentPage()
            ReadingTracker.stop(this)
        }
        super.onPause()
    }

    override fun onDestroy() {
        chromeHandler.removeCallbacksAndMessages(null)
        if (::bookId.isInitialized && ::publication.isInitialized) ReadingTracker.stop(this)
        if (::bookId.isInitialized && ::publication.isInitialized) saveCurrentPage()
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ID = "epub_id"
        private const val CHROME_HIDE_DELAY_MS = 3_500L
    }
}
