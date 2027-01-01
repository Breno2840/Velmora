package com.breno2840.velmora

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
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
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ReaderSettings
import com.breno2840.velmora.data.ReadingTracker
import com.breno2840.velmora.epub.EpubPublication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import org.json.JSONObject
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.epub.css.RsProperties
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.Color as ReadiumColor
import org.readium.r2.navigator.preferences.Theme as ReadiumTheme
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.toUrl
import org.readium.r2.shared.util.http.HttpClient
import org.readium.r2.shared.util.http.HttpError
import org.readium.r2.shared.util.http.HttpRequest
import org.readium.r2.shared.util.http.HttpStreamResponse
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser
import java.io.File
import java.io.IOException
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream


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

class EpubReaderActivity : FragmentActivity() {
    private lateinit var pageContainer: FrameLayout
    private lateinit var publication: EpubPublication
    private lateinit var contentDirectory: File
    private var navigatorPublication: Publication? = null
    private var navigator: EpubNavigatorFragment? = null
    private var currentLocator: Locator? = null
    private lateinit var bookId: String
    private lateinit var counter: TextView
    private lateinit var topBar: LinearLayout
    private lateinit var bottomPanel: LinearLayout
    private lateinit var rootLayout: FrameLayout
    private lateinit var titleView: TextView
    private lateinit var bookmarkBtn: TextView
    private lateinit var bookmarkRibbon: BookmarkRibbonView
    private lateinit var fontAction: TextView
    private lateinit var themeAction: TextView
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
    private var totalPositions = 0
    private var fontSize = ReaderSettings.DEFAULT_FONT_SIZE
    private var theme = 0
    private var lineHeight = 1.72f
    private var pageLayoutReady = false
    private var keepScreenOn = false
    private val prefs by lazy { getSharedPreferences("velmora_epub_$bookId", MODE_PRIVATE) }
    private val globalPrefs by lazy { getSharedPreferences(ReaderSettings.PREFS, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Readium's Fragment is rebuilt from the saved Locator instead of restoring a stale Fragment instance.
        super.onCreate(null)
        bookId = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        val item = MangaLibraryStore.find(this, bookId) ?: run { finish(); return }
        if (item.contentType != "epub" || item.contentPath.isBlank()) { finish(); return }
        contentDirectory = File(item.contentPath)
        try {
            publication = EpubPublication.open(contentDirectory)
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

        rootLayout = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(5), dp(16), dp(5))
        }
        titleView = TextView(this).apply {
            text = item.title
            textSize = 14f
            typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { showMoreMenu(this) }
        }
        topBar.addView(titleView, LinearLayout.LayoutParams(0, dp(36), 1f))
        bookmarkBtn = action(if (isCurrentPageBookmarked()) "⚑" else "⚐", 19) {
            toggleBookmark()
        }.apply {
            contentDescription = "Marcar esta página"
            minWidth = dp(40)
        }
        topBar.addView(bookmarkBtn, LinearLayout.LayoutParams(dp(42), dp(38)))

        val topPillWidth = minOf(
            (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt() - 36,
            360
        ).coerceAtLeast(240)
        rootLayout.addView(topBar, FrameLayout.LayoutParams(
            dp(topPillWidth), dp(62), Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply {
            topMargin = dp(16)
        })

        pageContainer = FrameLayout(this).apply {
            id = View.generateViewId()
            setBackgroundColor(Color.parseColor("#FAF5E8"))
        }
        val pageParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        rootLayout.addView(pageContainer, pageParams)
        bookmarkRibbon = BookmarkRibbonView(this).apply { visibility = View.GONE; contentDescription = "Marcador da página" }
        rootLayout.addView(bookmarkRibbon, FrameLayout.LayoutParams(dp(25), dp(54), Gravity.TOP or Gravity.END).apply { topMargin = dp(4); rightMargin = dp(25) })
        topBar.bringToFront()

        // Subtle divider above bottom controls
        bottomDivider = View(this)
        bottomDivider.visibility = View.GONE

        // Seamless bottom control bar matching the page theme
        bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(5), dp(18), dp(5))
        }
        seekBar = SeekBar(this).apply {
            max = 1000
            progress = 0
            isEnabled = false
            isFocusable = false
            isClickable = false
        }
        bottomPanel.addView(seekBar, LinearLayout.LayoutParams(-1, -2))

        val metaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(1), dp(4), dp(3))
        }
        counter = TextView(this).apply {
            textSize = 11f
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        metaRow.addView(counter, LinearLayout.LayoutParams(0, -2, 1f))
        fontAction = action("Aa", 16) { showAppearance() }.apply {
            contentDescription = "Fonte e aparência"
            minWidth = dp(38)
        }
        themeAction = action("☼", 21) {
            theme = (theme + 1) % 3
            prefs.edit().putInt("theme", theme).apply()
            globalPrefs.edit().putInt(ReaderSettings.EPUB_THEME, theme).apply()
            applyReadingStyle()
        }.apply {
            contentDescription = "Mudar aparência do livro"
            minWidth = dp(38)
        }
        metaRow.addView(fontAction, LinearLayout.LayoutParams(dp(42), dp(38)))
        metaRow.addView(themeAction, LinearLayout.LayoutParams(dp(42), dp(38)))
        bottomPanel.addView(metaRow)


        bottomPanel.background = readerPanel()
        val pillWidthDp = minOf(
            (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt() - 36,
            360
        ).coerceAtLeast(240)
        rootLayout.addView(bottomPanel, FrameLayout.LayoutParams(
            dp(pillWidthDp),
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            bottomMargin = dp(18)
        })
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            pageParams.setMargins(safe.left, safe.top, safe.right, safe.bottom)
            pageContainer.layoutParams = pageParams
            (topBar.layoutParams as FrameLayout.LayoutParams).apply {
                topMargin = maxOf(dp(16), safe.top + dp(10))
                leftMargin = safe.left + dp(12)
                rightMargin = safe.right + dp(12)
            }.also { topBar.layoutParams = it }
            (bottomPanel.layoutParams as FrameLayout.LayoutParams).apply {
                bottomMargin = maxOf(dp(18), safe.bottom + dp(18))
                leftMargin = safe.left + dp(12)
                rightMargin = safe.right + dp(12)
            }.also { bottomPanel.layoutParams = it }
            insets
        }
        setContentView(rootLayout)
        ViewCompat.requestApplyInsets(rootLayout)
        scheduleChromeHide()
        // Keep the EPUB viewport edge-to-edge. Overlay controls never affect its size.
        enterImmersiveMode()
        applyReadingStyle()
        updateBookmarkRibbon(false)
        openReadium(item)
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
        val link = readiumLinkForChapter(chapter)
        if (link != null) navigator?.go(link, animated = false)
        MangaLibraryStore.updateProgress(this, bookId, chapter)
        updateBookmarkButton()
        updateBookmarkRibbon(false)
        updateCounter()
    }

    @OptIn(ExperimentalReadiumApi::class)
    private fun applyReadingStyle() {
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
            topBar.background = readerPanel().apply {
                setColor(if (isDark) 0xFF1D1D1D.toInt() else 0xFFF8F3E8.toInt())
                setStroke(dp(1), if (isDark) 0x55FFFFFF.toInt() else 0x55877B68)
            }
            bottomDivider.setBackgroundColor(dividerColor)
            titleView.setTextColor(fgColor)
            // Reader actions follow the active paper theme for consistent contrast.
            if (::fontAction.isInitialized) fontAction.setTextColor(fgColor)
            if (::themeAction.isInitialized) themeAction.setTextColor(fgColor)
            bookmarkBtn.setTextColor(if (isCurrentPageBookmarked()) accentColor else mutedColor)
            if (::bookmarkRibbon.isInitialized) bookmarkRibbon.setColor(selectedBookmarkColor(accentColor))
            counter.setTextColor(mutedColor)
            seekBar.progressTintList = ColorStateList.valueOf(accentColor)
            seekBar.thumbTintList = ColorStateList.valueOf(accentColor)
            seekBar.progressBackgroundTintList = ColorStateList.valueOf(trackColor)
            bottomPanel.background = readerPanel().apply {
                setColor(if (isDark) 0xFF1D1D1D.toInt() else 0xFFF8F3E8.toInt())
                setStroke(dp(1), if (isDark) 0x55FFFFFF else 0x55877B68)
            }
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
        if (::pageContainer.isInitialized) pageContainer.setBackgroundColor(bgColor)
        navigator?.submitPreferences(readiumPreferences())
    }

    @OptIn(ExperimentalReadiumApi::class)
    private fun readiumPreferences(): EpubPreferences {
        val colors = when (theme) {
            1 -> Triple("#141414", "#EAE6DE", "#F2C94C")
            2 -> Triple("#F3E8D0", "#3B3123", "#A47B28")
            else -> Triple("#FAF5E8", "#1D1A15", "#B0892A")
        }
        return EpubPreferences(
            fontSize = (fontSize / 18.0).coerceIn(0.67, 1.78),
            lineHeight = lineHeight.toDouble(),
            pageMargins = 0.9,
            columnCount = org.readium.r2.navigator.preferences.ColumnCount.ONE,
            theme = when (theme) {
                1 -> ReadiumTheme.DARK
                2 -> ReadiumTheme.SEPIA
                else -> ReadiumTheme.LIGHT
            },
            backgroundColor = ReadiumColor(Color.parseColor(colors.first)),
            textColor = ReadiumColor(Color.parseColor(colors.second)),
            publisherStyles = false,
            scroll = false
        )
    }

    @OptIn(ExperimentalReadiumApi::class)
    private fun openReadium(item: com.breno2840.velmora.data.MangaItem) {
        lifecycleScope.launch {
            try {
                val archive = withContext(Dispatchers.IO) { ensureEpubArchive(item) }
                val readium = withContext(Dispatchers.IO) { parseReadiumPublication(archive) }
                navigatorPublication = readium
                totalPositions = withContext(Dispatchers.IO) { readium.positions().size }
                val storedLocator = prefs.getString("readium_locator", null)
                    ?.let { raw -> runCatching { Locator.fromJSON(JSONObject(raw)) }.getOrNull() }
                val factory = EpubNavigatorFactory(readium)
                supportFragmentManager.fragmentFactory = factory.createFragmentFactory(
                    initialLocator = storedLocator,
                    initialPreferences = readiumPreferences(),
                    listener = object : EpubNavigatorFragment.Listener {
                        override fun onExternalLinkActivated(url: org.readium.r2.shared.util.AbsoluteUrl) {
                            val value = url.toString()
                            if (value.startsWith("https://") || value.startsWith("http://")) {
                                runCatching {
                                    startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(value)))
                                }
                            }
                        }
                    },
                    configuration = EpubNavigatorFragment.Configuration(
                        readiumCssRsProperties = RsProperties(
                            overrides = mapOf("--RS__maxLineLength" to "none")
                        ),
                        shouldApplyInsetsPadding = false
                    )
                )
                supportFragmentManager.commitNow {
                    add(pageContainer.id, EpubNavigatorFragment::class.java, Bundle(), NAVIGATOR_TAG)
                }
                navigator = supportFragmentManager.findFragmentByTag(NAVIGATOR_TAG) as? EpubNavigatorFragment
                    ?: error("O navegador EPUB não foi criado.")
                pageLayoutReady = true
                navigator?.let { nav ->
                    installNavigatorInput(nav)
                    lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            nav.currentLocator.collect { locator ->
                                currentLocator = locator
                                prefs.edit().putString("readium_locator", locator.toJSON().toString()).apply()
                                val resolvedIndex = chapterIndexFor(locator) ?: chapter
                                if (chapter != resolvedIndex) {
                                    chapter = resolvedIndex
                                }
                                updateBookmarkButton()
                                updateBookmarkRibbon(false)
                                MangaLibraryStore.updateEpubProgress(
                                    this@EpubReaderActivity,
                                    bookId,
                                    resolvedIndex,
                                    readingProgression(locator, resolvedIndex)
                                )
                                updateCounter()
                            }
                        }
                    }
                    if (storedLocator == null) {
                        readiumLinkForChapter(chapter)?.let { nav.go(it, animated = false) }
                    }
                }
                applyReadingStyle()
                scheduleChromeHide()
            } catch (error: Exception) {
                Toast.makeText(
                    this@EpubReaderActivity,
                    error.message ?: "Não foi possível abrir este EPUB com o novo leitor.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        }
    }

    @OptIn(ExperimentalReadiumApi::class)
    private fun installNavigatorInput(nav: EpubNavigatorFragment) {
        nav.addInputListener(DirectionalNavigationAdapter(nav, animatedTransition = true))
        nav.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                toggleReaderChrome()
                return true
            }
        })
    }

    private suspend fun parseReadiumPublication(archive: File): Publication {
        val localOnly = object : HttpClient {
            override suspend fun stream(request: HttpRequest): Try<HttpStreamResponse, HttpError> =
                Try.failure(HttpError.IO(IOException("Recursos externos do EPUB estão desativados.")))
        }
        val retriever = AssetRetriever(contentResolver, localOnly)
        val asset = retriever.retrieve(archive.toUrl(isDirectory = false))
            .getOrElse { throw IOException("Não foi possível ler o arquivo EPUB.") }
        val opener = PublicationOpener(
            DefaultPublicationParser(
                this,
                httpClient = localOnly,
                assetRetriever = retriever,
                pdfFactory = null
            )
        )
        return opener.open(asset, allowUserInteraction = false)
            .getOrElse { throw IOException("O Readium não conseguiu interpretar este EPUB.") }
    }

    private fun ensureEpubArchive(item: com.breno2840.velmora.data.MangaItem): File {
        val saved = item.sourcePath.takeIf { it.isNotBlank() }?.let(::File)
        if (saved?.isFile == true) return saved
        val existing = File(contentDirectory.parentFile, "source.epub")
        if (existing.isFile && existing.length() > 0L) return existing
        require(contentDirectory.isDirectory) { "A pasta deste EPUB não foi encontrada." }
        ZipOutputStream(FileOutputStream(existing)).use { zip ->
            val files = contentDirectory.walkTopDown().filter { it.isFile }.toList()
            val mimetype = files.firstOrNull {
                it.relativeTo(contentDirectory).invariantSeparatorsPath == "mimetype"
            }
            if (mimetype != null) {
                val bytes = mimetype.readBytes()
                val crc = java.util.zip.CRC32().apply { update(bytes) }
                zip.putNextEntry(ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = bytes.size.toLong()
                    compressedSize = size
                    this.crc = crc.value
                })
                zip.write(bytes)
                zip.closeEntry()
            }
            files.filter { it != mimetype }.forEach { file ->
                val name = file.relativeTo(contentDirectory).invariantSeparatorsPath
                zip.putNextEntry(ZipEntry(name))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return existing
    }

    private fun readiumLinkForChapter(index: Int): Link? {
        val readium = navigatorPublication ?: return null
        val chapterFile = publication.chapters.getOrNull(index)?.file ?: return null
        val relative = chapterFile.relativeTo(contentDirectory).invariantSeparatorsPath
        return readium.readingOrder.firstOrNull { link ->
            val href = android.net.Uri.decode(link.href.toString().substringBefore('#')).trimStart('/')
            href == relative || href.endsWith("/$relative")
        }
    }

    private fun chapterIndexFor(locator: Locator): Int? {
        val rawHref = android.net.Uri.decode(
            locator.href.toString().substringBefore('#').substringBefore('?')
        ).trimStart('/')
        val exactMatch = publication.chapters.indexOfFirst { chapter ->
            val relative = chapter.file.relativeTo(contentDirectory).invariantSeparatorsPath
            rawHref == relative || rawHref.endsWith("/$relative") || relative.endsWith("/$rawHref")
        }
        if (exactMatch >= 0) return exactMatch
        val hrefName = rawHref.substringAfterLast('/')
        if (hrefName.isNotEmpty()) {
            return publication.chapters.indexOfFirst { chapter ->
                chapter.file.name.equals(hrefName, ignoreCase = true)
            }.takeIf { it >= 0 }
        }
        return null
    }

    @OptIn(ExperimentalReadiumApi::class)
    private fun move(delta: Int) {
        val nav = navigator ?: return
        val moved = if (delta > 0) nav.goForward(animated = true) else nav.goBackward(animated = true)
        if (moved) ReadingTracker.recordPageTurn(this, bookId)
    }

    private fun saveCurrentPage() {
        if (!::bookId.isInitialized) return
        currentLocator?.let { locator ->
            prefs.edit().putString("readium_locator", locator.toJSON().toString()).apply()
            val index = chapterIndexFor(locator) ?: chapter
            MangaLibraryStore.updateEpubProgress(this, bookId, index, readingProgression(locator, index))
        } ?: prefs.edit().putInt("page_$chapter", 0).apply()
    }

    private fun showMoreMenu(anchor: View) {
        val menu = android.widget.PopupMenu(this, anchor)
        menu.menu.add(0, 1, 1, "Sumário e Marcadores")
        menu.menu.add(0, 2, 2, if (isCurrentPageBookmarked()) "Remover marcador da página" else "Marcar esta página")
        menu.menu.add(0, 3, 3, "Alternar tema (Claro / Escuro / Sépia)")
        menu.menu.add(0, 4, 4, "Aparência e Fonte (Aa)")
        menu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> showContents()
                2 -> toggleBookmark()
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

    private fun currentBookmarkKey(): String? {
        val locator = currentLocator ?: return null
        val href = locator.href.toString()
        val progression = locator.locations.progression
        val position = locator.locations.position
        val anchor = progression?.let { "p:${(it * 100000.0).toInt()}" }
            ?: position?.let { "i:$it" }
            ?: return null
        return "$href#$anchor"
    }

    private fun bookmarkedPages(): MutableSet<String> {
        val raw = prefs.getStringSet("bookmark_pages", emptySet()) ?: emptySet()
        return raw.toMutableSet()
    }

    private fun isCurrentPageBookmarked(): Boolean {
        val key = currentBookmarkKey() ?: return false
        return bookmarkedPages().contains(key)
    }

    private fun updateBookmarkButton() {
        if (!::bookmarkBtn.isInitialized) return
        bookmarkBtn.text = if (isCurrentPageBookmarked()) "⚑" else "⚐"
        bookmarkBtn.contentDescription = if (isCurrentPageBookmarked()) {
            "Remover marcador desta página"
        } else {
            "Marcar esta página"
        }
        if (::rootLayout.isInitialized) applyReadingStyle()
    }

    private fun toggleBookmark() {
        val key = currentBookmarkKey()
        if (key == null) {
            Toast.makeText(this, "Aguarde a página terminar de carregar.", Toast.LENGTH_SHORT).show()
            return
        }
        val set = bookmarkedPages()
        val added = if (set.contains(key)) {
            set.remove(key)
            false
        } else {
            set.add(key)
            true
        }
        prefs.edit().putStringSet("bookmark_pages", set).apply()
        updateBookmarkButton()
        updateBookmarkRibbon(added)
        Toast.makeText(
            this,
            if (added) "Página marcada" else "Marcador removido",
            Toast.LENGTH_SHORT
        ).show()
    }


    private fun selectedBookmarkColor(themeAccent: Int): Int {
        val palette = intArrayOf(Color.rgb(214, 75, 75), Color.rgb(232, 145, 55), Color.rgb(225, 190, 65), Color.rgb(76, 151, 112), Color.rgb(91, 133, 205))
        val choice = globalPrefs.getInt("epub_bookmark_color", -1)
        return if (choice in palette.indices) palette[choice] else themeAccent
    }

    private fun updateBookmarkRibbon(animate: Boolean) {
        if (!::bookmarkRibbon.isInitialized) return
        val marked = isCurrentPageBookmarked()
        val accent = when (theme) { 1 -> Color.parseColor("#F2C94C"); 2 -> Color.parseColor("#A47B28"); else -> Color.parseColor("#B0892A") }
        bookmarkRibbon.setColor(selectedBookmarkColor(accent))
        bookmarkRibbon.animate().cancel()
        if (marked) {
            bookmarkRibbon.visibility = View.VISIBLE
            if (animate) {
                bookmarkRibbon.translationY = -dp(58).toFloat()
                bookmarkRibbon.alpha = 0f
                bookmarkRibbon.animate().translationY(0f).alpha(1f).setDuration(430)
                    .setInterpolator(android.view.animation.DecelerateInterpolator(1.5f)).start()
            } else { bookmarkRibbon.translationY = 0f; bookmarkRibbon.alpha = 1f }
        } else if (bookmarkRibbon.visibility == View.VISIBLE && animate) {
            bookmarkRibbon.animate().translationY(-dp(58).toFloat()).alpha(0f).setDuration(260)
                .withEndAction { bookmarkRibbon.visibility = View.GONE }.start()
        } else {
            bookmarkRibbon.visibility = View.GONE
            bookmarkRibbon.translationY = -dp(58).toFloat()
            bookmarkRibbon.alpha = 0f
        }
    }

    private class BookmarkRibbonView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private var ribbonColor = Color.rgb(176, 137, 42)
        init { setLayerType(View.LAYER_TYPE_SOFTWARE, null) }
        fun setColor(color: Int) { ribbonColor = color; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            path.reset(); path.moveTo(0f, 0f); path.lineTo(w, 0f); path.lineTo(w, h * .78f)
            path.lineTo(w * .5f, h * .62f); path.lineTo(0f, h * .78f); path.close()
            paint.color = ribbonColor
            paint.setShadowLayer(3f * resources.displayMetrics.density, 0f, 2f * resources.displayMetrics.density, 0x55000000)
            canvas.drawPath(path, paint)
        }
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
        val labels = publication.chapters.mapIndexed { index, item ->
            "${index + 1}. ${cleanChapterTitle(item.title, index)}"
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
            .setNeutralButton(if (isCurrentPageBookmarked()) "Remover marcador da página" else "Marcar esta página") { _, _ ->
                toggleBookmark()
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

    private fun readingProgression(locator: Locator, chapterIndex: Int): Double {
        val chapterCount = publication.chapters.size.coerceAtLeast(1)
        val localProgression = (locator.locations.progression ?: 0.0).coerceIn(0.0, 1.0)
        val reportedProgression = locator.locations.totalProgression
        val calculatedProgression = reportedProgression ?: (
            (chapterIndex + localProgression) / chapterCount.toDouble()
        )
        // Match the reader counter's end-of-book handling for the final spread.
        val isAtEnd = chapterIndex >= publication.chapters.lastIndex &&
            (reportedProgression ?: localProgression) >= 0.98
        return (if (isAtEnd) 1.0 else calculatedProgression).coerceIn(0.0, 1.0)
    }

    private fun updateCounter() {
        if (!::counter.isInitialized || !::publication.isInitialized || publication.chapters.isEmpty()) return

        val locator = currentLocator
        val progression = locator?.let { current ->
            val index = chapterIndexFor(current) ?: chapter
            readingProgression(current, index)
        } ?: 0.0
        val displayProgression = progression
        val percent = Math.round((displayProgression * 100).toFloat()).coerceIn(0, 100)
        if (::seekBar.isInitialized) {
            seekBar.progress = (displayProgression * seekBar.max).toInt().coerceIn(0, seekBar.max)
        }

        val currentPosition = locator?.locations?.position
        val chapterCount = publication.chapters.size
        counter.text = if (totalPositions > 0 && currentPosition != null) {
            "${currentPosition.coerceIn(1, totalPositions)} de $totalPositions  •  $percent%"
        } else {
            "${(chapter + 1).coerceIn(1, chapterCount)} de $chapterCount  •  $percent%"
        }
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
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
        cornerRadius = dp(32).toFloat()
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
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ID = "epub_id"
        private const val CHROME_HIDE_DELAY_MS = 8_000L
        private const val NAVIGATOR_TAG = "VelmoraReadiumEpubNavigator"
    }
}
