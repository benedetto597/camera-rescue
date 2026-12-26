# Rescue Cam: Sensor Recovery

[![Release APK](https://github.com/benedetto597/camera-rescue/actions/workflows/release-apk.yml/badge.svg)](https://github.com/benedetto597/camera-rescue/actions/workflows/release-apk.yml)
[![Build Play AAB](https://github.com/benedetto597/camera-rescue/actions/workflows/build-play-aab.yml/badge.svg)](https://github.com/benedetto597/camera-rescue/actions/workflows/build-play-aab.yml)
![Java 17](https://img.shields.io/badge/Java-17-orange)
![Android API 29-36](https://img.shields.io/badge/Android-API%2029--36-3DDC84)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)

Offline Android camera diagnostic and recovery utility (`io.github.benedetto597.rescuecam`) that keeps Samsung Galaxy phones usable when a secondary rear lens fails. It probes available `Camera2` sensors on-device, routes around broken multi-camera groups using standalone HAL targets, and includes a zero-dependency `Camera2` + `MediaRecorder` viewfinder with **zero `INTERNET` and zero `AccessibilityService` permissions**.

> **Note:** This repository **supersedes [`camera-s23-plus-rescue`](https://github.com/benedetto597/camera-s23-plus-rescue)**, generalizing the original Galaxy S23+ proof-of-concept into a Play Store–ready, multi-device utility for Galaxy S9–S25, FE, Note 9–20, Z Fold/Flip 1–6, and A series.
>
> **Independent Utility Disclaimer:** *Rescue Cam: Sensor Recovery* is an independent tool not affiliated with, authorized, endorsed, or connected with Samsung Electronics Co., Ltd. The terms "Samsung", "Galaxy", and "One UI" are used solely for descriptive hardware-compatibility purposes.

![Rescue Cam: Sensor Recovery](docs/play-store-assets/feature-graphic-1024x500.png)

## Overview

When a secondary rear sensor (such as the 0.6x Ultra-Wide `IMX564` / `sensorId 2`) develops an EEPROM or I2C hardware fault on a multi-camera Samsung Galaxy device, conventional camera apps stop working—even when the 1x primary, 3x telephoto, and front sensors are completely healthy.

- **Root cause in the HAL:** Samsung's camera HAL (`vendor.samsung.hardware.camera.provider`) exposes the public rear camera as logical multi-camera **`ID 0`** (`[2, 5, 6]`), while Samsung Camera's standard Photo mode opens internal logical **`device 20`** (`BACK_SEAMLESS_ZOOM` = `[58, 56, 52]`). During `InitializeOverrideSession()`, `isAvailableModule()` validates EEPROM calibration across **all grouped physical sensors at once**, aborting `ConfigureStreams()` whenever any single sub-module fails.
- **How Rescue Cam routes around it:**
  1. **On-device canary probing (`SensorScanner`):** Tests every public `Camera2` ID sequentially on a background `HandlerThread` with a 600 ms safety timeout and pairs the results with known standalone HAL bypass IDs from `SamsungModelDatabase`.
  2. **Single-sensor native routing (`ShootingModeMap`):** Launches Samsung Camera directly into **Pro Photo (`ShootingMode 3`)**, **Pro Video (`ShootingMode 36`)**, or **1x QR Scanner (`ShootingMode 40`, `SCAN_QR_CODE`)**, which bind directly to standalone `CameraId.BACK` (`device 56`, 1x Main) and `CameraId.BACK_TELE` (`device 52`, 3x Tele) without initializing the broken Ultra-Wide sensor.
  3. **Built-in universal `Camera2` viewfinder (`UniversalCameraController`):** Captures JPEG photos and MP4 videos directly from operational front (`ID 1`, `ID 3`) and public rear sensors, with zero accessibility services or screen overlays.

Detailed technical documentation in [`docs/`](docs/): [Hardware Diagnosis](docs/hardware-diagnosis.md) · [Software Architecture](docs/architecture.md) · [Roadmap & Compatibility Matrix](docs/ROADMAP.md) · [Play Store Readiness Guide](docs/play-store-readiness.md) · [Static Privacy Policy](docs/privacy-policy.html) · [Security Policy](SECURITY.md).

## Features

- **On-device sensor diagnostics (`SensorScanner` + `SamsungModelDatabase`):** Probes public `Camera2` IDs with non-blocking canary opens, classifies each sensor (`HEALTHY`, `DAMAGED`, `HAL_PRIVATE`, `UNKNOWN`), and matches device profiles across Galaxy S9–S25, FE, Note 9–20, Z Fold/Flip 1–6, and A series.
- **Dynamic lens selection & adaptive UI (`SensorSelectionState` + `DynamicUiBuilder`):** Excludes damaged sensors from rescue actions, dynamically builds rear rescue cards, publishes up to 4 dynamic launcher shortcuts (`RescueShortcutManager`), and exposes a Quick Settings Tile (`CameraRescueTileService`).
- **One UI–aware intent routing (`ShootingModeMap` + `OneUiSystemBridge`):** Detects One UI `2.x` through `8+` (via `SEM_PLATFORM_INT` with `SDK_INT` fallback) and launches Pro Photo (`ShootingMode 3`), Pro Video (`ShootingMode 36`), and direct 1x QR isolation (`ShootingMode 40`) using ordered Intent fallback variants.
- **Universal `Camera2` viewfinder (`UniversalCameraController` + `CameraViewerMath` + `ViewfinderGridOverlay`):**
  - Supports operational front and public rear lenses, automatically falling back to the front camera if a public rear sensor triggers a HAL error.
  - Safe digital zoom (`CONTROL_ZOOM_RATIO` on API 30+ with `SCALER_CROP_REGION` fallback), exposure compensation (EV), flash/torch (`Off`, `Auto`, `On`, `Torch`), countdown timer (`Off`, `3s`, `5s`, `10s`), and framing guides (`Off`, `3x3`, `Crosshair`).
  - Mechanical variable aperture control (`LENS_APERTURE` `f/1.5` ↔ `f/2.4` ↔ `Auto`) on supported hardware (Galaxy S9/S10/Note 9–10).
- **Transactional JPEG & MP4 capture (`MediaStoreSaver` + `VideoRecordingState`):** Saves 95%-quality JPEGs to `Pictures/RescueCam` and H.264/AAC MP4 videos to `Movies/RescueCam` using atomic `IS_PENDING` MediaStore writes. Requests `RECORD_AUDIO` only when starting video and cleanly degrades to video-only MP4 if denied.
- **4-stage HAL lockup recovery & One UI assistant (`CameraRecoveryEngine` + `OneUiAssistantGuide`):** Detects rapid crash returns (`<= 2500 ms`) and Camera2 lockup codes (`1..5`), escalating across 4 stages (primary Pro retry → alternate Pro variant → 1x QR isolation → Samsung Camera App Info) after a 350 ms bus cooldown. Includes a collapsible 4-step guide for One UI *Settings to keep* and *Side button* double-press setup.
- **Offline `.json` profile export/import (`DiagnosticProfileCodec`):** Strict pure-Java RFC-8259 JSON codec (no `org.json`) using Storage Access Framework (SAF) with schema, size (256 KiB), depth, and action-allowlist validation.
- **Privacy & Android 16 Play Store compliance (`PlayStoreCompliancePolicy`):** `targetSdk = 36` with edge-to-edge `WindowInsets`, adaptive large-screen/foldable resizing, R8/ProGuard shrinking, `allowBackup="false"`, zero third-party dependencies, zero `INTERNET`, and zero `AccessibilityService`.

## Architecture

The pipeline discovers public `Camera2` IDs alongside model-specific standalone HAL IDs, probes hardware health on a background thread, excludes faulty modules, and routes capture through either the built-in `Camera2` viewfinder or native single-sensor Samsung Camera modes.

```mermaid
flowchart TD
    subgraph DISC["1. Camera Discovery"]
        CM["CameraManager.getCameraIdList()<br/>Public logical ID 0 and physical IDs 1, 2, 3"]
        DB["SamsungModelDatabase<br/>Standalone HAL IDs 56 (Main 1x) and 52 (Tele 3x)"]
    end

    subgraph PROBE["2. Health Probe (SensorScanner)"]
        CANARY["Background HandlerThread<br/>openCamera() canary probe (600 ms timeout)"]
        CLASS{"Classify DiscoveredSensor"}
        OK["HEALTHY<br/>Public front (1, 3) or working rear"]
        BAD["DAMAGED<br/>Error / disconnect / HAL timeout<br/>(e.g. logical 0, Ultra-Wide 2)"]
        PRIV["HAL_PRIVATE<br/>Standalone rear targets (56, 52)"]
    end

    subgraph ROUTE["3. Routing Around Broken Module"]
        SEL["SensorSelectionState + DynamicUiBuilder<br/>Excludes DAMAGED sensors"]
        VIEWER["UniversalCameraController<br/>Direct Camera2 + MediaRecorder"]
        MAP["ShootingModeMap + OneUiSystemBridge<br/>Ordered Intent variants (One UI 2..8+)"]
        REC["CameraRecoveryEngine (Stages 0..3)<br/>HAL lockup / rapid crash-return recovery"]
    end

    subgraph CAP["4. Capture and Storage"]
        MS["MediaStoreSaver (IS_PENDING)<br/>JPEG in Pictures/RescueCam<br/>MP4 in Movies/RescueCam"]
        PRO["Samsung Camera ISP<br/>Pro Photo (Mode 3) / Pro Video (Mode 36)<br/>Standalone device 56 and 52 -> DCIM/Camera"]
        QR["Samsung QR Scanner (Mode 40)<br/>SCAN_QR_CODE -> device 56 only"]
    end

    CM --> CANARY
    DB --> CANARY
    CANARY --> CLASS
    CLASS -->|"onOpened()"| OK
    CLASS -->|"onError / timeout"| BAD
    CLASS -->|"HAL bypass profile"| PRIV

    OK --> SEL
    PRIV --> SEL
    BAD -. "excluded" .-> SEL

    SEL -->|"Public HEALTHY lenses"| VIEWER
    SEL -->|"Standalone rear lenses"| MAP
    MAP -. "crash return / lockup" .-> REC
    REC -->|"350 ms cooldown + escalate"| MAP

    VIEWER -->|"ImageReader / MediaRecorder"| MS
    MAP -->|"Pro Photo / Pro Video"| PRO
    MAP -->|"1x isolation (zero-accessibility)"| QR
```

### Reference HAL sensor map (verified on Galaxy S23+ `SM-S916U1`)

| Camera ID | Type | Facing | Physical sensor | Status under Ultra-Wide fault | Rescue Cam path |
| --- | --- | --- | --- | --- | --- |
| `0` | Logical multi-cam (`[2, 5, 6]`) | Rear | `IMX564` + `S5KGN3` + `S5K3K1` | Blocked (`ConfigureStreams()` fails) | Bypassed (`DAMAGED`) |
| `2` / `58` | Physical Ultra-Wide (0.6x) | Rear | `IMX564` (`sensorId 2`) | Faulty (EEPROM / I2C) | Excluded (`DAMAGED`) |
| `20` | Internal logical (`[58, 56, 52]`) | Rear | Seamless zoom group | Blocked by `58` | Bypassed via Pro/QR |
| `56` | Internal standalone (1x) | Rear | `S5KGN3` (`sensorId 0`) | Operational | `ShootingMode 3 / 36 / 40` |
| `52` | Internal standalone (3x) | Rear | `S5K3K1` (`sensorId 1`) | Operational | `ShootingMode 3 / 36` |
| `1`, `3` | Public physical (12 MP / 8.6 MP) | Front | `S5K3LU` (`sensorId 3`) | Operational | `UniversalCameraController` |

### Core modules

| Module | Role |
| --- | --- |
| `SensorScanner`, `DiscoveredSensor`, `SensorHealth` | Non-blocking `Camera2` canary probing and health classification |
| `SamsungModelDatabase`, `ShootingModeMap`, `OneUiSystemBridge` | Device profile catalog, One UI detection, and ordered native camera Intent launcher |
| `SensorSelectionState`, `DynamicUiBuilder`, `RescueActionSpec` | Pure-Java sensor filtering, adaptive card specs, and shortcut generation |
| `UniversalCameraController`, `CameraViewerMath`, `VideoRecordingState`, `ViewfinderGridOverlay` | In-app `Camera2` + `MediaRecorder` viewfinder, zoom/EV/flash/aperture math, and MP4 state machine |
| `CameraRecoveryEngine`, `OneUiAssistantGuide` | 4-stage HAL lockup recovery planner and persistent 4-step One UI setup assistant |
| `MediaStoreSaver`, `DiagnosticProfileCodec`, `RescuePreferences` | Atomic `IS_PENDING` MediaStore I/O, strict pure-Java JSON SAF codec, and local preferences |
| `PlayStoreCompliancePolicy` | Pure-Java policy audit for permissions, branding, SDK levels, and offline Data Safety summary |

## Tech stack

| Layer | Technology |
| --- | --- |
| Language | Java 17 (`sourceCompatibility` & `targetCompatibility = 17`) |
| Platform & SDK | Android SDK (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 29` in current source; published `v2.1.0` APK/AAB uses `minSdk = 30`), zero third-party dependencies (`android.useAndroidX=false`) |
| Camera & Media | `android.hardware.camera2`, `MediaRecorder`, `ImageReader`, `TextureView`, `MediaStore` (`IS_PENDING`), Storage Access Framework (SAF) |
| System Integration | `TileService` (Quick Settings), `ShortcutManager` (App Shortcuts), Samsung Camera & One UI Settings Intents |
| Build & Packaging | Gradle 8.11.1 + Android Gradle Plugin 8.9.1 (Kotlin DSL), R8/ProGuard shrinking, SDK CLI scripts (`aapt2`, `d8`, `zipalign`, `apksigner`) |
| Testing | 11 pure-Java unit test suites compiled and executed directly via `javac` / `java` |
| CI / CD | GitHub Actions: [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml) (tagged `v*` APK) and [`.github/workflows/build-play-aab.yml`](.github/workflows/build-play-aab.yml) (manual Play Store AAB) |

## Getting started

### Prerequisites

- **To install:** The currently published `v2.1.0` APK/AAB requires **Android 11+ (API 30+)**. Support for **Android 10+ (API 29+)** is implemented in the current source tree and will ship with the next release.
- **To build from source:** JDK 17+ (`JAVA_HOME`; Gradle `8.11.1` requires JDK 17–23), Android SDK (`ANDROID_HOME` or `ANDROID_SDK_ROOT`, defaulting on Windows to `%LOCALAPPDATA%\Android\Sdk`, with `platforms;android-36` and `build-tools;36.0.0`), and Gradle `8.11.1+` (this repository does not check in a `gradlew` wrapper).

### Option 1: Install from GitHub Releases APK

1. Download the latest `camera-rescue-v*.apk` (and optional `.sha256` checksum) from [GitHub Releases](https://github.com/benedetto597/camera-rescue/releases).
2. Verify the checksum and install on your device via ADB (or open the APK directly on the phone):

```bash
sha256sum -c camera-rescue-v2.1.0.apk.sha256
adb install -r camera-rescue-v2.1.0.apk
```

### Option 2: Build from source with Gradle

```bash
git clone https://github.com/benedetto597/camera-rescue.git
cd camera-rescue

# Ensure ANDROID_HOME points to your Android SDK (with platforms;android-36 and build-tools;36.0.0)
gradle assembleDebug --no-daemon

# Install the debug APK on a connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

To build a release Android App Bundle (`.aab`) with signing configured (see [Configuration](#configuration)):

```bash
gradle bundleRelease --no-daemon --stacktrace
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
```

### Option 3: Local Windows PowerShell build scripts

On Windows, the repository also provides self-contained SDK CLI scripts that resolve tools from `JAVA_HOME` (or `PATH`) and `ANDROID_HOME` / `ANDROID_SDK_ROOT` (or `%LOCALAPPDATA%\Android\Sdk`), run all unit tests, compile/align/sign the APK (or Gradle AAB), and verify `apksigner` + `aapt2 dump badging`:

```powershell
# Build, sign, and verify APK -> dist\camera-rescue-v2.1.0.apk
powershell -ExecutionPolicy Bypass -File .\scripts\build-local.ps1
adb install -r .\dist\camera-rescue-v2.1.0.apk

# Build and verify a signed release AAB -> app\build\outputs\bundle\release\app-release.aab
powershell -ExecutionPolicy Bypass -File .\scripts\build-aab-local.ps1
```

## Configuration

Release signing is read from environment variables first, falling back to an untracked `keystore.properties` file in the repo root (`.gitignore` excludes `*.jks`, `*.keystore`, `*.p12`, `keystore.properties`, and `*.aab`). Never commit keystores or signing credentials.

| Environment variable | `keystore.properties` key | Purpose |
| --- | --- | --- |
| `ANDROID_KEYSTORE_PATH` | `storeFile` | Path to the external upload keystore (`.jks` / `.keystore`) |
| `ANDROID_KEYSTORE_PASSWORD` | `storePassword` | Keystore password |
| `ANDROID_KEY_ALIAS` | `keyAlias` | Upload key alias |
| `ANDROID_KEY_PASSWORD` | `keyPassword` | Key password |
| `ANDROID_KEYSTORE_BASE64` | *(GitHub Actions Secret only)* | Base64-encoded upload keystore decoded into `$RUNNER_TEMP` and deleted in `if: always()` |

## Testing

All core business logic is written in pure Java (zero `android.*` imports) and covered by **11 unit test suites** under `app/src/test/java/com/s23plus/camera/`:

```powershell
# Windows (PowerShell)
powershell -ExecutionPolicy Bypass -File .\scripts\test-local.ps1
```

```bash
# Linux / macOS (matches CI)
mkdir -p build/test-classes
javac -encoding UTF-8 -d build/test-classes \
  app/src/main/java/com/s23plus/camera/{CameraConfig,SamsungModelDatabase,ShootingModeMap,OneUiAssistantGuide,CameraRecoveryEngine,SensorHealth,DiscoveredSensor,RescueActionSpec,SensorSelectionState,DynamicUiBuilder,CameraViewerMath,VideoRecordingState,DiagnosticProfileCodec,PlayStoreCompliancePolicy}.java \
  app/src/test/java/com/s23plus/camera/*.java

for suite in CameraConfigTest SamsungModelDatabaseTest ShootingModeMapTest \
  OneUiAssistantGuideTest CameraRecoveryEngineTest SensorSelectionStateTest \
  DynamicUiBuilderTest CameraViewerMathTest VideoRecordingStateTest \
  DiagnosticProfileCodecTest PlayStoreCompliancePolicyTest; do
  java -cp build/test-classes "com.s23plus.camera.${suite}"
done
```

## Security & privacy

- **100% offline:** `AndroidManifest.xml` omits `INTERNET`, `ACCESS_NETWORK_STATE`, and location permissions; zero analytics or third-party SDKs exist in the APK.
- **Zero-accessibility architecture:** Declares only `CAMERA`, optional `RECORD_AUDIO` (for MP4 audio), and `BIND_QUICK_SETTINGS_TILE`; `BIND_ACCESSIBILITY_SERVICE` and overlay permissions are prohibited and verified absent in CI badging checks.
- **Scoped storage & no cloud backup:** Writes exclusively via `MediaStore` (`IS_PENDING`) and SAF `.json` picker, with `android:allowBackup="false"`. See [`SECURITY.md`](SECURITY.md) and [`docs/privacy-policy.html`](docs/privacy-policy.html).

## Project structure

```text
camera-rescue/
├── .github/workflows/
│   ├── release-apk.yml          # Builds, verifies, and publishes tagged (v*) APKs to GitHub Releases
│   └── build-play-aab.yml       # Manual workflow_dispatch pipeline for signed Play Store AAB + R8 mapping
├── app/
│   ├── build.gradle.kts         # Android app config (API 29..36, Java 17, R8/ProGuard, signing)
│   ├── proguard-rules.pro       # Keep rules for MainActivity, TileService, and serialized enums
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml  # Minimal permissions (no INTERNET, no AccessibilityService)
│       │   ├── java/com/s23plus/camera/  # 23 Java classes: scanner, router, Camera2 viewer, codec, policy
│       │   └── res/             # Adaptive launcher icons, shortcut icons, Quick Settings tile drawable
│       └── test/java/com/s23plus/camera/ # 11 pure-Java unit test suites
├── docs/
│   ├── architecture.md          # Detailed module diagram and responsibilities
│   ├── hardware-diagnosis.md    # Galaxy S23+ CHI/CamX HAL logcat & sensor ID analysis
│   ├── index.html               # Static bilingual GitHub Pages landing page
│   ├── play-store-readiness.md  # ADR, Data Safety matrix, API 36 compliance, and signing runbook
│   ├── privacy-policy.html      # Static bilingual privacy policy (served on GitHub Pages)
│   ├── play-store-assets/       # Verified store icon (512x512) and feature graphic (1024x500)
│   └── ROADMAP.md               # Version milestones (v1.0.1 -> v2.1.0) and Galaxy compatibility matrix
├── scripts/
│   ├── common.ps1               # Shared JAVA_HOME and ANDROID_HOME / ANDROID_SDK_ROOT resolvers
│   ├── test-local.ps1           # Compiles and runs all 11 pure-Java test suites locally
│   ├── build-local.ps1          # Direct SDK CLI build, sign, and apksigner/aapt2 APK verification
│   ├── build-aab-local.ps1      # Git secret audit + Gradle bundleRelease + jarsigner verification
│   └── generate-play-assets.py  # Generates and validates Play Store graphic assets
├── SECURITY.md                  # Threat model, least-privilege rules, and signing policy
└── LICENSE                      # MIT License
```

## Roadmap

- Capture real-device phone screenshots across Android 11–16 devices for the published `v2.1.0` Closed Testing track (and publish the next release extending support to Android 10 / API 29).
- Expand hardware-verified `SamsungModelDatabase` profiles from community `.json` diagnostic exports across additional Galaxy A, S, and Z generations.
- Add optional localized UI strings (English / Spanish) alongside the existing bilingual privacy policy.

## License

[MIT](LICENSE) © 2026 Edgar Benedetto
