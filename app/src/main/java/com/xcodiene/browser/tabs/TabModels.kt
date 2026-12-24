package com.xcodiene.browser.tabs

import kotlinx.coroutines.flow.StateFlow

/**
 * Immutable representation of a browser tab.
 */
data class BrowserTab(
  val id: String,
  val title: String,
  val url: String,
  val isPrivate: Boolean = false,
  val isLoading: Boolean = false,
  val createdAtEpochMs: Long = 0L,
)

/**
 * Immutable state snapshot for tab management.
 */
data class TabCollectionState(
  val tabs: List<BrowserTab> = emptyList(),
  val activeTabId: String? = null,
)

/**
 * Boundary interface for tab orchestration (implementation deferred to Stage 2+).
 */
interface TabManagerContract {
  val state: StateFlow<TabCollectionState>
}
