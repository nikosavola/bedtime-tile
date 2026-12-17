<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/logo-dark.svg">
    <img src="docs/logo-light.svg" alt="Bedtime Tile" width="450">
  </picture>
</h1>

A Quick Settings tile for Android that gets the phone ready for bed in one tap. It turns on Extra Dim and turns off vibration and haptics. Tap it again in the morning and vibration comes back the way it was and Extra Dim turns off.

Android has a tile for Extra Dim but none for "Use vibration & haptics", and Do Not Disturb leaves touch and keyboard haptics on. The two settings live in different settings tables with different permissions, which is why no normal app can flip both. This one asks for those permissions once, and then works offline and across reboots. Without the Extra Dim one it still turns vibration off. There is no background service. The tile only runs while the Quick Settings panel is open.

Tested on a Pixel 8 Pro running Android 17.

## Assistant actions

On Android 16 and newer the app also offers three [AppFunctions](https://developer.android.com/ai/appfunctions), so a system assistant can check and change bedtime mode without the tile. `getBedtimeStatus` reports whether bedtime mode is on, `setBedtimeMode` turns it on or off, and `toggleBedtimeMode` flips it like a tap on the tile. They share the tile's code, so the two never disagree, and they work while the phone is locked.

## Install

1. Download the APK from the [latest release](https://github.com/nikosavola/bedtime-tile/releases/latest) and open it on the phone.
2. Open Bedtime Tile. It shows what is allowed so far and helps with the rest.
3. Tap "Open settings" and switch on "Modify system settings". That is enough for bedtime mode to turn vibration and haptics off.
4. For Extra Dim, Android needs a permission that only a shell can grant. Run this once, either from a computer with adb, or on the phone itself with Wireless debugging and an app like [LADB](https://github.com/tytydraco/LADB) or Termux. The app has a button that copies it.

   ```sh
   adb shell pm grant fi.nikosavola.bedtimetile android.permission.WRITE_SECURE_SETTINGS
   ```

5. Tap "Add the tile", or add it by hand from the Quick Settings edit screen.

Both permissions stay through reboots, and you can turn Wireless debugging off afterwards. Keep Developer options itself on, because some phones drop adb-granted permissions when it is switched off. Long-press the tile to get back to the setup screen.

### From source

You need the Android SDK, adb and [just](https://github.com/casey/just). Gradle fetches its own JDK 21. With the phone connected over USB or Wireless debugging, `just setup` builds the app, installs it, grants both permissions and adds the tile. `just pair <ip:port> <code>` and `just connect` handle Wireless debugging. If `adb devices` lists the phone twice, set `ANDROID_SERIAL` to one of them first. `just connect` prints the line to use.

## What it changes

| Setting | Table | Bedtime | Morning |
| --- | --- | --- | --- |
| `reduce_bright_colors_activated` (Extra Dim) | secure | 1, if allowed | 0, if bedtime mode turned it on |
| `vibrate_on` (Use vibration & haptics) | system | 0 | value from before bed |
| `haptic_feedback_enabled` (touch feedback) | system | 0 | value from before bed |

Vibration strength levels are never touched.

## Notes from Android 17

These are what the phone did, and they differ from what most guides say.

- Apps can't read hidden settings keys, even with `WRITE_SECURE_SETTINGS` granted and whatever the target SDK. The Extra Dim key is one of them, so the tile can't know what Extra Dim was before bed. Turning bedtime mode off therefore turns Extra Dim off even if you had it on before. The tile also keeps its own on/off state rather than reading it from the settings, so if you change these settings by hand while it is on, tap it twice to get back in sync.
- Writing `keyboard_vibration_enabled` fails with "You cannot keep your settings in the secure settings" even with both grants, so the tile does not touch it.
- With `vibrate_on=0`, `dumpsys vibrator_manager` reports touch feedback as off but keyboard feedback still at its old level. In AOSP the master switch blocks every vibration except accessibility ones, so the keyboard should be silent anyway. If yours still buzzes, set the keyboard's own vibration setting to the system default.

## Development

`just` lists the recipes. `just verify` runs the same checks as CI, including the unit tests for the bedtime rules, and `just install-pre` sets up the [prek](https://prek.j178.dev) hooks. `just tap` and `just state` toggle the tile and print the settings from adb, and `just appfunction <name> [json]` calls an AppFunction the way an assistant would. A locked phone holds a custom tile's tap until it is unlocked, so `just tap` stops there and asks.

## License

Apache-2.0
