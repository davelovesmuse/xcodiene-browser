package com.xcodiene.browser.engine

import android.os.Handler
import android.os.Looper
import com.xcodiene.browser.common.AppResult
import com.xcodiene.browser.privacy.SitePermissionType
import com.xcodiene.browser.privacy.SitePermissionsCodec
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.settings.BrowserProfile
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.settings.BrowserUserAgentMode
import com.xcodiene.browser.settings.BrowserViewportMode
import com.xcodiene.browser.settings.SitePermissionPolicy
import java.util.UUID
import java.util.concurrent.CountDownLatch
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
 * Represents an in-app permission prompt triggered by GeckoSession.PermissionDelegate
 * or the clearly-marked local simulated location test environment.
 */
data class PendingPermissionPrompt(
  val id: Long,
  val origin: String,
  val permissionLabel: String,
  val permissionType: SitePermissionType = SitePermissionType.LOCATION,
  val isSimulated: Boolean = false,
  private val onResolve: (granted: Boolean) -> Unit,
) {
  fun resolve(granted: Boolean) {
    onResolve(granted)
  }
}

/**
 * Logged event emitted whenever a website (or simulated test) triggers a permission decision.
 */
data class PermissionDecisionEvent(
  val origin: String,
  val type: SitePermissionType,
  val decisionLabel: String,
  val isSimulated: Boolean,
)

/**
 * Metadata describing the currently active GeckoSession isolation mode.
 */
data class SessionPrivacyInfo(
  val isPrivateSession: Boolean = false,
  val sessionIdShort: String = "default",
)

/**
 * Single-session Mozilla GeckoView 140.0 engine implementation.
 *
 * Applies browser presentation profiles (user-agent mode, viewport mode, optional custom UA),
 * enforces per-origin and global site permission policies, logs decisions, and supports
 * starting a fresh isolated privacy session via a new contextId / private mode.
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

  private val _sessionInfo = MutableStateFlow(SessionPrivacyInfo())
  val sessionInfo: StateFlow<SessionPrivacyInfo> = _sessionInfo.asStateFlow()

  @Volatile
  var onPermissionDecision: ((PermissionDecisionEvent) -> Unit)? = null

  @Volatile
  private var currentSettings: BrowserSettings = BrowserSettings()
  private var permissionPromptSeq: Long = 0L

  private var activeSession: GeckoSession? = null
  private var activeContextId: String? = null
  private var isPrivateModeActive: Boolean = false
  private var attachedView: GeckoView? = null
  private var pendingUrl: String? = null
  private var appliedProfileSignature: String? = null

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
      val type = when (perm.permission) {
        GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> SitePermissionType.LOCATION
        GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION ->
          SitePermissionType.NOTIFICATIONS
        else -> return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
      }

      val policy = resolvePolicy(perm.uri, type)
      val label = type.displayName.lowercase()

      return when (policy) {
        SitePermissionPolicy.BLOCK -> {
          emitDecision(perm.uri, type, "Blocked (policy)", isSimulated = false)
          GeckoResult.fromValue(ContentPermission.VALUE_DENY)
        }
        SitePermissionPolicy.ALLOW -> {
          emitDecision(perm.uri, type, "Allowed (policy)", isSimulated = false)
          GeckoResult.fromValue(ContentPermission.VALUE_ALLOW)
        }
        SitePermissionPolicy.ASK -> {
          val result = GeckoResult<Int>()
          enqueuePermissionPrompt(
            origin = perm.uri,
            label = label,
            type = type,
            isSimulated = false,
          ) { granted ->
            emitDecision(
              perm.uri,
              type,
              if (granted) "Allowed (prompt)" else "Denied (prompt)",
              isSimulated = false,
            )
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

      val videoPolicy = resolvePolicy(uri, SitePermissionType.CAMERA)
      val audioPolicy = resolvePolicy(uri, SitePermissionType.MICROPHONE)

      val videoBlocked = wantsVideo && videoPolicy == SitePermissionPolicy.BLOCK
      val audioBlocked = wantsAudio && audioPolicy == SitePermissionPolicy.BLOCK

      if ((!wantsVideo || videoBlocked) && (!wantsAudio || audioBlocked)) {
        if (wantsVideo) emitDecision(uri, SitePermissionType.CAMERA, "Blocked (policy)", false)
        if (wantsAudio) emitDecision(uri, SitePermissionType.MICROPHONE, "Blocked (policy)", false)
        callback.reject()
        return
      }

      val needsPrompt = (wantsVideo && videoPolicy == SitePermissionPolicy.ASK) ||
        (wantsAudio && audioPolicy == SitePermissionPolicy.ASK)

      val allowedVideo = if (wantsVideo && !videoBlocked) video.firstOrNull() else null
      val allowedAudio = if (wantsAudio && !audioBlocked) audio.firstOrNull() else null

      if (!needsPrompt) {
        if (allowedVideo != null) {
          emitDecision(uri, SitePermissionType.CAMERA, "Allowed (policy)", false)
        }
        if (allowedAudio != null) {
          emitDecision(uri, SitePermissionType.MICROPHONE, "Allowed (policy)", false)
        }
        callback.grant(allowedVideo, allowedAudio)
        return
      }

      val requestedLabel = buildString {
        if (wantsVideo && !videoBlocked) append("camera")
        if (wantsVideo && !videoBlocked && wantsAudio && !audioBlocked) append(" & ")
        if (wantsAudio && !audioBlocked) append("microphone")
      }.ifBlank { "media" }
      val primaryType = if (wantsVideo && !videoBlocked) {
        SitePermissionType.CAMERA
      } else {
        SitePermissionType.MICROPHONE
      }

      enqueuePermissionPrompt(
        origin = uri,
        label = requestedLabel,
        type = primaryType,
        isSimulated = false,
      ) { granted ->
        if (allowedVideo != null) {
          emitDecision(
            uri,
            SitePermissionType.CAMERA,
            if (granted) "Allowed (prompt)" else "Denied (prompt)",
            false,
          )
        }
        if (allowedAudio != null) {
          emitDecision(
            uri,
            SitePermissionType.MICROPHONE,
            if (granted) "Allowed (prompt)" else "Denied (prompt)",
            false,
          )
        }
        if (granted) callback.grant(allowedVideo, allowedAudio) else callback.reject()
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

  private fun resolvePolicy(origin: String, type: SitePermissionType): SitePermissionPolicy {
    val overrideRule = SitePermissionsCodec.findMatchingRule(
      rules = currentSettings.sitePermissionRules,
      rawOrigin = origin,
      type = type,
    )
    if (overrideRule != null) return overrideRule.policy
    return when (type) {
      SitePermissionType.LOCATION -> currentSettings.sitePermissions.location
      SitePermissionType.CAMERA -> currentSettings.sitePermissions.camera
      SitePermissionType.MICROPHONE -> currentSettings.sitePermissions.microphone
      SitePermissionType.NOTIFICATIONS -> currentSettings.sitePermissions.notifications
    }
  }

  private fun emitDecision(
    origin: String,
    type: SitePermissionType,
    decisionLabel: String,
    isSimulated: Boolean,
  ) {
    onPermissionDecision?.invoke(
      PermissionDecisionEvent(
        origin = origin,
        type = type,
        decisionLabel = decisionLabel,
        isSimulated = isSimulated,
      ),
    )
  }

  /**
   * Executes a clearly labeled simulated location permission test against the active
   * global + per-site rules. Never alters GPS or falsifies location to external sites.
   */
  fun runSimulatedLocationTest(origin: String = "https://simulated-test.local") {
    val effectivePolicy = resolvePolicy(origin, SitePermissionType.LOCATION)
    when (effectivePolicy) {
      SitePermissionPolicy.BLOCK -> {
        emitDecision(origin, SitePermissionType.LOCATION, "Blocked (simulated test)", true)
      }
      SitePermissionPolicy.ALLOW -> {
        emitDecision(origin, SitePermissionType.LOCATION, "Allowed (simulated test)", true)
      }
      SitePermissionPolicy.ASK -> {
        enqueuePermissionPrompt(
          origin = origin,
          label = "location (SIMULATED TEST)",
          type = SitePermissionType.LOCATION,
          isSimulated = true,
        ) { granted ->
          emitDecision(
            origin = origin,
            type = SitePermissionType.LOCATION,
            decisionLabel = if (granted) "Allowed (simulated test)" else "Denied (simulated test)",
            isSimulated = true,
          )
        }
      }
    }
  }

  private fun enqueuePermissionPrompt(
    origin: String,
    label: String,
    type: SitePermissionType,
    isSimulated: Boolean,
    onResolve: (Boolean) -> Unit,
  ) {
    _pendingPermission.value?.resolve(false)
    val id = ++permissionPromptSeq
    _pendingPermission.value = PendingPermissionPrompt(
      id = id,
      origin = origin,
      permissionLabel = label,
      permissionType = type,
      isSimulated = isSimulated,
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
   * Applies updated [BrowserSettings] (privacy, runtime options, and active browser profile)
   * live to both [GeckoRuntime] and the active [GeckoSession].
   * Reloads the current page only when the presentation profile actually changed.
   */
  fun applySettings(settings: BrowserSettings) {
    val profile = settings.activeProfile
    val nextSignature = profileSignature(profile)
    val profileChanged = appliedProfileSignature != null && appliedProfileSignature != nextSignature
    currentSettings = settings

    runOnMainThread {
      runtimeProvider.applySettings(settings)
      activeSession?.let { session ->
        applyProfileToSessionSettings(session.settings, profile)
        session.settings.useTrackingProtection =
          settings.privacyConfig.trackingProtectionLevel != TrackingProtectionLevel.OFF
        appliedProfileSignature = nextSignature
        if (profileChanged && session.isOpen && _pageState.value.url.isNotBlank()) {
          session.reload()
        }
      }
    }
  }

  override suspend fun initialize(): AppResult<Unit> {
    if (_engineState.value is EngineState.Ready && activeSession?.isOpen == true) {
      return AppResult.Success(Unit)
    }

    _engineState.value = EngineState.Initializing
    return try {
      runBlockingOnMain {
        val runtime = runtimeProvider.getOrCreate(currentSettings)
        val session = activeSession ?: createSession(
          privateMode = isPrivateModeActive,
          contextId = activeContextId,
        ).also { activeSession = it }
        if (!session.isOpen) {
          session.open(runtime)
        }
        _engineState.value = EngineState.Ready
        pendingUrl?.let { queued ->
          pendingUrl = null
          session.loadUri(queued)
        }
      }
      AppResult.Success(Unit)
    } catch (t: Throwable) {
      val message = t.message ?: "Failed to initialize Mozilla GeckoView runtime."
      _engineState.value = EngineState.Failed(reason = message, cause = t)
      AppResult.Error(message = message, cause = t)
    }
  }

  /**
   * Replaces the active session with a brand-new isolated [GeckoSession] using a fresh
   * `contextId` and private mode, purging any previous isolated context storage.
   */
  suspend fun startNewPrivacySession(privateMode: Boolean = true): AppResult<SessionPrivacyInfo> {
    return try {
      val newContextId = UUID.randomUUID().toString()
      val newShortId = newContextId.take(8)
      runBlockingOnMain {
        val oldContextId = activeContextId
        val viewToReattach = attachedView
        releaseSessionInternal(keepViewRef = false)

        if (!oldContextId.isNullOrBlank()) {
          runtimeProvider.clearDataForSessionContext(oldContextId)
        }

        isPrivateModeActive = privateMode
        activeContextId = newContextId
        _pageState.value = BrowserPageState()

        val runtime = runtimeProvider.getOrCreate(currentSettings)
        val freshSession = createSession(
          privateMode = privateMode,
          contextId = newContextId,
        )
        freshSession.open(runtime)
        activeSession = freshSession
        _engineState.value = EngineState.Ready
        _sessionInfo.value = SessionPrivacyInfo(
          isPrivateSession = privateMode,
          sessionIdShort = newShortId,
        )

        viewToReattach?.let { view ->
          attachTo(view)
        }
      }
      AppResult.Success(_sessionInfo.value)
    } catch (t: Throwable) {
      AppResult.Error(
        message = t.message ?: "Could not start a new isolated privacy session.",
        cause = t,
      )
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

  fun releaseSession() {
    releaseSessionInternal()
  }

  private fun releaseSessionInternal(keepViewRef: Boolean = false) {
    _pendingPermission.value?.resolve(false)
    _pendingPermission.value = null

    attachedView?.let { view ->
      if (view.session === activeSession) {
        view.releaseSession()
      }
    }
    if (!keepViewRef) {
      attachedView = null
    }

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

  private fun runBlockingOnMain(action: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      action()
      return
    }
    var thrown: Throwable? = null
    val latch = CountDownLatch(1)
    mainHandler.post {
      try {
        action()
      } catch (t: Throwable) {
        thrown = t
      } finally {
        latch.countDown()
      }
    }
    latch.await()
    thrown?.let { throw it }
  }

  private fun createSession(privateMode: Boolean, contextId: String?): GeckoSession {
    val profile = currentSettings.activeProfile
    val useTrackingProtection =
      currentSettings.privacyConfig.trackingProtectionLevel != TrackingProtectionLevel.OFF

    val builder = GeckoSessionSettings.Builder()
      .usePrivateMode(privateMode)
      .useTrackingProtection(useTrackingProtection)
      .userAgentMode(toGeckoUserAgentMode(profile.userAgentMode))
      .viewportMode(toGeckoViewportMode(profile.viewportMode))

    if (!contextId.isNullOrBlank()) {
      builder.contextId(contextId)
    }
    if (!profile.userAgentOverride.isNullOrBlank()) {
      builder.userAgentOverride(profile.userAgentOverride)
    }

    appliedProfileSignature = profileSignature(profile)

    return GeckoSession(builder.build()).apply {
      navigationDelegate = this@GeckoBrowserEngine.navigationDelegate
      progressDelegate = this@GeckoBrowserEngine.progressDelegate
      contentDelegate = this@GeckoBrowserEngine.contentDelegate
      permissionDelegate = this@GeckoBrowserEngine.permissionDelegate
    }
  }

  private fun applyProfileToSessionSettings(
    settings: GeckoSessionSettings,
    profile: BrowserProfile,
  ) {
    settings.userAgentMode = toGeckoUserAgentMode(profile.userAgentMode)
    settings.viewportMode = toGeckoViewportMode(profile.viewportMode)
    settings.userAgentOverride = profile.userAgentOverride?.takeIf { it.isNotBlank() }
  }

  private fun profileSignature(profile: BrowserProfile): String =
    "${profile.userAgentMode.id}|${profile.viewportMode.id}|${profile.userAgentOverride.orEmpty()}"

  private fun toGeckoUserAgentMode(mode: BrowserUserAgentMode): Int = when (mode) {
    BrowserUserAgentMode.MOBILE -> GeckoSessionSettings.USER_AGENT_MODE_MOBILE
    BrowserUserAgentMode.DESKTOP -> GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
  }

  private fun toGeckoViewportMode(mode: BrowserViewportMode): Int = when (mode) {
    BrowserViewportMode.MOBILE -> GeckoSessionSettings.VIEWPORT_MODE_MOBILE
    BrowserViewportMode.DESKTOP -> GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
  }
}
