# Android USB Permission Manager v0.2.0

First intended owner-signed GUI release. Experimental Android USB configuration utility; no root required. Requires temporary Wireless debugging for USB rule changes.

The maintainer reports that FidoParole, KeePassDX-FIDO2 and AGOV coexist with the TOKEN2 on a Samsung tablet, including after restart. Bitwarden may still interfere occasionally; cause and reproducibility are not yet established. No universal compatibility claim.

- Local Wireless ADB setup, automatic port discovery with manual fallback.
- Encrypted reusable ADB identity.
- Per-device persistent access and handler controls.
- Handler command receipts explicitly distinguished from verified system snapshots.

Handler exclusion does not prevent independent USB device enumeration. The app does not change default handlers. Turn Wireless debugging off after configuration.

Production application ID: `com.ordanexa.usbpm`. Debug previews retain `com.ordanexa.usbpm.preview`. The first production install requires new local ADB pairing and does not import preview-local receipts. System rules for other app UIDs are not changed by installing/removing the manager. Remove the preview and revoke its obsolete ADB pairing when no longer needed.

The release workflow checks the expected signing certificate, APK package/version, signature, alignment, embedded helper and checksums. Inspect SIGNING.txt and SHA256SUMS.

## Publication gate

Keep the release as a draft prerelease until the owner verifies installation/updates and completes the third-party license/native dependency review, including the transitive LGPL SPAKE2 component, corresponding source/relinking requirements and complete notices. See gui/THIRD_PARTY.md. Do not publish merely because the signing build succeeds.
