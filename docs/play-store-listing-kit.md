# Google Play Store Listing Kit — Rescue Cam: Sensor Recovery (`v2.2.0`)

Documento maestro listo para copiar y pegar en **Google Play Console** para la versión `v2.2.0` (`versionCode = 8`, `minSdk = 29`; AAB `v2.2.0` pendiente de generar). Todos los textos, permisos, rutas y avisos legales están alineados con [CameraConfig.java](../app/src/main/java/com/s23plus/camera/CameraConfig.java), [PlayStoreCompliancePolicy.java](../app/src/main/java/com/s23plus/camera/PlayStoreCompliancePolicy.java), [play-store-readiness.md](play-store-readiness.md) y [privacy-policy.html](privacy-policy.html).

---

## Resumen de Identidad Técnica y Conteo de Caracteres

| Atributo / Campo | Valor | Estado |
| --- | --- | --- |
| **Package / `applicationId`** | `io.github.benedetto597.rescuecam` | Verificado |
| **Versión / `versionCode`** | `2.2.0` (`8`) | Preparada (AAB pendiente de generar) |
| **SDK (`minSdk` / `targetSdk`)** | `29` (Android 10+ desde la `v2.2.0`; la `v2.1.0` requiere Android 11+ / `minSdk = 30`) / `36` (Android 16) | Verificado en código |
| **Política de Privacidad** | `https://benedetto597.github.io/camera-rescue/privacy-policy.html` | HTTPS |
| **Activos gráficos locales** | `docs/play-store-assets/icon-512x512.png` · `docs/play-store-assets/feature-graphic-1024x500.png` | Disponibles |
| **Nombre de la app (`es` / `en`)** | `27 / 30` caracteres | Cumple (`<= 30`) |
| **Descripción breve (`es-419` / `es-ES`)** | `77 / 80` caracteres | Cumple (`<= 80`) |
| **Descripción breve (`en-US`)** | `76 / 80` caracteres | Cumple (`<= 80`) |
| **Descripción completa (`es-419` / `es-ES`)** | `2945 / 4000` caracteres | Cumple (`<= 4000`) |
| **Descripción completa (`en-US`)** | `2714 / 4000` caracteres | Cumple (`<= 4000`) |
| **Novedades `v2.2.0` (`es`)** | `229 / 500` caracteres | Cumple (`<= 500`) |
| **Novedades `v2.2.0` (`en`)** | `220 / 500` caracteres | Cumple (`<= 500`) |
| **Notas de lanzamiento históricas `v2.1.0` (`es`)** | `412 / 500` caracteres | Cumple (`<= 500`) |
| **Notas de lanzamiento históricas `v2.1.0` (`en`)** | `392 / 500` caracteres | Cumple (`<= 500`) |

---

## 1. Ficha de Play Store: Español (`es-419` / `es-ES`)

### 1.1 Nombre de la app (máx. 30 caracteres)

<!-- BEGIN:title_es -->
```text
Rescue Cam: Sensor Recovery
```
<!-- END:title_es -->

### 1.2 Descripción breve (máx. 80 caracteres)

<!-- BEGIN:short_es -->
```text
Diagnóstico Camera2 offline, visor nativo y modos directos para tus sensores.
```
<!-- END:short_es -->

### 1.3 Descripción completa (máx. 4,000 caracteres)

<!-- BEGIN:full_es -->
```text
Rescue Cam: Sensor Recovery es una utilidad independiente y 100% offline de diagnóstico Camera2 y recuperación operativa de sensores de cámara. Cuando un módulo secundario trasero (como un lente ultra gran angular con fallo de hardware) provoca que una sesión multi-cámara se bloquee, Rescue Cam te ayuda a diagnosticar qué sensores siguen operativos y a utilizar tus lentes funcionales de forma directa y segura.

DIAGNÓSTICO DE SENSORES CAMERA2
• Escaneo local mediante Camera2 API para identificar sensores físicos y lógicos disponibles en tu dispositivo y verificar cuáles responden correctamente mediante pruebas canario en el propio teléfono.
• Exportación e importación offline de perfiles de diagnóstico en formato .json mediante el selector de archivos del sistema (Storage Access Framework), sin permisos amplios de almacenamiento ni conexiones de red.

MODOS DIRECTOS PARA AISLAR LENTES FUNCIONALES
En dispositivos Samsung Galaxy compatibles (series S, Note, Z y A), la app lanza modos nativos de un solo sensor que evitan el grupo multi-cámara afectado sin recurrir a servicios de accesibilidad ni superposiciones en pantalla:
• Foto Pro (ShootingMode 3): acceso directo a sensores traseros individuales como el lente principal 1x y el telefoto 3x cuando están operativos.
• Video Pro (ShootingMode 36): grabación con estabilización y audio sobre los sensores independientes funcionales.
• Escáner QR 1x directo (ShootingMode 40): aislamiento directo del lente principal 1x mediante la acción estándar del sistema, sin AccessibilityService.

VISOR NATIVO CAMERA2 100% OFFLINE
• Compatible con cámaras frontales y sensores traseros públicos operativos con respaldo automático.
• Captura de fotos JPEG en Pictures/RescueCam y grabación de video MP4 transaccional en Movies/RescueCam.
• Control de zoom digital seguro (CONTROL_ZOOM_RATIO en Android 11+ con respaldo SCALER_CROP_REGION), compensación de exposición (EV), flash y linterna, temporizador (3s / 5s / 10s), cuadrícula de encuadre y apertura variable mecánica (f/1.5 - f/2.4) en modelos compatibles.
• El permiso de micrófono (RECORD_AUDIO) solo se solicita al grabar video; si decides denegarlo, el visor graba MP4 solo de video sin interrupciones.
• Incluye mosaico opcional en Ajustes Rápidos, accesos directos y diseño adaptativo Edge-to-Edge para Android 16 (API 36).

PRIVACIDAD Y TRANSPARENCIA TOTAL
• 100% offline: sin permiso INTERNET, sin analíticas, sin telemetría, sin anuncios y sin copias automáticas en la nube (allowBackup desactivado).
• Cero AccessibilityService y cero permisos amplios de archivos. Todo permanece en tu dispositivo.

AVISO LEGAL DE INDEPENDENCIA Y MARCAS REGISTRADAS
Rescue Cam es una herramienta de utilidad independiente. No está afiliada, autorizada, respaldada ni conectada con Samsung Electronics Co., Ltd. Los términos 'Samsung', 'Galaxy' y 'One UI' se utilizan únicamente con fines descriptivos de compatibilidad técnica de hardware.
```
<!-- END:full_es -->

### 1.4 Novedades 2.2.0 / What's new — `v2.2.0` (máx. 500 caracteres)

<!-- BEGIN:whatsnew_es -->
```text
Novedades de v2.2.0:
• Ahora se puede instalar en Android 10 (antes requería Android 11).
• Sin cambios en privacidad: 100% offline, sin permiso INTERNET ni AccessibilityService.
• Mejoras internas de compilación y documentación.
```
<!-- END:whatsnew_es -->

### 1.5 Notas de lanzamiento históricas — `v2.1.0` (máx. 500 caracteres)

<!-- BEGIN:whatsnew_210_es -->
```text
Novedades de v2.1.0:
• Nueva arquitectura cero-accesibilidad: elimina AccessibilityService e incorpora Escáner QR 1x directo sin superposiciones.
• Compatibilidad completa con Android 16 (targetSdk 36), diseño Edge-to-Edge seguro y ventanas adaptativas.
• Guardado neutral en Pictures/RescueCam y Movies/RescueCam.
• Tarjeta y diálogo offline de Privacidad, Seguridad de Datos y Aviso Legal, más optimización R8.
```
<!-- END:whatsnew_210_es -->

---

## 2. Store Listing Copy: English (`en-US`)

### 2.1 App name (max. 30 characters)

<!-- BEGIN:title_en -->
```text
Rescue Cam: Sensor Recovery
```
<!-- END:title_en -->

### 2.2 Short description (max. 80 characters)

<!-- BEGIN:short_en -->
```text
Offline Camera2 sensor diagnostics, native viewfinder & direct camera modes.
```
<!-- END:short_en -->

### 2.3 Full description (max. 4,000 characters)

<!-- BEGIN:full_en -->
```text
Rescue Cam: Sensor Recovery is an independent, 100% offline Camera2 diagnostics and sensor recovery utility. When a secondary rear module (such as an ultra-wide lens with a hardware fault) causes multi-camera sessions to fail, Rescue Cam helps you probe which lenses remain healthy and keep using your functional cameras through clean, policy-compliant paths.

ON-DEVICE CAMERA2 SENSOR DIAGNOSTICS
• Local Camera2 inspection lists public physical and logical camera IDs and runs on-device canary probing to verify operational sensors.
• Export and import offline .json diagnostic profiles through the Android Storage Access Framework (SAF) file picker without broad storage permissions or network access.

DIRECT SINGLE-SENSOR CAMERA MODES
On compatible Samsung Galaxy devices (S, Note, Z, and A series), the app launches native single-sensor shooting modes that bypass the faulty multi-camera group without using Accessibility services or screen overlays:
• Pro Photo (ShootingMode 3): opens standalone rear lenses such as the 1x main and 3x telephoto sensors directly when operational.
• Pro Video (ShootingMode 36): enables stabilized video and audio recording on operational standalone sensors.
• Direct 1x QR Scanner (ShootingMode 40): invokes the standard 1x QR scanner intent directly with zero AccessibilityService dependencies.

INTEGRATED 100% OFFLINE CAMERA2 VIEWFINDER
• Works with functional front and operational public rear sensors with automatic fallback.
• Saves transactional JPEG photos to Pictures/RescueCam and MP4 videos to Movies/RescueCam.
• Includes safe digital zoom (CONTROL_ZOOM_RATIO on Android 11+ with SCALER_CROP_REGION fallback), EV exposure compensation, flash and torch controls, countdown timer (3s / 5s / 10s), framing grids, and mechanical variable aperture (f/1.5 - f/2.4) on supported hardware.
• Microphone access (RECORD_AUDIO) is requested only when starting video capture; if denied, recording cleanly degrades to video-only MP4.
• Includes an optional Quick Settings tile, app shortcuts, and adaptive Edge-to-Edge layout built for Android 16 (API 36).

PRIVACY BY DESIGN
• 100% offline: no INTERNET permission, no analytics, no crash telemetry, no ads, and no cloud auto-backup (allowBackup disabled).
• Zero AccessibilityService and zero broad media/storage permissions. Your photos, videos, and settings stay strictly on your device.

INDEPENDENT UTILITY & TRADEMARK DISCLAIMER
Rescue Cam: Sensor Recovery is an independent utility tool. It is not affiliated with, authorized, endorsed, sponsored by, or connected with Samsung Electronics Co., Ltd. The terms "Samsung", "Galaxy", and "One UI" are used solely for descriptive technical hardware-compatibility purposes.
```
<!-- END:full_en -->

### 2.4 What's new — `v2.2.0` (max. 500 characters)

<!-- BEGIN:whatsnew_en -->
```text
What's new in v2.2.0:
• Now installable on Android 10 (previously required Android 11).
• Privacy unchanged: 100% offline, no INTERNET permission, no AccessibilityService.
• Internal build and documentation improvements.
```
<!-- END:whatsnew_en -->

### 2.5 Historical release notes — `v2.1.0` (max. 500 characters)

<!-- BEGIN:whatsnew_210_en -->
```text
What's new in v2.1.0:
• Zero-accessibility architecture: removed AccessibilityService and added direct 1x QR Scanner launch without screen overlays.
• Android 16 (targetSdk 36) readiness with Edge-to-Edge WindowInsets handling and adaptive resizing.
• Neutral MediaStore paths in Pictures/RescueCam and Movies/RescueCam.
• Built-in offline Privacy & Legal dialog plus R8 release optimization.
```
<!-- END:whatsnew_210_en -->

---

## 3. Matriz Paso a Paso: Formularios de App Content y Store Settings en Play Console

Sigue esta matriz en **Google Play Console -> Policy and programs -> App content** y **Grow -> Store presence -> Store settings** para asegurar consistencia total con el `.aab` de `v2.2.0` (pendiente de generar) o con el `.aab` histórico de `v2.1.0`.

### 3.1 Resumen de Formularios de App Content

| Sección en Play Console | Respuesta / Valor Exacto | Justificación Técnica Verificada |
| --- | --- | --- |
| **Privacy policy** | `https://benedetto597.github.io/camera-rescue/privacy-policy.html` | HTML5 estático bilingüe en `docs/privacy-policy.html` (activar GitHub Pages en rama `main` carpeta `/docs` y validar HTTP 200 antes de enviar). |
| **Data safety — Overview** | **No** — `No data collected` y `No data shared` | `AndroidManifest.xml` no declara `INTERNET` ni `ACCESS_NETWORK_STATE`; cero SDKs de terceros, cero telemetría, cero analíticas. |
| **Data safety — Encryption in transit** | **No aplica (N/A — 100% offline)** | No existe transmisión de red saliente ni entrante. |
| **Data safety — Data deletion** | **Control exclusivamente local** (si el formulario solicita mecanismo) | Los usuarios borran `camera_rescue_prefs` desde *Ajustes -> Aplicaciones -> Almacenamiento -> Borrar datos* o desinstalando; medios en `Pictures/RescueCam` y `Movies/RescueCam` y perfiles `.json` se eliminan desde Galería/Archivos. |
| **Data safety — Independent security review** | **No** | No se declara insignia MASA ni auditoría externa. |
| **App access** | **All functionality in my app is available without any access restrictions** | La app abre directamente sin registro, cuenta, PIN, muro de pago ni credenciales de prueba. |
| **Ads** | **No, my app does not contain ads** | Cero SDKs publicitarios, cero banners, cero intersticiales, sin permiso `AD_ID`. |
| **Content rating (IARC)** | Categoría: **Utility, Productivity, Communication, or Other** · Todas las preguntas sensibles: **No** | Sin violencia, sin lenguaje ofensivo, sin contenido sexual, sin UGC, sin chat, sin ubicación, sin navegador web ni compras dentro de la app. Esperado: **Everyone / PEGI 3 / IARC 3+**. |
| **Target audience and content** | **18 and over** (o **16–17** y **18+**, excluyendo menores de 13 años) · Appeal to children: **No** | Herramienta técnica de diagnóstico Camera2 orientada a usuarios adultos de hardware Android; evita requisitos adicionales de *Families Policy*. |
| **Store settings — App or game** | **App** | Utilidad técnica. |
| **Store settings — Category** | **Tools** (`Herramientas`) | Categoría principal recomendada para utilidades de diagnóstico de hardware y recuperación de sensores; opcionalmente añadir etiquetas `Tools`, `Utilities`, `Camera`. |
| **Store settings — Contact & Website** | Website: `https://github.com/benedetto597/camera-rescue/issues` · Email: correo oficial del desarrollador en Play Console | Coincide con la sección de soporte de `docs/privacy-policy.html`. |

### 3.2 Declaraciones Negativas Obligatorias (App Content)

| Formulario / Declaración en Play Console | Selección Exacta | Notas |
| --- | --- | --- |
| **News apps** | **No** | No es una aplicación de noticias ni agregador editorial. |
| **Government apps** | **No** | Utilidad independiente sin afiliación gubernamental. |
| **Financial features** | **No** | No maneja pagos, banca, préstamos, cripto ni inversiones. |
| **Health apps** | **No** | No recopila ni procesa datos médicos o de salud. |
| **Advertising ID (`com.google.android.gms.permission.AD_ID`)** | **No** (no utiliza Advertising ID) | Sin anuncios ni atribución. |
| **COVID-19 contact tracing / status apps** (si aparece) | **No** | No aplica. |
| **Accessibility API / All Files Access / Foreground Services** | **No declarado / No aplica** | `BIND_ACCESSIBILITY_SERVICE` y `MANAGE_EXTERNAL_STORAGE` fueron eliminados; solo declara `CAMERA`, `RECORD_AUDIO` (opcional) y `BIND_QUICK_SETTINGS_TILE`. |

### 3.3 Nota Lista para Revisores de Google Play (App Access / Review Notes)

Si Play Console solicita instrucciones adicionales para el revisor, pega este texto en inglés:

```text
Rescue Cam: Sensor Recovery is a 100% offline hardware diagnostic and Camera2 utility. No login, account, or special credentials are required.
1. Launch the app and grant CAMERA permission when prompted to inspect available Camera2 sensors and open the integrated offline Camera2 viewfinder (saves JPEG to Pictures/RescueCam and MP4 to Movies/RescueCam; RECORD_AUDIO is optional and degrades cleanly to video-only MP4 if denied).
2. Direct Pro Photo, Pro Video, and 1x QR Scanner shortcuts invoke standard Samsung Camera shooting-mode intents when running on a compatible Samsung Galaxy device, with zero AccessibilityService or screen overlays.
3. No INTERNET permission is declared and no user data is collected or shared.
```

---

## 4. Kit de Closed Testing (14 Días Continuos)

> **Recordatorio de consola:** Para cuentas personales nuevas en Google Play Console, la pista de **Closed testing** exige mantener testers inscritos de forma continua durante **14 días consecutivos** (según el contador vigente de testers activos en Play Console, típicamente al menos **12 testers inscritos continuamente**) antes de habilitar el acceso a Producción.

### 4.1 Checklist Operativo Antes de Invitar Testers

1. Verifica que `https://benedetto597.github.io/camera-rescue/privacy-policy.html` responda **HTTP 200** desde GitHub Pages.
2. Compila y verifica el AAB release firmado (`scripts/build-aab-local.ps1` o `.github/workflows/build-play-aab.yml` -> `app-release.aab` + `mapping.txt`).
3. Sube `app-release.aab` y `mapping.txt` en **Testing -> Closed testing -> Create track / Manage track**.
4. Configura la lista de correos o Google Group de testers y copia el enlace de participación (*Join on Android* / *Join on the web*, formato `https://play.google.com/apps/testing/io.github.benedetto597.rescuecam`).
5. Completa todos los formularios de la **Sección 3** y envía los cambios a revisión de Closed Testing antes de distribuir el enlace.

### 4.2 Plantilla Corta de Invitación (Español — WhatsApp / Telegram / Email)

```text
¡Hola! Te invito a probar la beta cerrada de Rescue Cam: Sensor Recovery, una utilidad Android 100% offline para diagnosticar sensores Camera2 y mantener operativa la cámara cuando falla un lente secundario.

Pasos rápidos (toma 3 minutos):
1. Únete al programa de prueba aquí: [PEGAR_LINK_OPT_IN_PLAY_CONSOLE]
2. Toca "Convertirse en tester" y descarga la app desde Google Play.
3. Ábrela, realiza una prueba de sensores / toma 1 foto o video de prueba en el visor integrado y mantén la app instalada durante 14 días seguidos sin desinstalarla (requisito de Google Play para liberar a producción).

La app no tiene anuncios, no usa internet ni recopila datos. Si encuentras algo o quieres compartir tu modelo de teléfono y versión de Android, respóndeme por aquí o en: https://github.com/benedetto597/camera-rescue/issues
```

### 4.3 Short Invitation Template (English — WhatsApp / Telegram / Email)

```text
Hi! You're invited to the Closed Testing beta of Rescue Cam: Sensor Recovery, a 100% offline Android utility for Camera2 sensor diagnostics and keeping working camera lenses usable when a secondary lens fails.

Quick steps (takes 3 minutes):
1. Join the test program here: [PASTE_PLAY_CONSOLE_OPT_IN_LINK]
2. Tap "Become a tester" and install the app from Google Play.
3. Open the app, run a sensor check / capture 1 test photo or video in the built-in viewfinder, and keep the app installed for 14 consecutive days without uninstalling (required by Google Play before production access).

The app has zero ads, no internet permission, and collects no data. Please share your phone model, Android version, or any feedback by replying here or at: https://github.com/benedetto597/camera-rescue/issues
```

### 4.4 Guía Rápida de Prueba para Testers (3 Minutos)

**Español:**
1. Acepta la invitación en el enlace oficial e instala desde Google Play Store.
2. **Mantén la app instalada 14 días continuos** y ábrela brevemente al menos 2–3 veces durante ese periodo.
3. Pulsa el escaneo de sensores y abre el **Visor Camera2 Universal**; toma **1 foto JPEG** (se guarda en `Pictures/RescueCam`) y **1 video MP4 corto** (se guarda en `Movies/RescueCam`). Opcional: prueba denegar el permiso de micrófono para confirmar que graba MP4 solo de video.
4. Abre la tarjeta/diálogo de **Privacidad y Aviso Legal** para comprobar la información offline.
5. *(Solo si usas un Samsung Galaxy)* Prueba los accesos directos **Cámara Trasera Pro**, **Video Trasero Pro** y **Escáner QR 1x**.
6. Envía tu modelo de dispositivo, versión de Android y cualquier comentario al repositorio o por mensaje directo.

**English:**
1. Accept the opt-in link and install the app from Google Play Store.
2. **Keep the app installed for 14 consecutive days** and open it briefly 2–3 times over the testing window.
3. Run the sensor scan and open the **Universal Camera2 Viewfinder**; capture **1 JPEG photo** (`Pictures/RescueCam`) and **1 short MP4 video** (`Movies/RescueCam`). Optional: deny microphone permission once to verify clean video-only MP4 fallback.
4. Open the in-app **Privacy & Legal** dialog to verify the offline notice and trademark disclaimer.
5. *(Samsung Galaxy devices only)* Test **Pro Photo**, **Pro Video**, and **Direct 1x QR Scanner**.
6. Report your device model, Android version, and any issue via GitHub Issues or direct reply.
