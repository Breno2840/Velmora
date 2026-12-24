package com.breno2840.velmora.epub

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream
import java.net.URI

data class EpubChapter(val title: String, val file: File)
data class EpubPublication(val title: String, val chapters: List<EpubChapter>) {
    companion object {
        fun open(directory: File): EpubPublication {
            val container = File(directory, "META-INF/container.xml")
            require(container.isFile) { "EPUB inválido: container.xml não encontrado." }
            val containerParser = Xml.newPullParser()
            FileInputStream(container).use { containerParser.setInput(it, "UTF-8") }
            var opfPath: String? = null
            var event = containerParser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && containerParser.name == "rootfile") {
                    opfPath = containerParser.getAttributeValue(null, "full-path")
                    if (!opfPath.isNullOrBlank()) break
                }
                event = containerParser.next()
            }
            require(!opfPath.isNullOrBlank()) { "EPUB inválido: pacote OPF não encontrado." }
            val opf = File(directory, opfPath!!)
            require(opf.canonicalPath.startsWith(directory.canonicalPath + File.separator) && opf.isFile) {
                "EPUB inválido: caminho do pacote incorreto."
            }
            val parser = Xml.newPullParser()
            FileInputStream(opf).use { parser.setInput(it, "UTF-8") }
            val manifest = linkedMapOf<String, Pair<String, String>>()
            val spine = mutableListOf<String>()
            var title = ""
            event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "title" -> if (title.isBlank()) title = parser.nextText().trim()
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id")
                            val href = parser.getAttributeValue(null, "href")
                            val type = parser.getAttributeValue(null, "media-type") ?: ""
                            if (!id.isNullOrBlank() && !href.isNullOrBlank()) manifest[id] = href to type
                        }
                        "itemref" -> parser.getAttributeValue(null, "idref")?.let(spine::add)
                    }
                }
                event = parser.next()
            }
            val base = opf.parentFile ?: directory
            val chapters = spine.mapNotNull { id ->
                val item = manifest[id] ?: return@mapNotNull null
                if (item.second !in setOf("application/xhtml+xml", "text/html")) return@mapNotNull null
                val resolved = URI(base.toURI()).resolve(item.first).normalize()
                val file = File(resolved)
                if (!file.canonicalPath.startsWith(directory.canonicalPath + File.separator) || !file.isFile) null
                else EpubChapter(file.nameWithoutExtension.replace('_', ' '), file)
            }
            require(chapters.isNotEmpty()) { "Este EPUB não possui capítulos XHTML compatíveis." }
            return EpubPublication(title, chapters)
        }
    }
}
