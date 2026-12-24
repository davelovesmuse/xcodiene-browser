package com.xcodiene.browser.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.xcodiene.browser.privacy.NetworkPrivacySnapshot
import com.xcodiene.browser.privacy.VpnConnectionStatus

/**
 * Module 4 — IP Privacy Centre.
 * Reflects real Android [ConnectivityManager] VPN transport state without faking VPN status.
 */
@Composable
fun IpPrivacyScreenContent(
  networkPrivacy: NetworkPrivacySnapshot,
  onRefreshStatus: () -> Unit,
  onOpenIpExposureTest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  val isVpnActive = networkPrivacy.status == VpnConnectionStatus.VPN_ACTIVE
  val badgeColor = when (networkPrivacy.status) {
    VpnConnectionStatus.VPN_ACTIVE -> MaterialTheme.colorScheme.primary
    VpnConnectionStatus.CONNECTED_NO_VPN -> MaterialTheme.colorScheme.secondary
    VpnConnectionStatus.OFFLINE -> MaterialTheme.colorScheme.error
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .testTag("ip_privacy_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "vpn_live_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = if (isVpnActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
          } else {
            MaterialTheme.colorScheme.surfaceContainer
          },
          border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("vpn_status_card"),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (isVpnActive) Icons.Outlined.VpnLock else Icons.Outlined.Public,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(22.dp),
              )
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = networkPrivacy.status.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Transports: ${networkPrivacy.transportSummary}" +
                  if (networkPrivacy.isValidated) " · Internet validated" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item(key = "ip_actions") {
        SettingsSection(
          title = "Network & Verification Tools",
          icon = Icons.Outlined.Language,
        ) {
          SettingsActionRow(
            title = "Open Android VPN Settings",
            subtitle = "Configure, enable, or switch your device-level VPN app directly in Android system settings.",
            icon = Icons.Outlined.VpnKey,
            onClick = {
              val vpnIntent = Intent(Settings.ACTION_VPN_SETTINGS)
              val fallbackIntent = Intent(Settings.ACTION_WIRELESS_SETTINGS)
              try {
                context.startActivity(vpnIntent)
              } catch (_: Exception) {
                try {
                  context.startActivity(fallbackIntent)
                } catch (_: Exception) {
                  // No settings activity available.
                }
              }
            },
            testTag = "open_vpn_settings_row",
          )
          SettingsDivider()
          SettingsActionRow(
            title = "Check Public IP in GeckoView",
            subtitle = "Opens https://api.ipify.org/ visibly inside the browser tab so you can confirm the IP websites see. No hidden background requests.",
            icon = Icons.Outlined.Public,
            onClick = onOpenIpExposureTest,
            testTag = "open_ip_test_row",
            badgeText = "Visible",
          )
          SettingsDivider()
          SettingsActionRow(
            title = "Refresh Network Status",
            subtitle = "Re-queries Android ConnectivityManager.NetworkCapabilities now.",
            icon = Icons.Outlined.Refresh,
            onClick = onRefreshStatus,
            testTag = "refresh_vpn_status_row",
          )
        }
      }

      item(key = "ip_explanations") {
        SettingsSection(
          title = "Network Privacy & VPN Limitations",
          icon = Icons.Outlined.Info,
          accentColor = MaterialTheme.colorScheme.secondary,
        ) {
          SettingsInfoRow(
            title = "How Websites See Your IP",
            subtitle = "Every direct HTTPS connection exposes your public IP address (ISP or VPN exit node). XCODIENE Browser does not include built-in proxies or IP rotation.",
            badgeText = "Direct",
          )
          SettingsDivider()
          SettingsInfoRow(
            title = "What a System VPN Covers",
            subtitle = "A trusted Android VPN masks your IP from destination sites and hides traffic contents from local Wi-Fi operators, but shifts trust to the VPN provider.",
            badgeText = "Info",
          )
          SettingsDivider()
          SettingsInfoRow(
            title = "Limitations of VPN Protection",
            subtitle = "A VPN does not prevent cookie tracking, account sign-in correlation, or DNS/WebRTC leaks if misconfigured in the VPN app itself.",
            badgeText = "Limit",
          )
        }
      }

      item(key = "ip_bottom_space") {
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }
}
