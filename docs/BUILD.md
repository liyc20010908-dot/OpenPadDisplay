# Build from source

Build on an Apple silicon Mac. The scripts run from the repository root or by absolute path. The app has no Python or Go runtime dependency. The tests use Python 3.10+ and Java 17+.

## macOS target

Install a compatible Xcode toolchain with the macOS SDK and Go 1.23 or newer. The host uses only the Go standard library. Build for the local architecture with a macOS 14 deployment target.

```sh
scripts/macos.sh
hdiutil verify dist/OpenPadDisplay.dmg
codesign --verify --strict --deep "$(cat .build/current-app)"
```

The script builds native helpers, applies ad-hoc signatures, and places the app and an Applications shortcut in a compressed disk image. A temporary staged app path is recorded in `.build/current-app`. Remove that temporary staging folder after tests. Developer ID signing and notarization are separate release tasks. When changing Go versions update LICENSES/Go.txt and Go-Patents.txt from the toolchain.

## Android target

Install a JDK (17+), Android SDK platform 31 and SDK build tools 34. The paths below are examples. Set them to your SDK layout.

```sh
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
export ANDROID_JAR="$HOME/Library/Android/sdk/platforms/android-31/android.jar"
export BUILD_TOOLS="$HOME/Library/Android/sdk/build-tools/34.0.0"
scripts/android.sh
"$BUILD_TOOLS/apksigner" verify --verbose dist/OpenPadDisplay.apk
```

The script downloads ZXing Core 3.5.3 from Maven Central and checks a pinned SHA-256. A first build generates an Android signing key and password outside the checkout under `~/.openpaddisplay-signing`. Set `OPD_KEYS` to override that directory. Restrict access and back it up separately. The password file stored beside the key is not a second security boundary. Use a managed release signing system for public updates. Self-built APKs from other keys cannot update this package in place.

## Checks

Quit the 6.0 menu bar app before using the integration tests. They bind the same ports and use an isolated temporary home. Run both build scripts first. The JVM uses the same decoder library and pairing code as the Android app. The camera, physical display timing and OS permissions need separate hardware tests.

```sh
export PATH="$JAVA_HOME/bin:$PATH"
(cd macos/host && go test ./...)
python3 tests/check.py
# Optional. Requires ffprobe, screen capture authorization and a graphical session.
python3 tests/check.py --video
```

The video test creates a temporary virtual display and checks one H.264 keyframe in memory. No frame file is saved.
