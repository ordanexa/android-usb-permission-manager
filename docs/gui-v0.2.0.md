# Android GUI — v0.2.0 design

Status: agreed scope and proposed implementation, not yet shipped. Keep the v0.1.0 CLI available.

## User flow

1. Install a signed APK.
2. Authorize the built-in local ADB client with Android Wireless debugging and the pairing code when required. No separate LADB or Shizuku installation.
3. Scan connected USB host devices and installed USB-relevant applications.
4. Select a device and review its observed rules and matching apps.
5. Stage explicit changes to access and handler selection, confirm, apply, read back, and report per-rule success or failure.
6. Disconnect and disable Wireless debugging when finished. The system retains its persistent USB rules.

## Devices

- Enumerate every connected USB host device (not just security keys).
- Store local inventory of observed devices, including disconnected entries, with last-seen time.
- Use the actual Android device filter fields for rule identity; VID/PID alone is not enough. Show manufacturer, product, class/subclass/protocol and serial if available; avoid requiring serial access merely for discovery.
- Clearly distinguish observed inventory and desired changes from current system state. Do not claim writes to disconnected devices are supported: the current Binder setters require a live UsbDevice. Queue only explicitly confirmed pending changes locally and require reconnection and revalidation before applying.
- Where identical devices are indistinguishable to Android's filter, disclose that rules may apply to all matching devices. Reject ambiguous selection.
- USB host devices only for the first GUI release; USB accessory mode is a separate API.

## Applications

Automatically discover candidates from:
- Activities with USB_DEVICE_ATTACHED intent and matching usb-device XML metadata; match device-level and interface-level class filters as Android does. Distinguish exact VID/PID and broad class/wildcard matches.
- Existing default handler, denied handler preferences, and persistent/current USB permissions observed in the Android USB service dump; resolve app names and UIDs in owner profile.
- Apps observed requesting USB access, where system evidence is available. Do not claim a historical audit trail that the OS does not expose.
- Optional manual app picker for applications that enumerate devices at runtime without declaring USB attachment handlers (e.g. FidoParole after its manifest change). Include a clear reason badge for each candidate.

Android does not provide a complete registry of all applications capable of runtime USB access. A manifest-only scan is insufficient; unknown apps must remain manually selectable. Do not scan or upload private application data. No internet service or telemetry. Package visibility needs explicit handling (USB intent queries plus authorized shell package listing, or justified all-package visibility if required).

## Rules and readback

Two independent controls per device/app:
- Access: persistent allow, persistent deny, or no observed persistent rule. Do not label deny as reset to prompt; the available setter only writes true/false. Do not expose reset unless its actual system operation is verified.
- Handler: eligible, excluded, current default where observed. Exclusion only affects system attachment resolution; it cannot universally stop application-specific runtime reactions. Preserve existing defaults unless explicitly changed using a separately verified operation.

Resolve package names to current UIDs at apply time; detect shared UIDs and reject stale/ambiguous targets. No automatic grants or denials, including system services. Show system readback separately from requested state. Parse dumps defensively and mark unsupported/unknown rather than inventing state. Current scope: owner profile user 0; no cross-profile changes.

## Security and implementation

- Reuse the proven shell DEX backend via app_process. Use a fixed, validated command protocol with no arbitrary terminal in the app. No USB interface claims, no PIN or token data access.
- Evaluate libadb-android 3.1.1 for local Wireless ADB pairing/TLS; library documents no security audit. Review dependency licensing (Apache-2.0 or GPL-3.0-or-later choice and transitive obligations) before distribution.
- Only connect to the local device. Pairing must be user initiated, credentials stored privately or kept session-only, no logging of pairing code. Prefer disconnect/revoke pairing after configuration; do not keep background shell or enable debugging automatically. Disable Wireless debugging when finished.
- Build reproducibly, establish a durable APK signing identity before first public APK, verify signing certificate and SHA256, publish separate experimental release with source and changelog. No secrets in repository.

## Acceptance tests

- Recognize TOKEN2 349e:0024 and a separate card reader, including broad matching handlers.
- Discover Driver Card Reader Pro from actual package metadata or existing USB state; allow manual fallback. Confirm its handler exclusion for TOKEN2 only, then test reconnect and normal card reader operation.
- FidoParole and KeePassDX remain functional; AGOV login still works. No blanket changes or default reassignment.
- Test multiple connected devices, disconnected inventory, same VID/PID ambiguous matches, incorrect pairing, reconnect, stale app UID, unsupported Binder method, readback errors and process restart.
- Verify no residual background service and persisted system rules after Wireless debugging is disabled and device rebooted.

## References

- https://developer.android.com/develop/connectivity/usb/host
- https://android.googlesource.com/platform/frameworks/base/+/master/services/usb/java/com/android/server/usb/UsbProfileGroupSettingsManager.java
- https://github.com/MuntashirAkon/libadb-android

The v0.1.0 CLI predecessor's persistent grant was verified on Samsung Android 16. The GUI, generalized discovery and launch exclusion are not yet device-tested.
