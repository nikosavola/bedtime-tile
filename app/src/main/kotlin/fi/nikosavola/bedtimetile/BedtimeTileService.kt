package fi.nikosavola.bedtimetile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import fi.nikosavola.bedtimetile.bedtime.Problem
import fi.nikosavola.bedtimetile.bedtime.bedtimeController

class BedtimeTileService : TileService() {
  override fun onStartListening() = refresh()

  override fun onClick() {
    if (bedtimeController().toggle().problem == Problem.NotAllowed) openSetup() else refresh()
  }

  private fun refresh() {
    val tile = qsTile ?: return
    val bedtime = bedtimeController().current()
    tile.state = if (bedtime.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    tile.subtitle =
      getString(
        when {
          !bedtime.active -> R.string.tile_off
          bedtime.dimmed -> R.string.tile_on
          else -> R.string.tile_on_no_dim
        },
      )
    tile.updateTile()
  }

  // The Intent overload is the only one below Android 14, and throws from 14 on.
  @SuppressLint("StartActivityAndCollapseDeprecated")
  private fun openSetup() {
    val intent = Intent(this, SetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startActivityAndCollapse(
        PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
      )
    } else {
      @Suppress("DEPRECATION") startActivityAndCollapse(intent)
    }
  }
}
