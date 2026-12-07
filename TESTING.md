# QRIFY testing report

## Automated coverage included

- `QrDomainTest`: QR matrix round-trip decoded by ZXing's independent reader; URL/phone/Wi-Fi/email/WhatsApp/Maps payload building; UPI VPA and URI parsing/building; SVG output safety.
- `RoomHistoryTest` (instrumented): local history insertion, favorite update and deletion.
- `PdfExportTest` (instrumented): QRIFY's actual A4 PDF exporter writes a file through the configured FileProvider and produces PDF-signature bytes.
- GitHub Actions runs `lint`, `testDebugUnitTest`, `assembleDebug` and `assembleRelease` on each push/PR and on manual dispatch.

## Execution results

| Check | Result |
| --- | --- |
| Gradle configuration | Passed locally with JDK 17 and Android SDK Platform 36 |
| JVM tests | Passed: 6 tests, 0 failures (`testDebugUnitTest`) |
| Android lint | Passed: `lint` (non-blocking warnings remain) |
| Debug APK | Built and signature-verified: `app/build/outputs/apk/debug/app-debug.apk` |
| Release APK | Built unsigned: `app/build/outputs/apk/release/app-release-unsigned.apk` |
| Instrumentation tests | `assembleDebugAndroidTest` passed; tests were not executed because no emulator/device was attached |

The final merged debug and release manifests were checked: network permissions (`INTERNET` and `ACCESS_NETWORK_STATE`) are absent. The APKs retain camera access and an AndroidX receiver permission. The release APK needs a user-owned signing key before distribution.

## Device checklist

Before release, test first install with airplane mode enabled; API 23 permission denial; camera preview after rotate/background/resume; torch absent/present; duplicate suppression and continuous mode; gallery scan; real bank app hand-off cancellation; URL warning; large QR printing; file-save cancellation; Room history after process restart; dark theme and larger fonts; English/Hindi/Punjabi screens on narrow devices. QRIFY does not claim it can verify a completed UPI transaction.
