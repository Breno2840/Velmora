package com.breno2840.velmora.epub

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream

data class EpubChapter(val title: String, val file: File)
data class EpubPublication(val title: String, val chapters: List<EpubChapter>) {
    companion object {
        fun open(directory: File): EpubPublication {
            val root = directory.canonicalFile
            val container = File(root, "META-INF/container.xml")
            require(container.isFile) { "EPUB inválido: container.xml não encontrado." }

            // Keep each input stream open for the entire parser traversal.
            // XmlPullParser reads lazily; closing the stream immediately after
            // setInput() causes the reported "stream closed" error.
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

            val manifest = linkedMapOf<String, Pair<String, String>>()
            val spine = mutableListOf<String>()
            var title = ""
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
                                if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                                    manifest[id] = href to type
                                }
                            }
                            "itemref" -> parser.getAttributeValue(null, "idref")?.let(spine::add)
                        }
                    }
                    event = parser.next()
                }
            }

            val base = opf.parentFile ?: root
            val chapters = spine.mapNotNull { id ->
                val item = manifest[id] ?: return@mapNotNull null
                val mediaType = item.second.substringBefore(';').trim().lowercase()
                val hrefPath = item.first.substringBefore('#').substringBefore('?')
                val isHtmlDocument = mediaType in setOf("application/xhtml+xml", "text/html") ||
                    (mediaType.isBlank() && hrefPath.substringAfterLast('.', "").lowercase() in setOf("xhtml", "html", "htm"))
                if (!isHtmlDocument) return@mapNotNull null
                val resolved = base.toURI().resolve(hrefPath).normalize()
                val file = File(resolved).canonicalFile
                if (!file.path.startsWith(root.path + File.separator) || !file.isFile) null
                else EpubChapter(file.nameWithoutExtension.replace('_', ' '), file)
            }
            require(chapters.isNotEmpty()) { "Este EPUB não possui capítulos XHTML compatíveis." }
            return EpubPublication(title, chapters)
        }
    }
}
