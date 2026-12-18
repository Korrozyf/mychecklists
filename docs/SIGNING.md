# Release signing

Android only installs an update over an existing app when both APKs are signed with the **same key**.
Losing the key means users have to uninstall the app (and lose their data unless they made a backup) to install a new version.

## Where the key lives

- The PKCS#12 keystore is **never committed** (see `.gitignore`).
- The CI reads it from these GitHub Actions secrets:

| Secret | Content |
|---|---|
| `KEYSTORE_BASE64` | The keystore file, base64-encoded |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias (`mychecklists`) |
| `KEY_PASSWORD` | Key password (same as the keystore password for PKCS#12) |

- The maintainer keeps an offline copy of the keystore and its password. GitHub secrets cannot be read back, so this copy is the only way to recover the key.

## Local signed build

```sh
export MYCHECKLISTS_KEYSTORE=/path/to/mychecklists-release.p12
export MYCHECKLISTS_KEYSTORE_PASSWORD=...
./gradlew assembleRelease
```

Without these variables, `assembleRelease` produces an unsigned APK.
