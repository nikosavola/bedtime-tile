package fi.nikosavola.bedtimetile.bedtime

/** Why a bedtime change did not go through. */
enum class Problem {
  /** The app lacks a permission, or lost it. */
  NotAllowed,
  /** Android has the permission but turned the write down. */
  Refused,
}

/** Whether bedtime mode is on, whether it dimmed the screen, and why a change failed if it did. */
data class Outcome(val active: Boolean, val dimmed: Boolean, val problem: Problem? = null)

/** What the phone lets this app read and change. Writes return null on success. */
interface DeviceSettings {
  /** The grant that only a shell can give. */
  fun canDim(): Boolean

  /** "Modify system settings", which the user can switch on in Settings. */
  fun canSilence(): Boolean

  /**
   * The current value of a vibration setting, or null where the platform won't let apps read it.
   */
  fun readVibration(key: String): Int?

  fun writeVibration(key: String, value: Int): Problem?

  fun writeExtraDim(on: Boolean): Problem?
}

/** What bedtime mode remembers between runs. */
data class Saved(
  val active: Boolean = false,
  val dimmed: Boolean = false,
  /** The vibration settings from before bedtime mode turned them off. */
  val baseline: Map<String, Int> = emptyMap(),
)

interface BedtimeStore {
  fun load(): Saved

  fun save(saved: Saved)
}

/**
 * Bedtime mode, shared by the Quick Settings tile, the setup screen and the AppFunctions.
 *
 * Plain Kotlin on purpose: everything Android is behind [DeviceSettings] and [BedtimeStore], so the
 * rules here run in JVM unit tests with fakes. [onChange] fires after a change went through.
 */
class BedtimeController(
  private val device: DeviceSettings,
  private val store: BedtimeStore,
  private val onChange: () -> Unit = {},
) {
  /** Whether the app may dim the screen. Without it bedtime mode only turns vibration off. */
  fun canDim(): Boolean = device.canDim()

  /** Whether the app may turn vibration off. */
  fun canSilence(): Boolean = device.canSilence()

  /** The state bedtime mode is in now. */
  fun current(): Outcome = store.load().toOutcome()

  /** The live "Use vibration & haptics" switch, or null where apps can't read it. */
  fun vibrationOn(): Boolean? = device.readVibration(VIBRATE_ON)?.let { it != 0 }

  /** Asking for the state it is already in changes nothing. */
  fun set(enabled: Boolean): Outcome {
    val saved = store.load()
    if (enabled == saved.active) return saved.toOutcome()
    val problem =
      when {
        !device.canSilence() && !device.canDim() -> Problem.NotAllowed
        enabled -> enable(saved)
        else -> disable(saved)
      }
    if (problem == null) onChange()
    return store.load().toOutcome(problem)
  }

  fun toggle(): Outcome = set(!store.load().active)

  private fun enable(saved: Saved): Problem? {
    val baseline = VIBRATION_KEYS.associateWith { device.readVibration(it) ?: ON }
    val dim = device.canDim()
    val problem =
      VIBRATION_KEYS.firstNotNullOfOrNull { device.writeVibration(it, 0) }
        ?: if (dim) device.writeExtraDim(true) else null
    if (problem != null) {
      // Best effort: a half-applied change would leave vibration off with nothing remembered.
      VIBRATION_KEYS.forEach { device.writeVibration(it, baseline.getValue(it)) }
      return problem
    }
    store.save(saved.copy(active = true, dimmed = dim, baseline = baseline))
    return null
  }

  // A lost shell grant must not keep vibration from coming back, so Extra Dim is skipped then.
  private fun disable(saved: Saved): Problem? {
    val undim = saved.dimmed && device.canDim()
    val problem =
      (if (undim) device.writeExtraDim(false) else null)
        ?: VIBRATION_KEYS.firstNotNullOfOrNull {
          device.writeVibration(it, saved.baseline[it] ?: ON)
        }
    if (problem != null) {
      // Best effort: bedtime mode is still on, so the phone should match it.
      VIBRATION_KEYS.forEach { device.writeVibration(it, 0) }
      if (undim) device.writeExtraDim(true)
      return problem
    }
    store.save(saved.copy(active = false, dimmed = false))
    return null
  }

  private fun Saved.toOutcome(problem: Problem? = null) = Outcome(active, active && dimmed, problem)

  companion object {
    const val VIBRATE_ON = "vibrate_on"
    // keyboard_vibration_enabled would be the explicit keyboard switch, but apps can't write it.
    private val VIBRATION_KEYS = listOf(VIBRATE_ON, "haptic_feedback_enabled")
    private const val ON = 1
  }
}
