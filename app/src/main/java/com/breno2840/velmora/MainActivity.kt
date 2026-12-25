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
        homeScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(34))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val mark = TextView(this).apply {
            text = "V"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(25, 25, 23))
            typeface = Typeface.create("serif", Typeface.BOLD)
            background = rounded(primary, dp(15))
        }
        header.addView(mark, LinearLayout.LayoutParams(dp(44), dp(44)))
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
            addView(label("VELMORA", 16, textColor, true))
            addView(label("LEITURA, SEM PRESSA", 9, muted, true))
        }
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val settings = TextView(this).apply {
            text = "⚙"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            background = rounded(surface, dp(15))
            contentDescription = "Configurações"
            setOnClickListener { showAppSettings() }
        }
        header.addView(settings, LinearLayout.LayoutParams(dp(44), dp(44)))
        column.addView(header)

        column.addView(label("BIBLIOTECA PESSOAL", 10, primary, true).apply {
            letterSpacing = 0.16f
            setPadding(0, dp(34), 0, dp(9))
        })
        column.addView(label("Entre na sua\npróxima história.", 32, textColor, true).apply {
            letterSpacing = -0.035f
            setLineSpacing(dp(1).toFloat(), 0.98f)
        })
        column.addView(label("Seus livros, mangás e quadrinhos. Tudo em um só lugar, até offline.", 13, muted, false).apply {
            setPadding(0, dp(11), 0, dp(20))
        })

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        importButton = MaterialButton(this).apply {
            text = "＋  Adicionar arquivo"
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.rgb(27, 26, 23))
            backgroundTintList = android.content.res.ColorStateList.valueOf(primary)
            cornerRadius = dp(15)
            setOnClickListener { openImporter() }
        }
        actions.addView(importButton, LinearLayout.LayoutParams(0, dp(50), 1.15f))
        val scan = TextView(this).apply {
            text = "Explorar aparelho"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            background = rounded(surface, dp(15))
            setOnClickListener { ensureStorageAccess(force = true) }
        }
        actions.addView(scan, LinearLayout.LayoutParams(0, dp(50), 0.95f).apply {
            leftMargin = dp(10)
        })
        column.addView(actions)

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
        column.addView(importStatus, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(14)
        })

        val featuredHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(34), 0, dp(13))
        }
        featuredHeader.addView(label("RETOMAR LEITURA", 10, primary, true).apply {
            letterSpacing = 0.14f
        }, LinearLayout.LayoutParams(0, -2, 1f))
        featuredHeader.addView(label("SEU MOMENTO", 9, muted, true).apply {
            letterSpacing = 0.1f
        })
        column.addView(featuredHeader)
        featuredContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        column.addView(featuredContainer)

        collectionAnchor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val collectionHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(34), 0, dp(13))
        }
        collectionHeader.addView(label("Sua estante", 21, textColor, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        collectionHeader.addView(label("COLEÇÃO", 9, muted, true).apply {
            letterSpacing = 0.12f
        })
        collectionAnchor.addView(collectionHeader)
        library = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        collectionAnchor.addView(library)
        column.addView(collectionAnchor)

        column.addView(label("Feito para ler no seu ritmo.", 15, textColor, true).apply {
            setPadding(0, dp(28), 0, dp(7))
        })
        column.addView(label("Seu progresso fica salvo no dispositivo. Os arquivos originais permanecem onde estão.", 12, muted, false))
        homeScroll.addView(column)
        root.addView(homeScroll, LinearLayout.LayoutParams(-1, -1))
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.setPadding(0, bars.top, 0, bars.bottom)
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
                setPadding(dp(20), dp(26), dp(20), dp(26))
                background = rounded(surface, dp(20))
            }
            empty.addView(label("Sua estante ainda está vazia", 17, textColor, true).apply {
                gravity = Gravity.CENTER
            })
            empty.addView(label("Adicione um arquivo ou procure publicações no aparelho.", 12, muted, false).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, dp(8), 0, 0)
            })
            library.addView(empty, LinearLayout.LayoutParams(-1, -2))
            featuredContainer.addView(label("Quando começar a ler, sua publicação aparecerá aqui.", 12, muted, false).apply {
                setPadding(0, 0, 0, dp(4))
            })
            return
        }

        val featured = items.firstOrNull { it.hasProgress } ?: items.first()
        val resumeCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(13), dp(16), dp(13))
            background = rounded(Color.rgb(39, 40, 39), dp(22))
            isClickable = true
            isFocusable = true
            setOnClickListener { openReader(featured) }
        }
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(Color.rgb(55, 51, 46), dp(12))
            clipToOutline = true
            contentDescription = "Capa de ${featured.title}"
        }
        resumeCard.addView(cover, LinearLayout.LayoutParams(dp(104), dp(144)))
        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), 0, 0, 0)
        }
        details.addView(label(if (featured.hasProgress) "CONTINUAR DE ONDE PAROU" else "ADICIONADO À ESTANTE", 9, primary, true).apply {
            letterSpacing = 0.06f
        })
        details.addView(label(featured.title, 18, textColor, true).apply {
            maxLines = 3
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(9), 0, dp(7))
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
        details.addView(label(position, 11, muted, false))
        val continueLabel = TextView(this).apply {
            text = if (featured.hasProgress) "Continuar lendo  →" else "Começar a ler  →"
            textSize = 12f
            setTextColor(primary)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, dp(17), 0, 0)
        }
        details.addView(continueLabel)
        resumeCard.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
        featuredContainer.addView(resumeCard)
        executor.execute {
            val bitmap = runCatching {
                MangaLibraryStore.loadPageBitmap(this, featured, 0, 700)
            }.getOrNull()
            runOnUiThread {
                if (bitmap != null && cover.parent != null && !isFinishing && !isDestroyed) {
                    cover.setImageBitmap(bitmap)
                }
            }
        }

        library.addView(label("${items.size} PUBLICAÇÕES", 10, muted, true).apply {
            letterSpacing = 0.1f
            setPadding(0, 0, 0, dp(12))
        })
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
                setPadding(dp(8), dp(8), dp(8), dp(10))
                background = rounded(surface, dp(17))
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
            val thumb = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(Color.rgb(48, 45, 41), dp(11))
                clipToOutline = true
                contentDescription = "Capa de ${item.title}"
                if (item.contentType == "epub") {
                    setImageResource(R.drawable.ic_velmora)
                    scaleType = ImageView.ScaleType.CENTER
                }
            }
            if (item.contentType != "epub" && item.pageFiles.isNotEmpty()) {
                val targetThumb = thumb
                executor.execute {
                    val bitmap = runCatching {
                        MangaLibraryStore.loadPageBitmap(this@MainActivity, item, 0, 600)
                    }.getOrNull()
                    runOnUiThread {
                        if (bitmap != null && targetThumb.parent != null && !isFinishing && !isDestroyed) {
                            targetThumb.setImageBitmap(bitmap)
                        }
                    }
                }
            }
            card.addView(thumb, LinearLayout.LayoutParams(dp(142), dp(194)))
            card.addView(label(item.title, 13, textColor, true).apply {
                maxLines = 2
                setPadding(dp(2), dp(9), dp(2), 0)
            }, LinearLayout.LayoutParams(dp(142), dp(43)))
            val rtl = getSharedPreferences("velmora_reader_${item.id}", MODE_PRIVATE)
                .getBoolean("direction_rtl", false)
            val currentPage = if (rtl) item.pageFiles.size - item.lastPage else item.lastPage + 1
            val status = when {
                item.contentType == "epub" && item.hasProgress -> "Cap. ${item.lastPage + 1}"
                item.contentType == "epub" -> "Livro digital"
                item.hasProgress -> "Pág. $currentPage"
                else -> "${item.pageFiles.size} páginas"
            }
            card.addView(label(status, 10, primary, true).apply {
                setPadding(dp(2), dp(5), dp(2), 0)
                maxLines = 1
            })
            row.addView(card, LinearLayout.LayoutParams(dp(158), -2).apply {
                rightMargin = dp(11)
            })
        }
        horizontal.addView(row)
        library.addView(horizontal, LinearLayout.LayoutParams(-1, -2))
        library.addView(label("Toque em uma capa para abrir sua leitura. Pressione para ver a localização do arquivo.", 11, muted, false).apply {
            setPadding(0, dp(6), 0, 0)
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
