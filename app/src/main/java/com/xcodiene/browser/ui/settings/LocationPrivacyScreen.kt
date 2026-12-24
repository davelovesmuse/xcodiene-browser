package com.xcodiene.browser.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xcodiene.browser.privacy.PermissionHistoryEntry
import com.xcodiene.browser.privacy.SitePermissionRule
import com.xcodiene.browser.privacy.SitePermissionType
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.settings.SitePermissionPolicy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Module 5 — Location Privacy.
 * Global Allow/Block/Ask, per-website rules, permission revocation, bounded history,
 * and a clearly marked SIMULATED TEST DATA controlled location test bench.
 */
@Composable
fun LocationPrivacyScreenContent(
  settings: BrowserSettings,
  locationOsGranted: Boolean,
  onLocationPolicyChanged: (SitePermissionPolicy) -> Unit,
  onUpsertLocationRule: (origin: String, policy: SitePermissionPolicy) -> Unit,
  onRevokeLocationRule: (origin: String) -> Unit,
  onRevokeAllLocationRules: () -> Unit,
  onClearHistory: () -> Unit,
  onRunSimulatedTest: (origin: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddRuleDialog by remember { mutableStateOf(false) }
  var testOriginInput by remember { mutableStateOf("https://simulated-test.local") }

  val locationRules = remember(settings.sitePermissionRules) {
    settings.sitePermissionRules.filter { it.type == SitePermissionType.LOCATION }
  }
  val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .testTag("location_privacy_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "loc_global_policy") {
        SettingsSection(
          title = "Global Location Policy",
          icon = Icons.Outlined.LocationOn,
        ) {
          SettingsOptionGroup(
            title = "Default Website Location Access",
            subtitle = if (locationOsGranted) {
              "Android OS location permission is granted. Policy enforced per request by GeckoSession."
            } else {
              "Android OS location permission is NOT declared or granted in Stage 2.5's least-privilege manifest. External sites cannot read hardware GPS."
            },
            options = SitePermissionPolicy.entries,
            selectedOption = settings.sitePermissions.location,
            optionLabel = { it.displayName },
            onOptionSelected = onLocationPolicyChanged,
            testTagPrefix = "location_global",
          )
        }
      }

      item(key = "loc_site_rules_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "PER-WEBSITE RULES (${locationRules.size})",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (locationRules.isNotEmpty()) {
              TextButton(
                onClick = onRevokeAllLocationRules,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("revoke_all_location_rules_button"),
              ) {
                Text("Revoke All", color = MaterialTheme.colorScheme.error)
              }
            }
            TextButton(
              onClick = { showAddRuleDialog = true },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("add_location_rule_button"),
            ) {
              Icon(Icons.Outlined.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(4.dp))
              Text("Add Site")
            }
          }
        }
      }

      if (locationRules.isEmpty()) {
        item(key = "loc_rules_empty") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No per-website overrides yet. All sites follow your global Location policy above.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(items = locationRules, key = { "${it.type.id}_${it.origin}" }) { rule ->
          LocationRuleCard(
            rule = rule,
            onPolicyChanged = { newPolicy -> onUpsertLocationRule(rule.origin, newPolicy) },
            onRevoke = { onRevokeLocationRule(rule.origin) },
          )
        }
      }

      // Clearly labeled Controlled Simulated Test Environment
      item(key = "loc_simulated_test") {
        SettingsSection(
          title = "Controlled Test Environment",
          icon = Icons.Outlined.Science,
          accentColor = MaterialTheme.colorScheme.secondary,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StatusBadge(text = "SIMULATED TEST DATA", isAccent = true)
            Text(
              text = "Verifies how your global policy and per-site rules react to a location request locally. This does NOT spoof GPS or send fake coordinates to third-party websites.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
              value = testOriginInput,
              onValueChange = { testOriginInput = it },
              label = { Text("Test origin") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("simulated_location_origin_input"),
            )
            OutlinedButton(
              onClick = { onRunSimulatedTest(testOriginInput.trim().ifEmpty { "https://simulated-test.local" }) },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("run_simulated_location_test_button"),
            ) {
              Text("Run Simulated Location Check")
            }
          }
        }
      }

      item(key = "loc_history_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.History,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "PERMISSION HISTORY (${settings.permissionHistory.size})",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          if (settings.permissionHistory.isNotEmpty()) {
            TextButton(
              onClick = onClearHistory,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("clear_permission_history_button"),
            ) {
              Text("Clear Log")
            }
          }
        }
      }

      if (settings.permissionHistory.isEmpty()) {
        item(key = "loc_history_empty") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No permission decisions recorded yet. Decisions are capped at 50 entries for low memory usage.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(items = settings.permissionHistory, key = { it.id }) { entry ->
          PermissionHistoryRow(entry = entry, dateFormatter = dateFormatter)
        }
      }

      item(key = "loc_bottom_space") {
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }

  if (showAddRuleDialog) {
    AddLocationRuleDialog(
      onDismiss = { showAddRuleDialog = false },
      onSave = { origin, policy ->
        onUpsertLocationRule(origin, policy)
        showAddRuleDialog = false
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationRuleCard(
  rule: SitePermissionRule,
  onPolicyChanged: (SitePermissionPolicy) -> Unit,
  onRevoke: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = rule.origin,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = onRevoke,
          modifier = Modifier.testTag("revoke_rule_${rule.origin}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = "Revoke rule",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SitePermissionPolicy.entries.forEach { policy ->
          FilterChip(
            selected = rule.policy == policy,
            onClick = { onPolicyChanged(policy) },
            label = { Text(policy.displayName) },
            modifier = Modifier.heightIn(min = 48.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun PermissionHistoryRow(
  entry: PermissionHistoryEntry,
  dateFormatter: SimpleDateFormat,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = entry.origin,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (entry.isSimulated) {
            StatusBadge(text = "SIMULATED", isAccent = true)
          }
        }
        Text(
          text = "${entry.type.displayName} · ${entry.decisionLabel}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = dateFormatter.format(Date(entry.timestampMs)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddLocationRuleDialog(
  onDismiss: () -> Unit,
  onSave: (String, SitePermissionPolicy) -> Unit,
) {
  var origin by remember { mutableStateOf("https://") }
  var policy by remember { mutableStateOf(SitePermissionPolicy.BLOCK) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text("Add Location Site Rule") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = origin,
          onValueChange = { origin = it },
          label = { Text("Website origin (e.g. https://maps.example.com)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("location_rule_origin_input"),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SitePermissionPolicy.entries.forEach { opt ->
            FilterChip(
              selected = policy == opt,
              onClick = { policy = opt },
              label = { Text(opt.displayName) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val clean = origin.trim()
          if (clean.length > 8) {
            onSave(clean, policy)
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.testTag("save_location_rule_button"),
      ) { Text("Save Rule") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
