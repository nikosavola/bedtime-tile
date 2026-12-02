package fi.nikosavola.bedtimetile

import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import fi.nikosavola.bedtimetile.bedtime.bedtimeController
import fi.nikosavola.bedtimetile.ui.BedtimeTheme
import fi.nikosavola.bedtimetile.ui.SetupActions
import fi.nikosavola.bedtimetile.ui.SetupScreen
import fi.nikosavola.bedtimetile.ui.SetupState

/** Shows which permissions are in place and helps with the ones that are missing. */
class SetupActivity : ComponentActivity() {
  private val grantCommand by lazy {
    "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
  }
  // Filled in onCreate: the permission checks need the context, which a constructor doesn't have.
  private var state by
    mutableStateOf(SetupState(canSilence = false, canDim = false, canAddTile = false))

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    val actions = SetupActions(::openWriteSettings, ::copyCommand, ::addTile)
    setContent {
      BedtimeTheme {
        // The permissions change outside the app, in Settings or from a shell.
        var state by remember { mutableStateOf(currentState()) }
        LifecycleResumeEffect(Unit) {
          state = currentState()
          onPauseOrDispose {}
        }
        SetupScreen(state, grantCommand, actions)
      }
    }
  }

  private fun currentState(): SetupState {
    val bedtime = bedtimeController()
    return SetupState(
      canSilence = bedtime.canSilence(),
      canDim = bedtime.canDim(),
      canAddTile = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
    )
  }

  private fun openWriteSettings() {
    startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:$packageName".toUri()))
  }

  private fun copyCommand() {
    getSystemService(ClipboardManager::class.java)
      .setPrimaryClip(ClipData.newPlainText(getString(R.string.setup_dim_title), grantCommand))
    // Android 13 and newer show their own confirmation when something is copied.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      Toast.makeText(this, R.string.setup_copied, Toast.LENGTH_SHORT).show()
    }
  }

  private fun addTile() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    getSystemService(StatusBarManager::class.java).requestAddTileService(
      ComponentName(this, BedtimeTileService::class.java),
      getString(R.string.tile_label),
      Icon.createWithResource(this, R.drawable.ic_bedtime),
      mainExecutor,
    ) {}
  }
}
