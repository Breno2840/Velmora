package com.breno2840.velmora

import android.app.Activity
import android.app.AlertDialog
import android.app.ProgressDialog
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.content.Intent
import android.graphics.Color
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.HorizontalScrollView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import com.breno2840.velmora.data.AchievementStore
import com.breno2840.velmora.data.MangaItem
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ImportProgress
import com.breno2840.velmora.data.DuplicateImportException
import com.breno2840.velmora.data.ReadingTracker
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val screenBackground = Color.rgb(8, 8, 9)
    private val surface = Color.rgb(19, 19, 21)
    private val primary = Color.rgb(198, 169, 119)
    private val muted = Color.rgb(151, 149, 145)
    private val textColor = Color.rgb(244, 241, 235)
    private var selectedCategory = "Todos"
    private lateinit var categoryContainer: LinearLayout
    private lateinit var categoryScroll: HorizontalScrollView
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var library: LinearLayout
    private lateinit var featuredContainer: LinearLayout
    private lateinit var statsContainer: LinearLayout
    private lateinit var importStatus: LinearLayout
    private lateinit var importStatusText: TextView
    private var pendingUpdateApk: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = screenBackground
        window.navigationBarColor = surface
        setContentView(buildHome())
        refreshLibrary()
        window.decorView.postDelayed({ ensureStorageAccess() }, 700)
        window.decorView.postDelayed({ checkForUpdates(silent = true) }, 1800)
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private lateinit var homeScroll: ScrollView
    private lateinit var collectionAnchor: LinearLayout

    private fun buildHome(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(screenBackground)
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(12), dp(22), dp(8))
        }
        val brand = TextView(this).apply {
            text = "VELMORA"
            textSize = 19f
            letterSpacing = 0.16f
            setTextColor(textColor)
            typeface = Typeface.create("serif", Typeface.BOLD)
        }
        toolbar.addView(brand, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            gravity = Gravity.CENTER_VERTICAL
        })
        val add = TextView(this).apply {
            text = "+"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(primary)
            background = rounded(Color.rgb(25, 25, 26), dp(15))
            contentDescription = "Adicionar publicação"
            isClickable = true
            isFocusable = true
            setOnClickListener { openImporter() }
        }
        toolbar.addView(add, LinearLayout.LayoutParams(dp(42), dp(42)).apply {
            rightMargin = dp(9)
        })
        val settings = TextView(this).apply {
            text = "⋯"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            background = rounded(Color.rgb(25, 25, 26), dp(15))
            contentDescription = "Configurações"
            isClickable = true
            isFocusable = true
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        }
        toolbar.addView(settings, LinearLayout.LayoutParams(dp(42), dp(42)))
        root.addView(toolbar)

        homeScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, dp(30))
        }
        val intro = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), 0, dp(22), dp(14))
        }
        intro.addView(label("SUA BIBLIOTECA", 9, primary, true).apply {
            letterSpacing = 0.2f
        })
        intro.addView(label("Histórias que ficam.", 30, textColor, true).apply {
            typeface = Typeface.create("serif", Typeface.NORMAL)
            letterSpacing = -0.025f
            setPadding(0, dp(5), 0, dp(2))
        })
        intro.addView(label("Livros, mangás e quadrinhos em um só lugar.", 12, muted, false))
        content.addView(intro)

        categoryScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
        }
        categoryContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(3), dp(22), dp(17))
        }
        categoryScroll.addView(categoryContainer)
        content.addView(categoryScroll)
        buildCategoryTabs()

        featuredContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), 0, dp(22), 0)
        }
        content.addView(featuredContainer)

        statsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(22), dp(17), dp(22), dp(4))
        }
        content.addView(statsContainer)

        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(27), dp(22), dp(13))
        }
        heading.addView(label("Sua coleção", 23, textColor, true).apply {
            typeface = Typeface.create("serif", Typeface.NORMAL)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(label("CAPAS", 8, muted, true).apply {
            letterSpacing = 0.18f
        })
        content.addView(heading)

        library = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(library)

        importStatus = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(surface, dp(15))
            visibility = View.GONE
        }
        importStatusText = label("Preparando importação…", 12, textColor, true)
        importStatus.addView(importStatusText)
        importStatus.addView(ProgressBar(this).apply { isIndeterminate = true },
            LinearLayout.LayoutParams(-1, dp(3)).apply { topMargin = dp(9) })
        content.addView(importStatus, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(22), dp(16), dp(22), 0)
        })

        homeScroll.addView(content)
        root.addView(homeScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(7), dp(18), dp(7))
            setBackgroundColor(Color.rgb(13, 13, 14))
        }
        bottom.addView(navItem("▦", "Biblioteca", true).apply {
            isClickable = true
            setOnClickListener { homeScroll.smoothScrollTo(0, 0) }
        }, LinearLayout.LayoutParams(0, dp(56), 1f))
        bottom.addView(navItem("◷", "Progresso", false).apply {
            isClickable = true
            setOnClickListener { openStats() }
        }, LinearLayout.LayoutParams(0, dp(56), 1f))
        root.addView(bottom)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun buildCategoryTabs() {
        if (!::categoryContainer.isInitialized) return
        categoryContainer.removeAllViews()
        listOf("Todos", "Livros", "Quadrinhos", "Em andamento").forEachIndexed { index, category ->
            val selected = selectedCategory == category
            val chip = TextView(this).apply {
                text = category
                textSize = 10f
                letterSpacing = 0.01f
                gravity = Gravity.CENTER
                setTextColor(if (selected) Color.rgb(12, 12, 12) else muted)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(if (selected) primary else Color.rgb(23, 23, 24), dp(22))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (selectedCategory != category) {
                        selectedCategory = category
                        buildCategoryTabs()
                        refreshLibrary()
                    }
                }
            }
            categoryContainer.addView(chip, LinearLayout.LayoutParams(-2, dp(36)).apply {
                if (index > 0) leftMargin = dp(8)
            })
        }
    }

    private fun refreshLibrary() {
        if (!::library.isInitialized) return
        library.removeAllViews(); featuredContainer.removeAllViews()
        if (::statsContainer.isInitialized) refreshStats()
        val allItems = MangaLibraryStore.all(this)
        val items = allItems.filter { item ->
            when (selectedCategory) {
                "Livros" -> item.contentType == "epub"
                "Quadrinhos" -> item.contentType != "epub"
                "Em andamento" -> item.hasProgress
                else -> true
            }
        }
        if (items.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(22), dp(32), dp(22), dp(30)); background = rounded(Color.rgb(29,31,31), dp(22))
            }
            empty.addView(label("✧", 34, primary, true).apply { gravity = Gravity.CENTER })
            empty.addView(label("Sua próxima história começa aqui", 17, textColor, true).apply {
                gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setPadding(0, dp(13), 0, dp(7))
            })
            empty.addView(label("Adicione um mangá, livro ou quadrinho para montar sua coleção.", 12, muted, false).apply {
                gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
            })
            empty.addView(TextView(this).apply {
                text = "＋  ADICIONAR PUBLICAÇÃO"; textSize = 10f; letterSpacing = 0.08f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(24,24,22)); background = rounded(primary, dp(14)); setPadding(dp(18),dp(13),dp(18),dp(13))
                isClickable = true; setOnClickListener { openImporter() }
            }, LinearLayout.LayoutParams(-2,-2).apply { topMargin = dp(20) })
            library.addView(empty); return
        }
        val featured = items.firstOrNull { it.hasProgress }
        if (featured != null) {
            val resume = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(15),dp(15),dp(16),dp(15)); background = rounded(Color.rgb(20,20,21),dp(18))
                isClickable = true; isFocusable = true; setOnClickListener { openReader(featured) }
            }
            val cover = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(Color.rgb(48,49,45),dp(8))
                clipToOutline = true; contentDescription = "Capa de ${featured.title}"
            }
            resume.addView(cover,LinearLayout.LayoutParams(dp(96),dp(136)))
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(15),0,0,0) }
            info.addView(label("CONTINUAR LENDO",9,primary,true).apply { letterSpacing = 0.16f })
            info.addView(label(featured.title,18,textColor,true).apply {
                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0,dp(8),0,dp(7))
            })
            val position = if (featured.contentType == "epub") "Capítulo ${featured.lastPage+1}"
                else "Página ${featured.lastPage+1} de ${featured.pageFiles.size}"
            info.addView(label(position,11,muted,false))
            val totalProgress = if (featured.contentType == "epub") featured.contentCount else featured.pageFiles.size
            val progressValue = if (totalProgress > 0) ((featured.lastPage + 1f) / totalProgress).coerceIn(0f, 1f) else 0f
            val progressTrack = android.widget.FrameLayout(this).apply {
                background = rounded(Color.rgb(57, 54, 48), dp(3))
                addView(View(this@MainActivity).apply {
                    background = rounded(primary, dp(3))
                }, android.widget.FrameLayout.LayoutParams((dp(132) * progressValue).toInt().coerceAtLeast(dp(3)), dp(3), Gravity.START))
            }
            info.addView(progressTrack, LinearLayout.LayoutParams(dp(132), dp(3)).apply { topMargin = dp(13) })
            resume.addView(info,LinearLayout.LayoutParams(0,-2,1f)); featuredContainer.addView(resume)
            executor.execute {
                val bitmap = runCatching { MangaLibraryStore.loadPageBitmap(this,featured,0,500) }.getOrNull()
                runOnUiThread { if(bitmap!=null && cover.parent!=null && !isFinishing && !isDestroyed) cover.setImageBitmap(bitmap) }
            }
        }
        library.addView(label("${items.size} LIVROS NA ESTANTE",10,muted,true).apply {
            letterSpacing = 0.13f; setPadding(0,0,0,dp(13))
        })
        val style = getSharedPreferences("velmora_ui",MODE_PRIVATE).getString("library_style","covers")
        if (style == "spines") {
            items.forEachIndexed { index,item ->
                val entry = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10),dp(9),dp(14),dp(9)); background = rounded(Color.rgb(29,31,31),dp(15))
                    isClickable = true; isFocusable = true; setOnClickListener { animateBookOpen(this,item) }
                    setOnLongClickListener { showItemDetails(item); true }
                }
                entry.addView(ShelfSpineView(this,item.title,index),LinearLayout.LayoutParams(dp(42),dp(86)))
                val meta = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(13),0,0,0) }
                meta.addView(label(item.title,14,textColor,true).apply { maxLines=2; ellipsize=android.text.TextUtils.TruncateAt.END })
                meta.addView(label(if(item.contentType=="epub") "Livro digital" else "${item.pageFiles.size} páginas",11,muted,false).apply { setPadding(0,dp(6),0,0) })
                entry.addView(meta,LinearLayout.LayoutParams(0,-2,1f))
                library.addView(entry,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(9) })
            }
            return
        }
        if (style == "list") {
            buildListShelf(items)
            return
        }
        buildCoverShelf(items)
    }

    private fun buildListShelf(items: List<MangaItem>) {
        items.forEach { item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(11), dp(8), dp(11))
                background = rounded(Color.rgb(25, 27, 29), dp(14))
                isClickable = true
                isFocusable = true
                setOnClickListener { animateBookOpen(this, item) }
                setOnLongClickListener { showItemDetails(item); true }
            }
            val cover = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(Color.rgb(48, 46, 40), dp(6))
                clipToOutline = true
                contentDescription = "Capa de ${item.title}"
            }
            row.addView(cover, LinearLayout.LayoutParams(dp(70), dp(100)))
            if (item.contentType == "epub") {
                cover.setImageResource(R.drawable.ic_velmora)
                cover.scaleType = ImageView.ScaleType.CENTER_INSIDE
            } else {
                executor.execute {
                    val bitmap = runCatching {
                        MangaLibraryStore.loadPageBitmap(this@MainActivity, item, 0, 500)
                    }.getOrNull()
                    runOnUiThread {
                        if (bitmap != null && cover.parent != null && !isFinishing && !isDestroyed) {
                            cover.setImageBitmap(bitmap)
                        }
                    }
                }
            }

            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(13), 0, dp(4), 0)
            }
            info.addView(label(item.title, 15, textColor, true).apply {
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            val total = if (item.contentType == "epub") item.contentCount else item.pageFiles.size
            val position = when {
                !item.hasProgress -> "Não lido"
                item.contentType == "epub" -> "Capítulo ${item.lastPage + 1} de ${total.coerceAtLeast(1)}"
                else -> "Página ${item.lastPage + 1} de ${total.coerceAtLeast(1)}"
            }
            info.addView(label(
                if (item.contentType == "epub") "Livro digital" else "${total} páginas",
                11, muted, false
            ).apply { setPadding(0, dp(5), 0, 0) })
            if (item.hasProgress && total > 0) {
                val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100
                    this.progress = (((item.lastPage + 1).toFloat() / total) * 100).toInt().coerceIn(0, 100)
                    progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(232, 190, 66))
                    progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(65, 65, 65))
                }
                info.addView(progress, LinearLayout.LayoutParams(-1, dp(4)).apply {
                    topMargin = dp(10)
                })
            }
            info.addView(label(position, 11, muted, false).apply {
                setPadding(0, dp(7), 0, 0)
            })
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(TextView(this).apply {
                text = "⋮"
                textSize = 22f
                gravity = Gravity.CENTER
                setTextColor(muted)
                setOnClickListener { showItemDetails(item) }
            }, LinearLayout.LayoutParams(dp(28), dp(48)))
            library.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            })
        }
    }

    private fun buildCoverShelf(items: List<MangaItem>) {
        val horizontal = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            setPadding(dp(22), 0, dp(22), dp(8))
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }
        items.forEachIndexed { index, item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                isClickable = true
                isFocusable = true
                setOnClickListener { animateBookOpen(this, item) }
                setOnLongClickListener { showItemDetails(item); true }
            }
            val coverFrame = android.widget.FrameLayout(this).apply {
                background = rounded(Color.rgb(26, 26, 27), dp(8))
                clipToOutline = true
            }
            val cover = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "Capa de ${item.title}"
            }
            coverFrame.addView(cover, android.widget.FrameLayout.LayoutParams(-1, -1))
            if (item.contentType == "epub") {
                cover.setImageResource(R.drawable.ic_velmora)
                cover.scaleType = ImageView.ScaleType.CENTER_INSIDE
                cover.setPadding(dp(34), dp(44), dp(34), dp(44))
                cover.setBackgroundColor(Color.rgb(44, 39, 32))
            } else if (item.pageFiles.isNotEmpty()) {
                executor.execute {
                    val bitmap = runCatching {
                        MangaLibraryStore.loadPageBitmap(this@MainActivity, item, 0, 760)
                    }.getOrNull()
                    runOnUiThread {
                        if (bitmap != null && cover.parent != null && !isFinishing && !isDestroyed) {
                            cover.setImageBitmap(bitmap)
                        }
                    }
                }
            }
            card.addView(coverFrame, LinearLayout.LayoutParams(dp(154), dp(224)))
            card.addView(label(item.title, 13, textColor, true).apply {
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(1), dp(10), dp(1), 0)
            }, LinearLayout.LayoutParams(dp(154), dp(48)))
            val total = if (item.contentType == "epub") item.contentCount else item.pageFiles.size
            val progress = if (item.hasProgress && total > 0) {
                ((item.lastPage + 1f) / total).coerceIn(0f, 1f)
            } else 0f
            val track = android.widget.FrameLayout(this).apply {
                background = rounded(Color.rgb(48, 47, 45), dp(2))
                addView(View(this@MainActivity).apply {
                    background = rounded(primary, dp(2))
                }, android.widget.FrameLayout.LayoutParams((dp(154) * progress).toInt(), dp(3), Gravity.START))
            }
            card.addView(track, LinearLayout.LayoutParams(dp(154), dp(3)).apply {
                topMargin = dp(3)
            })
            val status = when {
                !item.hasProgress -> if (item.contentType == "epub") "Não iniciado" else "${total} páginas"
                item.contentType == "epub" -> "Capítulo ${item.lastPage + 1} de ${total.coerceAtLeast(1)}"
                else -> "Página ${item.lastPage + 1} de ${total.coerceAtLeast(1)}"
            }
            card.addView(label(status, 10, muted, false).apply {
                setPadding(dp(1), dp(6), dp(1), 0)
            })
            row.addView(card, LinearLayout.LayoutParams(dp(154), -2).apply {
                if (index < items.lastIndex) rightMargin = dp(14)
            })
        }
        horizontal.addView(row)
        library.addView(horizontal, LinearLayout.LayoutParams(-1, -2))
    }

    private fun shelfBook(item: MangaItem, bookWidth: Int): View {
        val book = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener { animateBookOpen(this, item) }
            setOnLongClickListener { showItemDetails(item); true }
        }
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(Color.rgb(43, 45, 43), dp(7))
            clipToOutline = true
            contentDescription = "Capa de ${item.title}"
        }
        book.addView(cover, LinearLayout.LayoutParams(-1, (bookWidth * 1.45).toInt()))
        if (item.contentType == "epub") {
            cover.setBackgroundColor(Color.rgb(66, 61, 53))
            cover.setImageResource(R.drawable.ic_velmora)
            cover.scaleType = ImageView.ScaleType.CENTER_INSIDE
        } else if (item.pageFiles.isNotEmpty()) {
            executor.execute {
                val bitmap = runCatching {
                    MangaLibraryStore.loadPageBitmap(this@MainActivity, item, 0, 620)
                }.getOrNull()
                runOnUiThread {
                    if (bitmap != null && cover.parent != null && !isFinishing && !isDestroyed) {
                        cover.setImageBitmap(bitmap)
                    }
                }
            }
        }
        book.addView(label(item.title, 13, textColor, true).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(-1, dp(40)).apply { topMargin = dp(8) })
        val status = if (item.contentType == "epub") "EPUB"
            else if (item.hasProgress) "${item.lastPage + 1}/${item.pageFiles.size}"
            else "${item.pageFiles.size} págs."
        book.addView(label(status, 10, muted, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, 0)
        })
        return book
    }

    private fun refreshStats() {
        statsContainer.removeAllViews()
        val achievements = AchievementStore.all(this)
        val unlocked = achievements.count { it.unlocked }
        val cards = listOf(
            Triple("TEMPO", ReadingTracker.formatDuration(ReadingTracker.totalTime(this)), "◷"),
            Triple("ACERVO", MangaLibraryStore.all(this).size.toString(), "▤"),
            Triple("CONQUISTAS", "$unlocked/${achievements.size}", "✓")
        )
        cards.forEachIndexed { index, (title, value, symbol) ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = rounded(Color.rgb(29, 31, 33), dp(16))
                isClickable = true
                isFocusable = true
                setOnClickListener { openStats() }
            }
            card.addView(label("$symbol  $title", 8, primary, true).apply { letterSpacing = 0.08f })
            card.addView(label(value, 18, textColor, true).apply { setPadding(0, dp(7), 0, 0) })
            statsContainer.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (index < 2) rightMargin = dp(10)
            })
        }
    }

    private fun openStats() {
        startActivity(Intent(this, ReadingStatsActivity::class.java))
    }

    private fun animateBookOpen(view: View, item: MangaItem) {
        val enabled = getSharedPreferences("velmora_ui", MODE_PRIVATE).getBoolean("book_open_animation", true)
        if (!enabled) { openReader(item); return }
        view.animate().cancel()
        view.cameraDistance = 12000f * resources.displayMetrics.density
        view.animate().scaleX(1.06f).scaleY(1.04f).translationY(-dp(7).toFloat())
            .setDuration(100).withEndAction {
                view.animate().rotationY(-62f).alpha(0.72f).setDuration(170).withEndAction {
                    openReader(item)
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                }.start()
            }.start()
    }

    private fun showItemDetails(item: MangaItem) {
        val message = if (item.sourcePath.isNotBlank()) {
            val source = File(item.sourcePath)
            "Nome: ${source.name}\nFormato: ${source.extension.uppercase().ifBlank { "desconhecido" }}\nPáginas encontradas: ${item.pageFiles.size}\n\nCaminho completo:\n${item.sourcePath}"
        } else "Este título foi importado para o armazenamento privado do Velmora."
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
                    startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:$packageName")))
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
        if (::library.isInitialized) refreshLibrary()
        if (pendingUpdateApk != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.canRequestPackageInstalls()) {
            installOrRequestPermission()
        }
        if (hasStorageAccess() && !scanInProgress) runStorageScan()
    }

    private var scanInProgress = false
    private var hasShownScanSummary = false
    private fun hasStorageAccess(): Boolean = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun ensureStorageAccess(force: Boolean = false) {
        if (hasStorageAccess()) { runStorageScan(); return }
        if (Build.VERSION.SDK_INT >= 30) {
            AlertDialog.Builder(this).setTitle("Biblioteca automática")
                .setMessage("Para localizar publicações em todo o armazenamento, o Android precisa autorizar o acesso a arquivos. O Velmora usará esse acesso para encontrar e ler arquivos compatíveis, sem copiá-los para a biblioteca.")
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

    private fun runStorageScan() {
        if (scanInProgress || !hasStorageAccess()) return
        scanInProgress = true
        if (::importStatus.isInitialized) {
            importStatus.visibility = View.VISIBLE
            importStatusText.text = "Procurando publicações no dispositivo…"
        }
        executor.execute {
            val result = runCatching { MangaLibraryStore.scanStorageDetailed(this) }
            runOnUiThread {
                scanInProgress = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (::importStatus.isInitialized) importStatus.visibility = View.GONE
                refreshLibrary()
                result.onSuccess { summary ->
                    if (!hasShownScanSummary && (summary.added > 0 || summary.rejectedEpub > 0 || summary.rejectedArchives > 0)) {
                        hasShownScanSummary = true
                        val skipped = summary.rejectedEpub + summary.rejectedArchives
                        if (skipped > 0) {
                            val details = summary.failureDetails.take(8).joinToString("\n")
                            val message = buildString {
                                append("${summary.added} publicação(ões) adicionada(s).\n")
                                append("${skipped} arquivo(s) reconhecido(s), mas não indexado(s).")
                                if (details.isNotBlank()) append("\n\nDetalhes:\n$details")
                                if (summary.failureDetails.size > 8) append("\n… e mais ${summary.failureDetails.size - 8} falha(s).")
                                append("\n\nVocê ainda pode tentar importar esses arquivos manualmente.")
                            }
                            AlertDialog.Builder(this)
                                .setTitle("Alguns arquivos não apareceram")
                                .setMessage(message)
                                .setPositiveButton("Entendi", null)
                                .show()
                        } else if (summary.added > 0) {
                            Toast.makeText(this, "${summary.added} publicação(ões) encontrada(s).", Toast.LENGTH_LONG).show()
                        }
                    }
                }.onFailure { error ->
                    Toast.makeText(this, error.message ?: "Não foi possível pesquisar o armazenamento.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_STORAGE && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) runStorageScan()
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
                        refreshLibrary()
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
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius.toFloat()
    }
    private fun navItem(symbol: String, title: String, selected: Boolean): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        box.addView(label(symbol, 22, if (selected) primary else muted, true).apply { gravity = Gravity.CENTER })
        box.addView(label(title, 12, if (selected) textColor else muted, selected).apply { gravity = Gravity.CENTER })
        return box
    }
    private fun label(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        includeFontPadding = false
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object { private const val REQUEST_IMPORT = 4102; private const val REQUEST_STORAGE = 4103 }
}
