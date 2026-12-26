# Orchestrator Handoff — Rescue Cam: Sensor Recovery

> **Fuente de verdad del estado actual del proyecto.** Lee este archivo antes de planificar o ejecutar la siguiente fase.

## 1. Estado Actual Verificado

- **Versión liberada:** `v2.1.0` (`versionCode = 7`, `applicationId = io.github.benedetto597.rescuecam`, `namespace = com.s23plus.camera`, `targetSdk = 36`, `compileSdk = 36`). Los artefactos `v2.1.0` **ya publicados/generados** (APK y AAB) usan **`minSdk = 30` (Android 11+)**.
- **Código actual (post-`v2.1.0`, próxima versión):** `minSdk` bajado a **`29` (Android 10+)** con ramas de compatibilidad en `MainActivity` y `CameraRescueTileService`, scripts locales portables vía `scripts/common.ps1` (`JAVA_HOME` / `ANDROID_HOME`), `dist/` en `.gitignore` y portada estática `docs/index.html` para la raíz de GitHub Pages. El soporte de Android 10 llegará con la próxima versión.
- **Título público:** `Rescue Cam: Sensor Recovery` (`27` chars, nombre corto `Rescue Cam`)
- **Rama principal:** `main` (sincronizada con `origin/main` y tag `v2.1.0`)
- **Último commit de código/documentación previo al handoff:** `7f3569e`
- **Tag de lanzamiento:** `v2.1.0`
- **Artefacto APK local verificado:** `dist/camera-rescue-v2.1.0.apk` (`111,734` bytes, firmado v1+v2+v3 con `apksigner`, `aapt2 dump badging` verificado: `io.github.benedetto597.rescuecam`, `versionCode=7`, `versionName=2.1.0`, `targetSdkVersion=36`, 0 permisos prohibidos)
- **GitHub Pages (Portada y Política de Privacidad):** Habilitado en `main` (`/docs`), sirviendo `https://benedetto597.github.io/camera-rescue/privacy-policy.html` (**HTTP 200**, run `46215971426`), La portada `docs/index.html` para la raíz del sitio se publica cuando llegue a `main`.
- **Firma Play Store y Secretos CI:** Upload Keystore externa generada fuera del repositorio (alias `rescue-cam-upload`, huella pública SHA-256 `F1:8C:AE:76:E2:39:40:F5:D3:E4:2F:FE:7C:3D:5D:92:BF:A4:65:37:C9:B5:36:2F:F6:21:5F:2F:C8:C1:DB:17`) y 4 GitHub Secrets configurados y verificados (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`). Cero contraseñas, contenido de keystore ni rutas privadas en Git.
- **Artefacto Play Store AAB (`v2.1.0`):** `.github/workflows/build-play-aab.yml` ejecutado en verde (run `46216223703`); artefacto `rescue-cam-play-aab` (`app-release.aab` + `mapping.txt`) descargado externamente fuera del repositorio y verificado localmente con `jarsigner -verify` (`"jar verified."`) + `keytool -printcert`.
- **Activos y Listing Kit de Play Store (`docs/`):** `docs/play-store-listing-kit.md`, `docs/play-store-assets/icon-512x512.png` (`512x512` PNG RGBA, `33,854` bytes) y `docs/play-store-assets/feature-graphic-1024x500.png` (`1024x500` PNG RGBA, `324,808` bytes), validados con `scripts/generate-play-assets.py --validate-only`.
- **Workflows GitHub Actions (Node.js 24, costo `$0`):** `.github/workflows/release-apk.yml` (solo tag `v*`) y `.github/workflows/build-play-aab.yml` (solo `workflow_dispatch`) actualizados a `actions/checkout@v7`, `actions/setup-java@v6`, `gradle/actions/setup-gradle@v5`, `actions/upload-artifact@v7` y `softprops/action-gh-release@v3`.
- **Estado de pruebas unitarias (`scripts/test-local.ps1`):** **93/93 PASS** en **11 suites puras de Java** (compiladas sin `android.jar`):
  - `CameraConfigTest`: `9/9` PASS
  - `SamsungModelDatabaseTest`: `14/14` PASS
  - `ShootingModeMapTest`: `7/7` PASS
  - `OneUiAssistantGuideTest`: `6/6` PASS
  - `CameraRecoveryEngineTest`: `5/5` PASS
  - `SensorSelectionStateTest`: `5/5` PASS
  - `DynamicUiBuilderTest`: `9/9` PASS
  - `CameraViewerMathTest`: `9/9` PASS
  - `VideoRecordingStateTest`: `6/6` PASS
  - `DiagnosticProfileCodecTest`: `11/11` PASS
  - `PlayStoreCompliancePolicyTest`: `12/12` PASS (incluye validación de contrato real de `AndroidManifest.xml`, `app/build.gradle.kts`, `docs/privacy-policy.html` y coherencia de `minSdk` entre Gradle, `scripts/build-local.ps1` y `release-apk.yml`)
- **Estado de compilación (`scripts/build-local.ps1`):** Exit code `0` (`aapt2` 36.0.0 + `javac -source 17 -target 17` + `d8` `--min-api 29` + `zipalign` + `apksigner` + `apksigner verify` + `aapt2 dump badging`)
- **Verificación en hardware real:** Únicamente el Samsung Galaxy S23+ (`SM-S916U1`) está verificado en hardware real; el resto de modelos del catálogo está sin probar en teléfono.

---

## 2. Resumen de Entregables Completados en `v2.1.0` (Fase 4 — Play Store Readiness)

| Commit | Alcance | Archivos Clave |
| :--- | :--- | :--- |
| `41bd336` | Branding `v2.1.0` libre de marcas registradas, specs cero-accesibilidad (`REAR_QR_DIRECT`) y motor puro `PlayStoreCompliancePolicy` (TDD) | `CameraConfig.java`, `RescueActionSpec.java`, `DynamicUiBuilder.java`, `OneUiAssistantGuide.java`, `PlayStoreCompliancePolicy.java`, `CameraConfigTest.java`, `DynamicUiBuilderTest.java`, `OneUiAssistantGuideTest.java`, `PlayStoreCompliancePolicyTest.java`, `scripts/test-local.ps1` |
| `30f9af8` | Eliminación completa de `RearCaptureService` y `accessibility_service_config.xml`, manifiesto API 36 adaptativo, `WindowInsets` edge-to-edge y tarjeta + diálogo offline de Privacidad/Aviso Legal | `AndroidManifest.xml`, `MainActivity.java`, `MediaStoreSaver.java`, `RescueShortcutManager.java`, `CameraRescueTileService.java` (y eliminación de `RearCaptureService.java`, `res/xml/accessibility_service_config.xml`) |
| `b17054b` | Build `compileSdk=36` / `targetSdk=36`, R8/ProGuard, firma release segura sin secretos en Git, verificación `apksigner`/`aapt2`/`jarsigner`, scripts y workflows APK (`v*`) + AAB (`workflow_dispatch`) | `.gitignore`, `build.gradle.kts`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `scripts/build-local.ps1`, `scripts/build-aab-local.ps1`, `.github/workflows/release-apk.yml`, `.github/workflows/build-play-aab.yml` |
| `f28ec13` | Política de Privacidad estática bilingüe (`docs/privacy-policy.html`), guía técnica `docs/play-store-readiness.md` y test de contrato real del workspace (`11/11`) | `docs/privacy-policy.html`, `docs/play-store-readiness.md`, `PlayStoreCompliancePolicyTest.java` |
| `afbc502` | Actualización de documentación técnica `v2.1.0`, plan de implementación y APK verificado `dist/camera-rescue-v2.1.0.apk` | `README.md`, `SECURITY.md`, `docs/ROADMAP.md`, `docs/architecture.md`, `docs/superpowers/plans/2026-11-25-v2.1.0-play-store-readiness.md`, `dist/camera-rescue-v2.1.0.apk` |

---

## 3. Decisiones Técnicas y Reglas de Arquitectura Vigentes

1. **Límite estricto de pruebas en Java puro (`scripts/test-local.ps1`):**
   - `javac` compila `$PureSources` **sin `android.jar`**. Las 11 suites puras (`CameraConfig`, `SamsungModelDatabase`, `ShootingModeMap`, `OneUiAssistantGuide`, `CameraRecoveryEngine`, `SensorSelectionState`, `DynamicUiBuilder`, `CameraViewerMath`, `VideoRecordingState`, `DiagnosticProfileCodec`, `PlayStoreCompliancePolicy`) usan únicamente `java.*`.
2. **Arquitectura Cero-Accesibilidad y Cumplimiento Play Store (`PlayStoreCompliancePolicy`):**
   - `RearCaptureService` y `BIND_ACCESSIBILITY_SERVICE` fueron eliminados completamente. El rescate trasero opera mediante `ShootingMode 3` (Pro), `ShootingMode 36` (Video Pro), `ShootingMode 40` (`REAR_QR_DIRECT` sin overlay) y el visor nativo `Camera2` (`UniversalCameraController`).
   - El manifiesto declara únicamente `CAMERA` y `RECORD_AUDIO` (opcional, degradable a video sin audio), con `android:allowBackup="false"`, cero `INTERNET` y cero permisos amplios de almacenamiento.
3. **Dual Package Alignment (`applicationId != namespace`):**
   - `applicationId` público: `io.github.benedetto597.rescuecam` (libre de marcas registradas).
   - `namespace` interno Java: `com.s23plus.camera` (preserva compatibilidad de perfiles `.json` `schemaVersion = 1` y acciones `com.s23plus.camera.action.*`).
   - En compilaciones directas sin Gradle (`scripts/build-local.ps1` y `release-apk.yml`), `aapt2 link` recibe el manifiesto temporal con `package="com.s23plus.camera"` y `--rename-manifest-package io.github.benedetto597.rescuecam --custom-package com.s23plus.camera`.
4. **Android 16 (`targetSdk = 36`) & Edge-to-Edge:**
   - `MainActivity` aplica `WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()` sin acumular padding y elimina el bloqueo de orientación `screenOrientation="portrait"` para pantallas grandes y plegables (`resizeableActivity="true"`).
   - `MediaStoreSaver` guarda en `Pictures/RescueCam` (JPEG) y `Movies/RescueCam` (MP4) con `IS_PENDING = 1 -> 0`.
5. **Seguridad de Firma y Artefactos Release:**
   - `.gitignore` excluye `*.jks`, `*.keystore`, `*.p12`, `*.pk8`, `*.pem`, `keystore.properties`, `signing.properties` y `*.aab`.
   - `app/build.gradle.kts` habilita R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) y jamás usa firma `debug` en `release`.
   - `.github/workflows/release-apk.yml` (solo tag `v*`) y `.github/workflows/build-play-aab.yml` (solo `workflow_dispatch`) operan con triggers de costo `$0` y acciones nativas de Node.js 24 (`actions/checkout@v7`, `actions/setup-java@v6`, `gradle/actions/setup-gradle@v5` por licencia open-source, `actions/upload-artifact@v7` y `softprops/action-gh-release@v3`). El workflow de AAB compila y verifica con `jarsigner -verify` (`jar verified.`) el `.aab` firmado con limpieza en `$RUNNER_TEMP`.

---

## 4. Próximos Pasos (Operación en Google Play Console)

Hitos técnicos ya cerrados y verificados: GitHub Pages activo (`HTTP 200`, run `46215971426`), Upload Keystore externa + 4 GitHub Secrets configurados, AAB `v2.1.0` firmado y verificado (run `46216223703`, `jarsigner` + `keytool -printcert`), y `docs/play-store-listing-kit.md` + gráficos validados en `docs/play-store-assets/`.

Pendiente únicamente en dispositivo y consola:
1. Capturar al menos 2 capturas reales en teléfono (opcionalmente enmarcadas con `scripts/generate-play-assets.py --screenshots <dir> --frame-screenshots`).
2. Cargar Store Listing, ícono, gráfico de funciones y formularios de App Content / Data Safety usando `docs/play-store-listing-kit.md` y la URL verificada `https://benedetto597.github.io/camera-rescue/privacy-policy.html`.
3. Subir `app-release.aab` (`v2.1.0`, run `46216223703`, `minSdk = 30`) + `mapping.txt` a **Closed testing**, revisar el Pre-launch Report (Android 11–16) e iniciar la ventana continua de 14 días. Cuando se genere la próxima versión desde el código actual, ampliará compatibilidad a Android 10–16 (`minSdk = 29`).
