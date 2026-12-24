package com.xcodiene.browser.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.xcodiene.browser.engine.SessionPrivacyInfo
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.settings.BrowserSettings

/**
 * Module 3 — Fingerprint Privacy Centre.
 * Provides transparent exposure assessment, real GeckoView 140.0 anti-tracking protections,
 * honest unsupported API labels, Reset Privacy Configuration, and New Isolated Session.
 */
@Composable
fun FingerprintPrivacyScreenContent(
  settings: BrowserSettings,
  sessionInfo: SessionPrivacyInfo,
  onBlockFingerprintingChanged: (Boolean) -> Unit,
  onStorageIsolationChanged: (Boolean) -> Unit,
  onTrackingLevelChanged: (TrackingProtectionLevel) -> Unit,
  onResetPrivacyConfiguration: (alsoClearSiteData: Boolean) -> Unit,
  onStartNewPrivacySession: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val privacy = settings.privacyConfig
  var showResetDialog by remember { mutableStateOf(false) }
  var alsoClearData by remember { mutableStateOf(true) }
  var showNewSessionDialog by remember { mutableStateOf(false) }

  val riskLevel = when {
    privacy.trackingProtectionLevel == TrackingProtectionLevel.STRICT &&
      privacy.blockFingerprintingTrackers &&
      privacy.storageIsolationEnabled -> "Reduced"
    privacy.blockFingerprintingTrackers ||
      privacy.trackingProtectionLevel != TrackingProtectionLevel.OFF -> "Moderate"
    else -> "Elevated"
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .testTag("fingerprint_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "fp_summary") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = "Tracker-Based Exposure: $riskLevel",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = "No mobile browser can promise complete fingerprint elimination or spoof real hardware identity. XCODIENE Browser uses Mozilla GeckoView's supported anti-tracking and storage isolation APIs to limit cross-site correlation.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusBadge(
              text = if (sessionInfo.isPrivateSession) {
                "Isolated private session (${sessionInfo.sessionIdShort})"
              } else {
                "Standard session (${sessionInfo.sessionIdShort})"
              },
              isAccent = sessionInfo.isPrivateSession,
            )
          }
        }
      }

      item(key = "fp_supported_controls") {
        SettingsSection(
          title = "Supported GeckoView Protections",
          icon = Icons.Outlined.Shield,
        ) {
          SettingsSwitchRow(
            title = "Block Fingerprinting Trackers",
            subtitle = "Enables GeckoView ContentBlocking.AntiTracking.FINGERPRINTING to block known fingerprinter scripts.",
            checked = privacy.blockFingerprintingTrackers,
            onCheckedChange = onBlockFingerprintingChanged,
            testTag = "fp_block_trackers_switch",
            badgeText = "Active API",
          )
          SettingsDivider()
          SettingsSwitchRow(
            title = "Cross-Site Storage Isolation",
            subtitle = "Maps to CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS (dFPI) to partition cookies per site.",
            checked = privacy.storageIsolationEnabled,
            onCheckedChange = onStorageIsolationChanged,
            testTag = "fp_storage_isolation_switch",
            badgeText = "Active API",
          )
          SettingsDivider()
          SettingsOptionGroup(
            title = "Enhanced Tracking Protection",
            subtitle = "Adjusts GeckoView's built-in tracker list strictness (Strict may affect some logins).",
            options = TrackingProtectionLevel.entries,
            selectedOption = privacy.trackingProtectionLevel,
            optionLabel = { it.label },
            onOptionSelected = onTrackingLevelChanged,
            testTagPrefix = "fp_etp_level",
          )
        }
      }

      item(key = "fp_session_actions") {
        SettingsSection(
          title = "Session & Privacy Reset",
          icon = Icons.Outlined.CleaningServices,
          accentColor = MaterialTheme.colorScheme.secondary,
        ) {
          SettingsActionRow(
            title = "Start New Privacy Session",
            subtitle = "Closes the current session, clears isolated context storage, and opens a fresh private GeckoSession with a new contextId.",
            icon = Icons.Outlined.VisibilityOff,
            onClick = { showNewSessionDialog = true },
            testTag = "new_privacy_session_row",
            badgeText = "Isolated",
          )
          SettingsDivider()
          SettingsActionRow(
            title = "Reset Privacy Configuration",
            subtitle = "Restores ETP, cookie, Safe Browsing, fingerprinting, and permission defaults with optional site data wipe.",
            icon = Icons.Outlined.RestartAlt,
            onClick = { showResetDialog = true },
            testTag = "reset_privacy_config_row",
            isDestructive = true,
          )
        }
      }

      item(key = "fp_unsupported") {
        SettingsSection(
          title = "Exposed Characteristics & API Limits",
          icon = Icons.Outlined.PrivacyTip,
          accentColor = MaterialTheme.colorScheme.secondary,
        ) {
          SettingsInfoRow(
            title = "Canvas Readback Protection",
            subtitle = "Per-API canvas noise/blocking controls are not exposed in GeckoView 140.0's public Java API.",
            badgeText = "Engine Limit",
          )
          SettingsDivider()
          SettingsInfoRow(
            title = "WebGL Vendor & Renderer Strings",
            subtitle = "GPU renderer strings remain visible to WebGL pages; GeckoView does not expose a safe per-app override toggle.",
            badgeText = "Engine Limit",
          )
          SettingsDivider()
          SettingsInfoRow(
            title = "AudioContext Fingerprinting",
            subtitle = "Dedicated AudioContext randomization is not exposed in GeckoView's public API.",
            badgeText = "Engine Limit",
          )
          SettingsDivider()
          SettingsInfoRow(
            title = "Font Enumeration & Screen Metrics",
            subtitle = "Installed system fonts and physical viewport ratios can contribute to entropy. Hardware properties are never spoofed.",
            badgeText = "Visible",
          )
        }
      }

      item(key = "fp_bottom_space") {
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }

  if (showNewSessionDialog) {
    AlertDialog(
      onDismissRequest = { showNewSessionDialog = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text("Start New Privacy Session?") },
      text = {
        Text(
          "Your current webpage and back/forward stack will close. A brand-new private GeckoSession with an isolated context ID will open immediately.",
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showNewSessionDialog = false
            onStartNewPrivacySession()
          },
          modifier = Modifier.testTag("confirm_new_privacy_session_button"),
        ) { Text("Start Session") }
      },
      dismissButton = {
        TextButton(onClick = { showNewSessionDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text("Reset Privacy Configuration?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "This restores Enhanced Tracking Protection (Standard), Cookie Policy (Block Trackers), Safe Browsing (On), Fingerprinting Tracker Blocking (On), Storage Isolation (On), global site permissions, and clears per-site permission overrides.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { alsoClearData = !alsoClearData },
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = alsoClearData,
              onCheckedChange = { alsoClearData = it },
              modifier = Modifier.testTag("reset_also_clear_data_checkbox"),
            )
            Text(
              text = "Also clear cache, cookies, site data & session history",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showResetDialog = false
            onResetPrivacyConfiguration(alsoClearData)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_reset_privacy_button"),
        ) { Text("Reset") }
      },
      dismissButton = {
        TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
      },
    )
  }
}
