# Run `just` or `just --list` to see all recipes.
#
# gradle recipes cap parallelism via max_workers (default 2, override with JUST_MAX_WORKERS): a
# workstation preference, so it lives here rather than in the committed gradle.properties.
#
# Device recipes take a serial because a wirelessly paired phone shows up twice in `adb devices`
# (once by mDNS name, once by ip:port), and a bare adb call then refuses to pick one.

max_workers := env('JUST_MAX_WORKERS', '2')
sdk := env('ANDROID_HOME', env('ANDROID_SDK_ROOT', if os() == 'macos' { env('HOME') + '/Library/Android/sdk' } else { env('HOME') + '/Android/Sdk' }))
gradle := 'ANDROID_HOME="' + sdk + '" ./gradlew --max-workers=' + max_workers
adb := sdk + '/platform-tools/adb'
apk := 'app/build/outputs/apk/debug/app-debug.apk'
package := 'fi.nikosavola.bedtimetile'
tile := package + '/.BedtimeTileService'
serial := env('ANDROID_SERIAL', '')
adb_s := adb + if serial == '' { '' } else { ' -s ' + serial }

# List available recipes
default:
    @just --list

# Auto-format the Kotlin sources with ktfmt and ktlint
[group('lint')]
format:
    {{ gradle }} formatAll

# Run ktfmt, ktlint and detekt checks, matching the CI "verify" job
[group('lint')]
lint:
    {{ gradle }} lintAll

# Run Android Lint
[group('lint')]
android-lint:
    {{ gradle }} :app:lintDebug

# Install prek hooks so format and lint run on every commit
[group('lint')]
install-pre:
    prek install

# Run all pre-commit hooks against every tracked file
[group('lint')]
precommit:
    prek run --all-files

# Build the debug APK
[group('build')]
assemble:
    {{ gradle }} :app:assembleDebug

# Build the release APK (R8-minified, unsigned)
[group('build')]
assemble-release:
    {{ gradle }} :app:assembleRelease

# Remove build outputs
[group('build')]
clean:
    {{ gradle }} clean

# Full local gate: lint, Android Lint and both builds, matching CI
[group('test')]
verify:
    {{ gradle }} lintAll :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --no-daemon

# List connected adb devices, including wireless ones
[group('device')]
devices:
    {{ adb }} devices -l

# Pair a phone: get ip:port and code from Wireless debugging > Pair device with pairing code
[group('device')]
pair ip_port code:
    {{ adb }} pair {{ ip_port }} {{ code }}

# Connect to a previously paired phone found via mDNS
[group('device')]
connect:
    #!/usr/bin/env bash
    set -euo pipefail
    ADB="{{ adb }}"
    "$ADB" start-server
    target=$("$ADB" mdns services | grep '_adb-tls-connect._tcp' | awk '{print $3}' | head -1)
    if [ -z "$target" ]; then
      echo "No paired phone found via mDNS. Enable Wireless debugging, then run: just pair <ip:port> <code>" >&2
      exit 1
    fi
    "$ADB" connect "$target"
    echo "Use it with: export ANDROID_SERIAL=$target"

# Build, install, grant both settings permissions and add the tile to Quick Settings
[group('device')]
setup: assemble
    {{ adb_s }} install -r {{ apk }}
    {{ adb_s }} shell pm grant {{ package }} android.permission.WRITE_SECURE_SETTINGS
    {{ adb_s }} shell appops set {{ package }} WRITE_SETTINGS allow
    {{ adb_s }} shell cmd statusbar add-tile {{ tile }}

# Show whether the grants are in place
[group('device')]
check-grants:
    {{ adb_s }} shell dumpsys package {{ package }} | grep 'WRITE_SECURE_SETTINGS: granted'
    {{ adb_s }} shell appops get {{ package }} WRITE_SETTINGS

# Print the settings the tile writes
[group('device')]
state:
    @echo "extra dim: $({{ adb_s }} shell settings get secure reduce_bright_colors_activated)"
    @echo "vibrate_on: $({{ adb_s }} shell settings get system vibrate_on)"
    @echo "haptic_feedback_enabled: $({{ adb_s }} shell settings get system haptic_feedback_enabled)"

# Tap the tile from adb. click-tile only lands reliably on a freshly opened panel, and a locked
# phone holds a custom tile's tap until it is unlocked, so this stops there instead.
[group('device')]
tap:
    #!/usr/bin/env bash
    set -euo pipefail
    adb=({{ adb_s }})
    "${adb[@]}" shell input keyevent KEYCODE_WAKEUP
    if "${adb[@]}" shell dumpsys window | grep -q 'isKeyguardShowing=true'; then
      echo "The phone is locked. Unlock it, then run just tap again." >&2
      exit 1
    fi
    "${adb[@]}" shell cmd statusbar collapse
    sleep 1
    "${adb[@]}" shell cmd statusbar expand-settings
    sleep 3
    "${adb[@]}" shell cmd statusbar click-tile {{ tile }}
    sleep 2
    "${adb[@]}" shell cmd statusbar collapse
    just state

# Call one of the AppFunctions, e.g. `just appfunction setBedtimeMode '{"enabled":true}'`
[group('device')]
appfunction function params='{}':
    {{ adb_s }} shell cmd app_function execute-app-function --package {{ package }} \
        --function '{{ package }}.appfunctions.BedtimeAppFunctions#{{ function }}' \
        --parameters "'{{ params }}'" --brief-yaml

# Stream logcat filtered to crashes and the tile's own log tag
[group('device')]
logcat:
    {{ adb_s }} logcat -s AndroidRuntime BedtimeTile

# Remove the tile and the app from the phone
[group('device')]
uninstall:
    -{{ adb_s }} shell cmd statusbar remove-tile {{ tile }}
    {{ adb_s }} uninstall {{ package }}
