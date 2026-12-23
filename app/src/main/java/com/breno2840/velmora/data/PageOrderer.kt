package com.breno2840.velmora.data

import com.breno2840.velmora.util.PageNameComparator
import java.util.Locale

/**
 * Converts archive entry names into a stable, one-based page sequence.
 *
 * This class deliberately does not decode images. Archive extraction, image validation,
 * and bitmap decoding belong to later layers of the import pipeline.
 */
object PageOrderer {
    private val comparator = PageNameComparator()

    private val supportedExtensions = setOf("jpg", "jpeg", "png", "webp", "bmp")

    fun order(entryNames: Iterable<String>): List<MangaPage> {
        val orderedNames = entryNames
            .map { it.replace('\\', '/') }
            .filter(::isPageImage)
            .distinct()
            .sortedWith(comparator)

        return orderedNames.mapIndexed { index, name ->
            MangaPage(
                sourceName = name,
                displayIndex = index + 1,
                mimeType = mimeTypeFor(name)
            )
        }
    }

    private fun isPageImage(path: String): Boolean {
        val name = path.substringAfterLast('/')
        if (name.isBlank() || name.startsWith(".") || name == "__MACOSX") return false

        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return extension in supportedExtensions
    }

    private fun mimeTypeFor(path: String): String? = when (
        path.substringAfterLast('.', "").lowercase(Locale.ROOT)
    ) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "bmp" -> "image/bmp"
        else -> null
    }
}
