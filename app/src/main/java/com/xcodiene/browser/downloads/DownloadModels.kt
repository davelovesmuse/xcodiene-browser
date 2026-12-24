package com.xcodiene.browser.downloads

import kotlinx.coroutines.flow.StateFlow

/**
 * Lifecycle state of a single file download.
 */
sealed interface DownloadState {
  data object Queued : DownloadState

  data class InProgress(val bytesDownloaded: Long, val totalBytes: Long?) : DownloadState

  data class Completed(val destinationUri: String) : DownloadState

  data class Failed(val reason: String) : DownloadState

  data object Cancelled : DownloadState
}

/**
 * Immutable download item descriptor.
 */
data class DownloadItem(
  val id: String,
  val fileName: String,
  val sourceUrl: String,
  val mimeType: String?,
  val state: DownloadState,
)

/**
 * Contract for coordinating browser downloads (implementation deferred to a later stage).
 */
interface DownloadManagerContract {
  val downloads: StateFlow<List<DownloadItem>>
}
