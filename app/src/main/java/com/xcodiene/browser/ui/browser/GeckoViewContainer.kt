package com.xcodiene.browser.ui.browser

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.xcodiene.browser.engine.GeckoBrowserEngine
import org.mozilla.geckoview.GeckoView

/**
 * Jetpack Compose host for the real Mozilla [GeckoView].
 *
 * Ensures safe session attachment when ready and clean detachment on disposal to avoid leaks.
 */
@Composable
fun GeckoViewContainer(
  engine: GeckoBrowserEngine,
  isSessionReady: Boolean,
  modifier: Modifier = Modifier,
) {
  var geckoViewRef by remember { mutableStateOf<GeckoView?>(null) }

  DisposableEffect(engine) {
    onDispose {
      geckoViewRef?.let(engine::detachFrom)
      geckoViewRef = null
    }
  }

  AndroidView(
    modifier = modifier.testTag("gecko_view"),
    factory = { context ->
      GeckoView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
        geckoViewRef = this
        if (isSessionReady) {
          engine.attachTo(this)
        }
      }
    },
    update = { view ->
      geckoViewRef = view
      if (isSessionReady) {
        engine.attachTo(view)
      } else {
        engine.detachFrom(view)
      }
    },
  )
}
