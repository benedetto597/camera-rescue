# Google Play Store Technical Readiness Guide (`v2.2.0`)

This document describes the technical compliance architecture, Data Safety declarations, Android 16 (API 36) target configuration, and secure release signing/AAB build workflow for **Rescue Cam: Sensor Recovery** (`v2.2.0`, `versionCode = 8`).

---

## 1. Identity & Trademark Compliance

| Attribute | Value | Notes |
| --- | --- | --- |
| **Play Store Title** | `Rescue Cam: Sensor Recovery` | 27 characters (`<= 30` char limit, trademark-free) |
| **Short Launcher Label** | `Rescue Cam` | Defined in `CameraConfig.APP_SHORT_NAME` & `AndroidManifest.xml` |
| **Public `applicationId`** | `io.github.benedetto597.rescuecam` | Reverse-DNS lowercase, no protected brand segments |
| **Internal Java `namespace`** | `com.s23plus.camera` | Preserved for `.json` diagnostic profile & internal action backward compatibility |
| **Version** | `2.2.0` (`versionCode = 8`) | Synchronized across `CameraConfig`, `app/build.gradle.kts`, `scripts/build-local.ps1`, and `.github/workflows/release-apk.yml` |
| **Adaptive Launcher Icon** | `res/mipmap-anydpi-v26/ic_launcher*.xml` | Vector lens + medical rescue cross (`ic_launcher_foreground.xml` / `ic_launcher_background.xml`), trademark-free |
| **MediaStore Paths** | `Pictures/RescueCam` · `Movies/RescueCam` | Neutral output directories without legacy device/brand strings |

### Independent Utility Disclaimer
`CameraConfig.TRADEMARK_DISCLAIMER` (rendered in-app via the Privacy & Legal card/dialog and mirrored in `docs/privacy-policy.html`) explicitly states:
- The application is an independent utility tool not affiliated with, authorized, endorsed, or connected with **Samsung Electronics Co., Ltd.**
- Terms such as `Samsung`, `Galaxy`, and `One UI` are used solely for descriptive technical hardware-compatibility purposes.

All identity, title, `applicationId`, disclaimer, permission, and MediaStore path invariants are enforced by automated pure-Java policy checks in `PlayStoreCompliancePolicy` and `PlayStoreCompliancePolicyTest`.

---

## 2. Architecture Decision Record (ADR): Zero-Accessibility Architecture

### Decision
Remove `RearCaptureService` (`AccessibilityService`), `accessibility_service_config.xml`, and `BIND_ACCESSIBILITY_SERVICE` completely, replacing screen-capture/overlay automation with direct native camera modes and an integrated universal `Camera2` viewfinder.

### Context
Google Play's Accessibility API policy restricts `AccessibilityService` declarations strictly to assistive tools designed for users with disabilities. Declaring `BIND_ACCESSIBILITY_SERVICE` for camera HUD automation or screen capture triggers rejection during Google Play review.

### Replacement Architecture
Instead of accessibility overlays, rear camera isolation and local capture operate through four clean, policy-compliant paths:
1. **Pro Photo (`ShootingMode 3`)**: Launches Samsung Camera directly into `CameraConfig.MODE_PRO_PHOTO` (`com.sec.android.app.camera.shootingmode.pro`), opening standalone sensors (`CameraId.BACK` device `56` / `BACK_TELE` device `52`) and bypassing the multi-camera seamless zoom group (`device 20`).
2. **Pro Video (`ShootingMode 36`)**: Launches Samsung Camera directly into `CameraConfig.MODE_PRO_VIDEO` (`com.sec.android.app.camera.shootingmode.provideo`) on standalone sensors (`56` / `52`) with stabilization and audio support.
3. **Direct 1x QR Scanner (`ShootingMode 40`)**: Invokes the exported intent `com.sec.android.app.camera.action.SCAN_QR_CODE` (`REAR_QR_DIRECT`), isolating the 1x primary sensor (`device 56`) directly without any `AccessibilityService` or screen overlays.
4. **Universal `Camera2` Viewfinder**: In-app native `Camera2` preview and capture pipeline (`MainActivity` + `MediaStoreSaver`) supporting functional front and rear public camera IDs, JPEG (`Pictures/RescueCam`) and MP4 (`Movies/RescueCam`) transactional capture, zoom (`CONTROL_ZOOM_RATIO` / `SCALER_CROP_REGION`), EV compensation, flash/torch, timer, grid, and variable aperture where supported.

### Consequences
- Zero `AccessibilityService` or `SYSTEM_ALERT_WINDOW` declarations in `AndroidManifest.xml`.
- Automated manifest and badging checks verify that `RearCaptureService` and `BIND_ACCESSIBILITY_SERVICE` remain absent.

---

## 3. Google Play Data Safety Form Matrix

| Data Safety Question | Answer | Technical Justification |
| --- | --- | --- |
| **Does your app collect or share any of the required user data types?** | **No — No data collected, No data shared** | `android.permission.INTERNET` and `ACCESS_NETWORK_STATE` are not declared. Zero analytics, zero crash telemetry, zero third-party network SDKs. |
| **Is all user data encrypted in transit?** | **N/A (100% offline)** | No network transmission exists. |
| **Do you provide a way for users to request data deletion?** | **Local-only control** | Users clear `SharedPreferences` (`camera_rescue_prefs`) via Android App Settings or uninstalling; local media/profiles can be deleted via Gallery/Files. |
| **Privacy Policy URL** | `https://benedetto597.github.io/camera-rescue/privacy-policy.html` | Self-contained static HTML5 bilingual policy (`docs/privacy-policy.html`). |

### Permission & Storage Audit

| Component | Declaration / Mechanism | Purpose & Scope |
| --- | --- | --- |
| `android.permission.CAMERA` | Manifest + Runtime request | Local `Camera2` viewfinder and on-device sensor canary probing. |
| `android.permission.RECORD_AUDIO` | Manifest + Optional runtime request | Requested only when initiating MP4 video recording; if denied, recording cleanly degrades to video-only MP4. |
| `android.permission.BIND_QUICK_SETTINGS_TILE` | `<service>` permission on `CameraRescueTileService` | Optional Quick Settings tile shortcut to launch the app. |
| `INTERNET` / `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE` / `READ_MEDIA_*` | **Not declared** | Media writes use scoped `MediaStore` (`Pictures/RescueCam`, `Movies/RescueCam`); profile import/export uses Storage Access Framework (SAF) `.json` picker. |
| `android:allowBackup="false"` | `<application>` attribute | Prevents unencrypted automatic cloud backup of `camera_rescue_prefs`. |

---

## 4. API 36 (Android 16) Technical Compliance

Configured in `app/build.gradle.kts` and `MainActivity.java`:
- **SDK Levels**: `compileSdk = 36`, `targetSdk = 36`, `minSdk = 29` (**Android 10+ starting in `v2.2.0`; `v2.1.0` requires Android 11+ / `minSdk = 30`**).
- **Edge-to-Edge (`WindowInsets`)**: `MainActivity` registers `setOnApplyWindowInsetsListener` consuming `WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()` on API 30+ (with `getSystemWindowInset*` fallback on API 29) so content avoids status bar, navigation bar, and display cutout overlap on Android 15/16 edge-to-edge enforcement.
- **Adaptive Resizing & Large Screens**: `MainActivity` declares `android:resizeableActivity="true"` and `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"` with **no** `android:screenOrientation="portrait"` lock, satisfying Android 16 adaptive layout expectations on foldables/tablets.
- **R8 Shrinking & Resource Optimization**: `release` build type enables `isMinifyEnabled = true` and `isShrinkResources = true` with `app/proguard-rules.pro` keeping `MainActivity`, `CameraRescueTileService`, and enum names serialized by `DiagnosticProfileCodec` / `RescuePreferences`.
- **App Bundle Configuration**: `bundle` block enables `language`, `density`, and `abi` splits.

---

## 5. Secure Release Signing & AAB Build Guide

Never store Upload Keystore files, signing properties, or credentials in Git (`.gitignore` excludes `*.jks`, `*.keystore`, `*.p12`, `keystore.properties`, `signing.properties`, and `*.aab`).

### Step 1: Generate an External Upload Keystore
Create the Upload Keystore outside the repository directory using JDK 17 `keytool`:

```powershell
keytool -genkeypair -v `
  -keystore <OUTSIDE_REPO_PATH>\rescue-cam-upload.jks `
  -storetype PKCS12 `
  -keyalg RSA -keysize 2048 -validity 10000 `
  -alias rescue-cam-upload
```

Store a secure offline backup of this Upload Keystore. Google Play App Signing will use it to verify every `.aab` upload.

### Step 2A: Build & Verify Signed AAB Locally (`scripts/build-aab-local.ps1`)
Ensure `JAVA_HOME` points to a **JDK 17–23** installation (required by Gradle 8.11.1; otherwise `PATH` is searched) and `ANDROID_HOME` (or `ANDROID_SDK_ROOT`, defaulting to `%LOCALAPPDATA%\Android\Sdk`) points to your Android SDK. Configure signing via **either**:
- An ignored `keystore.properties` file in the project root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), **or**
- Process environment variables: `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.

Then run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build-aab-local.ps1
```

The script automatically runs:
1. `git ls-files` audit confirming zero tracked keystores, properties, or `.aab` artifacts.
2. All 11 pure-Java unit test suites (`scripts/test-local.ps1`).
3. `gradle bundleRelease --no-daemon --stacktrace` producing `app/build/outputs/bundle/release/app-release.aab`.
4. `jarsigner -verify -verbose -certs` confirming `jar verified.`.

### Step 2B: Build & Verify Signed AAB via GitHub Actions (`.github/workflows/build-play-aab.yml`)
1. Configure repository secrets in GitHub Settings (`Secrets and variables -> Actions`):
   - `ANDROID_KEYSTORE_BASE64` (base64-encoded upload `.jks`/`.keystore`)
   - `ANDROID_KEYSTORE_PASSWORD`
   - `ANDROID_KEY_ALIAS`
   - `ANDROID_KEY_PASSWORD`
2. Trigger **Build Play Store AAB (Manual Dispatch Only)** (`workflow_dispatch`) from the Actions tab.
3. The workflow runs all 11 unit test suites, decodes the keystore exclusively to `$RUNNER_TEMP`, runs `gradle bundleRelease`, verifies `app-release.aab` with `jarsigner -verify`, uploads `app-release.aab` + `mapping.txt` as workflow artifacts, and removes temporary keystore files in `if: always()`.

### Step 3: Manual Artifact Verification Commands
Verify a signed AAB:
```powershell
jarsigner -verify -verbose -certs app\build\outputs\bundle\release\app-release.aab
```

Verify a signed APK built by `scripts/build-local.ps1`:
```powershell
java -jar <sdk>\build-tools\36.0.0\lib\apksigner.jar verify --print-certs dist\camera-rescue-v2.2.0.apk
<sdk>\build-tools\36.0.0\aapt2.exe dump badging dist\camera-rescue-v2.2.0.apk
```
Confirm `aapt2 dump badging` prints:
- `name='io.github.benedetto597.rescuecam'`
- `versionCode='8'`
- `versionName='2.2.0'`
- `minSdkVersion:'29'` (or `sdkVersion:'29'`)
- `targetSdkVersion:'36'`
- `application-label:'Rescue Cam: Sensor Recovery'`
- Zero occurrences of `android.permission.INTERNET` or `BIND_ACCESSIBILITY_SERVICE`.

### Verified Release Signing & Historical AAB Status (`v2.1.0`)
- **External Upload Keystore**: Created outside the repository with alias `rescue-cam-upload` (public certificate SHA-256 fingerprint: `F1:8C:AE:76:E2:39:40:F5:D3:E4:2F:FE:7C:3D:5D:92:BF:A4:65:37:C9:B5:36:2F:F6:21:5F:2F:C8:C1:DB:17`). No passwords, keystore contents, or private host paths are stored in Git.
- **GitHub Actions Secrets**: All 4 required secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) are configured and verified.
- **Historical Signed AAB Workflow (`v2.1.0`, `versionCode = 7`, `minSdk = 30`)**: `.github/workflows/build-play-aab.yml` passed (run `46216223703`, `$0`-cost `workflow_dispatch` trigger, Node.js 24 action runtimes). Artifact `rescue-cam-play-aab` (`app-release.aab` + `mapping.txt`) was downloaded outside the repository and verified locally with `jarsigner -verify` (`jar verified.`) and `keytool -printcert`.
- **Pending `v2.2.0` AAB (`versionCode = 8`, `minSdk = 29`)**: Not yet generated or published; run `scripts/build-aab-local.ps1` or `.github/workflows/build-play-aab.yml` when ready to release `v2.2.0`.

---

## 6. Pre-Submission Technical Checklist

- [x] **GitHub Pages Landing & Privacy Policy**: GitHub Pages is live on `main` (`/docs`), serving both the static bilingual landing page (`docs/index.html` at `https://benedetto597.github.io/camera-rescue/`) and the Privacy Policy (`https://benedetto597.github.io/camera-rescue/privacy-policy.html`), both **HTTP 200**.
- [x] **Pure-Java Compliance & Unit Suites**: `scripts/test-local.ps1` passes all 11 suites (`94/94 PASS`, including `PlayStoreCompliancePolicyTest` `13/13` with cross-file `minSdk` and version consistency verification).
- [x] **Upload Keystore, 4 GitHub Secrets & Node 24 `$0`-Cost CI Workflows**: External Upload Keystore (`rescue-cam-upload`, SHA-256 `F1:8C:AE:76:E2:39:40:F5:D3:E4:2F:FE:7C:3D:5D:92:BF:A4:65:37:C9:B5:36:2F:F6:21:5F:2F:C8:C1:DB:17`), 4 GitHub Secrets verified, and `.github/workflows/release-apk.yml` (`v*`, including `Check tag matches versionName`) + `.github/workflows/build-play-aab.yml` (`workflow_dispatch`) updated to Node.js 24 actions.
- [x] **Historical Signed Release AAB Verified (`v2.1.0`)**: `.github/workflows/build-play-aab.yml` succeeded (run `46216223703`) and `rescue-cam-play-aab` (`app-release.aab` + `mapping.txt`) was verified locally with `jarsigner -verify` (`jar verified.`) + `keytool -printcert`.
- [ ] **Build & Verify Signed Release AAB (`v2.2.0`)**: Generate and verify the `v2.2.0` AAB (`versionCode = 8`, `minSdk = 29`) via `scripts/build-aab-local.ps1` or `.github/workflows/build-play-aab.yml` with `jarsigner -verify` + `keytool -printcert`.
- [x] **Play Store Listing Kit & Graphic Assets**: `docs/play-store-listing-kit.md`, `docs/play-store-assets/icon-512x512.png`, and `docs/play-store-assets/feature-graphic-1024x500.png` generated and validated (`scripts/generate-play-assets.py --validate-only`).
- [ ] **Phone Screenshots**: Capture at least 2 real device screenshots (optionally framed via `scripts/generate-play-assets.py --screenshots <dir> --frame-screenshots`).
- [ ] **R8 Mapping Symbolication**: Upload `mapping.txt` alongside `app-release.aab` in Play Console (from the `rescue-cam-play-aab` artifact).
- [ ] **Play Console App Content Declarations**:
  - Privacy Policy URL set to `https://benedetto597.github.io/camera-rescue/privacy-policy.html`.
  - Data Safety set to **No data collected** / **No data shared**.
  - App Access declared as fully functional without login credentials (using copy/matrix from `docs/play-store-listing-kit.md`).
- [ ] **Closed Testing Track Readiness**: Upload a verified signed `.aab` (`v2.2.0` once generated for Android 10+, or the historical `v2.1.0` AAB for Android 11+) to the Play Console **Closed testing** track, review the Pre-launch Report, confirm zero policy warnings, and start the 14-day continuous testing window (Android 10+ starting in `v2.2.0`; `v2.1.0` requires Android 11+).
