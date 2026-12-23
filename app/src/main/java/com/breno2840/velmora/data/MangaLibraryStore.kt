package com.breno2840.velmora.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.github.junrar.Archive
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream

data class MangaItem(val id: String, val title: String, val pageFiles: List<String>, val lastPage: Int = 0)

object MangaLibraryStore {
    private const val PREFS = "velmora_library"
    private const val KEY_ITEMS = "items"
    private const val MAX_PAGES = 2000
    private const val MAX_FILE_BYTES = 40L * 1024 * 1024
    private const val MAX_IMPORT_BYTES = 1024L * 1024 * 1024
    private const val MAX_ARCHIVE_BYTES = 1024L * 1024 * 1024
    private val allowed = setOf("jpg", "jpeg", "png", "webp", "bmp")
    private val archiveExtensions = setOf("cbz", "zip", "cbr", "rar")

    fun all(context: Context): List<MangaItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val pages = item.optJSONArray("pages") ?: JSONArray()
                MangaItem(item.optString("id"), item.optString("title", "Mangá"),
                    (0 until pages.length()).map { pages.getString(it) }, item.optInt("lastPage", 0))
            }
        }.getOrDefault(emptyList())
    }

    fun find(context: Context, id: String): MangaItem? = all(context).firstOrNull { it.id == id }

    fun updateProgress(context: Context, id: String, page: Int) {
        save(context, all(context).map {
            if (it.id == id) it.copy(lastPage = page.coerceIn(0, (it.pageFiles.size - 1).coerceAtLeast(0))) else it
        })
    }

    fun `import`(context: Context, uris: List<Uri>): MangaItem {
        require(uris.isNotEmpty()) { "Nenhum arquivo selecionado." }
        val firstName = displayName(context, uris.first())
        val extension = firstName.substringAfterLast('.', "").lowercase()
        val isArchive = extension in archiveExtensions
        val id = UUID.randomUUID().toString()
        val directory = File(context.filesDir, "library/$id").apply { mkdirs() }
        val candidates = mutableListOf<Pair<String, File>>()
        var totalBytes = 0L

        return try {
            if (isArchive) {
                require(uris.size == 1) { "Importe um arquivo compactado por vez." }
                when (extension) {
                    "cbz", "zip" -> {
                        context.contentResolver.openInputStream(uris.first())?.use { raw ->
                            ZipInputStream(raw).use { zip ->
                                var entry = zip.nextEntry
                                while (entry != null) {
                                    if (!entry.isDirectory && isImage(entry.name) && candidates.size < MAX_PAGES) {
                                        val output = File(directory, "tmp_${candidates.size}.img")
                                        val bytes = FileOutputStream(output).use { out ->
                                            val buffer = ByteArray(32 * 1024)
                                            var count: Int
                                            var fileBytes = 0L
                                            while (zip.read(buffer).also { count = it } > 0) {
                                                fileBytes += count
                                                totalBytes += count
                                                require(fileBytes <= MAX_FILE_BYTES && totalBytes <= MAX_IMPORT_BYTES) {
                                                    "O conteúdo extraído ultrapassa o limite de importação de 1 GB."
                                                }
                                                out.write(buffer, 0, count)
                                            }
                                            fileBytes
                                        }
                                        if (bytes > 0 && validImage(output)) candidates.add(entry.name to output) else output.delete()
                                    }
                                    zip.closeEntry()
                                    entry = zip.nextEntry
                                }
                            }
                        } ?: error("Não foi possível abrir o arquivo.")
                    }
                    "cbr", "rar" -> {
                        // Junrar's InputStream constructor caches the archive in RAM.
                        // Stage the SAF stream on disk and use Archive(File) instead.
                        val archiveFile = File(directory, "source.rar")
                        try {
                            context.contentResolver.openInputStream(uris.first())?.use { input ->
                                FileOutputStream(archiveFile).use { out ->
                                    val buffer = ByteArray(64 * 1024)
                                    var count: Int
                                    var archiveBytes = 0L
                                    while (input.read(buffer).also { count = it } > 0) {
                                        archiveBytes += count
                                        require(archiveBytes <= MAX_ARCHIVE_BYTES) {
                                            "O arquivo RAR ultrapassa o limite de 1 GB."
                                        }
                                        out.write(buffer, 0, count)
                                    }
                                }
                            } ?: error("Não foi possível abrir o arquivo RAR.")

                            Archive(archiveFile).use { rar ->
                                var header = rar.nextFileHeader()
                                while (header != null) {
                                    val entryName = header.fileName ?: ""
                                    if (!header.isDirectory && !header.isEncrypted &&
                                        isImage(entryName) && candidates.size < MAX_PAGES) {
                                        require(header.unpSize <= MAX_FILE_BYTES) {
                                            "Uma página excede o limite de 40 MB."
                                        }
                                        require(totalBytes + header.unpSize <= MAX_IMPORT_BYTES) {
                                            "O conteúdo extraído ultrapassa o limite de 1 GB."
                                        }
                                        val output = File(directory, "tmp_${candidates.size}.img")
                                        val bytes = rar.getInputStream(header).use { pageInput ->
                                            FileOutputStream(output).use { out ->
                                                val buffer = ByteArray(32 * 1024)
                                                var count: Int
                                                var fileBytes = 0L
                                                while (pageInput.read(buffer).also { count = it } > 0) {
                                                    fileBytes += count
                                                    totalBytes += count
                                                    require(fileBytes <= MAX_FILE_BYTES && totalBytes <= MAX_IMPORT_BYTES) {
                                                        "O conteúdo extraído ultrapassa o limite de importação de 1 GB."
                                                    }
                                                    out.write(buffer, 0, count)
                                                }
                                                fileBytes
                                            }
                                        }
                                        if (bytes > 0 && validImage(output)) candidates.add(entryName to output) else output.delete()
                                    } else if (header.isEncrypted && isImage(entryName)) {
                                        error("Este RAR contém páginas protegidas por senha. A importação de arquivos com senha ainda não está disponível.")
                                    }
                                    header = rar.nextFileHeader()
                                }
                            }
                        } finally {
                            archiveFile.delete()
                        }
                    }
                }
            } else {
                require(uris.all { isImage(displayName(context, it)) }) {
                    "Formato não reconhecido. Selecione imagens ou um arquivo CBZ, ZIP, CBR ou RAR."
                }
                uris.take(MAX_PAGES).forEachIndexed { index, uri ->
                    val output = File(directory, "tmp_$index.img")
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(output).use { out ->
                            val buffer = ByteArray(32 * 1024)
                            var count: Int
                            var fileBytes = 0L
                            while (input.read(buffer).also { count = it } > 0) {
                                fileBytes += count
                                totalBytes += count
                                require(fileBytes <= MAX_FILE_BYTES && totalBytes <= MAX_IMPORT_BYTES) {
                                    "O conjunto de imagens excede o limite de importação."
                                }
                                out.write(buffer, 0, count)
                            }
                            fileBytes
                        }
                    } ?: 0L
                    if (bytes > 0 && validImage(output)) candidates.add(displayName(context, uri) to output) else output.delete()
                }
            }

            val comparator = com.breno2840.velmora.util.PageNameComparator()
            val ordered = candidates.sortedWith { a, b -> comparator.compare(a.first, b.first) }
            require(ordered.isNotEmpty()) {
                "Nenhuma página de imagem válida foi encontrada neste arquivo."
            }
            val pages = ordered.mapIndexed { index, pair ->
                val ext = pair.first.substringAfterLast('.', "jpg").lowercase().let {
                    if (it in allowed) it else "jpg"
                }
                val destination = File(directory, "page_%04d.%s".format(index + 1, ext))
                if (!pair.second.renameTo(destination)) {
                    pair.second.copyTo(destination, overwrite = true)
                    pair.second.delete()
                }
                destination.absolutePath
            }
            val title = if (isArchive) firstName.substringBeforeLast('.', firstName).ifBlank {
                "Mangá importado"
            } else "Mangá importado"
            MangaItem(id, title, pages).also { save(context, all(context) + it) }
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }

    fun delete(context: Context, id: String) {
        File(context.filesDir, "library/$id").deleteRecursively()
        save(context, all(context).filterNot { it.id == id })
    }

    private fun save(context: Context, items: List<MangaItem>) {
        val array = JSONArray()
        items.forEach { manga ->
            val pages = JSONArray()
            manga.pageFiles.forEach(pages::put)
            array.put(JSONObject().put("id", manga.id).put("title", manga.title)
                .put("pages", pages).put("lastPage", manga.lastPage))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    private fun displayName(context: Context, uri: Uri): String {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Mangá"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        return name
    }

    private fun isImage(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in allowed

    private fun validImage(file: File): Boolean {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return options.outWidth > 0 && options.outHeight > 0
    }
}
