# QRIFY for Android

**Scan. Create. Pay. Simplified.** A native, offline-first Android QR and barcode utility built with Kotlin, Jetpack Compose, Material 3, MVVM, CameraX, bundled ML Kit, ZXing, Room and DataStore.

## What works

- Live QR/barcode scanning through CameraX and the **bundled** ML Kit model; gallery scanning uses Android's Photo Picker. Supported formats include QR, EAN-8/13, UPC-A/E, Code 39/93/128, ITF, Codabar, PDF417, Aztec and Data Matrix.
- QR generation for URLs, text, email, phone, SMS, Wi-Fi, vCard, WhatsApp, UPI, Maps and custom text. Includes adjustable raster size, error correction, color choices, optional center logo, PNG/JPG/SVG export, PDF export and image sharing.
- UPI request parsing and QR creation. Payee, VPA, amount and note are shown for review. Opening a payment request is always an explicit user action in a compatible UPI application. QRIFY does not collect credentials or report payment success.
- On-device Room history, favorites, search, filters, delete controls and CSV/PDF export; DataStore appearance and language preferences.
- English, Hindi and Punjabi resources; system/light/dark appearance.
- No account, analytics, internet permission or cloud service. Camera permission is only requested when the user opens scanning. Files are exported through Android's Storage Access Framework.

Scanned content is untrusted. Only validated HTTP(S) links receive an open action and the user sees a warning/confirmation first. Other content is never executed. Wi-Fi QR data is never auto-connected.

## Architecture

```text
app/src/main/java/com/qrify/app/
  data/       Room entity/DAO, database, repository, DataStore ViewModel, export helpers
  domain/     QR content builders, UPI validation/parser, ZXing image/SVG factory
  ui/         Compose navigation/screens, CameraX/ML Kit analyzer, theme
```

The first release keeps one Android module so it is straightforward to edit on a phone; domain/data/UI boundaries are kept as packages and can be split into Gradle modules later. Database history is local and is not encrypted by this starter; do not use it to store secrets or banking credentials.

## Build from source

The repository includes a Gradle wrapper, so a separate Gradle installation is not required. Use JDK 17 or newer and Android SDK Platform 36 / Build Tools 36.0.0.

```bash
./gradlew testDebugUnitTest
./gradlew lint
./gradlew assembleDebug
./gradlew assembleRelease
```

Debug APK: `app/build/outputs/apk/debug/`

Release APK: `app/build/outputs/apk/release/`. Unless a signing key is supplied, the release APK is **unsigned** and cannot be installed as a normal update. The GitHub Actions workflow builds both and uploads them as downloadable artifacts; it runs lint and local JVM tests. Device-only tests are under `app/src/androidTest` and require an emulator/device.

## Phone-first workflow (no local SDK setup)

1. Create a private or public GitHub repository and upload this project (or push it from Termux with `git init`, `git add .`, `git commit`, and `git push`). Keep `.jks`, `.keystore`, `keystore.properties`, passwords, and tokens out of Git.
2. Open the repository's **Actions** tab in the GitHub Android app or mobile browser. On a push, pull request, or manual run, the workflow builds debug/release APKs and makes an `qrify-apks-*` artifact available from the completed run.
3. Download the debug APK artifact to the Android phone, tap it, allow installation from that download source if Android asks, then install. The debug variant uses application ID `com.qrify.app.debug`; the release variant uses `com.qrify.app`.
4. To edit on a phone, use GitHub's web editor for small changes or Termux + `git` for a full repository checkout. Commit and push to trigger a fresh build. You can also open the repository on a computer in Android Studio; sync and run `app` as usual.

## Secure release signing

Create a key once in a trusted Android build environment, back it up offline, and never commit it:

```bash
keytool -genkeypair -v -keystore qrify-release.jks -keyalg RSA -keysize 3072 -validity 10000 -alias qrify
```

Set environment variables before a local release build:

```bash
export QRIFY_KEYSTORE_PATH=/secure/path/qrify-release.jks
export QRIFY_KEYSTORE_PASSWORD='...'
export QRIFY_KEY_ALIAS='qrify'
export QRIFY_KEY_PASSWORD='...'
./gradlew assembleRelease
```

For GitHub Actions, add repository secrets named `QRIFY_KEYSTORE_BASE64`, `QRIFY_KEYSTORE_PASSWORD`, `QRIFY_KEY_ALIAS` and `QRIFY_KEY_PASSWORD`. Create the base64 value locally with `base64 -w0 qrify-release.jks` (or your platform's equivalent). The workflow writes the decoded key only into the ephemeral runner directory and does not include it in the artifact. Losing the key means you cannot publish updates signed as the same app identity; store it and its passwords separately and securely.

## Test coverage and current verification status

The JVM tests cover UPI parsing/validation, content construction, SVG safety and a QR round-trip decoded independently with ZXing. Instrumentation tests cover Room and Android `PdfDocument`. Camera permission denial, real camera lifecycle/torch, offline-first-run model packaging, dark mode and Hindi/Punjabi on multiple screen sizes still require physical devices or emulators.

Local verification completed with JDK 17 and Android SDK Platform 36: `lint`, six JVM tests, debug/release APK assembly, and instrumentation-test APK compilation all pass. Lint reports non-blocking warnings. The instrumented Room/PDF, camera, and device UI checks have not been executed because no emulator/device was attached; see `TESTING.md` for exact results.

## Dependency baseline

Versions are pinned in `gradle/libs.versions.toml`: Android Gradle Plugin 8.13.2, Kotlin 2.2.20, Compose BOM 2025.10.00, CameraX 1.5.1, ML Kit barcode-scanning 17.3.0 (bundled model), ZXing 3.5.4, Room 2.8.4, DataStore 1.1.7 and AndroidX Test Core/Runner 1.6.1. The build uses Google Maven and Maven Central only. No paid services or APIs are used.

References: [Android Gradle Plugin release/compatibility notes](https://developer.android.com/build/releases/gradle-plugin), [AndroidX stable release catalog](https://developer.android.com/jetpack/androidx/versions), [AndroidX Test Core metadata in Google Maven](https://dl.google.com/dl/android/maven2/androidx/test/core/maven-metadata.xml), and [ML Kit Barcode Scanning for Android](https://developers.google.com/ml-kit/vision/barcode-scanning/android). The ML Kit guide distinguishes the bundled dependency (`com.google.mlkit:barcode-scanning`) from the Play-services downloadable model; QRIFY uses the bundled artifact for first-use offline availability.
