package com.xcodiene.browser.engine

import android.os.Handler
import android.os.Looper
import com.xcodiene.browser.common.AppResult
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.settings.SitePermissionPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError

/**
 * Represents an in-app permission prompt triggered by GeckoSession.PermissionDelegate.
 */
data class PendingPermissionPrompt(
  val id: Long,
  val origin: String,
  val permissionLabel: String,
  private val onResolve: (granted: Boolean) -> Unit,
) {
  fun resolve(granted: Boolean) {
    onResolve(granted)
  }
}

/**
 * Single-session Mozilla GeckoView 140.0 engine implementation.
 *
 * Manages:
 * - Lazy, one-time [org.mozilla.geckoview.GeckoRuntime] creation via [GeckoRuntimeProvider]
 * - Single [GeckoSession] creation, opening prior to display, and clean shutdown
 * - Safe [GeckoView] attach/detach without observer or view leaks
 * - Real URL loading, back/forward navigation, reload, stop, progress, title, security, and error reporting
 * - Live settings application (tracking protection, cookie behavior, Safe Browsing, theme, locales)
 * - Live [GeckoSession.PermissionDelegate] honoring user [BrowserSettings.sitePermissions]
 * - Real session history purge (`purgeHistory()`) and storage clearing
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

  private val _pendingPermission = MutableStateFlow<PendingPermissionPrompt?>(null)
  val pendingPermission: StateFlow<PendingPermissionPrompt?> = _pendingPermission.asStateFlow()

  @Volatile
  private var currentSettings: BrowserSettings = BrowserSettings()
  private var permissionPromptSeq: Long = 0L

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
      perms: List<ContentPermission>,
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

  private val permissionDelegate = object : GeckoSession.PermissionDelegate {
    override fun onContentPermissionRequest(
      session: GeckoSession,
      perm: ContentPermission,
    ): GeckoResult<Int>? {
      val policy = when (perm.permission) {
        GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION ->
          currentSettings.sitePermissions.location
        GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION ->
          currentSettings.sitePermissions.notifications
        else -> return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
      }

      val label = when (perm.permission) {
        GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "location"
        GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "notifications"
        else -> "site permission"
      }

      return when (policy) {
        SitePermissionPolicy.BLOCK -> GeckoResult.fromValue(ContentPermission.VALUE_DENY)
        SitePermissionPolicy.ALLOW -> GeckoResult.fromValue(ContentPermission.VALUE_ALLOW)
        SitePermissionPolicy.ASK -> {
          val result = GeckoResult<Int>()
          enqueuePermissionPrompt(origin = perm.uri, label = label) { granted ->
            result.complete(
              if (granted) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY,
            )
          }
          result
        }
      }
    }

    override fun onMediaPermissionRequest(
      session: GeckoSession,
      uri: String,
      video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
      audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
      callback: GeckoSession.PermissionDelegate.MediaCallback,
    ) {
      val wantsVideo = !video.isNullOrEmpty()
      val wantsAudio = !audio.isNullOrEmpty()

      val videoPolicy = currentSettings.sitePermissions.camera
      val audioPolicy = currentSettings.sitePermissions.microphone

      val videoBlocked = wantsVideo && videoPolicy == SitePermissionPolicy.BLOCK
      val audioBlocked = wantsAudio && audioPolicy == SitePermissionPolicy.BLOCK

      if ((!wantsVideo || videoBlocked) && (!wantsAudio || audioBlocked)) {
        callback.reject()
        return
      }

      val needsPrompt = (wantsVideo && videoPolicy == SitePermissionPolicy.ASK) ||
        (wantsAudio && audioPolicy == SitePermissionPolicy.ASK)

      val allowedVideo = if (wantsVideo && !videoBlocked) video.firstOrNull() else null
      val allowedAudio = if (wantsAudio && !audioBlocked) audio.firstOrNull() else null

      if (!needsPrompt) {
        callback.grant(allowedVideo, allowedAudio)
        return
      }

      val requestedLabel = buildString {
        if (wantsVideo && !videoBlocked) append("camera")
        if (wantsVideo && !videoBlocked && wantsAudio && !audioBlocked) append(" & ")
        if (wantsAudio && !audioBlocked) append("microphone")
      }.ifBlank { "media" }

      enqueuePermissionPrompt(origin = uri, label = requestedLabel) { granted ->
        if (granted) {
          callback.grant(allowedVideo, allowedAudio)
        } else {
          callback.reject()
        }
      }
    }

    override fun onAndroidPermissionsRequest(
      session: GeckoSession,
      permissions: Array<out String>?,
      callback: GeckoSession.PermissionDelegate.Callback,
    ) {
      // Android hardware/location/notification runtime permissions are not requested
      // in Stage 2.5's least-privilege manifest; reject cleanly without crashing.
      callback.reject()
    }
  }

  private fun enqueuePermissionPrompt(
    origin: String,
    label: String,
    onResolve: (Boolean) -> Unit,
  ) {
    // Reject any superseded prompt so its GeckoResult/callback never leaks or hangs.
    _pendingPermission.value?.resolve(false)
    val id = ++permissionPromptSeq
    _pendingPermission.value = PendingPermissionPrompt(
      id = id,
      origin = origin,
      permissionLabel = label,
      onResolve = { granted ->
        if (_pendingPermission.value?.id == id) {
          _pendingPermission.value = null
        }
        onResolve(granted)
      },
    )
  }

  fun respondToPendingPermission(granted: Boolean) {
    _pendingPermission.value?.resolve(granted)
  }

  /**
   * Applies updated [BrowserSettings] live to both [GeckoRuntime] and the active [GeckoSession].
   */
  fun applySettings(settings: BrowserSettings) {
    currentSettings = settings
    runOnMainThread {
      runtimeProvider.applySettings(settings)
      activeSession?.settings?.useTrackingProtection =
        settings.privacyConfig.trackingProtectionLevel != TrackingProtectionLevel.OFF
    }
  }

  override suspend fun initialize(): AppResult<Unit> {
    if (_engineState.value is EngineState.Ready && activeSession?.isOpen == true) {
      return AppResult.Success(Unit)
    }

    _engineState.value = EngineState.Initializing
    return try {
      val initAction = {
        val runtime = runtimeProvider.getOrCreate(currentSettings)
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

  /**
   * Purges back/forward navigation history for the active [GeckoSession].
   */
  fun clearSessionHistory(): AppResult<Unit> {
    val session = activeSession?.takeIf { it.isOpen }
      ?: return AppResult.Error("No active session to clear history from.")
    session.purgeHistory()
    _pageState.update { it.copy(canGoBack = false, canGoForward = false) }
    return AppResult.Success(Unit)
  }

  suspend fun clearCache(): AppResult<Unit> = runtimeProvider.clearCache()

  suspend fun clearCookiesAndSiteData(): AppResult<Unit> =
    runtimeProvider.clearCookiesAndSiteData()

  override suspend fun shutdown(): AppResult<Unit> {
    return try {
      runOnMainThread { releaseSessionInternal() }
      AppResult.Success(Unit)
    } catch (t: Throwable) {
      AppResult.Error(message = t.message ?: "Failed to close GeckoSession.", cause = t)
    }
  }

  /**
   * Synchronous cleanup entry point for [androidx.lifecycle.ViewModel.onCleared].
   */
  fun releaseSession() {
    releaseSessionInternal()
  }

  private fun releaseSessionInternal() {
    _pendingPermission.value?.resolve(false)
    _pendingPermission.value = null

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
      session.permissionDelegate = null
      if (session.isOpen) {
        session.close()
      }
    }
    activeSession = null
    pendingUrl = null
    _engineState.value = EngineState.Standby
  }

  private fun runOnMainThread(action: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      action()
    } else {
      mainHandler.post(action)
    }
  }

  private fun createSession(): GeckoSession {
    val useTrackingProtection =
      currentSettings.privacyConfig.trackingProtectionLevel != TrackingProtectionLevel.OFF

    val settings = GeckoSessionSettings.Builder()
      .usePrivateMode(false)
      .useTrackingProtection(useTrackingProtection)
      .build()

    return GeckoSession(settings).apply {
      navigationDelegate = this@GeckoBrowserEngine.navigationDelegate
      progressDelegate = this@GeckoBrowserEngine.progressDelegate
      contentDelegate = this@GeckoBrowserEngine.contentDelegate
      permissionDelegate = this@GeckoBrowserEngine.permissionDelegate
    }
  }
}
