# Changelog

## 0.2.0 (release candidate source, not yet published)

- Prepare owner-controlled persistent APK signing and verified draft-release workflow.
- Separate production and preview application IDs; first production install requires fresh ADB pairing.
- Maintainer reports TOKEN2 coexistence with FidoParole, KeePassDX-FIDO2 and AGOV after restart; occasional Bitwarden interference remains unresolved.
- Public release pending signing setup, device validation and third-party license review.

## 0.2.0-alpha.3 (GUI preview)

- Separate Access and Handler controls and compact application cards.
- Persist successful handler commands locally with model/package/UID and timestamp; distinguish receipts from system observations.
- Show operation success/failure at the affected app; preserve prior successful history if a later command fails.
- Preserve unknown/ambiguous state when system readback is absent or conflicting.
- Add status presentation tests and document USB enumeration limitations. Existing exclusions cannot be reconstructed from local history.
- Preview signing remains temporary; physical-device validation pending.

## 0.2.0-alpha.2 (GUI preview)

- Guided setup with best-effort adjacent Developer options on Android 12L+.
- Local mDNS pairing/connection port discovery and automatic connection after pairing; manual port fallback.
- AES-GCM encrypted reusable ADB identity using Android Keystore; no pairing-code storage.
- Finish action cleans up the helper and disconnects, then opens Settings; debugging switch and split-screen exit remain manual.
- Physical Samsung testing pending; preview signing remains temporary.

## 0.2.0-alpha.1 (GUI preview source)

- Local Wireless ADB pairing and connection, embedded CLI helper deployment.
- Connected USB devices and persisted model inventory; disconnected entries are read-only.
- Matching USB manifest filters and observed permissions; manual runtime-only app picker.
- Explicit per-device access and handler preference changes, raw system readback.
- Initial parser tests and debug-signed CI preview build; physical-device tests pending.
- Durable release signing and full third-party license audit pending.

## 0.1.0 (experimental)

- Standalone DEX for the authorized ADB shell.
- Read-only device listing and USB service dump.
- Explicit VID:PID and package selection for persistent USB grants and denials.
- Add and remove device-specific USB handler preference exclusions.
- Reproducible GitHub Actions build with source commit and SHA256 manifest.

The predecessor's persistent grant was verified on Samsung Android 16; the generalized commands and launch exclusions still require device testing.
