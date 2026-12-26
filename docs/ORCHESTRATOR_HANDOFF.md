# Orchestrator Handoff — Rescue Cam: Sensor Recovery

> **Fuente de verdad del estado actual del proyecto.** Lee este archivo antes de planificar o ejecutar la siguiente fase.

## 1. Estado Actual Verificado

- **Orientación del proyecto:** Rescue Cam ya no se publicará en Google Play (nunca llegó a estar disponible ahí) y pasa a ser una app gratuita de código abierto distribuida como APK en GitHub Releases (actualizable con Obtainium), sin tiendas de pago. F-Droid se solicitará desde `2027-05-12` y el soporte español/inglés llegará en `v2.3.0`.
- **Última versión publicada:** `v2.2.1` (2026-12-26, commit `ed263a8`, PR 2; `versionCode = 9`, `applicationId = io.github.benedetto597.rescuecam`, `namespace = com.s23plus.camera`, `minSdk = 29` / Android 10+, `targetSdk = 36`, `compileSdk = 36`). La `v2.2.0` (`versionCode = 8`, commit `81756b5`) fue la primera con la clave permanente.
- **Qué corrige la `v2.2.1`:** la prueba en el S23+ real mostró que la `v2.2.0` daba por buena la gran angular dañada (abría, pero no entregaba imagen) y que «Cambiar» se atascaba en ella. Ahora `LensProbe` exige una imagen y `SensorSelectionState.nextLensId` salta las lentes que fallan. Comprobado en el S23+ con una copia de prueba (foto y revisión guardada) y con la APK publicada, instalada sobre la `2.2.0` (2 de 3 lentes y cambio entre las dos frontales): foto con ambas frontales y descarte de la revisión guardada por la `2.2.0`.
- **Anterior:** `v2.1.0` (`versionCode = 7`, Android 11+), firmada con una clave temporal que ya no existe. Quien la tenga debe exportar su perfil, desinstalarla e instalar la `v2.2.0` una sola vez.
- **Título público:** `Rescue Cam: Sensor Recovery` (nombre corto `Rescue Cam`).
- **Tareas 1, 2, 3, 4, 4A, 4B y 6 del plan `v2.2.0` unidas en `main` (PR 1):**
  - `scripts/test.sh` y `scripts/test-local.ps1` descubren automáticamente las fuentes Java puras y ejecutan todas las suites unitarias (`PrivacyPolicyGuardTest` incluida).
  - `.github/workflows/ci.yml` ejecuta pruebas unitarias, `gradle lintRelease` y `assembleDebug` en `pull_request`, `push` a `main` y `workflow_dispatch`.
  - `.github/workflows/release-apk.yml` compila con Gradle 8.11.1, exige los 4 secretos de firma mediante `scripts/require-signing-env.sh`, elimina claves temporales, verifica la APK con `scripts/verify-apk.sh` contra `app/signing-certificate.sha256` y exige `docs/releases/v<versión>.md` para publicar con etiqueta `v*`.
  - Retiro de Google Play completado: eliminados los flujos, scripts, guías de tienda y el bloque `bundle` de Gradle; `PlayStoreCompliancePolicy` renombrado a `PrivacyPolicyGuard` (sin regla de 30 caracteres); icono y gráfico movidos a `fastlane/metadata/android/en-US/images/` (`icon.png` y `featureGraphic.png`).
  - Apoyo al proyecto: `ProjectLinks`, `ExternalLinkOpener`, `docs/support.html` (redirige a `/apoyar`) y texto en `docs/privacy-policy.html`. La fila está en Ajustes → El proyecto.
  - Interfaz nueva (Tareas 4A y 4B): Inicio, Cámara y Ajustes sobre `MainActivity`, probadas en un emulador Android 17 a 360 y 411 dp, con letra al 100 %, 130 % y 200 % y en horizontal. La cámara de Samsung se simuló con una app falsa: los modos Pro, Pro Video y QR reales se comprobaron en el S23+ (Android 17, One UI 9) el 2026-12-26.
  - Corregido un fallo presente en la `v2.1.0` publicada: `SensorScanner` esperaba en el mismo hilo que debía recibir la respuesta y daba por dañada toda cámara pública. Las copias anteriores a la `2.2.0` no restauran su revisión.
  - Notas de lanzamiento creadas en [`docs/releases/v2.2.0.md`](releases/v2.2.0.md) y documentación actualizada (`README.md`, `SECURITY.md`, `docs/ROADMAP.md`, `docs/architecture.md`).
- **Firma permanente y secretos CI:** huella pública SHA-256 en [`app/signing-certificate.sha256`](../app/signing-certificate.sha256) (`F1:8C:AE:76:E2:39:40:F5:D3:E4:2F:FE:7C:3D:5D:92:BF:A4:65:37:C9:B5:36:2F:F6:21:5F:2F:C8:C1:DB:17`) y 4 GitHub Secrets configurados (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`). Cero contraseñas, contenido de keystore ni rutas privadas en Git.
- **GitHub Pages:** habilitado en `main` (`/docs`), sirviendo `docs/index.html` (`https://benedetto597.github.io/camera-rescue/`) y `docs/privacy-policy.html` (`https://benedetto597.github.io/camera-rescue/privacy-policy.html`).
- **Pendiente de retiro en Git (con permiso de Edgar):** `dist/camera-rescue-v2.1.0.apk` sigue en el repo y no coincide con la APK publicada en Releases.
- **Verificación en hardware real:** únicamente el Samsung Galaxy S23+ (`SM-S916U1`) está verificado en hardware real; el resto de modelos del catálogo está sin probar en teléfono.

---

## 2. Resumen de Entregables Completados en `v2.1.0` (Histórico — Fase 4)

> **Histórico:** esta tabla documenta los commits cerrados durante la fase `v2.1.0`. Varios archivos y flujos listados aquí fueron retirados o renombrados en la preparación de `v2.2.0`.

| Commit | Alcance | Archivos Clave |
| :--- | :--- | :--- |
| `41bd336` | Branding `v2.1.0` libre de marcas registradas, specs cero-accesibilidad (`REAR_QR_DIRECT`) y motor puro `PlayStoreCompliancePolicy` (TDD) | `CameraConfig.java`, `RescueActionSpec.java`, `DynamicUiBuilder.java`, `OneUiAssistantGuide.java`, `PlayStoreCompliancePolicy.java`, `CameraConfigTest.java`, `DynamicUiBuilderTest.java`, `OneUiAssistantGuideTest.java`, `PlayStoreCompliancePolicyTest.java`, `scripts/test-local.ps1` |
| `30f9af8` | Eliminación completa de `RearCaptureService` y `accessibility_service_config.xml`, manifiesto API 36 adaptativo, `WindowInsets` edge-to-edge y tarjeta + diálogo offline de Privacidad/Aviso Legal | `AndroidManifest.xml`, `MainActivity.java`, `MediaStoreSaver.java`, `RescueShortcutManager.java`, `CameraRescueTileService.java` (y eliminación de `RearCaptureService.java`, `res/xml/accessibility_service_config.xml`) |
| `b17054b` | Build `compileSdk=36` / `targetSdk=36`, R8/ProGuard, firma release segura sin secretos en Git, verificación `apksigner`/`aapt2`/`jarsigner`, scripts y workflows APK (`v*`) + AAB (`workflow_dispatch`) | `.gitignore`, `build.gradle.kts`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `scripts/build-local.ps1`, `scripts/build-aab-local.ps1`, `.github/workflows/release-apk.yml`, `.github/workflows/build-play-aab.yml` |
| `f28ec13` | Política de Privacidad estática bilingüe (`docs/privacy-policy.html`), guía técnica `docs/play-store-readiness.md` y test de contrato real del workspace (`11/11`) | `docs/privacy-policy.html`, `docs/play-store-readiness.md`, `PlayStoreCompliancePolicyTest.java` |
| `afbc502` | Actualización de documentación técnica `v2.1.0`, plan de implementación y APK verificado `dist/camera-rescue-v2.1.0.apk` | `README.md`, `SECURITY.md`, `docs/ROADMAP.md`, `docs/architecture.md`, `docs/superpowers/plans/2026-11-25-v2.1.0-play-store-readiness.md`, `dist/camera-rescue-v2.1.0.apk` |

---

## 3. Decisiones Técnicas y Reglas de Arquitectura Vigentes

1. **Límite estricto de pruebas en Java puro (`scripts/test.sh` y `scripts/test-local.ps1`):**
   - Ambos scripts descubren automáticamente las clases de `app/src/main/java/com/s23plus/camera/` sin `import android` y ejecutan todas las suites `*Test.java` sin `android.jar`.
2. **Arquitectura cero-accesibilidad y guardia de privacidad (`PrivacyPolicyGuard`):**
   - Sin `AccessibilityService` ni overlays; el rescate trasero opera mediante `ShootingMode 3` (Pro), `ShootingMode 36` (Video Pro), `ShootingMode 40` (`REAR_QR_DIRECT`) y el visor `Camera2` (`UniversalCameraController`).
   - El manifiesto declara únicamente `CAMERA`, `RECORD_AUDIO` (opcional, degradable a video sin audio) y `BIND_QUICK_SETTINGS_TILE`, con `android:allowBackup="false"`, cero `INTERNET`, cero dependencias de terceros y sin regla de 30 caracteres para el título.
3. **Dual Package Alignment (`applicationId != namespace`):**
   - `applicationId` público: `io.github.benedetto597.rescuecam`.
   - `namespace` interno Java: `com.s23plus.camera` (preserva compatibilidad de perfiles `.json` `schemaVersion = 1` y acciones `com.s23plus.camera.action.*`).
   - En compilaciones directas sin Gradle (`scripts/build-local.ps1`), `aapt2 link` renombra el paquete del manifiesto a `io.github.benedetto597.rescuecam` manteniendo `--custom-package com.s23plus.camera`.
4. **Android 10–16 (`minSdk = 29`, `targetSdk = 36`) y Edge-to-Edge:**
   - `MainActivity` aplica `WindowInsets` (con respaldo en API 29) sin bloqueo `portrait` (`resizeableActivity="true"`).
   - `MediaStoreSaver` guarda en `Pictures/RescueCam` (JPEG) y `Movies/RescueCam` (MP4) con `IS_PENDING = 1 -> 0`.
5. **Seguridad de firma y flujos CI/CD:**
   - `.gitignore` excluye archivos de clave privada (`*.jks`, `*.keystore`, `*.p12`, `*.pk8`, `*.pem`), `keystore.properties` y `signing.properties`.
   - `app/build.gradle.kts` habilita R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) y nunca firma `release` con `debug`.
   - `release-apk.yml` compila con Gradle 8.11.1, valida secretos (`scripts/require-signing-env.sh`), limpia la clave en `if: always()` y verifica la APK firmada con `scripts/verify-apk.sh` contra `app/signing-certificate.sha256`.

---

## 4. Próximos Pasos

1. **Página de donativos: hecha.** Vive en el sitio de la marca BSCode (`https://bscode.bscodehn.workers.dev/apoyar?app=rescue-cam`, repo privado `bscode-web`) desde el 2026-12-26, y `docs/support.html` lleva a ella. La app no cambia: abre siempre `support.html`.
2. **Lentes sin probar en otros Samsung (decisión de Edgar):** en modelos distintos del S23+ la app muestra Principal y Zoom (IDs 56 y 52) como «Funciona» sin haberlas probado, porque solo la cámara de Samsung puede abrirlas.
3. **Clave de firma:** Edgar debe confirmar que tiene dos copias en lugares distintos; la `v2.2.0` y la `v2.2.1` se publicaron sin esa confirmación por escrito.
4. **Releases `v2.2.0` y `v2.2.1`: hechos.** Cada APK se descargó del Release y se verificó con `scripts/verify-apk.sh`. Próximas etiquetas: subir solo la etiqueta concreta, nunca `git push --tags`.
5. **Sitio del proyecto (Tarea 5): hecho en la rama `feat/pagina-rescue-cam`.** `docs/index.html` explica cómo instalar, cómo salir de la `v2.1.0` y qué modelos están comprobados, en español e inglés. Al unirla, poner `docs/releases/v2.1.0.md` como nota del Release `v2.1.0`: `gh release edit v2.1.0 --notes-file docs/releases/v2.1.0.md`.
6. **Colaboración y siguientes versiones (Tareas 8, 9 y `v2.3.0`):** añadir `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, plantillas de issues, `.github/FUNDING.yml` y reporte de compatibilidad desde la app; después planificar `v2.3.0` (español e inglés y ficha para F-Droid desde `2027-05-12`).
