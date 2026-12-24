# Release checklist

1. Use this project directory as the repository root. Do not publish the parent development workspace. Check licenses, dependency notices and staged files. Review the chosen MIT grant with the project owner.
2. Run Go tests, both builds, the QR integration test and the optional video check. Verify package identity, upgrade signing continuity and both fresh-install and reconnect behavior.
3. Test a real camera scan on a trusted LAN. Check screen capture permission, display arrangement, opt-in touch, revocation, reconnect and app exit. Record unverified combinations. Do not advertise guaranteed 60 fps.
4. For public macOS distribution sign all helpers and the app with an authorized Developer ID, notarize and staple, then verify on a clean machine. The included script only creates an ad-hoc preview. Sign APK updates with the same protected Android key.
5. Regenerate SHA-256 checksums after all signing. Review the source archive. Publish only reviewed artifacts and release notes, never the signing directory, build caches or the user profile.

## Suggested release notes for 6.0 preview

OpenPadDisplay pairs a Mac with an Android tablet using a single-use QR code. It supports an extended HiDPI desktop, authenticated TLS, hardware H.264, automatic and manual route selection, and optional touch. The current preview uses private macOS display APIs. Bluetooth, USB and private routed networking require extra setup. Apple notarization is not included.
