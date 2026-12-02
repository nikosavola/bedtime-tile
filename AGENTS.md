# AGENTS.md - Bedtime Tile

One Quick Settings `TileService` that turns on Extra Dim and turns off vibration and haptics, and restores vibration on the next tap. One module, `:app`, package `fi.nikosavola.bedtimetile`, no dependencies.

## Rules

- The app has no permissions a user can grant in the UI. `WRITE_SECURE_SETTINGS` and the `WRITE_SETTINGS` app op are granted over adb (`just setup`). A reinstall with `install -r` keeps them, a new package name or an uninstall does not.
- Since Android 12, apps can't read `@hide` settings keys, and on Android 17 that holds whatever the target SDK. Don't add a read of a hidden key without a fallback; `readSystem` catches the `SecurityException`. The tile keeps its own on/off state in shared preferences for the same reason.
- Non-public `Settings.System` keys can't be written by apps targeting 23 or higher, even with `WRITE_SECURE_SETTINGS`. Check a new key on a device before relying on it.
- AGP 9 has Kotlin built in: do not apply `org.jetbrains.kotlin.android`.
- The Gradle daemon runs on JDK 21, pinned in `gradle/gradle-daemon-jvm.properties`, and the foojay resolver provisions it.

## Build and check

```sh
just verify   # lintAll, Android Lint, debug and release builds
just setup    # install on a connected phone, grant, add the tile
just tap      # toggle the tile from adb and print the settings
```

There are no unit tests. The behaviour is all in system settings, so the check that matters is `just tap` on a real device.
