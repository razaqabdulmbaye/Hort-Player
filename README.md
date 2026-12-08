# Hort Player Android — starter build

This is a native Android Studio project (Kotlin + Jetpack Compose + AndroidX Media3).

## Included in this first build
- Import multiple audio files using Android's document picker.
- Persist imported file URI permissions and the song list across app launches.
- Play, pause, seek, next/previous.
- Shuffle queue order and repeat off/all/one.
- Favorites saved locally.
- Lyrics editor saved per track.
- Playback speed control.
- Timer to stop after a chosen number of minutes.
- Stop after a chosen number of track transitions.
- Share an imported audio file using Android's share sheet.
- Basic playlist-name creation.

## Not yet implemented
- Google Drive OAuth, upload, download, and synchronized cloud deletion.
- True foreground MediaSession/background playback and lock-screen controls.
- Playlist membership and full queue editing.
- Automatic metadata/artwork reading, equalizer, and offline-download management.
- Track timer behavior across app/process restarts.

These are deliberately listed rather than represented as completed. The first version is a functional local-player foundation, not a finished Play Store release.

## Build
1. Install Android Studio on a computer.
2. Open this project folder (`MusicPlayerAndroid`).
3. Allow Gradle sync and install the Android SDK platform 35 if prompted.
4. Connect an Android phone with USB debugging enabled, or use an emulator.
5. Press Run.

The project uses JDK 17 and Android Gradle Plugin 8.7.3. Google Drive integration will require a Google Cloud project, OAuth consent configuration, and the Drive API enabled.


## Build APK from a Huawei phone (no PC)
This project includes a GitHub Actions workflow that can compile the APK in GitHub's cloud:
1. Create/sign in to a GitHub account in your phone browser.
2. Create a new repository and upload the contents of this ZIP.
3. Open the repository's **Actions** tab and run **Build Hort Player APK**.
4. When the workflow finishes, open its run and download the `hort-player-debug-apk` artifact.
5. Extract the artifact ZIP and install the APK. Huawei may ask you to allow installation from that browser/file manager.

This cloud build route does not require Android Studio on your phone. The APK is a debug build for testing, not a Play Store release.
