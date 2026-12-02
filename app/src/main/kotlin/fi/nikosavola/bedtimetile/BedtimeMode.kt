package fi.nikosavola.bedtimetile

import android.Manifest
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.content.edit

/** Bedtime on or off, shared by the Quick Settings tile, the setup screen and the AppFunctions. */
object BedtimeMode {
  private const val TAG = "BedtimeTile"
  private const val PREFS = "baseline"
  private const val ACTIVE = "active"
  private const val DIMMED = "dimmed"
  private const val EXTRA_DIM = "reduce_bright_colors_activated"
  private const val VIBRATE_ON = "vibrate_on"
  // keyboard_vibration_enabled would be the explicit keyboard switch, but apps can't write it.
  private val VIBRATION_KEYS = listOf(VIBRATE_ON, "haptic_feedback_enabled")

  /** Whether a change went through, whether it dimmed the screen, and why not when it failed. */
  data class Outcome(val active: Boolean, val dimmed: Boolean, val problem: String? = null)

  /** The grant that only a shell can give. Without it bedtime mode leaves Extra Dim alone. */
  fun canDim(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
      PackageManager.PERMISSION_GRANTED

  /** "Modify system settings", which the user can switch on in Settings. */
  fun canSilence(context: Context): Boolean = Settings.System.canWrite(context)

  fun isActive(context: Context): Boolean = prefs(context).getBoolean(ACTIVE, false)

  /** Whether the current bedtime mode turned Extra Dim on. False while bedtime mode is off. */
  fun isDimmed(context: Context): Boolean =
    isActive(context) && prefs(context).getBoolean(DIMMED, false)

  /**
   * The live "Use vibration & haptics" switch, or null where the platform won't let apps read it.
   */
  fun vibrationOn(context: Context): Boolean? =
    context.contentResolver.readSystem(VIBRATE_ON)?.let { it != 0 }

  fun set(context: Context, enabled: Boolean): Outcome {
    if (enabled == isActive(context)) return Outcome(enabled, isDimmed(context))
    val problem =
      if (!canSilence(context) && !canDim(context)) PERMISSION_PROBLEM else write(context, enabled)
    if (problem == null) {
      TileService.requestListeningState(
        context,
        ComponentName(context, BedtimeTileService::class.java),
      )
    }
    return Outcome(isActive(context), isDimmed(context), problem)
  }

  fun toggle(context: Context): Outcome = set(context, !isActive(context))

  /** Applies [enabled] and records it, or returns why Android refused without recording it. */
  private fun write(context: Context, enabled: Boolean): String? {
    val cr = context.contentResolver
    val prefs = prefs(context)
    return try {
      if (enabled) {
        val baseline = VIBRATION_KEYS.associateWith { cr.readSystem(it) ?: 1 }
        VIBRATION_KEYS.forEach { Settings.System.putInt(cr, it, 0) }
        val dim = canDim(context)
        if (dim) Settings.Secure.putInt(cr, EXTRA_DIM, 1)
        prefs.edit {
          baseline.forEach { (key, value) -> putInt(key, value) }
          putBoolean(DIMMED, dim)
          putBoolean(ACTIVE, true)
        }
      } else {
        // Extra Dim is left as it is: apps can't read it on Android 17, so there is no baseline.
        VIBRATION_KEYS.forEach { Settings.System.putInt(cr, it, prefs.getInt(it, 1)) }
        prefs.edit { putBoolean(ACTIVE, false) }
      }
      null
    } catch (e: IllegalArgumentException) {
      Log.e(TAG, "settings write refused", e)
      "Android refused one of the settings: ${e.message}"
    } catch (e: SecurityException) {
      Log.e(TAG, "settings write refused", e)
      PERMISSION_PROBLEM
    }
  }

  private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  // Hidden keys throw on read for non-system apps since Android 12.
  private fun ContentResolver.readSystem(key: String): Int? =
    try {
      Settings.System.getInt(this, key)
    } catch (_: SecurityException) {
      null
    } catch (_: Settings.SettingNotFoundException) {
      null
    }

  private const val PERMISSION_PROBLEM =
    "The app is not allowed to change these settings yet. Open Bedtime Tile to set it up."
}
