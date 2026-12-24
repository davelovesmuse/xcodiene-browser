package com.xcodiene.browser.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.xcodiene.browser.R
import com.xcodiene.browser.engine.SessionPrivacyInfo
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.NetworkPrivacySnapshot
import com.xcodiene.browser.privacy.SitePermissionType
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.privacy.VpnConnectionStatus
import com.xcodiene.browser.settings.AppThemeMode
import com.xcodiene.browser.settings.BrowserLanguage
import com.xcodiene.browser.settings.BrowserProfile
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.settings.SearchEngine
import com.xcodiene.browser.settings.SitePermissionPolicy

/**
 * Module 6 — Searchable Settings Hub & Central Privacy Dashboard host.
 * Routes between HUB and modular Stage 2.5 sub-screens while keeping GeckoView live underneath.
 */
@Composable
fun SettingsScreen(
  settings: BrowserSettings,
  networkPrivacy: NetworkPrivacySnapshot,
  sessionInfo: SessionPrivacyInfo,
  route: SettingsRoute,
  searchQuery: String,
  statusMessage: String?,
  onConsumeStatusMessage: () -> Unit,
  onNavigateTo: (SettingsRoute) -> Unit,
  onBack: () -> Unit,
  onSearchQueryChanged: (String) -> Unit,
  onSelectProfile: (BrowserProfile) -> Unit,
  onSaveCustomProfile: (BrowserProfile) -> Unit,
  onRenameCustomProfile: (String, String) -> Unit,
  onDeleteCustomProfile: (BrowserProfile) -> Unit,
  onRestoreDefaultProfiles: () -> Unit,
  onTrackingProtectionChanged: (TrackingProtectionLevel) -> Unit,
  onCookiePolicyChanged: (CookiePolicy) -> Unit,
  onSafeBrowsingChanged: (Boolean) -> Unit,
  onBlockFingerprintingChanged: (Boolean) -> Unit,
  onStorageIsolationChanged: (Boolean) -> Unit,
  onResetPrivacyConfiguration: (Boolean) -> Unit,
  onStartNewPrivacySession: () -> Unit,
  onRefreshVpnStatus: () -> Unit,
  onOpenIpExposureTest: () -> Unit,
  onSearchEngineChanged: (SearchEngine) -> Unit,
  onBrowserLanguageChanged: (BrowserLanguage) -> Unit,
  onSearchSuggestionsChanged: (Boolean) -> Unit,
  onThemeModeChanged: (AppThemeMode) -> Unit,
  onCameraPermissionChanged: (SitePermissionPolicy) -> Unit,
  onMicrophonePermissionChanged: (SitePermissionPolicy) -> Unit,
  onLocationPermissionChanged: (SitePermissionPolicy) -> Unit,
  onNotificationPermissionChanged: (SitePermissionPolicy) -> Unit,
  onUpsertLocationRule: (String, SitePermissionPolicy) -> Unit,
  onRevokeLocationRule: (String) -> Unit,
  onRevokeAllLocationRules: () -> Unit,
  onClearPermissionHistory: () -> Unit,
  onRunSimulatedLocationTest: (String) -> Unit,
  onClearHistory: () -> Unit,
  onClearCache: () -> Unit,
  onClearCookiesAndSiteData: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(statusMessage) {
    if (!statusMessage.isNullOrBlank()) {
      snackbarHostState.showSnackbar(statusMessage)
      onConsumeStatusMessage()
    }
  }

  val cameraOsGranted = ContextCompat.checkSelfPermission(
    context, Manifest.permission.CAMERA,
  ) == PackageManager.PERMISSION_GRANTED
  val micOsGranted = ContextCompat.checkSelfPermission(
    context, Manifest.permission.RECORD_AUDIO,
  ) == PackageManager.PERMISSION_GRANTED
  val locationOsGranted = ContextCompat.checkSelfPermission(
    context, Manifest.permission.ACCESS_FINE_LOCATION,
  ) == PackageManager.PERMISSION_GRANTED
  val notificationOsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    ContextCompat.checkSelfPermission(
      context, Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  } else {
    true
  }

  Scaffold(
    modifier = modifier
      .fillMaxSize()
      .testTag("settings_screen"),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("settings_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.cd_settings_back),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = route.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = route.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      }
    },
  ) { innerPadding ->
    AnimatedContent(
      targetState = route,
      transitionSpec = { fadeIn() togetherWith fadeOut() },
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      label = "settings_route_transition",
    ) { activeRoute ->
      when (activeRoute) {
        SettingsRoute.HUB -> SettingsHubContent(
          settings = settings,
          networkPrivacy = networkPrivacy,
          sessionInfo = sessionInfo,
          searchQuery = searchQuery,
          onSearchQueryChanged = onSearchQueryChanged,
          onNavigateTo = onNavigateTo,
        )
        SettingsRoute.PROFILES -> ProfilesScreenContent(
          settings = settings,
          onSelectProfile = onSelectProfile,
          onSaveCustomProfile = onSaveCustomProfile,
          onRenameCustomProfile = onRenameCustomProfile,
          onDeleteCustomProfile = onDeleteCustomProfile,
          onRestoreDefaults = onRestoreDefaultProfiles,
        )
        SettingsRoute.FINGERPRINT -> FingerprintPrivacyScreenContent(
          settings = settings,
          sessionInfo = sessionInfo,
          onBlockFingerprintingChanged = onBlockFingerprintingChanged,
          onStorageIsolationChanged = onStorageIsolationChanged,
          onTrackingLevelChanged = onTrackingProtectionChanged,
          onResetPrivacyConfiguration = onResetPrivacyConfiguration,
          onStartNewPrivacySession = onStartNewPrivacySession,
        )
        SettingsRoute.IP_PRIVACY -> IpPrivacyScreenContent(
          networkPrivacy = networkPrivacy,
          onRefreshStatus = onRefreshVpnStatus,
          onOpenIpExposureTest = onOpenIpExposureTest,
        )
        SettingsRoute.LOCATION -> LocationPrivacyScreenContent(
          settings = settings,
          locationOsGranted = locationOsGranted,
          onLocationPolicyChanged = onLocationPermissionChanged,
          onUpsertLocationRule = onUpsertLocationRule,
          onRevokeLocationRule = onRevokeLocationRule,
          onRevokeAllLocationRules = onRevokeAllLocationRules,
          onClearHistory = onClearPermissionHistory,
          onRunSimulatedTest = onRunSimulatedLocationTest,
        )
        SettingsRoute.GENERAL -> GeneralSettingsContent(
          settings = settings,
          cameraOsGranted = cameraOsGranted,
          micOsGranted = micOsGranted,
          notificationOsGranted = notificationOsGranted,
          onTrackingProtectionChanged = onTrackingProtectionChanged,
          onCookiePolicyChanged = onCookiePolicyChanged,
          onSafeBrowsingChanged = onSafeBrowsingChanged,
          onSearchEngineChanged = onSearchEngineChanged,
          onBrowserLanguageChanged = onBrowserLanguageChanged,
          onSearchSuggestionsChanged = onSearchSuggestionsChanged,
          onThemeModeChanged = onThemeModeChanged,
          onCameraPermissionChanged = onCameraPermissionChanged,
          onMicrophonePermissionChanged = onMicrophonePermissionChanged,
          onNotificationPermissionChanged = onNotificationPermissionChanged,
          onClearHistory = onClearHistory,
          onClearCache = onClearCache,
          onClearCookiesAndSiteData = onClearCookiesAndSiteData,
        )
      }
    }
  }
}

@Composable
private fun SettingsHubContent(
  settings: BrowserSettings,
  networkPrivacy: NetworkPrivacySnapshot,
  sessionInfo: SessionPrivacyInfo,
  searchQuery: String,
  onSearchQueryChanged: (String) -> Unit,
  onNavigateTo: (SettingsRoute) -> Unit,
) {
  val privacy = settings.privacyConfig
  val searchResults = remember(searchQuery) { SettingsSearchIndex.filter(searchQuery) }
  val locationRulesCount = remember(settings.sitePermissionRules) {
    settings.sitePermissionRules.count { it.type == SitePermissionType.LOCATION }
  }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .testTag("settings_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "settings_search_bar") {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChanged,
          placeholder = { Text("Search privacy, profiles, VPN, cookies…") },
          leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChanged("") }) {
                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_search_input"),
        )
      }

      if (searchQuery.isNotBlank()) {
        if (searchResults.isEmpty()) {
          item(key = "search_empty") {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No settings match \"$searchQuery\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(items = searchResults, key = { it.id }) { entry ->
            HubNavigationCard(
              title = entry.title,
              subtitle = entry.description,
              badge = entry.route.title,
              icon = routeIcon(entry.route),
              accent = MaterialTheme.colorScheme.primary,
              onClick = { onNavigateTo(entry.route) },
              testTag = "search_result_${entry.id}",
            )
          }
        }
      } else {
        item(key = "dashboard_hero") {
          PrivacyDashboardCard(
            settings = settings,
            networkPrivacy = networkPrivacy,
            sessionInfo = sessionInfo,
          )
        }

        item(key = "nav_profiles") {
          HubNavigationCard(
            title = "Device & Browser Profiles",
            subtitle = "Active: ${settings.activeProfile.name} (${settings.activeProfile.presentationSummary})",
            badge = "${settings.customProfiles.size} custom",
            icon = Icons.Outlined.Devices,
            accent = MaterialTheme.colorScheme.primary,
            onClick = { onNavigateTo(SettingsRoute.PROFILES) },
            testTag = "nav_profiles_card",
          )
        }

        item(key = "nav_fingerprint") {
          val fpStatus = if (privacy.blockFingerprintingTrackers && privacy.storageIsolationEnabled) {
            "Hardened"
          } else {
            "Standard"
          }
          HubNavigationCard(
            title = "Fingerprint Privacy Centre",
            subtitle = "Tracker blocking: ${if (privacy.blockFingerprintingTrackers) "On" else "Off"} · Storage isolation: ${if (privacy.storageIsolationEnabled) "On" else "Off"}",
            badge = fpStatus,
            icon = Icons.Outlined.Fingerprint,
            accent = MaterialTheme.colorScheme.secondary,
            onClick = { onNavigateTo(SettingsRoute.FINGERPRINT) },
            testTag = "nav_fingerprint_card",
          )
        }

        item(key = "nav_ip_privacy") {
          val vpnAccent = if (networkPrivacy.status == VpnConnectionStatus.VPN_ACTIVE) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.secondary
          }
          HubNavigationCard(
            title = "IP Privacy & VPN Status",
            subtitle = "${networkPrivacy.status.label} · ${networkPrivacy.transportSummary}",
            badge = if (networkPrivacy.status == VpnConnectionStatus.VPN_ACTIVE) "VPN On" else "Direct",
            icon = Icons.Outlined.Public,
            accent = vpnAccent,
            onClick = { onNavigateTo(SettingsRoute.IP_PRIVACY) },
            testTag = "nav_ip_privacy_card",
          )
        }

        item(key = "nav_location") {
          HubNavigationCard(
            title = "Location Privacy",
            subtitle = "Global: ${settings.sitePermissions.location.displayName} · $locationRulesCount site rule(s) · ${settings.permissionHistory.size} log(s)",
            badge = settings.sitePermissions.location.displayName,
            icon = Icons.Outlined.LocationOn,
            accent = MaterialTheme.colorScheme.primary,
            onClick = { onNavigateTo(SettingsRoute.LOCATION) },
            testTag = "nav_location_card",
          )
        }

        item(key = "nav_general") {
          HubNavigationCard(
            title = "General, Data & Permissions",
            subtitle = "ETP: ${privacy.trackingProtectionLevel.label} · ${settings.searchEngine.displayName} · ${settings.themeMode.displayName}",
            badge = "Core",
            icon = Icons.Outlined.Tune,
            accent = MaterialTheme.colorScheme.secondary,
            onClick = { onNavigateTo(SettingsRoute.GENERAL) },
            testTag = "nav_general_card",
          )
        }
      }

      item(key = "hub_bottom_space") {
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun PrivacyDashboardCard(
  settings: BrowserSettings,
  networkPrivacy: NetworkPrivacySnapshot,
  sessionInfo: SessionPrivacyInfo,
) {
  val privacy = settings.privacyConfig
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("protection_summary_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Live Privacy Dashboard",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (sessionInfo.isPrivateSession) {
              "Isolated private session (${sessionInfo.sessionIdShort})"
            } else {
              "Standard GeckoView 140.0 session"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Text(
        text = "ETP: ${privacy.trackingProtectionLevel.label} · Cookies: ${privacy.cookiePolicy.label} · Safe Browsing: ${if (privacy.safeBrowsingEnabled) "On" else "Off"}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "FP Blocking: ${if (privacy.blockFingerprintingTrackers) "On" else "Off"} · Isolation: ${if (privacy.storageIsolationEnabled) "On" else "Off"} · Network: ${networkPrivacy.status.label}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun HubNavigationCard(
  title: String,
  subtitle: String,
  badge: String,
  icon: ImageVector,
  accent: Color,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          StatusBadge(text = badge, isAccent = true)
        }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private fun routeIcon(route: SettingsRoute): ImageVector = when (route) {
  SettingsRoute.HUB -> Icons.Outlined.Shield
  SettingsRoute.PROFILES -> Icons.Outlined.Devices
  SettingsRoute.FINGERPRINT -> Icons.Outlined.Fingerprint
  SettingsRoute.IP_PRIVACY -> Icons.Outlined.Public
  SettingsRoute.LOCATION -> Icons.Outlined.LocationOn
  SettingsRoute.GENERAL -> Icons.Outlined.Tune
}
