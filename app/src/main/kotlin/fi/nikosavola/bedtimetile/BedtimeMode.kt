package fi.nikosavola.bedtimetile

import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.Log

/** Bedtime on or off, shared by the Quick Settings tile and the AppFunctions. */
object BedtimeMode {
  private const val TAG = "BedtimeTile"
  private const val PREFS = "baseline"
  private const val ACTIVE = "active"
  private const val EXTRA_DIM = "reduce_bright_colors_activated"
  private const val VIBRATE_ON = "vibrate_on"
  // keyboard_vibration_enabled would be the explicit keyboard switch, but apps can't write it.
  private val VIBRATION_KEYS = listOf(VIBRATE_ON, "haptic_feedback_enabled")

  /** Whether a change went through, and why not when it didn't. */
  data class Outcome(val active: Boolean, val problem: String? = null)

  fun isActive(context: Context): Boolean = prefs(context).getBoolean(ACTIVE, false)

  /**
   * The live "Use vibration & haptics" switch, or null where the platform won't let apps read it.
   */
  fun vibrationOn(context: Context): Boolean? =
    context.contentResolver.readSystem(VIBRATE_ON)?.let { it != 0 }

  fun set(context: Context, enabled: Boolean): Outcome {
    if (enabled == isActive(context)) return Outcome(enabled)
    val problem = write(context, enabled)
    if (problem == null) {
      TileService.requestListeningState(
        context,
        ComponentName(context, BedtimeTileService::class.java),
      )
    }
    return Outcome(isActive(context), problem)
  }

  /** Applies [enabled] and records it, or returns why Android refused without recording it. */
  private fun write(context: Context, enabled: Boolean): String? {
    val cr = context.contentResolver
    val prefs = prefs(context)
    return try {
      if (enabled) {
        val baseline = VIBRATION_KEYS.associateWith { cr.readSystem(it) ?: 1 }
        Settings.Secure.putInt(cr, EXTRA_DIM, 1)
        VIBRATION_KEYS.forEach { Settings.System.putInt(cr, it, 0) }
        val editor = prefs.edit()
        baseline.forEach { (key, value) -> editor.putInt(key, value) }
        editor.putBoolean(ACTIVE, true).apply()
      } else {
        // Extra Dim is left as it is: apps can't read it on Android 17, so there is no baseline.
        VIBRATION_KEYS.forEach { Settings.System.putInt(cr, it, prefs.getInt(it, 1)) }
        prefs.edit().putBoolean(ACTIVE, false).apply()
      }
      null
    } catch (e: IllegalArgumentException) {
      Log.e(TAG, "settings write refused", e)
      "Android refused one of the settings: ${e.message}"
    } catch (e: SecurityException) {
      Log.e(TAG, "settings write refused, are the adb grants in place?", e)
      PERMISSION_PROBLEM
    }
  }

  fun toggle(context: Context): Outcome = set(context, !isActive(context))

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
    "The app is missing WRITE_SECURE_SETTINGS or WRITE_SETTINGS. Grant them once over adb, " +
      "see the README."
}
