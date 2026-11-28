# GUI v0.2.0 (release candidate source)

This is an experimental USB configuration utility. Production package ID:
`com.ordanexa.usbpm`. Debug previews keep `com.ordanexa.usbpm.preview` and
temporary debug keys. Production signing is prepared with an owner-controlled
persistent key; see [release signing](../docs/release-signing.md).
The first production install requires new ADB pairing; preview-local records
are not migrated. Existing USB rules for other apps remain in Android.
The maintainer reports successful TOKEN2 coexistence after a Samsung tablet
restart, with occasional Bitwarden interference still to investigate.

## Guided setup

1. Tap **Open Settings beside this app**. On Android 12L+ the app requests an adjacent window; the device may ignore it. If so, open Settings in split screen manually.
2. In Developer options enable Wireless debugging and confirm the network if asked.
3. First time: select Pair device with pairing code in Settings. Keep the dialog open; enter the six-digit code in the app and tap **Pair & Connect**. The app discovers the local pairing and connection ports with mDNS. Later, tap **Connect (already paired)** instead.
4. If discovery fails, expand **Manual port fallback** and enter the port(s) shown in Settings. The pairing and connection ports differ. All actual connections are to 127.0.0.1 only; no remote ADB host can be entered.
5. Select a device and configure individual rules. Read back results.
6. Tap **Finish & open Settings to disable debugging**. The app removes its temporary helper and disconnects, then requests Settings beside it. Switch Wireless debugging off manually. Android does not offer a regular app an API to dismiss another app's split-screen window; drag the divider towards Settings to return to full screen.
7. Keep the pairing for next use, or explicitly Forget the pairing in Android Settings to revoke it.

The ADB RSA key and certificate are encrypted at rest using an Android Keystore AES-GCM key, in app-private no-backup storage. The pairing code is not stored. Re-pairing is normally unnecessary until the system revokes the pairing or app data is cleared. The decrypted identity is held only in the running process. No background service. If the encrypted identity cannot be read, forget the Android pairing before clearing app data and pair again.

mDNS discovery is bounded, requires exactly one resolved local port, and may fail on some firmware or networks. Manual ports remain available. Wireless debugging and split-screen changes always remain under Android/user control.

Select a connected USB device. The inventory retains previously seen models;
disconnected rows are read-only. The app reads USB attachment XML filters and
system rule dumps, with a manual installed-app selector for runtime-only apps.
Package inventory is local and never uploaded. Grant/deny and handler exclusion
are distinct actions and require individual confirmation. The app refuses
ambiguous VID/PID matches and shared UIDs. It verifies the embedded DEX checksum
before running it in a shell-only temporary directory.

## Rule status and limitations

Each application card has independent Access and Handler controls. USB Access is
read from the latest available Android system snapshot. Handler state is shown
only if observed. A successfully returned handler setter is recorded locally
with its action and timestamp, scoped to the observed model/filter fields,
package name and UID. It is **not independent system readback**. Serial-level
identity is not available for all devices. The record may become stale after
external changes, app reinstall, or system reset. A failed command never
replaces the previous successful receipt; its outcome may be unknown. The
latest command result is displayed on the corresponding application card.

The history starts with this version: previously executed exclusions cannot be
reconstructed. Re-apply an exclusion deliberately to create a new receipt.
The USB manager is not a USB firewall: denying access or excluding a handler
does not prevent independent app enumeration or USB attachment broadcasts.
An app may still recognize a device without being allowed to open it.

Readback is best-effort for AOSP/Samsung text dumps. Some firmware does not
expose handler exclusions; unknown is not equivalent to allowed or denied.
Successful setter return is not a behavioral test. No reset-to-prompt,
default-handler changes, offline pending writes, accessory-mode or multi-user
support in this version. Inventory groups same model/class/name because serial
access may require permission. Do not use for devices requiring distinct
serial-level rules.

Build: JDK 17, Gradle 8.11.1, SDK 35, build-tools 35.0.0.
`gradle -p gui :app:assembleDebug` builds the embedded CLI DEX and APK.
The CLI v0.1.0 remains unchanged. Test on physical Android 11+ devices required.
