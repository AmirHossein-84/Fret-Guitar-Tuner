# FRET

FRET is an offline Android instrument tuner, reference tone generator, and metronome. It runs on Android 8.0 and newer.

## Build and test

Install JDK 21, Android SDK Platform 36.1, and Android SDK Build-Tools 36.0.0. Open the project in Android Studio or use the Gradle wrapper.

```sh
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

On Windows, run the same tasks with `gradlew.bat`. The debug APK is written to `app/build/outputs/apk/debug/`.

## GitHub releases

[Download the latest signed APK](../../releases/latest). Pull requests run tests and lint and produce a debug APK. Successful builds of the current commit on `main` also produce `fret.apk` and `SHA256SUMS`, then publish them to the latest GitHub Release. A maintainer can also run the Android APK workflow manually on `main`.

GitHub Actions uses the repository secrets `ANDROID_RELEASE_KEYSTORE_BASE64`, `ANDROID_RELEASE_KEYSTORE_PASSWORD`, and `ANDROID_RELEASE_KEY_PASSWORD`. The key alias is `upload`. Keep a secure backup of the keystore and its password. Android uses that key to verify updates to existing GitHub installations.
