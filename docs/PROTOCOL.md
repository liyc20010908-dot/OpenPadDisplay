# OpenPadDisplay 6 protocol

The Swift menu app starts Host through private pipes. Host owns the TLS identity and launches Display, AVC and Control only after authentication. Display creates an independent 1280 × 800 point HiDPI desktop. AVC uses ScreenCaptureKit and VideoToolbox. Control checks the display ID, its name and mirror/main state before posting normalized input. The Android client uses MediaCodec and a SurfaceView.

| Transport | Endpoint | Purpose |
| --- | --- | --- |
| LAN / routed IPv4 | TCP 18661 | TLS 1.2+ pairing, probes, video and input |
| Discovery | UDP 18662 | OpenPad-v6? and OpenPad-v6! datagrams |
| Bluetooth | 127.0.0.1 TCP 18664 | TLS over the optional RFCOMM bridge |
| USB | 127.0.0.1 TCP 18665 | TLS through a user-configured ADB reverse |

Host listens on IPv4 and filters incoming peer addresses to loopback, RFC 1918 and 100.64.0.0/10. This does not replace firewall rules. Discovery is unauthenticated. It is used only for locating candidates. A peer must present the exact certificate pinned during pairing.

## Enrollment and sessions

1. A QR carries `OPD6|IPv4|certificate_sha256_hex|one_time_random_hex`. Its 256-bit token expires in 120 seconds. Refreshing, closing the pairing window or using the code invalidates it.
2. Over pinned TLS on 18661 the tablet sends `PAIR6 <one_time_token>` with a newline. The host atomically consumes the code and returns `OK <device_token> <optional_bluetooth_address>`. It keeps only a digest of each persistent 256-bit device token.
3. The client can send `<device_token> test5` followed by newline to start a probe. After receiving `V5OK` it requests a 128 KiB sample with a single question mark byte. A probe does not create a display.
4. For video the client sends `<device_token> <quality_index> avc3` and newline. The server replies with signed 32-bit −4, then a sequence of big-endian 32-bit lengths. Length zero is a heartbeat. Each nonempty payload starts with the quality byte and a 32-bit encoding time in microseconds, followed by H.264 Annex B bytes.
5. The tablet sends newline-delimited acknowledgments, quality changes, status and touch commands. Coordinates are relative to the video rectangle, from 0 to 1. Touch injection is opt-in on the Mac. There is no arbitrary command execution protocol.

The compatibility strings test5 and avc3 reflect wire revisions. The new discovery namespace, pairing format and ports are separate from earlier versions.
