package com.xcodiene.browser.common

import android.os.Build
import com.xcodiene.browser.BuildConfig

/**
 * Centralized application metadata and Stage 1 architecture constants.
 */
object AppMetadata {
  const val PRODUCT_NAME: String = "XCODIENE Browser"
  const val STAGE_NUMBER: Int = 1
  const val BASE_PACKAGE: String = "com.xcodiene.browser"
  const val APPLICATION_ID: String = BuildConfig.APPLICATION_ID
  const val VERSION_NAME: String = BuildConfig.VERSION_NAME
  const val VERSION_CODE: Int = BuildConfig.VERSION_CODE
  const val MIN_SDK: Int = 26
  const val TARGET_SDK: Int = 37
  val deviceApiLevel: Int
    get() = Build.VERSION.SDK_INT
}
