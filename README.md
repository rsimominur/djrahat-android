# DJ Rahat Android

Native Android prototype for the DJ Rahat official music app.

## Build
Requires JDK 17 and Android SDK platform 35.

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions
Every push to `main` and manual workflow dispatch runs the Android debug build. Download the resulting APK from the Actions run's Artifacts section.

## Current status
This is the initial dark-theme UI prototype. It does not yet stream the live djrahat.com music catalogue. The next implementation phase must connect the website API, Media3 playback service, favourites persistence, offline MP3 downloads, lyrics, and Firebase notifications.
