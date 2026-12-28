package com.breno2840.velmora.epub

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream

data class EpubChapter(val title: String, val file: File)
data class EpubPublication(
    val title: String,
    val chapters: List<EpubChapter>,
    val coverFile: File? = null
) {
    companion object {
        fun open(directory: File): EpubPublication {
            val root = directory.canonicalFile
            val container = File(root, "META-INF/container.xml")
            require(container.isFile) { "EPUB inválido: container.xml não encontrado." }

            var opfPath: String? = null
            FileInputStream(container).use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(input, "UTF-8")
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "rootfile") {
                        opfPath = parser.getAttributeValue(null, "full-path")
                        if (!opfPath.isNullOrBlank()) break
                    }
                    event = parser.next()
                }
            }
            require(!opfPath.isNullOrBlank()) { "EPUB inválido: pacote OPF não encontrado." }

            val opf = File(root, opfPath!!).canonicalFile
            require(opf.path.startsWith(root.path + File.separator) && opf.isFile) {
                "EPUB inválido: caminho do pacote incorreto."
            }

            // Keep manifest properties and legacy cover metadata: EPUB 3 commonly
            // declares properties="cover-image", while EPUB 2 uses meta name="cover".
            val manifest = linkedMapOf<String, Pair<String, String>>()
            val spine = mutableListOf<String>()
            var title = ""
            var legacyCoverId: String? = null
            var guideCoverHref: String? = null
            var epub3CoverHref: String? = null

            FileInputStream(opf).use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(input, "UTF-8")
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "title" -> {
                                if (title.isBlank()) title = parser.nextText().trim()
                            }
                            "item" -> {
                                val id = parser.getAttributeValue(null, "id")
                                val href = parser.getAttributeValue(null, "href")
                                val type = parser.getAttributeValue(null, "media-type") ?: ""
                                val properties = parser.getAttributeValue(null, "properties")
                                    ?.split(Regex("\\s+")).orEmpty()
                                if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                                    manifest[id] = href to type
                                }
                                if ("cover-image" in properties && !href.isNullOrBlank()) {
                                    epub3CoverHref = href
                                }
                            }
                            "meta" -> {
                                if (parser.getAttributeValue(null, "name") == "cover") {
                                    legacyCoverId = parser.getAttributeValue(null, "content")
                                }
                            }
                            "reference" -> {
                                if (parser.getAttributeValue(null, "type")
                                        ?.split(Regex("\\s+"))?.any { it == "cover" } == true) {
                                    guideCoverHref = parser.getAttributeValue(null, "href")
                                }
                            }
                            "itemref" -> parser.getAttributeValue(null, "idref")?.let(spine::add)
                        }
                    }
                    event = parser.next()
                }
            }

            val base = opf.parentFile ?: root
            fun resolveInsideRoot(href: String?): File? {
                if (href.isNullOrBlank()) return null
                return runCatching {
                    val decoded = java.net.URLDecoder.decode(href.substringBefore('#'), "UTF-8")
                    val resolved = base.toURI().resolve(decoded).normalize()
                    File(resolved).canonicalFile.takeIf {
                        it.path.startsWith(root.path + File.separator) && it.isFile
                    }
                }.getOrNull()
            }

            val coverHref = epub3CoverHref
                ?: legacyCoverId?.let { manifest[it]?.first }
                ?: guideCoverHref
            val coverFile = resolveInsideRoot(coverHref)?.takeIf { file ->
                val extension = file.extension.lowercase()
                extension in setOf("jpg", "jpeg", "png", "webp", "gif")
            }

            val chapters = spine.mapNotNull { id ->
                val item = manifest[id] ?: return@mapNotNull null
                if (item.second !in setOf("application/xhtml+xml", "text/html")) return@mapNotNull null
                val file = resolveInsideRoot(item.first) ?: return@mapNotNull null
                EpubChapter(file.nameWithoutExtension.replace('_', ' '), file)
            }
            require(chapters.isNotEmpty()) { "Este EPUB não possui capítulos XHTML compatíveis." }
            return EpubPublication(title, chapters, coverFile)
        }
    }
}
