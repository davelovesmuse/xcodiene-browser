package com.xcodiene.browser.bookmarks

import kotlinx.coroutines.flow.StateFlow

/**
 * Immutable bookmark record.
 */
data class BookmarkItem(
  val id: String,
  val title: String,
  val url: String,
  val folder: String? = null,
  val createdAtEpochMs: Long = 0L,
)

/**
 * Storage boundary for bookmarks (implementation deferred to a later stage).
 */
interface BookmarkRepositoryContract {
  val bookmarks: StateFlow<List<BookmarkItem>>
}
