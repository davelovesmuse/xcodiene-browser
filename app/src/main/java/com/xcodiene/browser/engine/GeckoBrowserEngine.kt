package com.xcodiene.browser.engine

import android.os.Handler
import android.os.Looper
import com.xcodiene.browser.common.AppResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError

/**
 * Single-session Mozilla GeckoView 140.0 engine implementation for Stage 2.
 *
 * Manages:
 * - Lazy, one-time [GeckoRuntime] creation via [GeckoRuntimeProvider]
 * - Single [GeckoSession] creation, opening prior to display, and clean shutdown
 * - Safe [GeckoView] attach/detach without observer or view leaks
 * - Real URL loading, back/forward navigation, reload, stop, progress, title, security, and error reporting
 */
class GeckoBrowserEngine(
  private val runtimeProvider: GeckoRuntimeProvider,
) : BrowserEngineContract {

  private val mainHandler = Handler(Looper.getMainLooper())

  private val _engineState = MutableStateFlow<EngineState>(EngineState.Standby)
  val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

  override val state: EngineState
    get() = _engineState.value

  private val _pageState = MutableStateFlow(BrowserPageState())
  val pageState: StateFlow<BrowserPageState> = _pageState.asStateFlow()

  private var activeSession: GeckoSession? = null
  private var attachedView: GeckoView? = null
  private var pendingUrl: String? = null

  private val navigationDelegate = object : GeckoSession.NavigationDelegate {
    override fun onLoadRequest(
      session: GeckoSession,
      request: GeckoSession.NavigationDelegate.LoadRequest,
    ): GeckoResult<AllowOrDeny> {
      return when (GeckoErrorMapper.isSupportedNavigationUri(request.uri)) {
        is AppResult.Success -> GeckoResult.allow()
        is AppResult.Error -> GeckoResult.deny()
      }
    }

    override fun onLocationChange(
      session: GeckoSession,
      url: String?,
      perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
      hasUserGesture: Boolean,
    ) {
      val cleanUrl = url.orEmpty()
      if (cleanUrl == "about:blank") return
      _pageState.update { current ->
        current.copy(
          url = cleanUrl,
          isSecure = cleanUrl.startsWith("https://", ignoreCase = true),
          error = null,
        )
      }
    }

    override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
      _pageState.update { it.copy(canGoBack = canGoBack) }
    }

    override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
      _pageState.update { it.copy(canGoForward = canGoForward) }
    }

    override fun onLoadError(
      session: GeckoSession,
      uri: String?,
      error: WebRequestError,
    ): GeckoResult<String>? {
      val mapped = GeckoErrorMapper.toNavigationError(uri = uri, error = error)
      _pageState.update { current ->
        current.copy(
          isLoading = false,
          progress = 0,
          error = mapped,
        )
      }
      // Return null so the Compose layer renders a clean native error screen instead of custom HTML.
      return null
    }
  }

  private val progressDelegate = object : GeckoSession.ProgressDelegate {
    override fun onPageStart(session: GeckoSession, url: String) {
      if (url == "about:blank") return
      _pageState.update { current ->
        current.copy(
          url = url,
          isLoading = true,
          progress = 10,
          error = null,
        )
      }
    }

    override fun onProgressChange(session: GeckoSession, progress: Int) {
      val clamped = progress.coerceIn(0, 100)
      _pageState.update { current ->
        current.copy(
          progress = clamped,
          isLoading = clamped in 1..99,
        )
      }
    }

    override fun onPageStop(session: GeckoSession, success: Boolean) {
      _pageState.update { current ->
        current.copy(
          isLoading = false,
          progress = if (success) 100 else 0,
        )
      }
    }

    override fun onSecurityChange(
      session: GeckoSession,
      securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
    ) {
      _pageState.update { current ->
        current.copy(isSecure = securityInfo.isSecure)
      }
    }
  }

  private val contentDelegate = object : GeckoSession.ContentDelegate {
    override fun onTitleChange(session: GeckoSession, title: String?) {
      _pageState.update { current ->
        current.copy(title = title.orEmpty())
      }
    }
  }

  override suspend fun initialize(): AppResult<Unit> {
    if (_engineState.value is EngineState.Ready && activeSession?.isOpen == true) {
      return AppResult.Success(Unit)
    }

    _engineState.value = EngineState.Initializing
    return try {
      val initAction = {
        val runtime = runtimeProvider.getOrCreate()
        val session = activeSession ?: createSession().also { activeSession = it }
        if (!session.isOpen) {
          session.open(runtime)
        }
        _engineState.value = EngineState.Ready
        pendingUrl?.let { queued ->
          pendingUrl = null
          session.loadUri(queued)
        }
      }

      if (Looper.myLooper() == Looper.getMainLooper()) {
        initAction()
      } else {
        var thrown: Throwable? = null
        val latch = java.util.concurrent.CountDownLatch(1)
        mainHandler.post {
          try {
            initAction()
          } catch (t: Throwable) {
            thrown = t
          } finally {
            latch.countDown()
          }
        }
        latch.await()
        thrown?.let { throw it }
      }

      AppResult.Success(Unit)
    } catch (t: Throwable) {
      val message = t.message ?: "Failed to initialize Mozilla GeckoView runtime."
      _engineState.value = EngineState.Failed(reason = message, cause = t)
      AppResult.Error(message = message, cause = t)
    }
  }

  /**
   * Attaches the opened [GeckoSession] to [view], releasing any previous attachment first.
   */
  fun attachTo(view: GeckoView) {
    val session = activeSession ?: return
    if (!session.isOpen) return

    if (attachedView === view && view.session === session) {
      return
    }

    attachedView?.let { previous ->
      if (previous !== view && previous.session === session) {
        previous.releaseSession()
      }
    }

    if (view.session !== session) {
      view.releaseSession()
      view.setSession(session)
    }
    attachedView = view
  }

  /**
   * Safely detaches the active [GeckoSession] from [view] without closing the session.
   */
  fun detachFrom(view: GeckoView) {
    val session = activeSession
    if (session != null && view.session === session) {
      view.releaseSession()
    }
    if (attachedView === view) {
      attachedView = null
    }
  }

  fun loadUrl(url: String) {
    when (val validation = GeckoErrorMapper.isSupportedNavigationUri(url)) {
      is AppResult.Error -> {
        _pageState.update { current ->
          current.copy(
            isLoading = false,
            progress = 0,
            error = NavigationError(
              uri = url,
              category = WebRequestError.ERROR_CATEGORY_URI,
              code = WebRequestError.ERROR_MALFORMED_URI,
              message = validation.message,
              isSecurityError = false,
            ),
          )
        }
      }

      is AppResult.Success -> {
        val target = validation.data
        val session = activeSession
        if (session == null || !session.isOpen) {
          pendingUrl = target
          return
        }
        _pageState.update { current ->
          current.copy(
            url = target,
            isLoading = true,
            progress = 5,
            error = null,
          )
        }
        session.loadUri(target)
      }
    }
  }

  fun goBack() {
    activeSession?.takeIf { it.isOpen && _pageState.value.canGoBack }?.goBack()
  }

  fun goForward() {
    activeSession?.takeIf { it.isOpen && _pageState.value.canGoForward }?.goForward()
  }

  fun reload() {
    val session = activeSession?.takeIf { it.isOpen } ?: return
    val failedUri = _pageState.value.error?.uri
    if (!failedUri.isNullOrBlank()) {
      loadUrl(failedUri)
    } else if (_pageState.value.url.isNotBlank()) {
      _pageState.update { it.copy(error = null, isLoading = true, progress = 10) }
      session.reload()
    }
  }

  fun stop() {
    activeSession?.takeIf { it.isOpen }?.stop()
    _pageState.update { it.copy(isLoading = false, progress = 0) }
  }

  fun clearError() {
    _pageState.update { it.copy(error = null) }
  }

  override suspend fun shutdown(): AppResult<Unit> {
    return try {
      val closeAction = {
        attachedView?.let { view ->
          if (view.session === activeSession) {
            view.releaseSession()
          }
        }
        attachedView = null

        activeSession?.let { session ->
          session.navigationDelegate = null
          session.progressDelegate = null
          session.contentDelegate = null
          if (session.isOpen) {
            session.close()
          }
        }
        activeSession = null
        pendingUrl = null
        _engineState.value = EngineState.Standby
      }

      if (Looper.myLooper() == Looper.getMainLooper()) {
        closeAction()
      } else {
        mainHandler.post { closeAction() }
      }
      AppResult.Success(Unit)
    } catch (t: Throwable) {
      AppResult.Error(message = t.message ?: "Failed to close GeckoSession.", cause = t)
    }
  }

  /**
   * Synchronous cleanup entry point for [androidx.lifecycle.ViewModel.onCleared].
   */
  fun releaseSession() {
    attachedView?.let { view ->
      if (view.session === activeSession) {
        view.releaseSession()
      }
    }
    attachedView = null

    activeSession?.let { session ->
      session.navigationDelegate = null
      session.progressDelegate = null
      session.contentDelegate = null
      if (session.isOpen) {
        session.close()
      }
    }
    activeSession = null
    pendingUrl = null
    _engineState.value = EngineState.Standby
  }

  private fun createSession(): GeckoSession {
    val settings = GeckoSessionSettings.Builder()
      .usePrivateMode(false)
      .useTrackingProtection(false)
      .build()

    return GeckoSession(settings).apply {
      navigationDelegate = this@GeckoBrowserEngine.navigationDelegate
      progressDelegate = this@GeckoBrowserEngine.progressDelegate
      contentDelegate = this@GeckoBrowserEngine.contentDelegate
    }
  }
}
