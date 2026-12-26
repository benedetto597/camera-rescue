# Rescue Cam: Sensor Recovery

[![Release APK](https://github.com/benedetto597/camera-rescue/actions/workflows/release-apk.yml/badge.svg)](https://github.com/benedetto597/camera-rescue/actions/workflows/release-apk.yml)
[![CI](https://github.com/benedetto597/camera-rescue/actions/workflows/ci.yml/badge.svg)](https://github.com/benedetto597/camera-rescue/actions/workflows/ci.yml)
![Java 17](https://img.shields.io/badge/Java-17-orange)
![Android API 29-36](https://img.shields.io/badge/Android-API%2029--36-3DDC84)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)

Offline, open-source Android utility (`io.github.benedetto597.rescuecam`) for Samsung Galaxy phones whose camera app fails when one secondary rear lens is damaged.
It tests available `Camera2` sensors on-device, opens healthy lenses directly, and includes a zero-dependency `Camera2` + `MediaRecorder` viewfinder.
It does not repair hardware and requires zero `INTERNET` and zero `AccessibilityService` permissions.

[Download APK](https://github.com/benedetto597/camera-rescue/releases) · [Website](https://benedetto597.github.io/camera-rescue/) · [Support the project](https://benedetto597.github.io/camera-rescue/support.html?lang=en)

![Rescue Cam: Sensor Recovery](fastlane/metadata/android/en-US/images/featureGraphic.png)

## Install

Requires **Android 10+ (API 29+)** starting in `v2.2.0` (`v2.1.0` required Android 11+ / API 30+).

1. Download `camera-rescue-vX.Y.Z.apk` (and optional `.sha256` checksum) from [GitHub Releases](https://github.com/benedetto597/camera-rescue/releases).
2. **Upgrading from `v2.1.0`:** `v2.1.0` was signed with a temporary key, so Android will reject an in-place update once. Export your profile in the app, uninstall `v2.1.0`, install the latest version, restore the backup from **Ajustes → Copia del diagnóstico**, and tap **Revisar mi cámara**. The `v2.1.0` lens check reported working lenses as damaged, so its results are not restored. Your photos and videos remain on the device.
3. **Updates with Obtainium:** add the repository URL `https://github.com/benedetto597/camera-rescue` in [Obtainium](https://github.com/ImranR98/Obtainium) to track new GitHub Releases APKs.
4. **Verify signature and checksum:** compare `apksigner verify --print-certs` against the permanent certificate SHA-256 fingerprint (also stored in [`app/signing-certificate.sha256`](app/signing-certificate.sha256)):

```text
F1:8C:AE:76:E2:39:40:F5:D3:E4:2F:FE:7C:3D:5D:92:BF:A4:65:37:C9:B5:36:2F:F6:21:5F:2F:C8:C1:DB:17
```

```bash
sha256sum -c camera-rescue-vX.Y.Z.apk.sha256
apksigner verify --print-certs camera-rescue-vX.Y.Z.apk
```

## Using the app

The interface is in Spanish (English is planned for `v2.3.0`) and has three screens:

- **Inicio:** checks each lens and offers what still works: photo, video, QR, or unblocking the camera.
- **Cámara:** built-in viewfinder with zoom, flash, timer, exposure, grid, and video.
- **Ajustes:** side-button guide, shortcuts, lens selection, backup, and technical details.

## Compatibility

- **Verified on real hardware:** Samsung Galaxy S23+ (`SM-S916U1`) only.
- **Expected, untested on real devices:** other Samsung Galaxy S9–S25, FE, Note 9–20, Z Fold/Flip 1–6, and A-series models running Android 10+ (`SamsungModelDatabase` heuristics).

See the full compatibility matrix in [`docs/ROADMAP.md`](docs/ROADMAP.md), the HAL analysis in [`docs/hardware-diagnosis.md`](docs/hardware-diagnosis.md), and module details in [`docs/architecture.md`](docs/architecture.md).

## How it works

When a secondary rear lens (such as the 0.6x Ultra-Wide `IMX564` / `sensorId 2`) fails with an EEPROM or I2C fault, Samsung's multi-camera HAL validates all grouped rear sensors together (`ID 0` / internal `device 20`), blocking healthy lenses too. Rescue Cam probes public `Camera2` IDs on-device, excludes damaged modules, launches standalone single-sensor Samsung Camera modes (Pro Photo, Pro Video, 1x QR), and provides a built-in `Camera2` viewfinder for operational front and public rear sensors.

```mermaid
flowchart TD
    subgraph DISC["1. Camera Discovery"]
        CM["CameraManager.getCameraIdList()<br/>Public logical ID 0 and physical IDs 1, 2, 3"]
        DB["SamsungModelDatabase<br/>Standalone HAL IDs 56 (Main 1x) and 52 (Tele 3x)"]
    end

    subgraph PROBE["2. Health Probe (SensorScanner)"]
        CANARY["Background HandlerThread<br/>Open the lens and wait for one image<br/>(2 s + 4 s timeouts)"]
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

## Build and test

**Prerequisites:** JDK 17+ (`JAVA_HOME`), Android SDK (`ANDROID_HOME`, `platforms;android-36`, `build-tools;36.0.0`), and Gradle 8.11.1 (this repository does not check in `gradlew`).

```bash
# Run all pure-Java unit test suites (Linux / macOS / Git Bash)
bash scripts/test.sh

# Lint and build a debug APK with Gradle
gradle lintRelease assembleDebug --no-daemon
```

```powershell
# Windows: run all pure-Java unit test suites
powershell -ExecutionPolicy Bypass -File .\scripts\test-local.ps1

# Windows: direct SDK CLI build -> dist\camera-rescue-v2.2.1.apk
powershell -ExecutionPolicy Bypass -File .\scripts\build-local.ps1
```

## Release signing

Release builds read signing credentials from environment variables first, falling back to an untracked `keystore.properties` file in the repository root. Never commit keystores or credentials.

| Environment variable | `keystore.properties` key | Purpose |
| --- | --- | --- |
| `ANDROID_KEYSTORE_PATH` | `storeFile` | Path to the release keystore (`.jks` / `.keystore`) |
| `ANDROID_KEYSTORE_PASSWORD` | `storePassword` | Keystore password |
| `ANDROID_KEY_ALIAS` | `keyAlias` | Release key alias |
| `ANDROID_KEY_PASSWORD` | `keyPassword` | Key password |
| `ANDROID_KEYSTORE_BASE64` | *(GitHub Actions Secret only)* | Base64 keystore decoded into `$RUNNER_TEMP` and deleted in `if: always()` |

In CI (`.github/workflows/release-apk.yml`), [`scripts/require-signing-env.sh`](scripts/require-signing-env.sh) stops the build if any signing secret is missing, and [`scripts/verify-apk.sh`](scripts/verify-apk.sh) checks the signed APK against [`app/signing-certificate.sha256`](app/signing-certificate.sha256), version metadata, non-debuggable status, and allowed permissions:

```bash
bash scripts/verify-apk.sh dist/camera-rescue-v2.2.1.apk 2.2.1 9
```

## Privacy

- **100% offline:** declares no `INTERNET`, no network state, and no location permissions; zero third-party SDKs, analytics, or ads.
- **Minimal permissions:** only `CAMERA`, optional `RECORD_AUDIO` (degrades to video-only MP4 if denied), and `BIND_QUICK_SETTINGS_TILE`. No `AccessibilityService` or overlays.
- **Local storage only:** saves JPEGs to `Pictures/RescueCam`, MP4s to `Movies/RescueCam`, and optional `.json` profiles via SAF, with `android:allowBackup="false"`.

See [`SECURITY.md`](SECURITY.md) and [`docs/privacy-policy.html`](docs/privacy-policy.html).

## Support the project

Rescue Cam is free and open source, with no ads, in-app prompts, or paid features. Voluntary donations are accepted via the external support page: https://benedetto597.github.io/camera-rescue/support.html?lang=en. Opening it uses your browser; the app sends no data.

## How this was made

Written with AI assistance (Claude and Gemini) and human review.

---

**Independent Utility Disclaimer:** *Rescue Cam: Sensor Recovery* is an independent tool not affiliated with, authorized, endorsed, or connected with Samsung Electronics Co., Ltd. The terms "Samsung", "Galaxy", and "One UI" are used solely for descriptive hardware-compatibility purposes.

## License

[MIT](LICENSE) © 2026 Edgar Benedetto
