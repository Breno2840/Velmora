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

    private fun buildHome(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(screenBackground) }
        val content = ScrollView(this).apply { isFillViewport = true; clipToPadding = false }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(24))
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(label("VELMORA", 18, textColor, true), LinearLayout.LayoutParams(0, dp(42), 1f))
        top.addView(label("BIBLIOTECA", 10, muted, true))
        column.addView(top)
        column.addView(label("Sua biblioteca,\nno seu ritmo.", 30, textColor, true).apply {
            setPadding(0, dp(26), 0, dp(8)); letterSpacing = -0.035f
        })
        column.addView(label("Livros, mangás e quadrinhos em um só lugar.", 13, muted, false))
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(30), 0, dp(14))
        }
        section.addView(label("SUA COLEÇÃO", 11, muted, true).apply { letterSpacing = 0.14f },
            LinearLayout.LayoutParams(0, -2, 1f))
        section.addView(label("OFFLINE • NO SEU DISPOSITIVO", 9, primary, true))
        column.addView(section)
        library = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(library, LinearLayout.LayoutParams(-1, -2))
        importStatus = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(surface, dp(16))
            visibility = View.GONE
        }
        importStatusText = label("Preparando importação…", 13, textColor, true)
        importStatus.addView(importStatusText)
        importStatus.addView(ProgressBar(this).apply { isIndeterminate = true }, LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(12) })
        column.addView(importStatus, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        importButton = MaterialButton(this).apply {
            text = "＋  Adicionar à biblioteca"; isAllCaps = false; textSize = 14f
            setTextColor(Color.rgb(36, 26, 18))
            backgroundTintList = android.content.res.ColorStateList.valueOf(primary)
            cornerRadius = dp(16)
            setOnClickListener { openImporter() }
        }
        column.addView(importButton, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(18) })
        val scanButton = MaterialButton(this).apply {
            text = "⌕  Buscar arquivos no dispositivo"; isAllCaps = false; textSize = 14f
            setTextColor(textColor); backgroundTintList = android.content.res.ColorStateList.valueOf(surface)
            cornerRadius = dp(16); setOnClickListener { ensureStorageAccess(force = true) }
        }
        column.addView(scanButton, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(8) })
        column.addView(label("LEITURA RECENTE", 11, muted, true).apply {
            letterSpacing = 0.14f; setPadding(0, dp(30), 0, dp(10))
        })
        column.addView(label("Abra um título da sua coleção para continuar lendo.", 13, muted, false))
        content.addView(column)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(12)); setBackgroundColor(surface)
        }
        nav.addView(navItem("⌂", "Início", true), LinearLayout.LayoutParams(0, dp(54), 1f))
        nav.addView(navItem("▤", "Coleção", false), LinearLayout.LayoutParams(0, dp(54), 1f))
        nav.addView(navItem("⚙", "Ajustes", false).apply { setOnClickListener { showAppSettings() } }, LinearLayout.LayoutParams(0, dp(54), 1f))
        root.addView(nav)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.setPadding(0, systemBars.top, 0, 0)
            nav.setPadding(dp(12), dp(8), dp(12), systemBars.bottom + dp(8))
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
                setPadding(dp(22), dp(30), dp(22), dp(30))
                background = rounded(surface, dp(22))
            }
            empty.addView(label("✦", 30, primary, true).apply { gravity = Gravity.CENTER })
            empty.addView(label("Sua estante está esperando", 18, textColor, true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(7))
            })
            empty.addView(label("Adicione seu primeiro livro, mangá ou quadrinho para começar.", 13, muted, false).apply {
                gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
            })
            library.addView(empty, LinearLayout.LayoutParams(-1, -2))
            return
        }

        library.addView(label("${items.size} ${if (items.size == 1) "TÍTULO" else "TÍTULOS"} NA ESTANTE", 10, muted, true).apply {
            letterSpacing = 0.08f; setPadding(0, 0, 0, dp(12))
        })
        val horizontal = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, dp(18), dp(6))
        }
        items.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), dp(10), dp(10), dp(12))
                background = rounded(surface, dp(18))
                isClickable = true
                isFocusable = true
                setOnClickListener { openReader(item) }
                setOnLongClickListener {
                    val message = if (item.sourcePath.isNotBlank()) {
                        val source = File(item.sourcePath)
                        "Nome: \${source.name}\nFormato: \${source.extension.uppercase().ifBlank { "desconhecido" }}\nPáginas encontradas: \${item.pageFiles.size}\n\nCaminho completo:\n\${item.sourcePath}"
                    } else {
                        "Este título foi importado para o armazenamento privado do Velmora."
                    }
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
                background = rounded(Color.rgb(49, 43, 39), dp(12))
                clipToOutline = true
                if (item.pageFiles.isNotEmpty()) {
                    val targetCover = this
                    executor.execute {
                        val bitmap = runCatching { MangaLibraryStore.loadPageBitmap(this@MainActivity, item, 0, 900) }.getOrNull()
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
            card.addView(cover, LinearLayout.LayoutParams(dp(178), dp(236)))
            card.addView(label(item.title, 14, textColor, true).apply {
                maxLines = 2; setPadding(dp(2), dp(11), dp(2), 0)
            }, LinearLayout.LayoutParams(dp(178), dp(48)))
            val readingRtl = getSharedPreferences("velmora_reader_${item.id}", MODE_PRIVATE).getBoolean("direction_rtl", false)
            val readingPage = if (readingRtl) item.pageFiles.size - item.lastPage else item.lastPage + 1
            val status = if (item.sourcePath.isNotBlank()) {
                "${item.pageFiles.size} páginas • arquivo local (segure para detalhes)"
            } else if (item.contentType == "epub") {
                if (item.hasProgress) "Continuar • capítulo ${item.lastPage + 1}" else "Livro EPUB • não iniciado"
            } else if (item.hasProgress) "Continuar • pág. $readingPage" else "${item.pageFiles.size} páginas"
            card.addView(label(status, 11, primary, true).apply {
                setPadding(dp(2), dp(5), dp(2), 0); maxLines = 1
            })
            row.addView(card, LinearLayout.LayoutParams(dp(198), -2).apply {
                rightMargin = dp(12)
            })
        }
        horizontal.addView(row)
        library.addView(horizontal, LinearLayout.LayoutParams(-1, -2))
        library.addView(label("Toque em uma capa para continuar a leitura.", 11, muted, false).apply {
            setPadding(0, dp(8), 0, 0)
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
