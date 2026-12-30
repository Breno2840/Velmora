package com.breno2840.velmora

import android.Manifest
import android.app.AlertDialog
import android.app.ProgressDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.Environment
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.breno2840.velmora.ui.ExpressiveLibraryScreen
import com.breno2840.velmora.ui.VelmoraExpressiveTheme
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.breno2840.velmora.data.DuplicateImportException
import com.breno2840.velmora.data.ImportProgress
import com.breno2840.velmora.data.MangaItem
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ReadingTracker
import com.breno2840.velmora.epub.EpubPublication
import com.breno2840.velmora.ui.VelmoraUi
import java.io.File
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val bg get() = VelmoraUi.Background
    private val surface get() = VelmoraUi.Surface
    private val navBar get() = VelmoraUi.NavBar
    private val primary get() = VelmoraUi.Primary
    private val onPrimary get() = VelmoraUi.OnPrimary
    private val muted get() = VelmoraUi.Muted
    private val textColor get() = VelmoraUi.Text
    private val dividerColor get() = VelmoraUi.Border
    private val trackColor get() = VelmoraUi.Track

    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var library: LinearLayout
    private lateinit var tabsRow: LinearLayout
    private lateinit var searchBar: LinearLayout
    private lateinit var searchInput: EditText
    private lateinit var importStatus: LinearLayout
    private lateinit var importStatusText: TextView
    private var lastRenderedLibraryKey = ""
    private var lastStorageScanAt = 0L
    private lateinit var homeScroll: ScrollView
    private var pendingUpdateApk: File? = null

    private enum class FilterTab(val label: String) {
        ALL("Todos"),
        READING("Lendo"),
        TO_READ("A ler"),
        READ("Lidos"),
        FAVORITES("Favoritos")
    }

    private enum class SortMode(val label: String) {
        RECENT("Recentes"),
        TITLE("Título (A–Z)"),
        PROGRESS("Progresso")
    }

    private var activeTab = FilterTab.ALL
    private var sortMode = SortMode.RECENT
    private var searchQuery = ""
    private var scanInProgress = false
    private var composeBooks by mutableStateOf<List<MangaItem>>(emptyList())
    private var composeScanning by mutableStateOf(false)
    private var composeImportMessage by mutableStateOf<String?>(null)
    private lateinit var composeImportLauncher: ActivityResultLauncher<Array<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VelmoraUi.configure(this)
        composeImportLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) importWithCompose(uris)
        }
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = bg
        window.navigationBarColor = navBar
        composeBooks = MangaLibraryStore.all(this)
        setContent {
            VelmoraExpressiveTheme {
                ExpressiveLibraryScreen(
                    books = composeBooks,
                    scanning = composeScanning,
                    importMessage = composeImportMessage,
                    onOpen = ::openReader,
                    onImport = { composeImportLauncher.launch(arrayOf("*/*")) },
                    onRefresh = { scanLibrary(force = true) },
                    onCheckUpdates = { checkForUpdates(silent = false) },
                    onFavorite = {
                        MangaLibraryStore.toggleFavorite(this, it.id)
                        refreshComposeBooks()
                    },
                    onReadState = {
                        MangaLibraryStore.setRead(this, it.id, !it.read)
                        refreshComposeBooks()
                    },
                    onDelete = {
                        MangaLibraryStore.delete(this, it.id)
                        refreshComposeBooks()
                    },
                    onDetails = ::showItemDetails,
                    onStatistics = { startActivity(Intent(this, ReadingStatsActivity::class.java)) },
                    onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) }
                )
            }
        }
        window.decorView.postDelayed({ ensureStorageAccess() }, 700)
        window.decorView.postDelayed({ checkForUpdates(silent = true) }, 1800)
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun buildHome(): View {
        val root = FrameLayout(this).apply { setBackgroundColor(bg) }

        val mainColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        // Top app bar: VELMORA + Search, Sort, More
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(12), dp(10))
        }
        val brand = VelmoraUi.text(this, "VELMORA", 22, textColor, bold = true, serif = true).apply {
            letterSpacing = 0.08f
        }
        toolbar.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))

        toolbar.addView(iconButton("⌕", 24, "Buscar livros") {
            toggleSearch()
        })
        toolbar.addView(iconButton("≡", 24, "Ordenar") {
            showSortMenu(it)
        })
        toolbar.addView(iconButton("⋮", 22, "Mais opções") {
            showOverflowMenu(it)
        })
        mainColumn.addView(toolbar)

        // Expandable search bar
        searchBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = VelmoraUi.card(this@MainActivity, surface, 14, stroke = true)
            setPadding(dp(14), dp(4), dp(8), dp(4))
            visibility = View.GONE
        }
        searchInput = EditText(this).apply {
            hint = "Buscar por título…"
            setHintTextColor(muted)
            setTextColor(textColor)
            textSize = 14f
            background = null
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    searchQuery = s?.toString()?.trim().orEmpty()
                    refreshLibrary(animate = false)
                }
            })
        }
        searchBar.addView(searchInput, LinearLayout.LayoutParams(0, -2, 1f))
        searchBar.addView(iconButton("✕", 16, "Fechar busca") {
            searchInput.setText("")
            searchQuery = ""
            searchBar.visibility = View.GONE
            refreshLibrary(animate = false)
        })
        mainColumn.addView(searchBar, LinearLayout.LayoutParams(-1, dp(46)).apply {
            leftMargin = dp(20)
            rightMargin = dp(20)
            bottomMargin = dp(8)
        })

        // Filter tabs: Todos | Lendo | A ler | Lidos | Favoritos
        val tabsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(2), dp(14), 0)
        }
        tabsScroll.addView(tabsRow)
        mainColumn.addView(tabsScroll)
        mainColumn.addView(VelmoraUi.divider(this))
        buildTabs()

        // Scan status: a tiny, unobtrusive dot; detailed text is reserved for manual imports.
        importStatus = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 0)
            background = null
            alpha = 0f
            visibility = View.GONE
        }
        val scanIndicator = View(this).apply {
            background = rounded(primary, dp(4))
            contentDescription = "Procurando publicações"
        }
        importStatus.addView(scanIndicator, LinearLayout.LayoutParams(dp(8), dp(8)))
        importStatusText = VelmoraUi.text(this, "", 12, textColor, bold = true).apply {
            visibility = View.GONE
        }
        importStatus.addView(importStatusText, LinearLayout.LayoutParams(-2, -2).apply {
            leftMargin = dp(8)
        })

        // Book list scroll area
        homeScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        library = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(104))
        }
        homeScroll.addView(library)
        mainColumn.addView(homeScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        // Bottom navigation bar: Biblioteca | Estatísticas | Ajustes
        mainColumn.addView(VelmoraUi.divider(this))
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(navBar)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        bottom.addView(navItem(R.drawable.ic_nav_library, "Biblioteca", true) {
            homeScroll.smoothScrollTo(0, 0)
        }, LinearLayout.LayoutParams(0, dp(56), 1f))
        bottom.addView(navItem(R.drawable.ic_nav_statistics, "Estatísticas", false) {
            startActivity(Intent(this@MainActivity, ReadingStatsActivity::class.java))
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }, LinearLayout.LayoutParams(0, dp(56), 1f))
        bottom.addView(navItem(R.drawable.ic_nav_settings, "Ajustes", false) {
            startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }, LinearLayout.LayoutParams(0, dp(56), 1f))
        mainColumn.addView(bottom)

        root.addView(mainColumn, FrameLayout.LayoutParams(-1, -1))
        root.addView(importStatus, FrameLayout.LayoutParams(dp(8), dp(8), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = dp(108)
        })

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            mainColumn.setPadding(0, bars.top, 0, bars.bottom)
            (importStatus.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
                params.topMargin = bars.top + dp(108)
                importStatus.layoutParams = params
            }
            insets
        }
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun buildTabs() {
        tabsRow.removeAllViews()
        FilterTab.values().forEach { tab ->
            val selected = tab == activeTab
            val chip = VelmoraUi.text(
                this,
                tab.label,
                13,
                if (selected) onPrimary else muted,
                bold = selected
            ).apply {
                gravity = Gravity.CENTER
                setPadding(dp(17), dp(11), dp(17), dp(11))
                background = if (selected) VelmoraUi.pill(this@MainActivity, primary)
                    else VelmoraUi.pill(this@MainActivity, surface)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (activeTab != tab) {
                        activeTab = tab
                        buildTabs()
                        refreshLibrary(animate = true)
                    }
                }
            }
            tabsRow.addView(chip, LinearLayout.LayoutParams(-2, dp(42)).apply {
                rightMargin = dp(8)
            })
        }
    }

    private fun toggleSearch() {
        if (searchBar.visibility == View.VISIBLE) {
            searchBar.visibility = View.GONE
            searchInput.setText("")
            searchQuery = ""
            refreshLibrary(animate = false)
        } else {
            searchBar.alpha = 0f
            searchBar.visibility = View.VISIBLE
            searchBar.animate().alpha(1f).setDuration(180).start()
            searchInput.requestFocus()
        }
    }

    private fun showSortMenu(anchor: View) {
        val menu = PopupMenu(this, anchor)
        SortMode.values().forEachIndexed { i, mode ->
            val prefix = if (mode == sortMode) "✓  " else ""
            menu.menu.add(0, i, i, "$prefix${mode.label}")
        }
        menu.setOnMenuItemClickListener { item ->
            sortMode = SortMode.values()[item.itemId]
            refreshLibrary(animate = true)
            true
        }
        menu.show()
    }

    private fun showOverflowMenu(anchor: View) {
        val menu = PopupMenu(this, anchor)
        menu.menu.add(0, 1, 1, "Atualizar biblioteca")
        menu.menu.add(0, 2, 2, "Verificar atualizações")
        menu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> {
                    if (hasStorageAccess()) runStorageScan(force = true) else ensureStorageAccess(force = true)
                }
                2 -> checkForUpdates(silent = false)
            }
            true
        }
        menu.show()
    }

    private fun filteredItems(): List<MangaItem> {
        var items = MangaLibraryStore.all(this)
        if (searchQuery.isNotBlank()) {
            items = items.filter { it.title.contains(searchQuery, ignoreCase = true) }
        }
        items = when (activeTab) {
            FilterTab.ALL -> items
            FilterTab.READING -> items.filter { it.hasProgress && !it.read }
            FilterTab.TO_READ -> items.filter { !it.hasProgress && !it.read }
            FilterTab.READ -> items.filter { it.read }
            FilterTab.FAVORITES -> items.filter { it.favorite }
        }
        return when (sortMode) {
            SortMode.RECENT -> items
            SortMode.TITLE -> items.sortedBy { it.title.lowercase() }
            SortMode.PROGRESS -> items.sortedByDescending { progressPercent(it) }
        }
    }

    private fun progressPercent(item: MangaItem): Int {
        if (item.read) return 100
        if (!item.hasProgress) return 0
        if (item.contentType == "epub" && item.progression != null) {
            return Math.round(item.progression * 100.0).toInt().coerceIn(0, 100)
        }
        val total = totalUnits(item)
        if (total <= 0) return 0
        return (((item.lastPage + 1) * 100f) / total).toInt().coerceIn(0, 100)
    }

    private fun totalUnits(item: MangaItem): Int =
        if (item.contentCount > 0) item.contentCount else item.pageFiles.size

    private fun libraryRenderKey(): String = buildString {
        append(activeTab.name).append('|').append(sortMode.name).append('|').append(searchQuery)
        filteredItems().forEach { item ->
            append('|').append(item.id).append(':').append(item.title)
                .append(':').append(item.lastPage).append(':').append(item.hasProgress)
                .append(':').append(item.favorite).append(':').append(item.read)
                .append(':').append(item.contentCount)
                .append(':').append(item.progression)
        }
    }

    private fun refreshLibrary(animate: Boolean = false) {
        if (!::library.isInitialized) return
        val items = filteredItems()
        val renderKey = buildString {
            append(activeTab.name).append('|').append(sortMode.name).append('|').append(searchQuery)
            items.forEach { item ->
                append('|').append(item.id).append(':').append(item.title)
                    .append(':').append(item.lastPage).append(':').append(item.hasProgress)
                    .append(':').append(item.favorite).append(':').append(item.read)
                    .append(':').append(item.contentCount)
                    .append(':').append(item.progression)
            }
        }
        // Keep existing row and cover views when the visible library has not changed.
        if (renderKey == lastRenderedLibraryKey) return
        lastRenderedLibraryKey = renderKey
        library.removeAllViews()

        if (items.isEmpty()) {
            val emptyTitle = when {
                searchQuery.isNotBlank() -> "Nenhum resultado para \"$searchQuery\""
                activeTab == FilterTab.ALL -> "Sua biblioteca está vazia"
                activeTab == FilterTab.READING -> "Nenhum livro em leitura"
                activeTab == FilterTab.TO_READ -> "Nenhum livro na fila"
                activeTab == FilterTab.READ -> "Nenhum livro concluído ainda"
                activeTab == FilterTab.FAVORITES -> "Nenhum favorito ainda"
                else -> "Nada por aqui"
            }
            val emptySubtitle = if (activeTab == FilterTab.ALL && searchQuery.isBlank()) {
                "O Velmora procura automaticamente seus livros no armazenamento do dispositivo."
            } else {
                "Seus livros aparecerão aqui automaticamente."
            }
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(32), dp(72), dp(32), dp(48))
            }
            empty.addView(VelmoraUi.text(this, "✦", 36, primary, bold = true).apply { gravity = Gravity.CENTER })
            empty.addView(
                VelmoraUi.text(this, emptyTitle, 18, textColor, bold = true, serif = true).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    setPadding(0, dp(16), 0, dp(8))
                }
            )
            empty.addView(
                VelmoraUi.text(this, emptySubtitle, 13, muted).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    setLineSpacing(dp(3).toFloat(), 1f)
                }
            )
            library.addView(empty)
            return
        }

        val interpolator = DecelerateInterpolator()
        items.forEachIndexed { index, item ->
            val row = buildBookRow(item)
            if (animate) {
                row.alpha = 0f
                row.translationY = dp(12).toFloat()
                row.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(260)
                    .setStartDelay((index * 35L).coerceAtMost(280L))
                    .setInterpolator(interpolator)
                    .start()
            }
            library.addView(row)
            if (index < items.lastIndex) {
                library.addView(VelmoraUi.divider(this, horizontalMarginDp = 20))
            }
        }
    }

    private fun buildBookRow(item: MangaItem): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(12), dp(14))
            isClickable = true
            isFocusable = true
            setOnClickListener { animateBookOpen(this, item) }
            setOnLongClickListener { showItemDetails(item); true }
        }

        // Cover thumbnail (portrait 2:3 ratio)
        val coverFrame = FrameLayout(this).apply {
            background = rounded(Color.rgb(32, 30, 27), dp(8))
            clipToOutline = true
        }
        val coverImage = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Capa de ${item.title}"
        }
        coverFrame.addView(coverImage, FrameLayout.LayoutParams(-1, -1))

        if (item.contentType == "epub") {
            coverFrame.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(48, 42, 34), Color.rgb(26, 24, 21))
            ).apply { cornerRadius = dp(8).toFloat() }
            val fallbackTitle = VelmoraUi.text(
                this,
                item.title.take(18).uppercase(),
                9,
                primary,
                bold = true,
                serif = true
            ).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(dp(6), dp(8), dp(6), dp(8))
            }
            coverFrame.addView(fallbackTitle, FrameLayout.LayoutParams(-1, -1))

            executor.execute {
                val bitmap = runCatching {
                    val publication = EpubPublication.open(File(item.contentPath))
                    val cover = publication.coverFile ?: return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(cover.absolutePath, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 420 || bounds.outHeight / sample > 620) {
                        sample *= 2
                    }
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(cover.absolutePath, options)
                }.getOrNull()
                runOnUiThread {
                    if (bitmap != null && coverImage.parent != null && !isFinishing && !isDestroyed) {
                        coverImage.setImageBitmap(bitmap)
                        fallbackTitle.visibility = View.GONE
                        coverImage.bringToFront()
                    }
                }
            }
        } else if (item.pageFiles.isNotEmpty()) {
            executor.execute {
                val bitmap = runCatching {
                    MangaLibraryStore.loadPageBitmap(this@MainActivity, item, 0, 360)
                }.getOrNull()
                runOnUiThread {
                    if (bitmap != null && coverImage.parent != null && !isFinishing && !isDestroyed) {
                        coverImage.setImageBitmap(bitmap)
                    }
                }
            }
        }
        row.addView(coverFrame, LinearLayout.LayoutParams(dp(62), dp(90)))

        // Book info column
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(8), 0)
        }
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(
            VelmoraUi.text(this, item.title, 16, textColor, bold = true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        if (item.favorite) {
            titleRow.addView(VelmoraUi.text(this, " ★", 13, primary, bold = true))
        }
        info.addView(titleRow)

        val subtitleText = when (item.contentType) {
            "epub" -> "Livro digital • EPUB"
            else -> {
                val count = totalUnits(item)
                if (count > 0) "Quadrinho • $count páginas" else "Quadrinho"
            }
        }
        info.addView(
            VelmoraUi.text(this, subtitleText, 12, muted).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(4), 0, dp(10))
            }
        )

        val percent = progressPercent(item)
        val total = totalUnits(item)
        val unitLabel = if (item.contentType == "epub") "Capítulo" else "Página"

        if (item.read) {
            info.addView(VelmoraUi.text(this, "Lido", 12, primary, bold = false))
        } else if (item.hasProgress) {
            info.addView(progressBar(percent), LinearLayout.LayoutParams(-1, dp(4)).apply {
                bottomMargin = dp(6)
            })
            val pos = if (total > 0) "$unitLabel ${item.lastPage + 1} de $total" else "$unitLabel ${item.lastPage + 1}"
            info.addView(VelmoraUi.text(this, "$percent% • $pos", 12, muted))
        } else {
            info.addView(VelmoraUi.text(this, "Não lido", 12, muted))
        }

        row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))

        // Overflow menu button (⋮)
        val more = iconButton("⋮", 20, "Opções de ${item.title}") {
            showBookMenu(it, item)
        }
        row.addView(more)

        return row
    }

    private fun progressBar(percent: Int): View {
        val track = FrameLayout(this).apply {
            background = rounded(trackColor, dp(4))
        }
        val fill = View(this).apply {
            background = rounded(primary, dp(4))
        }
        track.addView(fill, FrameLayout.LayoutParams(0, -1))
        track.post {
            val w = ((track.width * percent.coerceIn(0, 100)) / 100f).toInt()
            fill.layoutParams = FrameLayout.LayoutParams(w.coerceAtLeast(if (percent > 0) dp(6) else 0), -1)
        }
        return track
    }

    private fun showBookMenu(anchor: View, item: MangaItem) {
        val menu = PopupMenu(this, anchor)
        menu.menu.add(0, 1, 1, "Abrir")
        menu.menu.add(0, 2, 2, if (item.favorite) "Remover dos favoritos" else "Adicionar aos favoritos")
        menu.menu.add(0, 3, 3, if (item.read) "Marcar como não lido" else "Marcar como lido")
        menu.menu.add(0, 4, 4, "Detalhes do arquivo")
        menu.menu.add(0, 5, 5, "Remover da biblioteca")
        menu.setOnMenuItemClickListener { choice ->
            when (choice.itemId) {
                1 -> openReader(item)
                2 -> {
                    MangaLibraryStore.toggleFavorite(this, item.id)
                    refreshLibrary(animate = false)
                }
                3 -> {
                    MangaLibraryStore.setRead(this, item.id, !item.read)
                    refreshLibrary(animate = false)
                }
                4 -> showItemDetails(item)
                5 -> confirmDelete(item)
            }
            true
        }
        menu.show()
    }

    private fun confirmDelete(item: MangaItem) {
        AlertDialog.Builder(this)
            .setTitle("Remover da biblioteca?")
            .setMessage("Deseja remover \"${item.title}\" do Velmora?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Remover") { _, _ ->
                MangaLibraryStore.delete(this, item.id)
                refreshLibrary(animate = false)
            }
            .show()
    }

    private fun animateBookOpen(view: View, item: MangaItem) {
        val enabled = getSharedPreferences("velmora_ui", MODE_PRIVATE).getBoolean("book_open_animation", true)
        if (!enabled) {
            openReader(item)
            return
        }
        view.animate().cancel()
        view.animate().scaleX(0.97f).scaleY(0.97f).alpha(0.85f).setDuration(90).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(90).withEndAction {
                openReader(item)
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }.start()
        }.start()
    }

    private fun showItemDetails(item: MangaItem) {
        val message = if (item.sourcePath.isNotBlank()) {
            val source = File(item.sourcePath)
            "Nome: ${source.name}\nFormato: ${source.extension.uppercase().ifBlank { "desconhecido" }}\nPáginas encontradas: ${totalUnits(item)}\n\nCaminho completo:\n${item.sourcePath}"
        } else {
            "Este título foi importado para o armazenamento privado do Velmora."
        }
        val readingTime = ReadingTracker.formatDuration(ReadingTracker.totalForBook(this, item.id))
        AlertDialog.Builder(this)
            .setTitle(if (item.sourcePath.isNotBlank()) "Localização do arquivo" else "Arquivo importado")
            .setMessage("$message\n\nTempo de leitura: $readingTime")
            .setPositiveButton("Fechar", null)
            .show()
    }

    private fun checkForUpdates(silent: Boolean) {
        Thread {
            val update = try {
                UpdateChecker.checkLatest()
            } catch (_: Exception) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && !silent) {
                        Toast.makeText(this, "Não foi possível verificar atualizações agora.", Toast.LENGTH_LONG).show()
                    }
                }
                return@Thread
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (update == null) {
                    if (!silent) Toast.makeText(this, "O Velmora já está na versão mais recente.", Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                AlertDialog.Builder(this)
                    .setTitle("Atualização disponível")
                    .setMessage("Velmora ${update.versionName}\n\n${update.notes.ifBlank { "Uma nova versão está disponível." }}\n\nDeseja baixar e instalar agora?")
                    .setNegativeButton("Depois", null)
                    .setPositiveButton("Atualizar") { _, _ -> downloadUpdate(update) }
                    .show()
            }
        }.start()
    }

    private fun downloadUpdate(update: AvailableUpdate) {
        val progress = ProgressDialog(this).apply {
            setTitle("Atualizando Velmora")
            setMessage("Preparando download…")
            setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
            isIndeterminate = true
            setCancelable(false)
            show()
        }
        Thread {
            val destination = File(cacheDir, "velmora-update.apk")
            try {
                UpdateChecker.download(update.downloadUrl, destination) { downloaded, total ->
                    runOnUiThread {
                        if (!isFinishing && progress.isShowing) {
                            if (total > 0L) {
                                progress.isIndeterminate = false
                                progress.max = 100
                                progress.progress = ((downloaded * 100L) / total).toInt()
                                progress.setMessage("Baixando atualização… ${downloaded / 1024} KB de ${total / 1024} KB")
                            } else {
                                progress.isIndeterminate = true
                                progress.setMessage("Baixando atualização…")
                            }
                        }
                    }
                }
                runOnUiThread {
                    if (!isFinishing) {
                        progress.dismiss()
                        pendingUpdateApk = destination
                        installOrRequestPermission()
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (!isFinishing) {
                        progress.dismiss()
                        Toast.makeText(this, error.message ?: "Falha ao baixar a atualização.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }.start()
    }

    private fun installOrRequestPermission() {
        val apk = pendingUpdateApk ?: return
        if (!apk.exists()) {
            pendingUpdateApk = null
            Toast.makeText(this, "O arquivo de atualização não foi encontrado.", Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this)
                .setTitle("Permitir instalação")
                .setMessage("Ative a permissão para o Velmora instalar atualizações baixadas por você. O Android ainda pedirá sua confirmação na instalação.")
                .setNegativeButton("Agora não", null)
                .setPositiveButton("Abrir configurações") { _, _ ->
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName")
                        )
                    )
                }
                .show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apk)
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(install)
            pendingUpdateApk = null
        } catch (error: Exception) {
            Toast.makeText(this, error.message ?: "Não foi possível abrir o instalador.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (VelmoraUi.paletteChanged) {
            VelmoraUi.paletteChanged = false
            recreate()
            return
        }
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed) refreshComposeBooks()
        }, 250L)
        if (pendingUpdateApk != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.canRequestPackageInstalls()
        ) installOrRequestPermission()
        if (hasStorageAccess() && !scanInProgress) scanLibrary()
    }

    private fun refreshComposeBooks() {
        composeBooks = MangaLibraryStore.all(this)
    }

    private fun importWithCompose(uris: List<Uri>) {
        composeImportMessage = "Preparando importação…"
        executor.execute {
            val result = runCatching {
                MangaLibraryStore.`import`(this, uris) { progress ->
                    runOnUiThread { if (!isFinishing) composeImportMessage = progress.message }
                }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                composeImportMessage = null
                result.onSuccess { item ->
                    refreshComposeBooks()
                    Toast.makeText(this, "${item.title} adicionado à biblioteca.", Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    val message = if (error is DuplicateImportException) error.message else error.message ?: "Não foi possível importar os arquivos."
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun scanLibrary(force: Boolean = false) {
        if (scanInProgress || !hasStorageAccess()) return
        val now = SystemClock.elapsedRealtime()
        if (!force && lastStorageScanAt != 0L && now - lastStorageScanAt < STORAGE_SCAN_INTERVAL_MS) return
        lastStorageScanAt = now
        scanInProgress = true
        composeScanning = true
        executor.execute {
            val result = runCatching { MangaLibraryStore.scanStorage(this) }
            runOnUiThread {
                scanInProgress = false
                composeScanning = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                refreshComposeBooks()
                result.onSuccess { count ->
                    if (count > 0) Toast.makeText(this, "$count publicação(ões) encontrada(s).", Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    Toast.makeText(this, error.message ?: "Não foi possível pesquisar o armazenamento.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    private fun hasStorageAccess(): Boolean = if (Build.VERSION.SDK_INT >= 30) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureStorageAccess(force: Boolean = false) {
        if (hasStorageAccess()) {
            scanLibrary(force = force)
            return
        }
        if (Build.VERSION.SDK_INT >= 30) {
            AlertDialog.Builder(this)
                .setTitle("Biblioteca automática")
                .setMessage("Para localizar publicações em todo o armazenamento, o Android precisa autorizar o acesso a arquivos. O Velmora usará esse acesso para encontrar e ler arquivos compatíveis, sem copiá-los.")
                .setNegativeButton("Agora não", null)
                .setPositiveButton("Continuar") { _, _ ->
                    try {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                    } catch (_: Exception) {
                        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    }
                }.show()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), REQUEST_STORAGE)
        }
    }

    private fun runStorageScan(force: Boolean = false) {
        if (scanInProgress || !hasStorageAccess()) return
        val now = SystemClock.elapsedRealtime()
        if (!force && lastStorageScanAt != 0L && now - lastStorageScanAt < STORAGE_SCAN_INTERVAL_MS) return
        lastStorageScanAt = now
        scanInProgress = true
        if (::importStatus.isInitialized) {
            importStatusText.visibility = View.GONE
            importStatus.setPadding(0, 0, 0, 0)
            importStatus.background = null
            importStatus.layoutParams = (importStatus.layoutParams as FrameLayout.LayoutParams).apply {
                width = dp(8)
                height = dp(8)
            }
            importStatus.animate().cancel()
            importStatus.visibility = View.VISIBLE
            importStatus.bringToFront()
            importStatus.alpha = 0f
            importStatus.animate().alpha(1f).setDuration(140).start()
        }
        executor.execute {
            val result = runCatching { MangaLibraryStore.scanStorage(this) }
            runOnUiThread {
                scanInProgress = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (::importStatus.isInitialized) {
                    importStatus.animate().cancel()
                    importStatus.animate()
                        .alpha(0f)
                        .scaleX(0.98f)
                        .scaleY(0.98f)
                        .setDuration(150)
                        .withEndAction {
                            importStatus.visibility = View.GONE
                            importStatus.scaleX = 1f
                            importStatus.scaleY = 1f
                        }
                        .start()
                }
                result.onSuccess { count ->
                    if (count > 0) {
                        refreshLibrary(animate = false)
                        Toast.makeText(this, "$count publicação(ões) encontrada(s).", Toast.LENGTH_LONG).show()
                    }
                }.onFailure { error ->
                    Toast.makeText(this, error.message ?: "Não foi possível pesquisar o armazenamento.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_STORAGE && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) scanLibrary(force = true)
    }

    private fun openImporter() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivityForResult(intent, REQUEST_IMPORT)
    }

    @Deprecated("Legacy result callback retained for API 23 compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_IMPORT || resultCode != RESULT_OK || data == null) return
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clip -> for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri) }
        if (uris.isEmpty()) data.data?.let(uris::add)
        if (uris.isEmpty()) return
        showImportProgress(ImportProgress("Preparando importação…"))
        executor.execute {
            try {
                val manga = MangaLibraryStore.`import`(this, uris) { progress ->
                    runOnUiThread { if (!isFinishing) showImportProgress(progress) }
                }
                runOnUiThread {
                    if (!isFinishing) {
                        importStatus.visibility = View.GONE
                        refreshLibrary(animate = true)
                        Toast.makeText(this, "${manga.title} adicionado à biblioteca.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (!isFinishing) {
                        importStatus.visibility = View.GONE
                        val message = if (error is DuplicateImportException) error.message else error.message ?: "Não foi possível importar os arquivos."
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun showImportProgress(progress: ImportProgress) {
        if (!::importStatus.isInitialized) return
        importStatus.setPadding(dp(14), dp(9), dp(16), dp(9))
        importStatus.layoutParams = (importStatus.layoutParams as FrameLayout.LayoutParams).apply {
            width = -2
            height = -2
        }
        importStatus.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setColor(Color.argb(248, Color.red(surface), Color.green(surface), Color.blue(surface)))
            setStroke(dp(1), dividerColor)
        }
        importStatusText.visibility = View.VISIBLE
        importStatus.visibility = View.VISIBLE
        importStatusText.text = if (progress.pagesProcessed > 0) {
            "${progress.message} • ${progress.pagesProcessed} páginas encontradas"
        } else progress.message
    }

    private fun openReader(manga: MangaItem) {
        if (manga.contentType == "epub") {
            startActivity(Intent(this, EpubReaderActivity::class.java).putExtra(EpubReaderActivity.EXTRA_ID, manga.id))
        } else {
            startActivity(Intent(this, ReaderActivity::class.java).putExtra(ReaderActivity.EXTRA_ID, manga.id))
        }
    }

    private fun iconButton(symbol: String, sizeSp: Int, description: String, onClick: (View) -> Unit): TextView =
        TextView(this).apply {
            text = symbol
            textSize = sizeSp.toFloat()
            gravity = Gravity.CENTER
            setTextColor(textColor)
            contentDescription = description
            isClickable = true
            isFocusable = true
            setOnClickListener {
                VelmoraUi.animatePress(this)
                onClick(this)
            }
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
        }

    private fun navItem(iconRes: Int, title: String, selected: Boolean, onClick: () -> Unit): View {
        val tint = if (selected) primary else muted
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = if (selected) VelmoraUi.pill(this@MainActivity, VelmoraUi.Raised) else null
            isClickable = true
            isFocusable = true
            contentDescription = title
            setOnClickListener {
                VelmoraUi.animatePress(this)
                onClick()
            }
        }
        box.addView(ImageView(this).apply {
            setImageResource(iconRes)
            imageTintList = android.content.res.ColorStateList.valueOf(tint)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = null
        }, LinearLayout.LayoutParams(dp(24), dp(24)))
        box.addView(VelmoraUi.text(this, title, 11, tint, bold = selected).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, 0)
        })
        return box
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(value: Int) = VelmoraUi.dp(this, value)

    companion object {
        private const val STORAGE_SCAN_INTERVAL_MS = 5 * 60 * 1000L
        private const val REQUEST_IMPORT = 4102
        private const val REQUEST_STORAGE = 4103
    }
}
