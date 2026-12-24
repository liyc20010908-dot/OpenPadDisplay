# Security and privacy

Use this preview only on networks and devices you trust. A paired tablet can see the virtual desktop and can interact with applications there when the Mac owner enables input. This desktop and its applications share the Mac user's session. It is not a sandbox.

- QR decoding runs locally. Pairing credentials, screen frames and input are not sent to a hosted service. No analytics or cloud account is used.
- The host stores its private key, certificate and peer token digests in `~/Library/Application Support/OpenPadDisplay` with owner-only file permissions. The tablet stores its device token and certificate fingerprint in app-private storage with backup disabled. These are ordinary local files, not hardware-bound credentials.
- Anyone with a fresh QR may race to enroll. Show codes only to intended devices. Revoke all peers and pair again after suspected disclosure. Exit the Mac app to stop all listeners.
- Do not expose the service via public port forwarding. Discovery and address-based filtering alone are not authentication. Keep optional USB debugging and Bluetooth disabled unless needed.
- Never commit QR images, network traces, pairing data, local addresses, signing keys, personal screenshots or raw logs. Report security issues privately to the repository owner via private vulnerability reporting when available. If unavailable, request a private contact without disclosing details publicly.

This preview has not undergone an independent security audit.
