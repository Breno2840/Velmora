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
    private val screenBackground = Color.rgb(17, 18, 20)
    private val surface = Color.rgb(27, 29, 32)
    private val primary = Color.rgb(199, 169, 138)
    private val muted = Color.rgb(167, 162, 156)
    private val textColor = Color.rgb(242, 238, 233)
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
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(screenBackground) }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(12), dp(22), dp(10))
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        brand.addView(label("V E L M O R A", 13, textColor, true))
        brand.addView(label("LEITURA, NO SEU RITMO", 8, muted, true).apply { letterSpacing = 0.13f; setPadding(0, dp(4), 0, 0) })
        toolbar.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val add = TextView(this).apply {
            text = "+"; textSize = 28f; gravity = Gravity.CENTER; setTextColor(Color.rgb(24,24,22))
            background = rounded(primary, dp(16)); contentDescription = "Adicionar publicação"
            isClickable = true; isFocusable = true; setOnClickListener { openImporter() }
        }
        toolbar.addView(add, LinearLayout.LayoutParams(dp(46), dp(46)).apply { rightMargin = dp(10) })
        val settings = TextView(this).apply {
            text = "☼"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(textColor)
            background = rounded(Color.rgb(37,39,40), dp(16)); contentDescription = "Configurações"
            isClickable = true; isFocusable = true
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        }
        toolbar.addView(settings, LinearLayout.LayoutParams(dp(46), dp(46)))
        root.addView(toolbar)

        homeScroll = ScrollView(this).apply { isFillViewport = true; clipToPadding = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(18), dp(22), dp(30)) }
        content.addView(label("BIBLIOTECA PESSOAL", 10, primary, true).apply { letterSpacing = 0.19f })
        content.addView(label("Entre nas\nsuas histórias.", 35, textColor, true).apply {
            letterSpacing = -0.045f; setLineSpacing(dp(-3).toFloat(), 1f); setPadding(0, dp(9), 0, dp(8))
        })
        content.addView(label("Seus mangás, livros e quadrinhos reunidos.", 13, muted, false).apply { setPadding(0, 0, 0, dp(24)) })
        featuredContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(featuredContainer)
        statsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(16), 0, dp(4))
        }
        content.addView(statsContainer)
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(30), 0, dp(14))
        }
        heading.addView(label("Sua estante", 22, textColor, true), LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(label("ACERVO", 9, muted, true).apply { letterSpacing = 0.15f })
        content.addView(heading)
        library = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(library)
        importStatus = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(surface, dp(16)); visibility = View.GONE
        }
        importStatusText = label("Preparando importação…", 12, textColor, true)
        importStatus.addView(importStatusText)
        importStatus.addView(ProgressBar(this).apply { isIndeterminate = true }, LinearLayout.LayoutParams(-1, dp(3)).apply { topMargin = dp(9) })
        content.addView(importStatus, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        homeScroll.addView(content)
        root.addView(homeScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(18), dp(9), dp(18), dp(9)); setBackgroundColor(Color.rgb(22,23,24))
        }
        bottom.addView(navItem("▦", "Biblioteca", true).apply {
            isClickable = true; setOnClickListener { homeScroll.smoothScrollTo(0, 0) }
        }, LinearLayout.LayoutParams(0, dp(60), 1f))
        bottom.addView(navItem("◷", "Progresso", false).apply {
            isClickable = true; setOnClickListener { openStats() }
        }, LinearLayout.LayoutParams(0, dp(60), 1f))
        root.addView(bottom)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()); view.setPadding(0, bars.top, 0, bars.bottom); insets
        }
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun refreshLibrary() {
        if (!::library.isInitialized) return
        library.removeAllViews(); featuredContainer.removeAllViews()
        if (::statsContainer.isInitialized) refreshStats()
        val items = MangaLibraryStore.all(this)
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
                setPadding(dp(14),dp(14),dp(16),dp(14)); background = rounded(Color.rgb(35,38,36),dp(20))
                isClickable = true; isFocusable = true; setOnClickListener { openReader(featured) }
            }
            val cover = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(Color.rgb(48,49,45),dp(8))
                clipToOutline = true; contentDescription = "Capa de ${featured.title}"
            }
            resume.addView(cover,LinearLayout.LayoutParams(dp(82),dp(112)))
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(15),0,0,0) }
            info.addView(label("CONTINUE DE ONDE PAROU",9,primary,true).apply { letterSpacing = 0.1f })
            info.addView(label(featured.title,16,textColor,true).apply {
                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0,dp(8),0,dp(7))
            })
            val position = if (featured.contentType == "epub") "Capítulo ${featured.lastPage+1}"
                else "Página ${featured.lastPage+1} de ${featured.pageFiles.size}"
            info.addView(label(position,11,muted,false))
            info.addView(View(this).apply { background = rounded(primary,dp(3)) },
                LinearLayout.LayoutParams(dp(58),dp(3)).apply { topMargin = dp(12) })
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
        val columns = if (resources.displayMetrics.widthPixels >= dp(700)) 4 else 3
        val spacing = dp(10)
        val availableWidth = resources.displayMetrics.widthPixels - dp(52)
        val bookWidth = ((availableWidth - spacing * (columns - 1)) / columns).coerceAtLeast(dp(72))
        items.chunked(columns).forEach { rowItems ->
            val shelf = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, dp(20))
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.BOTTOM
                setPadding(dp(4), 0, dp(4), 0)
            }
            rowItems.forEachIndexed { index, item ->
                row.addView(shelfBook(item, bookWidth), LinearLayout.LayoutParams(bookWidth, -2).apply {
                    if (index < rowItems.lastIndex) rightMargin = spacing
                })
            }
            shelf.addView(row)
            shelf.addView(View(this).apply {
                background = rounded(Color.rgb(74, 57, 43), dp(4))
                elevation = dp(2).toFloat()
            }, LinearLayout.LayoutParams(-1, dp(9)).apply {
                leftMargin = dp(4)
                rightMargin = dp(4)
                topMargin = dp(9)
            })
            shelf.addView(View(this).apply {
                setBackgroundColor(Color.rgb(38, 31, 26))
            }, LinearLayout.LayoutParams(-1, dp(2)))
            library.addView(shelf)
        }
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
