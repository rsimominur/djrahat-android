# DJ Rahat Android

Native Android music app for DJ Rahat.

## Current app capabilities

- Browse and stream the available DJ Rahat music catalogue.
- Save favourite tracks locally on the device.
- Background audio playback through Android Media3.
- Browse selected DJ Rahat videos and play them in the in-app YouTube player.
- View artist information and official links.

Online music, artwork and video features require an internet connection.

## Android build configuration

- Application ID: `com.djrahat.app`
- Current release version: `1.3.0` (`versionCode 31`)
- Minimum Android version: API 23
- Compile / target SDK: Android 16 (API 36)
- Android Gradle Plugin: 8.9.1
- Gradle: 8.11.1
- JDK: 17

The project does not currently include a Gradle Wrapper. The GitHub Actions workflow installs the pinned Gradle version directly.

## Build locally

With JDK 17, Android SDK 36, and Gradle 8.11.1 installed:

```bash
gradle assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

To validate the Play Store bundle:

```bash
gradle bundleRelease
```

Without release signing environment variables, this command creates an **unsigned AAB for build validation only**. It cannot be uploaded to Google Play.

## Signed Play Store bundle

The release signing configuration reads these environment variables:

- `DJRAHAT_UPLOAD_KEYSTORE` — path to the local JKS upload keystore.
- `DJRAHAT_UPLOAD_KEY_ALIAS` — upload key alias.
- `DJRAHAT_UPLOAD_STORE_PASSWORD` — keystore password.
- `DJRAHAT_UPLOAD_KEY_PASSWORD` — key password.

Never commit a keystore or passwords to this repository. For GitHub Actions, add the matching Base64 keystore and password values as repository Actions secrets. See [PLAY_STORE_RELEASE_CHECKLIST.md](PLAY_STORE_RELEASE_CHECKLIST.md).

## GitHub Actions

The **Build DJ Rahat Android** workflow:
1. Builds the debug APK.
2. Builds the release App Bundle.
3. Uploads a signed Play Store AAB when all upload-key secrets are configured; otherwise uploads an unsigned validation-only AAB with an explicit warning in the workflow summary.

Artifacts are available from the relevant GitHub Actions run.

## Privacy policy

The app privacy policy source is [preview/privacy-policy.html](preview/privacy-policy.html). The GitHub Pages workflow deploys the contents of `preview/` when the change is merged to `main`. Verify the deployed public page before adding it to Play Console.

## Release preparation

See [PLAY_STORE_RELEASE_CHECKLIST.md](PLAY_STORE_RELEASE_CHECKLIST.md) for upload-key setup, listing copy, privacy/Data Safety notes, required assets and account-dependent testing requirements.
