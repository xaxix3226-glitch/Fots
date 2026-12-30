# Releasing

## One-time setup

Android only installs an update if it has the same app ID and signing key as the
installed app, and a versionCode that is not lower.

Add these under **Settings > Secrets and variables > Actions**:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | `base64 -w0 your-key.jks` |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password |
| `KEY_ALIAS` | Optional, defaults to `upload` |

Use the key that signed the APK already on your phone. If you don't have it, make
a new one, then uninstall the old app once (this deletes its saves):

    keytool -genkeypair -keystore your-key.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000

Back up the key and passwords. Never commit them.

## Each release

**Actions > Build Release > Run workflow**, or push a `v*` tag. The APK is
attached to the GitHub release. versionCode increases automatically.
