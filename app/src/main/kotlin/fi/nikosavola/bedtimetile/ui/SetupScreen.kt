package fi.nikosavola.bedtimetile.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import fi.nikosavola.bedtimetile.R

/** What the setup screen shows. */
data class SetupState(val canSilence: Boolean, val canDim: Boolean, val canAddTile: Boolean)

/** What the setup screen's buttons do. */
class SetupActions(
  val openWriteSettings: () -> Unit,
  val copyCommand: () -> Unit,
  val addTile: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SetupScreen(state: SetupState, grantCommand: String, actions: SetupActions) {
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  Scaffold(
    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      LargeFlexibleTopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        subtitle = { Text(stringResource(R.string.setup_subtitle)) },
        scrollBehavior = scrollBehavior,
      )
    },
  ) { padding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(padding)
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Hero()
      PermissionCard(
        title = stringResource(R.string.setup_silence_title),
        allowed = state.canSilence,
        body = stringResource(R.string.setup_silence_body),
      ) {
        ExpressiveButton(
          R.string.setup_open_write_settings,
          R.drawable.ic_open,
          actions.openWriteSettings,
        )
      }
      DimCard(state.canDim, grantCommand, actions.copyCommand)
      TileCard(state.canAddTile, actions.addTile)
      Spacer(Modifier.heightIn(min = 16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Hero() {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Surface(
      modifier = Modifier.size(96.dp),
      shape = MaterialShapes.Cookie9Sided.toShape(),
      color = MaterialTheme.colorScheme.primaryContainer,
    ) {
      Icon(
        painterResource(R.drawable.ic_launcher_monochrome),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
    Text(
      stringResource(R.string.setup_intro),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun PermissionCard(
  title: String,
  allowed: Boolean,
  body: String,
  help: @Composable () -> Unit,
) {
  SectionCard {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
      StatusBadge(allowed)
    }
    AnimatedVisibility(visible = !allowed) {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          body,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        help()
      }
    }
  }
}

@Composable
private fun DimCard(allowed: Boolean, grantCommand: String, copyCommand: () -> Unit) {
  PermissionCard(
    title = stringResource(R.string.setup_dim_title),
    allowed = allowed,
    body = stringResource(R.string.setup_dim_body),
  ) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
      SelectionContainer {
        Text(
          grantCommand,
          modifier = Modifier.padding(16.dp),
          style = MaterialTheme.typography.bodyMedium,
          fontFamily = FontFamily.Monospace,
        )
      }
    }
    ExpressiveButton(
      R.string.setup_copy_command,
      R.drawable.ic_copy,
      copyCommand,
      tonal = true,
    )
  }
}

@Composable
private fun TileCard(canAddTile: Boolean, addTile: () -> Unit) {
  SectionCard {
    Text(stringResource(R.string.setup_tile_title), style = MaterialTheme.typography.titleLarge)
    Text(
      stringResource(R.string.setup_tile_body),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (canAddTile) {
      ExpressiveButton(R.string.setup_add_tile, R.drawable.ic_add, addTile, medium = true)
    }
  }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      content()
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusBadge(allowed: Boolean) {
  val (container, content) =
    if (allowed) {
      MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    } else {
      MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
  Surface(shape = MaterialTheme.shapes.extraLarge, color = container, contentColor = content) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        painterResource(if (allowed) R.drawable.ic_check else R.drawable.ic_remove),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Text(
        stringResource(if (allowed) R.string.setup_allowed else R.string.setup_not_allowed),
        style = MaterialTheme.typography.labelLarge,
      )
    }
  }
}

/** A button whose corners morph on press, the Material 3 Expressive way. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveButton(
  @StringRes label: Int,
  @DrawableRes icon: Int,
  onClick: () -> Unit,
  tonal: Boolean = false,
  medium: Boolean = false,
) {
  val height = if (medium) ButtonDefaults.MediumContainerHeight else ButtonDefaults.MinHeight
  val padding: PaddingValues = ButtonDefaults.contentPaddingFor(height)
  val modifier = Modifier.heightIn(min = height)
  val content: @Composable () -> Unit = {
    Icon(
      painterResource(icon),
      contentDescription = null,
      modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
    )
    Box(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
    Text(stringResource(label), style = ButtonDefaults.textStyleFor(height))
  }
  if (tonal) {
    FilledTonalButton(
      onClick = onClick,
      shapes = ButtonDefaults.shapes(),
      modifier = modifier,
      contentPadding = padding,
    ) {
      content()
    }
  } else {
    Button(
      onClick = onClick,
      shapes = ButtonDefaults.shapes(),
      modifier = modifier,
      contentPadding = padding,
    ) {
      content()
    }
  }
}

private const val GRANT_COMMAND =
  "adb shell pm grant fi.nikosavola.bedtimetile android.permission.WRITE_SECURE_SETTINGS"

@PreviewLightDark
@Composable
private fun SetupScreenNeedsSetupPreview() = SetupScreenPreview(canSilence = false, canDim = false)

@PreviewLightDark
@Composable
private fun SetupScreenReadyPreview() = SetupScreenPreview(canSilence = true, canDim = true)

@Composable
private fun SetupScreenPreview(canSilence: Boolean, canDim: Boolean) {
  BedtimeTheme {
    SetupScreen(
      SetupState(canSilence, canDim, canAddTile = true),
      GRANT_COMMAND,
      SetupActions({}, {}, {}),
    )
  }
}
