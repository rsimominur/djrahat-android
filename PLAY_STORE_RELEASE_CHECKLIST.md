# DJ Rahat — Google Play release checklist

This checklist describes the release preparation for the Android app. The app code and its existing screens/playback features are kept separate from the Play Store build changes.

## Project-side work prepared

- Android SDK: `compileSdk 36`, `targetSdk 36`.
- Android Gradle Plugin: `8.9.1`; CI Gradle: `8.11.1`; JDK: `17`.
- Publishing format: Android App Bundle (`.aab`).
- App version: `1.3.0` (`versionCode 31`).
- GitHub Actions continues to build the debug APK and also validates the release App Bundle.
- The bundle is signed only when all four upload-key secrets are configured. Otherwise the workflow labels it as an unsigned validation artifact; **an unsigned AAB must not be submitted to Google Play**.
- A draft app privacy policy is included at `preview/privacy-policy.html`. The existing Pages workflow deploys the `preview` folder when changes reach `main`.

## 1. Configure the upload key securely

DJ Rahat has never been published on Google Play, so create a new upload key for the first release. Run the helper script from the repository in Windows PowerShell: `scripts\\Create-PlayUploadKey.ps1`. It creates a JKS file under your Documents folder, verifies it, and places the Base64 value on your clipboard. It does not upload or print the private key. You can also generate one manually with this command:

```powershell
keytool -genkeypair -v -keystore djrahat-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias djrahat-upload
```

This app has not been published before, so this will be its first upload key. Use the alias `djrahat-upload` shown by the helper script. Keep the JKS file and password in separate secure backups. Do not create another key after the first successful Play upload unless Google Play's official upload-key reset process is needed.

For manual setup only, convert the JKS locally in Windows PowerShell for the GitHub secret `DJRAHAT_UPLOAD_KEY_BASE64`:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes(".\\djrahat-upload-key.jks"))
```

Copy the resulting Base64 text into the GitHub Actions secret. Do not paste the keystore or passwords into chat and do not commit the keystore.

In GitHub, open **Settings → Secrets and variables → Actions → New repository secret** and add all four:

| Secret name | Value |
|---|---|
| `DJRAHAT_UPLOAD_KEY_BASE64` | Base64 text of the JKS upload keystore |
| `DJRAHAT_UPLOAD_KEY_ALIAS` | `djrahat-upload` |
| `DJRAHAT_UPLOAD_STORE_PASSWORD` | Keystore password |
| `DJRAHAT_UPLOAD_KEY_PASSWORD` | Same password as the keystore (press ENTER at keytool's key-password prompt) |

After all four are saved, run the **Build DJ Rahat Android** workflow. The artifact named `dj-rahat-play-signed-aab` is the signed bundle intended for Play Console upload. Keep the upload key and passwords backed up; losing the key can complicate app updates.

In Play Console, enable **Play App Signing** and use this key as the upload key when prompted. Never upload the private keystore to the repository.

## 2. Privacy policy and Data Safety

The app policy page is in `preview/privacy-policy.html`. Once the GitHub Pages deployment for this change succeeds, the expected page URL is:

`https://rsimominur.github.io/djrahat-android/privacy-policy.html`

Open that URL in a private browser window and confirm it loads before entering it in Play Console. If the repository uses a different Pages/custom domain URL, use the actual deployed URL instead.

Source review found these relevant behaviours in the current app:
- No account registration or personal-profile form is present.
- Favourite track IDs are stored in private app preferences on the device.
- The app requests the public music catalogue from Supabase.
- The app contacts YouTube for channel/video information and uses the embedded YouTube player.
- Apple iTunes Lookup is queried for album artwork.
- Audio, artwork and thumbnails are fetched from the HTTPS content hosts referenced by the catalogue/video data.
- No in-app advertising or analytics SDK was found in the current Gradle dependencies.

Use this source review to complete the Play Console Data Safety form, including any information processed by third-party services. Do not simply select “no data collected” without checking the current Google Play definitions and the third-party providers' processing. Re-check the form if an analytics, advertising, account, crash-reporting or other SDK is added later.

### Supabase access review

The connected Supabase project was checked during release preparation:
- `public.music_tracks` has Row Level Security enabled.
- Its public read policy is limited to rows where `is_active = true`.
- The app's catalogue request is a GET/SELECT request.
- Unnecessary `INSERT`, `UPDATE`, `DELETE`, `TRUNCATE`, `REFERENCES` and `TRIGGER` grants were revoked from the `anon` role for this table.
- A follow-up privilege check confirmed anonymous SELECT remains allowed, anonymous INSERT/UPDATE/DELETE are denied, and RLS remains enabled.

Supabase still reports that the music catalogue table is discoverable in the public GraphQL schema because anonymous SELECT is allowed. That is consistent with the app's public catalogue design, but it means the active music catalogue is intentionally public. Do not store private or unreleased content in rows exposed by this policy. The GraphQL exposure was not disabled because the app and possible related clients may depend on public catalogue access.


## 3. Foreground Service declaration (required in Play Console)

The Android manifest declares `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, and the `mediaPlayback` service type for `.MusicPlaybackService`. The app uses AndroidX Media3 `MediaSessionService` to keep user-started music playing when the app is backgrounded or the screen is locked.

In **Play Console → App content → Foreground service permissions**, declare only **Media playback**. Suggested text (review it against the actual final build):

**Functionality description:**  
“DJ Rahat uses a media playback foreground service to continue streaming the song that a user explicitly starts in the Music screen when they switch apps or lock the device. Android Media3 provides an ongoing media notification and system media controls so the user can pause or stop playback.”

**User impact if deferred or interrupted:**  
“If the service is deferred or interrupted, the requested music pauses or stops. The user will not hear the selected track until they return to the app and resume playback. The app does not start music automatically at launch.”

**Demo video required:**  
Record a real screen video showing the user opening Music, tapping a song, confirming playback, moving the app to the background or locking the screen, and using the media notification/lock-screen controls to pause or resume. Upload the video to a stable public/unlisted URL and paste that URL into the Play Console declaration. Do not submit a mock animation; the video must show the released app behaviour.

Google requires a Play Console declaration for foreground service types used by apps targeting Android 14 or later, with a use-case description, user impact, and a demonstration video. Only keep this service if background playback remains a core user-requested feature.

## 4. Store listing content draft

**App name:** DJ Rahat

**Short description draft:**  
Stream DJ Rahat music, save favourites and watch official videos.

**Full description draft:**  
Enjoy DJ Rahat’s music and official videos in one place. Browse the available music catalogue, stream tracks, save your favourite songs to your on-device library, and watch featured videos inside the app.

Features:
- Browse and stream tracks from the DJ Rahat music catalogue.
- Save favourite tracks in a library stored on your device.
- Continue audio playback using Android media playback controls.
- Watch selected DJ Rahat videos through the embedded YouTube player.
- Find DJ Rahat’s artist information and official links.

An internet connection is required for online music, artwork and video content. Video playback is provided by YouTube and is subject to YouTube availability and restrictions.

Before publishing, confirm that all music, artwork, video links and promotional materials are owned, licensed or otherwise authorized for distribution through this app.

## 5. Assets and declarations still needed in Play Console

- Final 512 × 512 store icon and 1024 × 500 feature graphic.
- Genuine screenshots captured from the final app on supported device sizes.
- Public support contact details and the live privacy-policy URL.
- Accurate app category, target audience and content rating.
- Ads declaration. The current project has no in-app ad SDK, but the embedded YouTube player may show ads controlled by YouTube. Check the final app behaviour and Google Play’s definition before declaring whether the app contains ads; do not infer “No” solely from the absence of an ad SDK.
- Data Safety form and privacy disclosures.
- App access instructions if any feature is restricted (the current source does not show account login).
- Countries/regions, pricing (free or paid) and release track.
- Test the signed bundle on real devices before production rollout.

## 6. Account-dependent testing

The developer account type and creation date are not known from the repository. If this is a personal Play Console account created after 13 November 2023, Google requires a closed test with at least 12 testers continuously opted in for 14 days before the account can apply for production access. Confirm the exact requirement shown in that account's Play Console.

Google Play developer registration has a one-time fee. Account verification and review must be completed by the account owner.

## Important

The repository can prepare and build the app, but it cannot complete the developer-account verification, Play Console declarations, tester enrollment, ownership/licensing confirmations or Google's review on the account owner's behalf. A successful CI build is not the same as Play Store approval.
