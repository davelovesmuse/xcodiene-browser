package com.xcodiene.browser.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xcodiene.browser.R
import com.xcodiene.browser.engine.EngineState
import com.xcodiene.browser.engine.NavigationError
import com.xcodiene.browser.ui.settings.SettingsScreen

/**
 * Primary Stage 2 XCODIENE Browser screen powered by Mozilla GeckoView 140.0.
 */
@Composable
fun BrowserScreen(
  viewModel: BrowserViewModel,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val focusManager = LocalFocusManager.current

  BackHandler(enabled = uiState.isSettingsOpen) {
    viewModel.navigateSettingsBack()
  }

  BackHandler(enabled = !uiState.isSettingsOpen && uiState.pageState.canGoBack) {
    viewModel.onGoBack()
  }

  Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .imePadding(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      topBar = {
        BrowserTopChrome(
          uiState = uiState,
          onAddressChanged = viewModel::onAddressChanged,
          onAddressFocusChanged = viewModel::onAddressFocusChanged,
          onClearAddress = viewModel::onClearAddress,
          onSubmit = {
            if (viewModel.onSubmitAddress()) {
              focusManager.clearFocus()
            }
          },
          onDismissInputError = viewModel::onDismissInputError,
          onOpenSettings = {
            focusManager.clearFocus()
            viewModel.openSettings()
          },
        )
      },
      bottomBar = {
        BrowserBottomToolbar(
          canGoBack = uiState.pageState.canGoBack,
          canGoForward = uiState.pageState.canGoForward,
          isLoading = uiState.pageState.isLoading,
          canReload = uiState.pageState.url.isNotBlank() || uiState.pageState.error != null,
          onBack = viewModel::onGoBack,
          onForward = viewModel::onGoForward,
          onReloadOrStop = viewModel::onReloadOrStop,
          onHome = {
            focusManager.clearFocus()
            viewModel.onOpenHome()
          },
        )
      },
    ) { innerPadding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
      ) {
        val isReady = uiState.engineState is EngineState.Ready

        // Real Mozilla GeckoView host surface — kept mounted even while Settings is open.
        GeckoViewContainer(
          engine = viewModel.engine,
          isSessionReady = isReady,
          modifier = Modifier.fillMaxSize(),
        )

        val showStartSurface = uiState.pageState.url.isBlank() &&
          !uiState.pageState.isLoading &&
          uiState.pageState.error == null

        AnimatedVisibility(
          visible = showStartSurface,
          enter = fadeIn(tween(180)),
          exit = fadeOut(tween(180)),
        ) {
          StartSurfaceOverlay(
            engineState = uiState.engineState,
            searchEngineName = uiState.settings.searchEngine.displayName,
            activeProfileName = uiState.settings.activeProfile.name,
            protectionLabel = uiState.settings.privacyConfig.trackingProtectionLevel.label,
            vpnStatusLabel = uiState.networkPrivacy.status.label,
            isPrivateSession = uiState.sessionInfo.isPrivateSession,
            onOpenHome = {
              focusManager.clearFocus()
              viewModel.onOpenHome()
            },
            onOpenProfiles = {
              focusManager.clearFocus()
              viewModel.openSettings(com.xcodiene.browser.ui.settings.SettingsRoute.PROFILES)
            },
            onOpenPrivacyDashboard = {
              focusManager.clearFocus()
              viewModel.openSettings(com.xcodiene.browser.ui.settings.SettingsRoute.HUB)
            },
            onOpenIpPrivacy = {
              focusManager.clearFocus()
              viewModel.openSettings(com.xcodiene.browser.ui.settings.SettingsRoute.IP_PRIVACY)
            },
            onRetryEngine = viewModel::initializeEngine,
          )
        }

        val currentError = uiState.pageState.error
        if (currentError != null) {
          NavigationErrorOverlay(
            error = currentError,
            onRetry = viewModel::onRetryError,
            onOpenGoogle = {
              focusManager.clearFocus()
              viewModel.onOpenHome()
            },
          )
        }
      }
    }

    // Non-destructive Settings overlay preserves the exact GeckoSession and webpage underneath.
    AnimatedVisibility(
      visible = uiState.isSettingsOpen,
      enter = slideInHorizontally(initialOffsetX = { it / 3 }, animationSpec = tween(220)) + fadeIn(tween(180)),
      exit = slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(180)) + fadeOut(tween(150)),
    ) {
      SettingsScreen(
        settings = uiState.settings,
        networkPrivacy = uiState.networkPrivacy,
        sessionInfo = uiState.sessionInfo,
        route = uiState.settingsRoute,
        searchQuery = uiState.settingsSearchQuery,
        statusMessage = uiState.settingsStatusMessage,
        onConsumeStatusMessage = viewModel::consumeSettingsStatusMessage,
        onNavigateTo = viewModel::navigateSettingsTo,
        onBack = viewModel::navigateSettingsBack,
        onSearchQueryChanged = viewModel::onSettingsSearchChanged,
        onSelectProfile = viewModel::selectProfile,
        onSaveCustomProfile = viewModel::saveCustomProfile,
        onRenameCustomProfile = viewModel::renameCustomProfile,
        onDeleteCustomProfile = viewModel::deleteCustomProfile,
        onRestoreDefaultProfiles = viewModel::restoreDefaultProfiles,
        onTrackingProtectionChanged = viewModel::setTrackingProtectionLevel,
        onCookiePolicyChanged = viewModel::setCookiePolicy,
        onSafeBrowsingChanged = viewModel::setSafeBrowsingEnabled,
        onBlockFingerprintingChanged = viewModel::setBlockFingerprintingTrackers,
        onStorageIsolationChanged = viewModel::setStorageIsolationEnabled,
        onResetPrivacyConfiguration = viewModel::resetPrivacyConfiguration,
        onStartNewPrivacySession = viewModel::startNewPrivacySession,
        onRefreshVpnStatus = viewModel::refreshVpnStatus,
        onOpenIpExposureTest = viewModel::onOpenIpExposureTest,
        onSearchEngineChanged = viewModel::setSearchEngine,
        onBrowserLanguageChanged = viewModel::setBrowserLanguage,
        onSearchSuggestionsChanged = viewModel::setSearchSuggestionsEnabled,
        onThemeModeChanged = viewModel::setThemeMode,
        onCameraPermissionChanged = viewModel::setCameraPermission,
        onMicrophonePermissionChanged = viewModel::setMicrophonePermission,
        onLocationPermissionChanged = viewModel::setLocationPermission,
        onNotificationPermissionChanged = viewModel::setNotificationPermission,
        onUpsertLocationRule = { origin, policy ->
          viewModel.upsertSitePermissionRule(
            origin = origin,
            type = com.xcodiene.browser.privacy.SitePermissionType.LOCATION,
            policy = policy,
          )
        },
        onRevokeLocationRule = { origin ->
          viewModel.revokeSitePermissionRule(
            origin = origin,
            type = com.xcodiene.browser.privacy.SitePermissionType.LOCATION,
          )
        },
        onRevokeAllLocationRules = viewModel::revokeAllLocationRules,
        onClearPermissionHistory = viewModel::clearPermissionHistory,
        onRunSimulatedLocationTest = viewModel::runSimulatedLocationTest,
        onClearHistory = viewModel::clearSessionHistory,
        onClearCache = viewModel::clearCache,
        onClearCookiesAndSiteData = viewModel::clearCookiesAndSiteData,
      )
    }

    uiState.pendingPermission?.let { prompt ->
      AlertDialog(
        onDismissRequest = { viewModel.respondToPermission(false) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
          Text(
            text = if (prompt.isSimulated) {
              "Simulated Location Test"
            } else {
              stringResource(R.string.permission_prompt_title)
            },
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        },
        text = {
          Text(
            text = if (prompt.isSimulated) {
              "SIMULATED TEST DATA: Local check only. Allow ${prompt.origin} to access ${prompt.permissionLabel}? No GPS data is read or sent."
            } else {
              "Allow ${prompt.origin} to access ${prompt.permissionLabel}?"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        confirmButton = {
          Button(
            onClick = { viewModel.respondToPermission(true) },
            modifier = Modifier.testTag("permission_allow_button"),
          ) {
            Text(text = stringResource(R.string.permission_prompt_allow))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { viewModel.respondToPermission(false) },
            modifier = Modifier.testTag("permission_deny_button"),
          ) {
            Text(text = stringResource(R.string.permission_prompt_deny))
          }
        },
      )
    }
  }
}

@Composable
private fun BrowserTopChrome(
  uiState: BrowserUiState,
  onAddressChanged: (String) -> Unit,
  onAddressFocusChanged: (Boolean) -> Unit,
  onClearAddress: () -> Unit,
  onSubmit: () -> Unit,
  onDismissInputError: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val page = uiState.pageState
  val displayTitle = when {
    page.title.isNotBlank() -> page.title
    page.isLoading -> stringResource(R.string.browser_loading_label)
    page.url.isNotBlank() -> page.url
    else -> stringResource(R.string.browser_new_page_title)
  }

  val animatedProgress by animateFloatAsState(
    targetValue = if (page.isLoading) (page.progress / 100f).coerceIn(0.06f, 1f) else 0f,
    animationSpec = tween(durationMillis = 160),
    label = "page_progress",
  )

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Compact Page Title, Security & Settings Gear Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = if (page.isSecure) Icons.Outlined.Lock else Icons.Outlined.Public,
          contentDescription = if (page.isSecure) {
            stringResource(R.string.cd_security_secure)
          } else {
            stringResource(R.string.cd_security_insecure)
          },
          tint = if (page.isSecure) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = displayTitle,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .testTag("page_title_text"),
        )
        if (page.isLoading) {
          Text(
            text = "${page.progress}%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("loading_progress_percent"),
          )
        } else {
          Text(
            text = stringResource(R.string.brand_wordmark),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
          )
        }
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("settings_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.cd_settings),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      // Address / Search Bar + Go Button Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val barBorderColor = when {
          uiState.inputError != null -> MaterialTheme.colorScheme.error
          uiState.isAddressFocused -> MaterialTheme.colorScheme.primary
          else -> MaterialTheme.colorScheme.outlineVariant
        }

        Row(
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, barBorderColor, RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = if (page.isSecure && !uiState.isAddressFocused) {
              Icons.Outlined.Lock
            } else {
              Icons.Outlined.Search
            },
            contentDescription = stringResource(R.string.browser_address_placeholder),
            tint = if (uiState.isAddressFocused || page.isSecure) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(18.dp),
          )

          Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (uiState.addressInput.isEmpty()) {
              Text(
                text = "Search ${uiState.settings.searchEngine.displayName} or enter URL",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            BasicTextField(
              value = uiState.addressInput,
              onValueChange = onAddressChanged,
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
              ),
              cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go,
              ),
              keyboardActions = KeyboardActions(
                onGo = { onSubmit() },
              ),
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
                .onFocusChanged { focusState ->
                  onAddressFocusChanged(focusState.isFocused)
                }
                .testTag("address_input"),
            )
          }

          if (uiState.addressInput.isNotEmpty() && uiState.isAddressFocused) {
            IconButton(
              onClick = onClearAddress,
              modifier = Modifier.testTag("clear_address_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.cd_clear_address),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        Button(
          onClick = onSubmit,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("go_button"),
        ) {
          Text(
            text = stringResource(R.string.browser_go),
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.6.sp),
          )
        }
      }

      // Inline malformed / unsupported URL error banner
      AnimatedVisibility(visible = uiState.inputError != null) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .testTag("input_error_banner"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.WarningAmber,
              contentDescription = stringResource(R.string.cd_error_icon),
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = uiState.inputError.orEmpty(),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = onDismissInputError,
              modifier = Modifier.testTag("dismiss_input_error_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.browser_dismiss),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      // Thin electric-blue -> violet loading progress indicator
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(2.5.dp)
          .background(MaterialTheme.colorScheme.outlineVariant)
          .testTag("loading_progress_bar"),
      ) {
        if (animatedProgress > 0f) {
          Box(
            modifier = Modifier
              .fillMaxHeight()
              .fillMaxWidth(animatedProgress)
              .background(
                Brush.horizontalGradient(
                  colors = listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.secondary,
                  ),
                ),
              ),
          )
        }
      }
    }
  }
}

@Composable
private fun BrowserBottomToolbar(
  canGoBack: Boolean,
  canGoForward: Boolean,
  isLoading: Boolean,
  canReload: Boolean,
  onBack: () -> Unit,
  onForward: () -> Unit,
  onReloadOrStop: () -> Unit,
  onHome: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          enabled = canGoBack,
          modifier = Modifier.testTag("back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = if (canGoBack) {
              MaterialTheme.colorScheme.onSurface
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
          )
        }

        IconButton(
          onClick = onForward,
          enabled = canGoForward,
          modifier = Modifier.testTag("forward_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = stringResource(R.string.cd_forward),
            tint = if (canGoForward) {
              MaterialTheme.colorScheme.onSurface
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
          )
        }

        IconButton(
          onClick = onReloadOrStop,
          enabled = isLoading || canReload,
          modifier = Modifier.testTag("reload_button"),
        ) {
          Icon(
            imageVector = if (isLoading) Icons.Outlined.Close else Icons.Outlined.Refresh,
            contentDescription = if (isLoading) {
              stringResource(R.string.cd_stop)
            } else {
              stringResource(R.string.cd_reload)
            },
            tint = if (isLoading || canReload) {
              MaterialTheme.colorScheme.onSurface
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
          )
        }

        IconButton(
          onClick = onHome,
          modifier = Modifier.testTag("home_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Home,
            contentDescription = stringResource(R.string.cd_home),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartSurfaceOverlay(
  engineState: EngineState,
  searchEngineName: String,
  activeProfileName: String,
  protectionLabel: String,
  vpnStatusLabel: String,
  isPrivateSession: Boolean,
  onOpenHome: () -> Unit,
  onOpenProfiles: () -> Unit,
  onOpenPrivacyDashboard: () -> Unit,
  onOpenIpPrivacy: () -> Unit,
  onRetryEngine: () -> Unit,
) {
  val bg = MaterialTheme.colorScheme.background
  val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
  val electricBlue = MaterialTheme.colorScheme.primary
  val violet = MaterialTheme.colorScheme.secondary

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(listOf(surfaceLow, bg, bg)),
      )
      .drawBehind {
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(electricBlue.copy(alpha = 0.08f), Color.Transparent),
            center = Offset(size.width * 0.8f, size.height * 0.2f),
            radius = size.width * 0.7f,
          ),
          center = Offset(size.width * 0.8f, size.height * 0.2f),
          radius = size.width * 0.7f,
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(violet.copy(alpha = 0.09f), Color.Transparent),
            center = Offset(size.width * 0.2f, size.height * 0.7f),
            radius = size.width * 0.65f,
          ),
          center = Offset(size.width * 0.2f, size.height * 0.7f),
          radius = size.width * 0.65f,
        )
      }
      .padding(horizontal = 24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 440.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier
          .size(72.dp)
          .clip(RoundedCornerShape(18.dp))
          .border(
            width = 1.dp,
            brush = Brush.linearGradient(
              colors = listOf(electricBlue.copy(alpha = 0.65f), violet.copy(alpha = 0.65f)),
            ),
            shape = RoundedCornerShape(18.dp),
          ),
      ) {
        Image(
          painter = painterResource(id = R.drawable.xcodiene_icon_fg_1798129901505),
          contentDescription = stringResource(R.string.cd_brand_logo),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.brand_wordmark),
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = if (isPrivateSession) "PRIVATE SESSION" else stringResource(R.string.brand_product_label),
          style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 4.sp),
          color = if (isPrivateSession) electricBlue else violet,
        )
      }

      Text(
        text = stringResource(R.string.browser_start_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      // Live compact status pills reflecting real engine/DataStore/VPN state
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        HomepageStatusPill(
          label = "Profile: $activeProfileName",
          accent = electricBlue,
          onClick = onOpenProfiles,
          testTag = "home_profile_pill",
        )
        HomepageStatusPill(
          label = "ETP: $protectionLabel",
          accent = violet,
          onClick = onOpenPrivacyDashboard,
          testTag = "home_etp_pill",
        )
        HomepageStatusPill(
          label = vpnStatusLabel,
          accent = if (vpnStatusLabel.contains("Active", ignoreCase = true)) electricBlue else violet,
          onClick = onOpenIpPrivacy,
          testTag = "home_vpn_pill",
        )
      }

      when (engineState) {
        EngineState.Standby, EngineState.Initializing -> {
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = stringResource(R.string.browser_engine_initializing),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        EngineState.Ready -> {
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary),
              )
              Text(
                text = stringResource(R.string.browser_engine_ready),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }

          Spacer(modifier = Modifier.height(2.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Button(
              onClick = onOpenHome,
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("open_google_button"),
            ) {
              Text(
                text = "Open $searchEngineName",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.6.sp),
              )
            }
            OutlinedButton(
              onClick = onOpenPrivacyDashboard,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("home_privacy_button"),
            ) {
              Text(text = "Privacy")
            }
          }
        }

        is EngineState.Failed -> {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(R.string.browser_engine_failed_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
              )
              Text(
                text = engineState.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
              Button(
                onClick = onRetryEngine,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("retry_engine_button"),
              ) {
                Text(text = stringResource(R.string.browser_retry))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HomepageStatusPill(
  label: String,
  accent: Color,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(50),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
    modifier = Modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(50))
      .clickable(onClick = onClick)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(accent),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun NavigationErrorOverlay(
  error: NavigationError,
  onRetry: () -> Unit,
  onOpenGoogle: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .padding(24.dp)
      .testTag("navigation_error_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
      modifier = Modifier.widthIn(max = 440.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = if (error.isSecurityError) {
            Icons.Outlined.WarningAmber
          } else {
            Icons.Outlined.ErrorOutline
          },
          contentDescription = stringResource(R.string.cd_error_icon),
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(36.dp),
        )

        Text(
          text = if (error.isSecurityError) {
            stringResource(R.string.browser_error_security_title)
          } else {
            stringResource(R.string.browser_error_title)
          },
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )

        Text(
          text = error.message,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        if (!error.uri.isNullOrBlank()) {
          Text(
            text = error.uri,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
          )
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = stringResource(R.string.browser_error_code_format, error.category, error.code),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
          Button(
            onClick = onRetry,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("error_retry_button"),
          ) {
            Text(text = stringResource(R.string.browser_retry))
          }

          OutlinedButton(
            onClick = onOpenGoogle,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("error_home_button"),
          ) {
            Text(text = stringResource(R.string.browser_open_google))
          }
        }
      }
    }
  }
}
