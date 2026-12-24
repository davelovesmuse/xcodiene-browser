package com.xcodiene.browser.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TabletAndroid
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xcodiene.browser.settings.BrowserProfile
import com.xcodiene.browser.settings.BrowserProfiles
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.settings.BrowserUserAgentMode
import com.xcodiene.browser.settings.BrowserViewportMode
import java.util.UUID

/**
 * Module 2 — Device & Browser Profile Manager.
 * Controls browser presentation only (GeckoView UA mode, viewport mode, optional UA string).
 */
@Composable
fun ProfilesScreenContent(
  settings: BrowserSettings,
  onSelectProfile: (BrowserProfile) -> Unit,
  onSaveCustomProfile: (BrowserProfile) -> Unit,
  onRenameCustomProfile: (String, String) -> Unit,
  onDeleteCustomProfile: (BrowserProfile) -> Unit,
  onRestoreDefaults: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingProfile by remember { mutableStateOf<BrowserProfile?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var renamingProfile by remember { mutableStateOf<BrowserProfile?>(null) }
  var deletingProfile by remember { mutableStateOf<BrowserProfile?>(null) }
  var confirmRestore by remember { mutableStateOf(false) }

  val activeProfile = settings.activeProfile

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .testTag("profiles_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "presentation_notice") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Browser Presentation Only",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Profiles adjust GeckoView's user-agent mode, viewport layout, and optional UA header for web compatibility. They do not change Android OS version, hardware model, or device identifiers.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item(key = "active_actions") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = { showCreateDialog = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("create_profile_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Add,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(text = "New Preset")
          }
          OutlinedButton(
            onClick = { confirmRestore = true },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("restore_profiles_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.RestartAlt,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(text = "Defaults")
          }
        }
      }

      item(key = "header_builtin") {
        Text(
          text = "PREDEFINED PROFILES",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
      }

      items(items = BrowserProfiles.builtInProfiles, key = { it.id }) { profile ->
        ProfileCard(
          profile = profile,
          isSelected = profile.id == activeProfile.id,
          onSelect = { onSelectProfile(profile) },
          onEdit = null,
          onRename = null,
          onDelete = null,
        )
      }

      item(key = "header_custom") {
        Text(
          text = "CUSTOM PRESETS (${settings.customProfiles.size})",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
      }

      if (settings.customProfiles.isEmpty()) {
        item(key = "custom_empty") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "No custom presets yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Tap \"New Preset\" above to save your own UA mode, viewport mode, or custom browser User-Agent string.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(items = settings.customProfiles, key = { it.id }) { profile ->
          ProfileCard(
            profile = profile,
            isSelected = profile.id == activeProfile.id,
            onSelect = { onSelectProfile(profile) },
            onEdit = { editingProfile = profile },
            onRename = { renamingProfile = profile },
            onDelete = { deletingProfile = profile },
          )
        }
      }

      item(key = "profiles_bottom_space") {
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }

  if (showCreateDialog || editingProfile != null) {
    ProfileEditorDialog(
      initial = editingProfile,
      onDismiss = {
        showCreateDialog = false
        editingProfile = null
      },
      onSave = { saved ->
        onSaveCustomProfile(saved)
        showCreateDialog = false
        editingProfile = null
      },
    )
  }

  renamingProfile?.let { target ->
    RenameProfileDialog(
      initialName = target.name,
      onDismiss = { renamingProfile = null },
      onConfirm = { newName ->
        onRenameCustomProfile(target.id, newName)
        renamingProfile = null
      },
    )
  }

  deletingProfile?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingProfile = null },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text("Delete \"${target.name}\"?") },
      text = {
        Text(
          "This removes the custom preset from DataStore. If active, XCODIENE Browser switches back to Android Phone.",
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteCustomProfile(target)
            deletingProfile = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_delete_profile_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingProfile = null }) { Text("Cancel") }
      },
    )
  }

  if (confirmRestore) {
    AlertDialog(
      onDismissRequest = { confirmRestore = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text("Restore Default Profiles?") },
      text = {
        Text(
          "All custom presets will be removed and the active profile will reset to Android Phone.",
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRestoreDefaults()
            confirmRestore = false
          },
          modifier = Modifier.testTag("confirm_restore_profiles_button"),
        ) {
          Text("Restore")
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmRestore = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun ProfileCard(
  profile: BrowserProfile,
  isSelected: Boolean,
  onSelect: () -> Unit,
  onEdit: (() -> Unit)?,
  onRename: (() -> Unit)?,
  onDelete: (() -> Unit)?,
) {
  val icon = when (profile.id) {
    BrowserProfiles.ID_ANDROID_PHONE -> Icons.Outlined.PhoneAndroid
    BrowserProfiles.ID_ANDROID_TABLET -> Icons.Outlined.TabletAndroid
    BrowserProfiles.ID_DESKTOP_BROWSER -> Icons.Outlined.Computer
    BrowserProfiles.ID_CUSTOM_PRESENTATION -> Icons.Outlined.Tune
    else -> Icons.Outlined.Devices
  }
  val borderColor = if (isSelected) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.outlineVariant
  }
  val containerColor = if (isSelected) {
    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
  } else {
    MaterialTheme.colorScheme.surfaceContainer
  }

  Surface(
    shape = MaterialTheme.shapes.large,
    color = containerColor,
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onSelect)
      .testTag("profile_card_${profile.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
              if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
              } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
              },
            ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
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
              text = profile.name,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (isSelected) {
              StatusBadge(text = "Active", isAccent = true)
            }
          }
          Text(
            text = profile.presentationSummary,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        if (isSelected) {
          Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = "Selected profile",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      Text(
        text = "Viewport: ${profile.viewportHint}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = profile.compatibilityNote,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!profile.userAgentOverride.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = "UA override: ${profile.userAgentOverride}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      if (!profile.isBuiltIn && onEdit != null && onRename != null && onDelete != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          IconButton(
            onClick = onRename,
            modifier = Modifier.testTag("rename_profile_${profile.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DriveFileRenameOutline,
              contentDescription = "Rename profile",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onEdit,
            modifier = Modifier.testTag("edit_profile_${profile.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit profile",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_profile_${profile.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete profile",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditorDialog(
  initial: BrowserProfile?,
  onDismiss: () -> Unit,
  onSave: (BrowserProfile) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name.orEmpty()) }
  var uaMode by remember { mutableStateOf(initial?.userAgentMode ?: BrowserUserAgentMode.MOBILE) }
  var viewportMode by remember {
    mutableStateOf(initial?.viewportMode ?: BrowserViewportMode.MOBILE)
  }
  var uaOverride by remember { mutableStateOf(initial?.userAgentOverride.orEmpty()) }
  var note by remember { mutableStateOf(initial?.compatibilityNote.orEmpty()) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text(if (initial == null) "Create Custom Preset" else "Edit Custom Preset") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            errorText = null
          },
          label = { Text("Preset name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_name_input"),
        )
        Text("User-Agent Mode", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          BrowserUserAgentMode.entries.forEach { mode ->
            FilterChip(
              selected = uaMode == mode,
              onClick = { uaMode = mode },
              label = { Text(mode.label) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
        Text("Viewport Mode", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          BrowserViewportMode.entries.forEach { mode ->
            FilterChip(
              selected = viewportMode == mode,
              onClick = { viewportMode = mode },
              label = { Text(mode.label) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
        OutlinedTextField(
          value = uaOverride,
          onValueChange = {
            uaOverride = it
            errorText = null
          },
          label = { Text("Optional User-Agent override") },
          supportingText = { Text("Leave blank to use GeckoView's standard UA.") },
          maxLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_ua_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Compatibility note (optional)") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
        errorText?.let { msg ->
          Text(
            text = msg,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val nameErr = BrowserProfiles.validateName(name)
          val uaErr = BrowserProfiles.validateUserAgentOverride(uaOverride)
          if (nameErr != null) {
            errorText = nameErr
            return@Button
          }
          if (uaErr != null) {
            errorText = uaErr
            return@Button
          }
          val profile = BrowserProfile(
            id = initial?.id ?: "custom_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            isBuiltIn = false,
            userAgentMode = uaMode,
            viewportMode = viewportMode,
            viewportHint = BrowserProfiles.sanitizeViewportHint("", viewportMode),
            userAgentOverride = uaOverride.trim().ifEmpty { null },
            compatibilityNote = BrowserProfiles.sanitizeNote(note),
          )
          onSave(profile)
        },
        modifier = Modifier.testTag("save_profile_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun RenameProfileDialog(
  initialName: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text("Rename Preset") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            errorText = null
          },
          label = { Text("New name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        errorText?.let { Text(it, color = MaterialTheme.colorScheme.error) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val err = BrowserProfiles.validateName(name)
          if (err != null) {
            errorText = err
            return@Button
          }
          onConfirm(name.trim())
        },
      ) { Text("Rename") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
