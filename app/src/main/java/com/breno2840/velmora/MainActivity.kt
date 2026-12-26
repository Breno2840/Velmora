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
import com.breno2840.velmora.data.MangaItem
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ImportProgress
import com.breno2840.velmora.data.DuplicateImportException
import com.google.android.material.button.MaterialButton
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
    private lateinit var importStatus: LinearLayout
    private lateinit var importStatusText: TextView
    private lateinit var importButton: MaterialButton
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
            setPadding(dp(20), dp(10), dp(18), dp(10))
        }
        val mark = TextView(this).apply {
            text = "V"
            textSize = 19f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(24, 24, 22))
            typeface = Typeface.create("serif", Typeface.BOLD)
            background = rounded(primary, dp(13))
        }
        toolbar.addView(mark, LinearLayout.LayoutParams(dp(38), dp(38)))
        toolbar.addView(label("VELMORA", 15, textColor, true).apply {
            letterSpacing = 0.12f
            setPadding(dp(11), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        importButton = MaterialButton(this).apply {
            text = "+"
            textSize = 25f
            isAllCaps = false
            setTextColor(screenBackground)
            backgroundTintList = android.content.res.ColorStateList.valueOf(primary)
            cornerRadius = dp(14)
            contentDescription = "Adicionar publicação"
            minWidth = 0
            insetTop = 0
            insetBottom = 0
            setPadding(0, 0, 0, 0)
            setOnClickListener { openImporter() }
        }
        toolbar.addView(importButton, LinearLayout.LayoutParams(dp(42), dp(42)).apply {
            rightMargin = dp(9)
        })
        val settings = TextView(this).apply {
            text = "⋮"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            background = rounded(surface, dp(14))
            contentDescription = "Mais opções"
            isClickable = true
            isFocusable = true
            setOnClickListener { showAppSettings() }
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
            setPadding(dp(20), dp(14), dp(20), dp(26))
        }
        content.addView(label("Sua biblioteca", 27, textColor, true).apply {
            letterSpacing = -0.025f
        })
        content.addView(label("Tudo o que você lê, em um só lugar.", 13, muted, false).apply {
            setPadding(0, dp(4), 0, dp(22))
        })

        featuredContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        content.addView(featuredContainer)

        val collectionHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(27), 0, dp(12))
        }
        collectionHeader.addView(label("Sua estante", 19, textColor, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        collectionHeader.addView(label("COLEÇÃO", 9, muted, true).apply {
            letterSpacing = 0.13f
        })
        content.addView(collectionHeader)
        library = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(library)

        importStatus = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(surface, dp(14))
            visibility = View.GONE
        }
        importStatusText = label("Preparando importação…", 12, textColor, true)
        importStatus.addView(importStatusText)
        importStatus.addView(ProgressBar(this).apply { isIndeterminate = true },
            LinearLayout.LayoutParams(-1, dp(3)).apply { topMargin = dp(8) })
        content.addView(importStatus, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(14)
        })
        homeScroll.addView(content)
        root.addView(homeScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(8), dp(18), dp(8))
            setBackgroundColor(Color.rgb(24, 25, 27))
        }
        val shelfTab = TextView(this).apply {
            text = "▦   Estante"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(primary)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            background = rounded(Color.rgb(48, 43, 37), dp(18))
            isClickable = true
            setOnClickListener { homeScroll.smoothScrollTo(0, 0) }
        }
        bottomBar.addView(shelfTab, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            rightMargin = dp(7)
        })
        val exploreTab = TextView(this).apply {
            text = "⌕   Explorar aparelho"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(muted)
            isClickable = true
            isFocusable = true
            setOnClickListener { ensureStorageAccess(force = true) }
        }
        bottomBar.addView(exploreTab, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            leftMargin = dp(7)
        })
        root.addView(bottomBar)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun refreshLibrary() {
        if (!::library.isInitialized) return
        library.removeAllViews()
        if (::featuredContainer.isInitialized) featuredContainer.removeAllViews()
        val items = MangaLibraryStore.all(this)
        if (items.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(22), dp(34), dp(22), dp(34))
                background = rounded(surface, dp(20))
            }
            val symbol = label("▤", 34, primary, true).apply {
                gravity = Gravity.CENTER
            }
            empty.addView(symbol)
            empty.addView(label("Sua estante está vazia", 17, textColor, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, 0)
            })
            empty.addView(label("Adicione um livro, mangá ou quadrinho para começar.", 12, muted, false).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, dp(6), 0, 0)
            })
            library.addView(empty, LinearLayout.LayoutParams(-1, -2))
            return
        }

        val featured = items.firstOrNull { it.hasProgress } ?: items.first()
        val resume = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(14), dp(12))
            background = rounded(Color.rgb(35, 36, 37), dp(18))
            isClickable = true
            isFocusable = true
            setOnClickListener { openReader(featured) }
        }
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(Color.rgb(52, 49, 45), dp(10))
            clipToOutline = true
            contentDescription = "Capa de ${featured.title}"
        }
        resume.addView(cover, LinearLayout.LayoutParams(dp(76), dp(106)))
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
        }
        info.addView(label("RETOMAR", 9, primary, true).apply { letterSpacing = 0.12f })
        info.addView(label(featured.title, 16, textColor, true).apply {
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(7), 0, dp(5))
        })
        val position = if (featured.contentType == "epub") {
            if (featured.hasProgress) "Capítulo ${featured.lastPage + 1}" else "Livro digital"
        } else {
            val rtl = getSharedPreferences("velmora_reader_${featured.id}", MODE_PRIVATE)
                .getBoolean("direction_rtl", false)
            val current = if (rtl) featured.pageFiles.size - featured.lastPage else featured.lastPage + 1
            if (featured.hasProgress) "Página $current de ${featured.pageFiles.size}"
            else "${featured.pageFiles.size} páginas"
        }
        info.addView(label(position, 11, muted, false))
        info.addView(label("Continuar lendo  →", 12, primary, true).apply {
            setPadding(0, dp(10), 0, 0)
        })
        resume.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        featuredContainer.addView(resume)
        executor.execute {
            val bitmap = runCatching { MangaLibraryStore.loadPageBitmap(this, featured, 0, 500) }.getOrNull()
            runOnUiThread {
                if (bitmap != null && cover.parent != null && !isFinishing && !isDestroyed) cover.setImageBitmap(bitmap)
            }
        }

        library.addView(label("${items.size} PUBLICAÇÕES", 9, muted, true).apply {
            letterSpacing = 0.12f
            setPadding(0, 0, 0, dp(12))
        })
        val style = getSharedPreferences("velmora_ui", MODE_PRIVATE).getString("library_style", "covers")
        val horizontal = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            setPadding(if (style == "spines") dp(5) else 0, dp(5), dp(18), dp(5))
        }
        items.forEachIndexed { index, item ->
            if (style == "spines") {
                val spine = ShelfSpineView(this, item.title, index).apply {
                    contentDescription = "Abrir ${item.title}"
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { animateBookOpen(this, item) }
                    setOnLongClickListener { showItemDetails(item); true }
                }
                row.addView(spine, LinearLayout.LayoutParams(dp(58 + (index % 3) * 5), dp(184 + (index % 4) * 7)).apply {
                    rightMargin = dp(5)
                })
            } else {
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { animateBookOpen(this, item) }
                    setOnLongClickListener { showItemDetails(item); true }
                }
                val thumb = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded(Color.rgb(48, 45, 41), dp(10))
                    clipToOutline = true
                    contentDescription = "Capa de ${item.title}"
                    if (item.contentType == "epub") {
                        setImageResource(R.drawable.ic_velmora)
                        scaleType = ImageView.ScaleType.CENTER
                    }
                }
                tile.addView(thumb, LinearLayout.LayoutParams(dp(142), dp(194)))
                if (item.contentType != "epub" && item.pageFiles.isNotEmpty()) {
                    executor.execute {
                        val bitmap = runCatching { MangaLibraryStore.loadPageBitmap(this@MainActivity, item, 0, 550) }.getOrNull()
                        runOnUiThread {
                            if (bitmap != null && thumb.parent != null && !isFinishing && !isDestroyed) thumb.setImageBitmap(bitmap)
                        }
                    }
                }
                tile.addView(label(item.title, 13, textColor, true).apply {
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(0, dp(9), 0, 0)
                }, LinearLayout.LayoutParams(dp(142), dp(43)))
                val rtl = getSharedPreferences("velmora_reader_${item.id}", MODE_PRIVATE).getBoolean("direction_rtl", false)
                val current = if (rtl) item.pageFiles.size - item.lastPage else item.lastPage + 1
                val status = when {
                    item.contentType == "epub" && item.hasProgress -> "Cap. ${item.lastPage + 1}"
                    item.contentType == "epub" -> "EPUB"
                    item.hasProgress -> "Página $current"
                    else -> "${item.pageFiles.size} páginas"
                }
                tile.addView(label(status, 10, muted, false).apply { setPadding(0, dp(4), 0, 0) })
                row.addView(tile, LinearLayout.LayoutParams(dp(142), -2).apply { rightMargin = dp(16) })
            }
        }
        horizontal.addView(row)
        library.addView(horizontal, LinearLayout.LayoutParams(-1, -2))
        if (style == "spines") {
            val shelf = View(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.rgb(111,79,56), Color.rgb(58,42,32), Color.rgb(32,26,23)))
                    .apply { cornerRadius = dp(3).toFloat() }
                elevation = dp(3).toFloat()
            }
            library.addView(shelf, LinearLayout.LayoutParams(-1, dp(10)))
        }
    }

    private fun showAppSettings() {
        val enabled = getSharedPreferences("velmora_ui", MODE_PRIVATE).getBoolean("book_open_animation", true)
        AlertDialog.Builder(this)
            .setTitle("Configurações do Velmora")
            .setItems(arrayOf(
                "Aparência da biblioteca",
                "Animação ao abrir: ${if (enabled) "ativada" else "desativada"}",
                "Verificar atualizações",
                "Sobre o Velmora"
            )) { _, which ->
                when (which) {
                    0 -> showLibraryStyleSettings()
                    1 -> {
                        getSharedPreferences("velmora_ui", MODE_PRIVATE).edit().putBoolean("book_open_animation", !enabled).apply()
                        Toast.makeText(this, if (!enabled) "Animação ativada." else "Animação desativada.", Toast.LENGTH_SHORT).show()
                    }
                    2 -> checkForUpdates(silent = false)
                    3 -> startActivity(Intent(this, AboutActivity::class.java))
                }
            }.show()
    }

    private fun showLibraryStyleSettings() {
        val prefs = getSharedPreferences("velmora_ui", MODE_PRIVATE)
        val selected = if (prefs.getString("library_style", "covers") == "spines") 0 else 1
        AlertDialog.Builder(this)
            .setTitle("Estilo da estante")
            .setSingleChoiceItems(arrayOf("Livros pela lombada", "Capas de frente"), selected) { dialog, which ->
                prefs.edit().putString("library_style", if (which == 0) "spines" else "covers").apply()
                dialog.dismiss()
                refreshLibrary()
            }
            .setNegativeButton("Cancelar", null)
            .show()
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
            "Nome: ${source.name}\\nFormato: ${source.extension.uppercase().ifBlank { "desconhecido" }}\\nPáginas encontradas: ${item.pageFiles.size}\\n\\nCaminho completo:\\n${item.sourcePath}"
        } else "Este título foi importado para o armazenamento privado do Velmora."
        AlertDialog.Builder(this)
            .setTitle(if (item.sourcePath.isNotBlank()) "Localização do arquivo" else "Arquivo importado")
            .setMessage(message)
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
            val result = runCatching { MangaLibraryStore.scanStorage(this) }
            runOnUiThread {
                scanInProgress = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (::importStatus.isInitialized) importStatus.visibility = View.GONE
                refreshLibrary()
                result.onSuccess { count ->
                    if (count > 0) Toast.makeText(this, "$count publicação(ões) encontrada(s), sem copiar os arquivos.", Toast.LENGTH_LONG).show()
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
        importButton.isEnabled = false
        showImportProgress(ImportProgress("Preparando importação…"))
        executor.execute {
            try {
                val manga = MangaLibraryStore.`import`(this, uris) { progress ->
                    runOnUiThread { if (!isFinishing) showImportProgress(progress) }
                }
                runOnUiThread {
                    if (!isFinishing) {
                        importButton.isEnabled = true
                        importStatus.visibility = View.GONE
                        refreshLibrary()
                        Toast.makeText(this, "${manga.title} adicionado à biblioteca.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (!isFinishing) {
                        importButton.isEnabled = true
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
        box.addView(label(symbol, 19, if (selected) primary else muted, true).apply { gravity = Gravity.CENTER })
        box.addView(label(title, 10, if (selected) textColor else muted, selected).apply { gravity = Gravity.CENTER })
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
