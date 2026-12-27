package com.breno2840.velmora.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import com.github.junrar.Archive
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream
import java.util.zip.ZipFile

data class MangaItem(
    val id: String,
    val title: String,
    val pageFiles: List<String>,
    val lastPage: Int = 0,
    val contentHash: String = "",
    val hasProgress: Boolean = false,
    val contentType: String = "images",
    val contentPath: String = "",
    val sourcePath: String = "",
    val contentCount: Int = 0
)

data class ImportProgress(val message: String, val pagesProcessed: Int = 0)

data class ScanSummary(val added: Int, val rejectedEpub: Int, val rejectedArchives: Int, val failureDetails: List<String> = emptyList())

class DuplicateImportException(val existingTitle: String) : Exception("Este arquivo já está na biblioteca como \"$existingTitle\".")

object MangaLibraryStore {
    private const val PREFS = "velmora_library"
    private const val KEY_ITEMS = "items"
    private const val MAX_PAGES = 2000
    private const val MAX_FILE_BYTES = 40L * 1024 * 1024
    private const val MAX_IMPORT_BYTES = 1024L * 1024 * 1024
    private const val MAX_ARCHIVE_BYTES = 1024L * 1024 * 1024
    private val allowed = setOf("jpg", "jpeg", "png", "webp", "bmp")
    private val archiveExtensions = setOf("cbz", "zip", "cbr", "rar")

    /** Detects ZIP content by signature instead of trusting a possibly wrong extension. */
    private fun isZipArchive(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val signature = ByteArray(4)
            input.read(signature) == 4 && signature[0] == 0x50.toByte() && signature[1] == 0x4B.toByte() &&
                signature[2] in setOf(0x03.toByte(), 0x05.toByte(), 0x07.toByte()) &&
                signature[3] in setOf(0x04.toByte(), 0x06.toByte(), 0x08.toByte())
        }
    }.getOrDefault(false)

    fun all(context: Context): List<MangaItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val pages = item.optJSONArray("pages") ?: JSONArray()
                val contentType = item.optString("contentType", "images")
                val pagePaths = (0 until pages.length()).map { pages.getString(it) }
                MangaItem(
                    id = item.optString("id"),
                    title = item.optString("title", "Mangá"),
                    pageFiles = pagePaths,
                    lastPage = item.optInt("lastPage", 0),
                    contentHash = item.optString("contentHash", ""),
                    hasProgress = item.optBoolean("hasProgress", false),
                    contentType = contentType,
                    contentPath = item.optString("contentPath", ""),
                    sourcePath = item.optString("sourcePath", ""),
                    contentCount = item.optInt("contentCount", if (contentType == "epub") 0 else pagePaths.size)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun find(context: Context, id: String): MangaItem? = all(context).firstOrNull { it.id == id }

    fun updateProgress(context: Context, id: String, page: Int) {
        save(context, all(context).map {
            if (it.id != id) return@map it
            val maximum = when {
                it.contentCount > 0 -> it.contentCount - 1
                it.contentType == "epub" -> 100000
                else -> it.pageFiles.size - 1
            }
            it.copy(
                lastPage = page.coerceAtLeast(0).coerceAtMost(maximum.coerceAtLeast(0)),
                hasProgress = true
            )
        })
    }

    fun updateContentCount(context: Context, id: String, count: Int) {
        require(count > 0) { "A publicação precisa ter páginas ou capítulos." }
        save(context, all(context).map { if (it.id == id) it.copy(contentCount = count) else it })
    }

    fun `import`(context: Context, uris: List<Uri>, onProgress: (ImportProgress) -> Unit = {}): MangaItem {
        require(uris.isNotEmpty()) { "Nenhum arquivo selecionado." }
        val firstName = displayName(context, uris.first())
        val extension = firstName.substringAfterLast('.', "").lowercase()
        val isArchive = extension in archiveExtensions
        val isEpub = extension == "epub"
        val id = UUID.randomUUID().toString()
        val directory = File(context.filesDir, "library/$id").apply { mkdirs() }
        val candidates = mutableListOf<Pair<String, File>>()
        var totalBytes = 0L

        return try {
            onProgress(ImportProgress("Preparando importação…"))
            if (isEpub) {
                require(uris.size == 1) { "Importe um EPUB por vez." }
                onProgress(ImportProgress("Importando livro EPUB…"))
                val epubDir = File(directory, "epub").apply { mkdirs() }
                var entries = 0
                context.contentResolver.openInputStream(uris.first())?.use { raw ->
                    ZipInputStream(raw).use { zip ->
                        var entry = zip.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                entries++
                                require(entries <= 10000) { "O EPUB contém arquivos demais." }
                                val relative = entry.name.replace('\\', '/')
                                require(!relative.startsWith("/") && relative.split('/').none { it == ".." }) {
                                    "O EPUB contém um caminho inválido."
                                }
                                val output = File(epubDir, relative)
                                require(output.canonicalPath.startsWith(epubDir.canonicalPath + File.separator)) {
                                    "O EPUB contém um caminho inválido."
                                }
                                output.parentFile?.mkdirs()
                                FileOutputStream(output).use { out ->
                                    val buffer = ByteArray(32 * 1024)
                                    var count: Int
                                    while (zip.read(buffer).also { count = it } > 0) {
                                        totalBytes += count
                                        require(totalBytes <= 512L * 1024 * 1024) { "O EPUB ultrapassa o limite de 512 MB." }
                                        out.write(buffer, 0, count)
                                    }
                                }
                            }
                            zip.closeEntry()
                            entry = zip.nextEntry
                        }
                    }
                } ?: error("Não foi possível abrir o EPUB.")
                val publication = com.breno2840.velmora.epub.EpubPublication.open(epubDir)
                require(publication.chapters.isNotEmpty()) { "Este EPUB não contém capítulos legíveis." }
                val digest = MessageDigest.getInstance("SHA-256")
                epubDir.walkTopDown().filter { it.isFile }.sortedBy { it.relativeTo(epubDir).path }.forEach { file ->
                    digest.update(file.relativeTo(epubDir).path.toByteArray())
                    file.inputStream().use { input ->
                        val buffer = ByteArray(64 * 1024); var count: Int
                        while (input.read(buffer).also { count = it } > 0) digest.update(buffer, 0, count)
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                val duplicate = all(context).firstOrNull { it.contentHash == hash && hash.isNotBlank() }
                if (duplicate != null) throw DuplicateImportException(duplicate.title)
                val item = MangaItem(id, publication.title.ifBlank { firstName.substringBeforeLast('.') }, emptyList(),
                    contentHash = hash, contentType = "epub", contentPath = epubDir.absolutePath,
                    contentCount = publication.chapters.size)
                save(context, all(context) + item)
                return item
            }
            if (isArchive) {
                require(uris.size == 1) { "Importe um arquivo compactado por vez." }
                when (extension) {
                    "cbz", "zip" -> {
                        onProgress(ImportProgress("Extraindo páginas…"))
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
                                        if (bytes > 0 && validImage(output)) { candidates.add(entry.name to output); onProgress(ImportProgress("Extraindo páginas…", candidates.size)) } else output.delete()
                                    }
                                    zip.closeEntry()
                                    entry = zip.nextEntry
                                }
                            }
                        } ?: error("Não foi possível abrir o arquivo.")
                    }
                    "cbr", "rar" -> {
                        onProgress(ImportProgress("Copiando arquivo compactado…"))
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

                            onProgress(ImportProgress("Extraindo páginas…"))
                            if (isZipArchive(archiveFile)) {
                                ZipFile(archiveFile).use { zip ->
                                    val entries = zip.entries()
                                    while (entries.hasMoreElements() && candidates.size < MAX_PAGES) {
                                        val entry = entries.nextElement()
                                        if (entry.isDirectory || !isImage(entry.name)) continue
                                        val output = File(directory, "tmp_${candidates.size}.img")
                                        val bytes = zip.getInputStream(entry).use { input ->
                                            FileOutputStream(output).use { out ->
                                                val buffer = ByteArray(32 * 1024)
                                                var count: Int
                                                var fileBytes = 0L
                                                while (input.read(buffer).also { count = it } > 0) {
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
                                        if (bytes > 0 && validImage(output)) {
                                            candidates.add(entry.name to output)
                                            onProgress(ImportProgress("Extraindo páginas…", candidates.size))
                                        } else output.delete()
                                    }
                                }
                            } else {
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
                                            if (bytes > 0 && validImage(output)) {
                                                candidates.add(entryName to output)
                                                onProgress(ImportProgress("Extraindo páginas…", candidates.size))
                                            } else output.delete()
                                        } else if (header.isEncrypted && isImage(entryName)) {
                                            error("Este RAR contém páginas protegidas por senha. A importação de arquivos com senha ainda não está disponível.")
                                        }
                                        header = rar.nextFileHeader()
                                    }
                                }
                            }
                        } finally {
                            archiveFile.delete()
                        }
                    }
                }
            } else {
                onProgress(ImportProgress("Importando imagens…"))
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
                    if (bytes > 0 && validImage(output)) { candidates.add(displayName(context, uri) to output); onProgress(ImportProgress("Importando imagens…", candidates.size)) } else output.delete()
                }
            }

            onProgress(ImportProgress("Verificando páginas…", candidates.size))
            val comparator = com.breno2840.velmora.util.PageNameComparator()
            val ordered = candidates.sortedWith { a, b -> comparator.compare(a.first, b.first) }
            require(ordered.isNotEmpty()) {
                "Nenhuma página de imagem válida foi encontrada neste arquivo."
            }
            onProgress(ImportProgress("Verificando se já existe…", ordered.size))
            val digest = MessageDigest.getInstance("SHA-256")
            ordered.forEach { (_, file) ->
                file.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var count: Int
                    while (input.read(buffer).also { count = it } > 0) digest.update(buffer, 0, count)
                }
            }
            val contentHash = digest.digest().joinToString("") { "%02x".format(it) }
            val duplicate = all(context).firstOrNull { it.contentHash.isNotBlank() && it.contentHash == contentHash }
            if (duplicate != null) throw DuplicateImportException(duplicate.title)
            onProgress(ImportProgress("Adicionando à biblioteca…", ordered.size))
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
            MangaItem(id, title, pages, contentHash = contentHash, contentCount = pages.size).also {
                save(context, all(context) + it)
            }
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }


    private fun importScannedEpub(context: Context, file: File, onFailure: (String) -> Unit = {}): MangaItem? {
        val path = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
        val digest = MessageDigest.getInstance("SHA-256").digest(path.toByteArray())
        val id = "scan_epub_" + digest.take(12).joinToString("") { "%02x".format(it) }
        if (all(context).any { it.id == id || it.sourcePath == path }) return null
        if (file.length() > 512L * 1024 * 1024) { onFailure("arquivo maior que 512 MB"); return null }
        val directory = File(context.filesDir, "library/$id").apply { mkdirs() }
        return try {
            val epubDir = File(directory, "epub").apply { mkdirs() }
            var entries = 0
            var totalBytes = 0L
            ZipFile(file).use { zip ->
                val enumeration = zip.entries()
                while (enumeration.hasMoreElements()) {
                    val entry = enumeration.nextElement()
                    if (entry.isDirectory) continue
                    entries++
                    require(entries <= 10000) { "O EPUB contém arquivos demais." }
                    val relative = entry.name.replace('\\', '/')
                    require(!relative.startsWith("/") && relative.split('/').none { it == ".." }) {
                        "O EPUB contém um caminho inválido."
                    }
                    val output = File(epubDir, relative)
                    require(output.canonicalPath.startsWith(epubDir.canonicalPath + File.separator)) {
                        "O EPUB contém um caminho inválido."
                    }
                    output.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        output.outputStream().use { out ->
                            val buffer = ByteArray(32 * 1024)
                            var count: Int
                            while (input.read(buffer).also { count = it } > 0) {
                                totalBytes += count
                                require(totalBytes <= 512L * 1024 * 1024) {
                                    "O EPUB ultrapassa o limite de 512 MB."
                                }
                                out.write(buffer, 0, count)
                            }
                        }
                    }
                }
            }
            val publication = com.breno2840.velmora.epub.EpubPublication.open(epubDir)
            MangaItem(
                id = id,
                title = publication.title.ifBlank { file.nameWithoutExtension },
                pageFiles = emptyList(),
                contentType = "epub",
                contentPath = epubDir.absolutePath,
                sourcePath = path,
                contentCount = publication.chapters.size
            )
        } catch (error: Exception) {
            directory.deleteRecursively()
            onFailure(error.message ?: error.javaClass.simpleName)
            null
        }
    }

    fun scanStorage(context: Context): Int = scanStorageDetailed(context).added

    /**
     * Scans supported publications and keeps track of files that were recognized
     * by extension but could not be indexed. The old API remains available.
     */
    fun scanStorageDetailed(context: Context): ScanSummary {
        val existing = all(context).toMutableList()
        val knownPaths = existing.map { it.sourcePath }.filter { it.isNotBlank() }.toMutableSet()
        val roots = mutableListOf<File>()
        val primary = Environment.getExternalStorageDirectory()
        if (primary.isDirectory) roots.add(primary)
        File("/storage").listFiles()?.filter {
            it.isDirectory && it.name != "emulated" && it.name != "self"
        }?.forEach { roots.add(it) }

        val comparator = com.breno2840.velmora.util.PageNameComparator()
        val visited = HashSet<String>()
        var added = 0
        var rejectedEpub = 0
        var rejectedArchives = 0
        val failureDetails = mutableListOf<String>()

        roots.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }.forEach { root ->
            root.walkTopDown().onEnter { dir ->
                val path = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                val normalizedPath = path.lowercase()
                !dir.name.startsWith(".") && !path.contains("/Android/data/") &&
                    !path.contains("/Android/obb/") &&
                    !normalizedPath.contains("/whatsapp documents") &&
                    visited.add(path)
            }.filter { it.isFile }.forEach fileLoop@{ file ->
                val ext = file.extension.lowercase()
                if (ext != "epub" && ext !in archiveExtensions) return@fileLoop
                val path = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                if (path in knownPaths) return@fileLoop
                if (!file.canRead()) {
                    if (ext == "epub") rejectedEpub++ else rejectedArchives++
                    if (failureDetails.size < 20) failureDetails.add("${file.name}: sem permissão de leitura")
                    return@fileLoop
                }

                if (ext == "epub") {
                    var epubFailure: String? = null
                    val item = importScannedEpub(context, file) { epubFailure = it }
                    if (item == null) {
                        rejectedEpub++
                        if (failureDetails.size < 20) failureDetails.add("${file.name}: ${epubFailure ?: "estrutura EPUB inválida ou limite excedido"}")
                        return@fileLoop
                    }
                    existing.add(item)
                    knownPaths.add(path)
                    added++
                    return@fileLoop
                }

                try {
                    val names = if (isZipArchive(file)) {
                        ZipFile(file).use { zip ->
                            zip.entries().asSequence().filter { !it.isDirectory && isImage(it.name) }
                                .map { it.name }.toList().sortedWith(comparator)
                        }
                    } else {
                        Archive(file).use { rar ->
                            val found = mutableListOf<String>()
                            var header = rar.nextFileHeader()
                            while (header != null) {
                                val name = header.fileName ?: ""
                                if (!header.isDirectory && !header.isEncrypted && isImage(name)) found.add(name)
                                header = rar.nextFileHeader()
                            }
                            found.sortedWith(comparator)
                        }
                    }
                    if (names.isEmpty()) {
                        rejectedArchives++
                        return@fileLoop
                    }
                    val digest = MessageDigest.getInstance("SHA-256").digest(path.toByteArray())
                    val id = "scan_" + digest.take(12).joinToString("") { "%02x".format(it) }
                    if (existing.any { it.id == id }) return@fileLoop
                    existing.add(MangaItem(
                        id, file.nameWithoutExtension.ifBlank { "Publicação" },
                        names, contentType = "archive", sourcePath = path, contentCount = names.size
                    ))
                    knownPaths.add(path)
                    added++
                } catch (error: Exception) {
                    // Keep scanning other files, but preserve the reason for the diagnostic screen.
                    rejectedArchives++
                    if (failureDetails.size < 20) failureDetails.add("${file.name}: ${error.message ?: error.javaClass.simpleName}")
                }
            }
        }
        if (added > 0) save(context, existing)
        return ScanSummary(added, rejectedEpub, rejectedArchives, failureDetails)
    }

    fun loadPageBitmap(context: Context, item: MangaItem, index: Int, maxDimension: Int): android.graphics.Bitmap? {
        if (index !in item.pageFiles.indices) return null
        val entryName = item.pageFiles[index]
        val source = if (item.contentType == "archive") {
            val archive = File(item.sourcePath)
            if (!archive.isFile) return null
            val cacheDir = File(context.cacheDir, "velmora-pages").apply { mkdirs() }
            val key = MessageDigest.getInstance("SHA-256")
                .digest((item.sourcePath + "|" + entryName + "|" + archive.length() + "|" + archive.lastModified()).toByteArray())
                .take(16).joinToString("") { "%02x".format(it) }
            File(cacheDir, "$key.img").also { cached ->
                if (!cached.isFile || cached.length() == 0L) {
                    val input = if (isZipArchive(archive)) {
                        val zip = ZipFile(archive)
                        val entry = zip.getEntry(entryName) ?: run { zip.close(); return null }
                        zip.getInputStream(entry).also { stream ->
                            // The stream owns the ZipFile lifetime through this wrapper.
                        }
                    } else {
                        val rar = Archive(archive)
                        val header = rar.nextFileHeader()
                        var match = header
                        while (match != null && match.fileName != entryName) match = rar.nextFileHeader()
                        val selected = match ?: run { rar.close(); return null }
                        rar.getInputStream(selected)
                    }
                    input.use { stream ->
                        cached.outputStream().use { out ->
                            val buffer = ByteArray(32 * 1024)
                            var total = 0L
                            var count: Int
                            while (stream.read(buffer).also { count = it } > 0) {
                                total += count
                                require(total <= MAX_FILE_BYTES) { "Uma página excede o limite de 40 MB." }
                                out.write(buffer, 0, count)
                            }
                        }
                    }
                }
            }
        } else File(entryName)
        if (!source.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) sample *= 2
        return BitmapFactory.decodeFile(source.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) })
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
                .put("pages", pages).put("lastPage", manga.lastPage).put("contentHash", manga.contentHash)
                .put("hasProgress", manga.hasProgress).put("contentType", manga.contentType)
                .put("contentPath", manga.contentPath).put("sourcePath", manga.sourcePath)
                .put("contentCount", manga.contentCount))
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
