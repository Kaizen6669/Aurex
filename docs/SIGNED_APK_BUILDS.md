# Signed Aurex APK builds

Aurex release APKs are signed in GitHub Actions. The signing keystore is never committed to this repository.

## One-time signing key setup

Create one private Android release keystore and keep a secure offline backup. Do not regenerate it for routine releases.

On a trusted computer with JDK 17 or newer:

```bash
keytool -genkeypair -v \
  -keystore aurex-release.jks \
  -alias aurex-release \
  -keyalg RSA -keysize 4096 -validity 10000
```

Choose strong, unique passwords. Store the keystore and passwords in a secure password manager or encrypted backup. Losing this key means future APKs cannot update installations signed with it.

Encode the keystore as one Base64 line:

- Linux: `base64 -w 0 aurex-release.jks`
- macOS: `base64 < aurex-release.jks | tr -d '\\n'`

In GitHub, open **Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret | Value |
| --- | --- |
| `AUREX_KEYSTORE_BASE64` | Complete Base64 output |
| `AUREX_KEYSTORE_PASSWORD` | Keystore password |
| `AUREX_KEY_ALIAS` | `aurex-release` (or the alias you chose) |
| `AUREX_KEY_PASSWORD` | Key password |

Never paste the keystore, Base64 value, or passwords into a chat, issue, commit, or workflow log.

## Build

- Pull requests and CI runs build a debug APK for development. It uses application ID `com.aurex.app.debug` and is not the update-compatible release package.
- To create a signed release, push a version tag such as `v0.1.0`, or run **Actions → Aurex Signed Release APK → Run workflow**.
- The signed APK is uploaded as a 30-day Actions artifact. Download it from the successful workflow run.

The release package ID is `com.aurex.app`. Every release must keep this ID and use the same signing key to install as an in-place update.

## First install and updates

The first signed release may need to be installed once. Later signed releases made with the same keystore can update it without uninstalling, provided Android accepts the version upgrade.

The existing debug build has package ID `com.aurex.app.debug`; it is a separate app and cannot be upgraded in place to the release package. If you have installed a release-signed build from a different key, Android will reject an update signed by this key. Back up user data before switching installations.

Do not distribute a release until the signing secrets are configured and the workflow reports successful signature verification.
