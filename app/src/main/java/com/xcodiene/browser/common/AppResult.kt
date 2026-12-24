package com.xcodiene.browser.common

/**
 * Type-safe result wrapper for operations across XCODIENE Browser modules.
 */
sealed interface AppResult<out T> {
  data class Success<out T>(val data: T) : AppResult<T>

  data class Error(val message: String, val cause: Throwable? = null) : AppResult<Nothing>
}
