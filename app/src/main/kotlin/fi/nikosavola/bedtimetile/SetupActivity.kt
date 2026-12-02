package fi.nikosavola.bedtimetile

import android.app.Activity
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

/** Shows which permissions are in place and helps with the ones that are missing. */
class SetupActivity : Activity() {
  private val grantCommand by lazy {
    "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContentView(R.layout.activity_setup)
    findViewById<TextView>(R.id.grant_command).text = grantCommand
    findViewById<Button>(R.id.open_write_settings).setOnClickListener {
      startActivity(
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")),
      )
    }
    findViewById<Button>(R.id.copy_command).setOnClickListener {
      getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText(getString(R.string.setup_dim_title), grantCommand))
      // Android 13 and newer show their own confirmation when something is copied.
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(this, R.string.setup_copied, Toast.LENGTH_SHORT).show()
      }
    }
    setUpAddTile()
  }

  override fun onResume() {
    super.onResume()
    val silence = BedtimeMode.canSilence(this)
    val dim = BedtimeMode.canDim(this)
    findViewById<TextView>(R.id.silence_status)
      .setText(if (silence) R.string.setup_allowed else R.string.setup_not_allowed)
    findViewById<View>(R.id.silence_help).visibility = gone(silence)
    findViewById<TextView>(R.id.dim_status)
      .setText(if (dim) R.string.setup_allowed else R.string.setup_not_allowed)
    findViewById<View>(R.id.dim_help).visibility = gone(dim)
  }

  private fun setUpAddTile() {
    val button = findViewById<Button>(R.id.add_tile)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      button.visibility = View.GONE
      return
    }
    button.setOnClickListener {
      getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(this, BedtimeTileService::class.java),
        getString(R.string.tile_label),
        Icon.createWithResource(this, R.drawable.ic_bedtime),
        mainExecutor,
      ) {}
    }
  }

  private fun gone(hide: Boolean) = if (hide) View.GONE else View.VISIBLE
}
