package com.xcodiene.browser.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xcodiene.browser.R

/**
 * Stage 1 application shell for XCODIENE Browser.
 * Displays branding, GeckoView runtime binding status, and interactive architecture module inspection.
 */
@Composable
fun XcodieneAppShell(
  viewModel: XcodieneShellViewModel,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  XcodieneAppShellContent(
    uiState = uiState,
    onModuleClicked = viewModel::onModuleClicked,
    modifier = modifier,
  )
}

@Composable
internal fun XcodieneAppShellContent(
  uiState: XcodieneShellUiState,
  onModuleClicked: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val backgroundBase = MaterialTheme.colorScheme.background
  val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
  val electricBlue = MaterialTheme.colorScheme.primary
  val violet = MaterialTheme.colorScheme.secondary
  val outlineSubtle = MaterialTheme.colorScheme.outlineVariant

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(surfaceLow, backgroundBase, backgroundBase),
        ),
      )
      .drawBehind {
        // Restrained ambient glows — obsidian depth with electric blue & violet hints
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(electricBlue.copy(alpha = 0.09f), Color.Transparent),
            center = Offset(size.width * 0.88f, size.height * 0.08f),
            radius = size.width * 0.72f,
          ),
          center = Offset(size.width * 0.88f, size.height * 0.08f),
          radius = size.width * 0.72f,
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(violet.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(size.width * 0.10f, size.height * 0.42f),
            radius = size.width * 0.68f,
          ),
          center = Offset(size.width * 0.10f, size.height * 0.42f),
          radius = size.width * 0.68f,
        )
        // Subtle top architectural grid hairlines
        val gridSpacing = 36.dp.toPx()
        val maxGridY = size.height * 0.28f
        var x = 0f
        while (x < size.width) {
          drawLine(
            color = outlineSubtle.copy(alpha = 0.22f),
            start = Offset(x, 0f),
            end = Offset(x, maxGridY),
            strokeWidth = 1f,
          )
          x += gridSpacing
        }
        var y = 0f
        while (y < maxGridY) {
          val fade = (1f - (y / maxGridY)).coerceIn(0f, 1f)
          drawLine(
            color = outlineSubtle.copy(alpha = 0.22f * fade),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f,
          )
          y += gridSpacing
        }
      },
  ) {
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
        contentAlignment = Alignment.TopCenter,
      ) {
        val isWide = maxWidth >= 680.dp
        val maxContentWidth = if (isWide) 840.dp else 600.dp

        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .widthIn(max = maxContentWidth)
            .testTag("shell_module_list"),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item(key = "hero") {
            BrandHeroSection(versionName = uiState.versionName)
            Spacer(modifier = Modifier.height(12.dp))
          }

          item(key = "environment_header") {
            SectionLabel(text = stringResource(R.string.section_environment))
          }

          item(key = "environment_card") {
            EnvironmentCard(uiState = uiState)
            Spacer(modifier = Modifier.height(12.dp))
          }

          item(key = "modules_header") {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              SectionLabel(text = stringResource(R.string.section_modules))
              Text(
                text = "${uiState.modules.size} PACKAGES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          if (isWide) {
            val pairedModules = uiState.modules.chunked(2)
            items(
              items = pairedModules,
              key = { pair -> pair.joinToString("-") { it.id } },
            ) { pair ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                pair.forEach { module ->
                  ModuleCard(
                    module = module,
                    isExpanded = uiState.expandedModuleId == module.id,
                    onClick = { onModuleClicked(module.id) },
                    modifier = Modifier.weight(1f),
                  )
                }
                if (pair.size == 1) {
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }
          } else {
            items(
              items = uiState.modules,
              key = { it.id },
            ) { module ->
              ModuleCard(
                module = module,
                isExpanded = uiState.expandedModuleId == module.id,
                onClick = { onModuleClicked(module.id) },
              )
            }
          }

          item(key = "guardrails") {
            Spacer(modifier = Modifier.height(8.dp))
            StageScopeCard()
          }

          item(key = "footer") {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.footer_copyright),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun BrandHeroSection(
  versionName: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(top = 8.dp, bottom = 4.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.testTag("stage_badge"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(6.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary),
          )
          Text(
            text = stringResource(R.string.stage_badge),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Text(
        text = "v$versionName",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Box(
        modifier = Modifier
          .size(64.dp)
          .clip(RoundedCornerShape(16.dp))
          .border(
            width = 1.dp,
            brush = Brush.linearGradient(
              colors = listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
              ),
            ),
            shape = RoundedCornerShape(16.dp),
          ),
      ) {
        Image(
          painter = painterResource(id = R.drawable.xcodiene_icon_fg_1798129901505),
          contentDescription = stringResource(R.string.cd_brand_logo),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.brand_wordmark),
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
        )
        Text(
          text = stringResource(R.string.brand_product_label),
          style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 4.sp),
          color = MaterialTheme.colorScheme.secondary,
          maxLines = 1,
        )
      }
    }

    Text(
      text = stringResource(R.string.brand_tagline),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun SectionLabel(
  text: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.padding(start = 2.dp),
  )
}

@Composable
private fun EnvironmentCard(
  uiState: XcodieneShellUiState,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("environment_card"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        SpecMetric(
          label = stringResource(R.string.label_engine),
          value = uiState.engineName,
          accent = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        SpecMetric(
          label = stringResource(R.string.label_min_sdk),
          value = "API ${uiState.minSdk} (Android 8.0)",
          modifier = Modifier.weight(1f),
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        SpecMetric(
          label = stringResource(R.string.label_package),
          value = uiState.applicationId,
          monospace = true,
          modifier = Modifier.weight(1f),
        )
        SpecMetric(
          label = stringResource(R.string.label_target_sdk),
          value = "API ${uiState.targetSdk}",
          modifier = Modifier.weight(1f),
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.label_runtime_state),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.secondary),
          )
          Text(
            text = stringResource(R.string.value_runtime_standby),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

@Composable
private fun SpecMetric(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  monospace: Boolean = false,
  accent: Color = MaterialTheme.colorScheme.onSurface,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = label.uppercase(),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = value,
      style = if (monospace) {
        MaterialTheme.typography.titleSmall
      } else {
        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
      },
      color = accent,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun ModuleCard(
  module: ModuleDescriptor,
  isExpanded: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isActiveShell = module.status == ModuleStatus.ACTIVE_SHELL
  val borderColor = if (isExpanded) {
    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
  } else {
    MaterialTheme.colorScheme.outlineVariant
  }
  val iconTint = if (isActiveShell) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.secondary
  }
  val iconBg = if (isActiveShell) {
    MaterialTheme.colorScheme.primaryContainer
  } else {
    MaterialTheme.colorScheme.secondaryContainer
  }
  val chevronRotation by animateFloatAsState(
    targetValue = if (isExpanded) 180f else 0f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "module_chevron",
  )

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .semantics(mergeDescendants = true) {}
      .clickable(onClick = onClick)
      .testTag("module_card_${module.id}"),
    shape = MaterialTheme.shapes.medium,
    color = if (isExpanded) {
      MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
      MaterialTheme.colorScheme.surfaceContainer
    },
    border = BorderStroke(1.dp, borderColor),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(iconBg),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = moduleIconFor(module.id),
            contentDescription = stringResource(R.string.cd_module_icon),
            tint = iconTint,
            modifier = Modifier.size(20.dp),
          )
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = stringResource(module.titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = module.packagePath,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        StatusPill(isActiveShell = isActiveShell)

        Icon(
          imageVector = Icons.Outlined.ExpandMore,
          contentDescription = stringResource(R.string.cd_status_icon),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier
            .size(20.dp)
            .rotate(chevronRotation),
        )
      }

      AnimatedVisibility(
        visible = isExpanded,
        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Text(
            text = stringResource(module.descriptionRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
          )
          Text(
            text = module.contractName,
            style = MaterialTheme.typography.labelMedium,
            color = iconTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun StatusPill(
  isActiveShell: Boolean,
  modifier: Modifier = Modifier,
) {
  val label = if (isActiveShell) {
    stringResource(R.string.status_active)
  } else {
    stringResource(R.string.status_foundation)
  }
  val contentColor = if (isActiveShell) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.onSurfaceVariant
  }
  val bgColor = if (isActiveShell) {
    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerHighest
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = bgColor,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      maxLines = 1,
    )
  }
}

@Composable
private fun StageScopeCard(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("stage_scope_card"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        imageVector = Icons.Outlined.Info,
        contentDescription = stringResource(R.string.cd_status_icon),
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier
          .padding(top = 2.dp)
          .size(20.dp),
      )
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.section_guardrails),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.secondary,
        )
        Text(
          text = stringResource(R.string.guardrail_notice),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private fun moduleIconFor(id: String): ImageVector = when (id) {
  "engine" -> Icons.Outlined.Public
  "tabs" -> Icons.Outlined.Layers
  "privacy" -> Icons.Outlined.Shield
  "settings" -> Icons.Outlined.Tune
  "ui" -> Icons.Outlined.Palette
  "downloads" -> Icons.Outlined.Download
  "bookmarks" -> Icons.Outlined.BookmarkBorder
  else -> Icons.Outlined.Code
}
