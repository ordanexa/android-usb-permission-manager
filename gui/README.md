# GUI preview v0.2.0-alpha.1

This is a **test build**, not a production security tool. The package ID is
`com.ordanexa.usbpm.preview`. CI uses an ephemeral Android debug signing key:
future APKs may require uninstall/reinstall. Do not rely on this identity for
production upgrades. Durable signing is intentionally deferred.

Use Android Wireless debugging in split screen. Enter the six-digit code and
**pairing port**, tap Pair, then enter the distinct **connection port** displayed
on the main Wireless debugging screen and tap Connect. No LADB or other app is
needed. The connection is restricted to 127.0.0.1. The ephemeral pairing key is held in memory until app process exit (LibADB
caches the TLS context). Disconnect closes the shell; forget the pairing in
Settings, then turn Wireless debugging off when done. The key is not saved on disk. No background service.

Select a connected USB device. The inventory retains previously seen models;
disconnected rows are read-only. The app reads USB attachment XML filters and
system rule dumps, with a manual installed-app selector for runtime-only apps.
Package inventory is local and never uploaded. Grant/deny and handler exclusion
are distinct actions and require individual confirmation. The app refuses
ambiguous VID/PID matches and shared UIDs. It verifies the embedded DEX checksum
before running it in a shell-only temporary directory.

Readback is best-effort for AOSP/Samsung text dumps. Some firmware does not
expose handler exclusions; unknown is not equivalent to allowed or denied.
Successful setter return is not a behavioral test. No reset-to-prompt,
default-handler changes, offline pending writes, accessory-mode or multi-user
support in this alpha. Inventory groups same model/class/name because serial
access may require permission. Do not use for devices requiring distinct
serial-level rules.

Build: JDK 17, Gradle 8.11.1, SDK 35, build-tools 35.0.0.
`gradle -p gui :app:assembleDebug` builds the embedded CLI DEX and APK.
The CLI v0.1.0 remains unchanged. Test on physical Android 11+ devices required.
