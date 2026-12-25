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
        homeScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(28))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandMark = TextView(this).apply {
            text = "V"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(screenBackground)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = rounded(primary, dp(13))
        }
        header.addView(brandMark, LinearLayout.LayoutParams(dp(38), dp(38)))
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), 0, 0, 0)
            addView(label("VELMORA", 16, textColor, true))
            addView(label("SUA BIBLIOTECA DIGITAL", 9, muted, true).apply { letterSpacing = 0.08f })
        }
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val settingsButton = TextView(this).apply {
            text = "⋯"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            background = rounded(surface, dp(14))
            contentDescription = "Ajustes"
            setOnClickListener { showAppSettings() }
        }
        header.addView(settingsButton, LinearLayout.LayoutParams(dp(44), dp(44)))
        column.addView(header)

        column.addView(label("Um mundo de histórias.\nSempre ao seu alcance.", 29, textColor, true).apply {
            letterSpacing = -0.035f
            setPadding(0, dp(30), 0, dp(7))
        })
        column.addView(label("Leia no seu ritmo, até mesmo sem internet.", 13, muted, false))

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(19), dp(20), dp(19))
            background = rounded(Color.rgb(39, 40, 39), dp(22))
        }
        val heroTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heroTop.addView(label("SUA ESTANTE, DO SEU JEITO", 10, primary, true), LinearLayout.LayoutParams(0, -2, 1f))
        heroTop.addView(label("✦  OFFLINE", 10, muted, true))
        hero.addView(heroTop)
        hero.addView(label("Cada página no\nseu próprio tempo.", 22, textColor, true).apply {
            setPadding(0, dp(15), 0, dp(6)); letterSpacing = -0.02f
        })
        hero.addView(label("Mangás, quadrinhos e livros reunidos em um só lugar.", 12, muted, false))
        val heroActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(17), 0, 0)
        }
        val addAction = MaterialButton(this).apply {
            text = "＋  Adicionar"
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.rgb(28, 27, 24))
            backgroundTintList = android.content.res.ColorStateList.valueOf(primary)
            cornerRadius = dp(13)
            setOnClickListener { openImporter() }
        }
        heroActions.addView(addAction, LinearLayout.LayoutParams(0, dp(48), 1f))
        val scanAction = TextView(this).apply {
            text = "Buscar no aparelho"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            background = rounded(Color.rgb(54, 55, 53), dp(13))
            setOnClickListener { ensureStorageAccess(force = true) }
        }
        heroActions.addView(scanAction, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(9) })
        hero.addView(heroActions)
        column.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(25) })

        importStatus = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(13), dp(16), dp(13))
            background = rounded(surface, dp(15))
            visibility = View.GONE
        }
        importStatusText = label("Preparando importação…", 13, textColor, true)
        importStatus.addView(importStatusText)
        importStatus.addView(ProgressBar(this).apply { isIndeterminate = true },
            LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(10) })
        column.addView(importStatus, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        collectionAnchor = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val collectionHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(30), 0, dp(13))
        }
        collectionHeader.addView(label("Minha biblioteca", 20, textColor, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        collectionHeader.addView(label("COLEÇÃO", 9, primary, true).apply { letterSpacing = 0.12f })
        collectionAnchor.addView(collectionHeader)
        library = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        collectionAnchor.addView(library)
        column.addView(collectionAnchor)

        column.addView(label("Sua leitura acompanha você", 17, textColor, true).apply {
            setPadding(0, dp(27), 0, dp(7))
        })
        column.addView(label("O progresso fica salvo no dispositivo. Seus arquivos continuam onde estão.", 12, muted, false))
        homeScroll.addView(column)
        root.addView(homeScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(7), dp(14), dp(7))
            setBackgroundColor(surface)
        }
        nav.addView(navItem("⌂", "Início", true).apply {
            setOnClickListener { homeScroll.smoothScrollTo(0, 0) }
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        nav.addView(navItem("▤", "Biblioteca", false).apply {
            setOnClickListener { homeScroll.post { homeScroll.smoothScrollTo(0, collectionAnchor.top) } }
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        nav.addView(navItem("⚙", "Ajustes", false).apply {
            setOnClickListener { showAppSettings() }
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(nav)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.setPadding(0, bars.top, 0, 0)
            nav.setPadding(dp(14), dp(7), dp(14), bars.bottom + dp(7))
            insets
        }
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun refreshLibrary() {
        if (!::library.isInitialized) return
        library.removeAllViews()
        val items = MangaLibraryStore.all(this)
        if (items.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(28), dp(20), dp(28))
                background = rounded(surface, dp(20))
            }
            empty.addView(label("▤", 30, primary, true).apply { gravity = Gravity.CENTER })
            empty.addView(label("Sua estante está vazia", 17, textColor, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(6))
            })
            empty.addView(label("Adicione um livro, mangá ou quadrinho para começar.", 12, muted, false).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
            })
            library.addView(empty, LinearLayout.LayoutParams(-1, -2))
            return
        }

        val count = label("${items.size} PUBLICAÇÕES", 10, muted, true).apply {
            letterSpacing = 0.1f
            setPadding(0, 0, 0, dp(12))
        }
        library.addView(count)
        val horizontal = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, dp(18), dp(8))
        }
        items.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(9), dp(9), dp(9), dp(11))
                background = rounded(surface, dp(18))
                isClickable = true
                isFocusable = true
                setOnClickListener { openReader(item) }
                setOnLongClickListener {
                    val message = if (item.sourcePath.isNotBlank()) {
                        val source = File(item.sourcePath)
                        "Nome: ${source.name}\nFormato: ${source.extension.uppercase().ifBlank { "desconhecido" }}\nPáginas encontradas: ${item.pageFiles.size}\n\nCaminho completo:\n${item.sourcePath}"
                    } else "Este título foi importado para o armazenamento privado do Velmora."
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(if (item.sourcePath.isNotBlank()) "Localização do arquivo" else "Arquivo importado")
                        .setMessage(message)
                        .setPositiveButton("Fechar", null)
                        .show()
                    true
                }
            }
            val cover = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(Color.rgb(48, 45, 41), dp(12))
                clipToOutline = true
                contentDescription = "Capa de ${item.title}"
                if (item.pageFiles.isNotEmpty()) {
                    val targetCover = this
                    executor.execute {
                        val bitmap = runCatching {
                            MangaLibraryStore.loadPageBitmap(this@MainActivity, item, 0, 900)
                        }.getOrNull()
                        runOnUiThread {
                            if (bitmap != null && targetCover.parent != null && !isFinishing && !isDestroyed) {
                                targetCover.setImageBitmap(bitmap)
                            }
                        }
                    }
                }
            }
            if (item.contentType == "epub") {
                cover.setBackgroundColor(Color.rgb(66, 58, 50))
                cover.setImageResource(R.drawable.ic_velmora)
                cover.scaleType = ImageView.ScaleType.CENTER
            }
            card.addView(cover, LinearLayout.LayoutParams(dp(164), dp(220)))
            card.addView(label(item.title, 14, textColor, true).apply {
                maxLines = 2
                setPadding(dp(2), dp(10), dp(2), 0)
            }, LinearLayout.LayoutParams(dp(164), dp(46)))
            val rtl = getSharedPreferences("velmora_reader_${item.id}", MODE_PRIVATE)
                .getBoolean("direction_rtl", false)
            val currentPage = if (rtl) item.pageFiles.size - item.lastPage else item.lastPage + 1
            val status = when {
                item.contentType == "epub" && item.hasProgress -> "Continuar • capítulo ${item.lastPage + 1}"
                item.contentType == "epub" -> "Livro digital"
                item.hasProgress -> "Continuar • pág. $currentPage"
                else -> "${item.pageFiles.size} páginas"
            }
            card.addView(label(status, 11, primary, true).apply {
                setPadding(dp(2), dp(5), dp(2), 0)
                maxLines = 1
            })
            row.addView(card, LinearLayout.LayoutParams(dp(182), -2).apply {
                rightMargin = dp(12)
            })
        }
        horizontal.addView(row)
        library.addView(horizontal, LinearLayout.LayoutParams(-1, -2))
        library.addView(label("Toque em uma capa para abrir sua leitura.", 11, muted, false).apply {
            setPadding(0, dp(5), 0, 0)
        })
    }

    private fun showAppSettings() {
        AlertDialog.Builder(this)
            .setTitle("Velmora")
            .setItems(arrayOf("Verificar atualizações", "Sobre o aplicativo")) { _, which ->
                if (which == 0) checkForUpdates(silent = false)
                else AlertDialog.Builder(this)
                    .setTitle("Velmora")
                    .setMessage("Biblioteca e leitor digital offline.\n\nVersão ${BuildConfig.VERSION_NAME}")
                    .setPositiveButton("Fechar", null)
                    .show()
            }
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
