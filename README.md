# OpenPadDisplay

[简体中文](README.zh-CN.md) · [Build from source](docs/BUILD.md) · [Security](SECURITY.md) · [Troubleshooting](docs/TROUBLESHOOTING.md)

Use an Android tablet as a **separate desktop** for your Mac. Drag a window onto the tablet, leave a reference document there, or enable touch to click, drag and scroll. The Mac creates a virtual display on demand. The tablet receives H.264 video and sends input back over a paired TLS connection.

**6.0 preview** · Apple silicon macOS host · Android client · MIT

## What to install

[Download for Mac (DMG)](https://github.com/liyc20010908-dot/OpenPadDisplay/releases/download/v6.0.0/OpenPadDisplay.dmg) · [Download for Android (APK)](https://github.com/liyc20010908-dot/OpenPadDisplay/releases/download/v6.0.0/OpenPadDisplay.apk) · [Checksums](https://github.com/liyc20010908-dot/OpenPadDisplay/releases/download/v6.0.0/SHA256SUMS.txt)

| Device | File | Requirements |
| --- | --- | --- |
| Mac | `OpenPadDisplay.dmg` | Apple silicon, macOS 14 or later, screen capture permission, hardware H.264 encoder |
| Tablet | `OpenPadDisplay.apk` | Android 8+ or an Android-compatible OS, rear camera, hardware H.264 decoder capable of 2560 × 1600 |

These are build targets. Device support varies. There is no iOS, Windows or native HarmonyOS NEXT client. Both devices must be running. The regular Wi-Fi path needs no developer tools, USB debugging, account or cloud service.

## After pairing

Press **Command + Space** on your Mac, type **OpenPadDisplay** and press Return. If the overlapping rectangles are already in the menu bar, the host is running. Select **OpenPadDisplay 6.0** there to reopen its window. Open the tablet app and choose **自动** (Auto). If previously disconnected, tap **连接副屏**. No fresh scan is needed unless pairing has been reset. Enable touch on the Mac again after each host launch if desired.

## First connection

1. Obtain both files and verify their SHA-256 checksums. For source builds, see the [build guide](docs/BUILD.md). Drag the Mac app to Applications. The preview is ad-hoc signed and **not notarized**. If your Mac refuses it, build from source on a trusted Mac. Keep system protections enabled.
2. Launch OpenPadDisplay. The menu bar icon looks like two overlapping rectangles. Allow local network access and incoming connections for the bundled **Host** if prompted. Select **屏幕录制权限** to review screen capture access. Restart the app after a permission change if asked.
3. Put both devices on the same non-isolated private network. Choose the Mac's Wi-Fi address (usually en0). Click **刷新配对码** for a new QR code.
4. Install the APK. Allow the camera while using the app. Scan the entire square within two minutes. Treat the QR image as a secret. Once paired, the tablet reconnects using its saved credentials.
5. Use macOS Displays to arrange the additional screen. Tap **☰** on the tablet to select a route or quality preset. For input, enable **允许平板触控副屏** on the Mac, allow Accessibility if requested, then enable **触控 Mac** on the tablet. Touch is off on the Mac at each launch.

Close the window to hide the QR and keep serving paired devices. **退出副屏** stops the service. **撤销全部配对** disconnects the current session and invalidates all saved tablet tokens.

## Connections and quality

| Panel | Behavior |
| --- | --- |
| 自动 · Auto | Compare authenticated delay and throughput samples. Periodically recheck with hysteresis. Bluetooth is a last resort when available. |
| 局域网 · LAN | Discover the host on the local network or use the saved pairing address. |
| 跨网 · Private network | Enter a reachable private IPv4 address over an existing routed network or VPN. Pair locally first. No hosted relay or automatic NAT traversal. |
| USB · Advanced | With an authorized debugging connection, run `adb reverse tcp:18665 tcp:18665` after pairing. |
| 蓝牙 · Experimental | Enable **启用蓝牙备用** on the Mac before scanning, pair in OS settings, and allow Nearby Devices. Classic RFCOMM, 1280 × 800. |
| 离线热点 · Local hotspot | Start a local-only hotspot on a supported tablet, then join it on the Mac. Internet access may be interrupted. |

The 16 / 28 / 45 Mbps settings are encoder targets for 2560 × 1600. Actual traffic depends on motion. The target is up to 60 fps. Network jitter, hardware, and composition can lower the displayed frame rate. The UI reports decoder throughput. It does not measure touch-to-photon latency.

## Scope and limitations

One active tablet per Mac. Multiple tablets may be paired. Each tablet stores one Mac. No audio, clipboard sync or remote shell. The UI is primarily Chinese. The virtual display uses private CoreGraphics interfaces, which may change across macOS releases. Screen recording and Accessibility approvals can be reset by a new ad-hoc build.

- [Architecture and protocol](docs/PROTOCOL.md)
- [Contributing](CONTRIBUTING.md) and [release checklist](docs/RELEASE.md)
- [License](LICENSE) and [third-party notices](NOTICE.md)
