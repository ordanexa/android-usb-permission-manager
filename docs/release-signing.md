# Owner-controlled APK signing

Never commit a keystore, password, or private key. Create a dedicated PKCS12 key locally, not in CI. Store an encrypted offline backup of the keystore and its password before configuring GitHub. Losing this key prevents ordinary updates to the distributed APK.

PowerShell (JDK keytool and authenticated GitHub CLI required; run from a private directory, not the repository):

```powershell
keytool -genkeypair -keystore usbpm-release.p12 -storetype PKCS12 -alias usbpm -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Ordanexa USB Permission Manager"
keytool -list -v -keystore usbpm-release.p12 -alias usbpm
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\usbpm-release.p12).Path)) | gh secret set USBPM_KEYSTORE_BASE64 -R ordanexa/android-usb-permission-manager
gh secret set USBPM_KEYSTORE_PASSWORD -R ordanexa/android-usb-permission-manager
gh secret set USBPM_CERT_SHA256 -R ordanexa/android-usb-permission-manager
```

Use the interactive password prompt. For USBPM_CERT_SHA256 enter the SHA256 certificate fingerprint printed by keytool (colons accepted). PKCS12 uses the same store and key password. Never paste these secrets into chat.

After backing up and configuring the secrets, run **Prepare signed GUI release** on main in GitHub Actions. The signing step uses the key only in a temporary restricted runner directory, checks the pinned certificate fingerprint and removes the keystore. The workflow uploads a signed APK artifact and creates a draft prerelease without replacing existing releases. Publication requires successful physical-device installation testing and third-party license review. Keep the private key and password under owner control; the public certificate fingerprint can be documented.
