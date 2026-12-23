package com.breno2840.velmora

import android.app.Activity
import android.app.AlertDialog
import android.app.ProgressDialog
import android.os.Build
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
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
        column.addView(label("Sua próxima\nleitura começa aqui.", 29, textColor, true).apply {
            setPadding(0, dp(25), 0, dp(8)); letterSpacing = -0.025f
        })
        column.addView(label("Sua coleção, em um só lugar.", 14, muted, false))
        column.addView(label("SUA COLEÇÃO", 11, muted, true).apply {
            letterSpacing = 0.14f; setPadding(0, dp(30), 0, dp(14))
        })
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
            text = "Importar mangá"; isAllCaps = false; textSize = 14f
            setTextColor(Color.rgb(36, 26, 18))
            backgroundTintList = android.content.res.ColorStateList.valueOf(primary)
            cornerRadius = dp(16)
            setOnClickListener { openImporter() }
        }
        column.addView(importButton, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(18) })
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
            library.addView(label("Sua biblioteca ainda está vazia", 19, textColor, true).apply {
                setPadding(0, dp(12), 0, dp(6))
            })
            library.addView(label("Importe um arquivo CBZ, CBR, ZIP, RAR ou selecione imagens para começar.", 14, muted, false))
            return
        }
        items.forEach { manga ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(14), dp(12), dp(14))
                background = rounded(surface, dp(18))
                isClickable = true
                setOnClickListener { openReader(manga) }
            }
            val cover = TextView(this).apply {
                text = "漫"; textSize = 27f; gravity = Gravity.CENTER
                setTextColor(primary); background = rounded(Color.rgb(49, 43, 39), dp(12))
            }
            card.addView(cover, LinearLayout.LayoutParams(dp(62), dp(82)))
            val details = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0)
            }
            details.addView(label(manga.title, 16, textColor, true).apply { maxLines = 2 })
            details.addView(label("${manga.pageFiles.size} páginas", 12, muted, false).apply {
                setPadding(0, dp(7), 0, 0)
            })
            val readingRtl = getSharedPreferences("velmora_reader_${manga.id}", MODE_PRIVATE).getBoolean("direction_rtl", false)
            val readingPage = if (readingRtl) manga.pageFiles.size - manga.lastPage else manga.lastPage + 1
            details.addView(label(if (manga.hasProgress) "Continuar • página $readingPage" else "Ainda não iniciado", 11, primary, true).apply {
                setPadding(0, dp(7), 0, 0)
            })
            card.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(label("›", 27, muted, false))
            library.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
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
        startActivity(Intent(this, ReaderActivity::class.java).putExtra(ReaderActivity.EXTRA_ID, manga.id))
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

    companion object { private const val REQUEST_IMPORT = 4102 }
}
