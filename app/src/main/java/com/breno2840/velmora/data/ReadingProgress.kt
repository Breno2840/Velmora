package com.breno2840.velmora.data

/**
 * Reader position uses a zero-based pageIndex internally.
 * Convert to a one-based page number only when presenting it to the reader UI.
 */
data class ReadingProgress(
    val mangaId: String,
    val chapterId: String,
    val pageIndex: Int,
    val pageCount: Int,
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
) {
    init {
        require(mangaId.isNotBlank()) { "mangaId cannot be blank" }
        require(chapterId.isNotBlank()) { "chapterId cannot be blank" }
        require(pageCount >= 0) { "pageCount cannot be negative" }
        require(pageIndex >= 0) { "pageIndex cannot be negative" }
        require(pageCount == 0 || pageIndex < pageCount) {
            "pageIndex must point to an existing page"
        }
    }

    val pageNumber: Int
        get() = if (pageCount == 0) 0 else pageIndex + 1

    val isComplete: Boolean
        get() = pageCount > 0 && pageIndex == pageCount - 1
}
