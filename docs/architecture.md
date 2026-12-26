# Arquitectura de Software — Rescue Cam: Sensor Recovery (`io.github.benedetto597.rescuecam` · `v2.2.1`)

**Repositorio oficial:** `https://github.com/benedetto597/camera-rescue`  
**Distribución:** código abierto por APK en GitHub Releases (+ Obtainium), sin tiendas de pago. F-Droid desde `2027-05-12`; español e inglés previstos en `v2.3.0`.  
**Namespace Java interno:** `com.s23plus.camera` · **Application ID público:** `io.github.benedetto597.rescuecam` · **`targetSdk = 36` / `minSdk = 29`** *(Android 10+ desde la `v2.2.0`; la `v2.1.0` requiere Android 11+ / `minSdk = 30`)*

---

## 1. Diagrama de Flujo y Ruteo de Sensores (Arquitectura Cero-Accesibilidad)

```mermaid
flowchart TD
    Launcher["App Shortcuts / Quick Settings Tile"] -->|ACTION_LAUNCH_* / ACTION_OPEN_INTEGRATED_VIEWER / ACTION_QUICK_RECOVERY| MainActivity["MainActivity<br/>Inicio · Cámara · Ajustes"]
    User["Usuario en dispositivo Galaxy"] --> MainActivity

    MainActivity -->|Diagnóstico Canary| Scanner["SensorScanner + SamsungModelDatabase"]
    Scanner -->|DiscoveredSensor List| Selection["SensorSelectionState + RescuePreferences"]
    Selection -->|Sensores Sanos Seleccionados| Builder["DynamicUiBuilder -> RescueActionSpec & Viewer Sensors"]
    MainActivity -->|Export / Import SAF .json| Codec["DiagnosticProfileCodec (Java Puro)"]
    MainActivity -->|Auditoría & Privacidad| Policy["PrivacyPolicyGuard (Java Puro)"]

    MainActivity -->|One UI 2..8+ & Perfil| ModeMap["ShootingModeMap + OneUiSystemBridge"]
    MainActivity -->|Pasos Persistentes| Assistant["OneUiAssistantGuide -> Settings / Side Key"]
    MainActivity -->|Retorno Rápido / Error HAL| Recovery["CameraRecoveryEngine (Etapas 0..3)"]

    Builder -->|Atajos Dinámicos| Shortcuts["RescueShortcutManager & CameraRescueTileService"]
    Builder -->|Tarjetas Adaptativas| ModeMap
    Builder -->|Lentes Públicos Operativos| ViewerCtrl["UniversalCameraController (Camera2 + MediaRecorder)"]
    ViewerCtrl <-->|Cálculos Puros| ViewerMath["CameraViewerMath + VideoRecordingState"]
    ViewerCtrl -->|Overlay Encuadre| GridOverlay["ViewfinderGridOverlay"]

    ViewerCtrl -->|JPEG Pictures/RescueCam| MediaStore["MediaStoreSaver (IS_PENDING)"]
    ViewerCtrl -->|MP4 Movies/RescueCam| MediaStore
    ModeMap -->|ShootingMode 3 o 36 + Fallback| NativePro["Cámara Nativa: CameraId.BACK (ID 56) & BACK_TELE (ID 52)"]
    ModeMap -->|ShootingMode 40 Directo 1x| NativeQr["Cámara Nativa: SCAN_QR_CODE (ID 56 · Sin Accesibilidad)"]
    Recovery -->|Reinicio Sesión + Escalado Pro/QR/AppInfo| ModeMap
```

---

## 2. Responsabilidades por Módulo

| Archivo | Responsabilidad |
| :--- | :--- |
| [`CameraConfig.java`](../app/src/main/java/com/s23plus/camera/CameraConfig.java) | Constantes inmutables de identidad (`Rescue Cam: Sensor Recovery`, `io.github.benedetto597.rescuecam`, `TRADEMARK_DISCLAIMER`, `PRIVACY_POLICY_URL`), hardware (`ID 1`, `ID 3`, `ID 56`, `ID 52`), rutas `MediaStore` (`Pictures/RescueCam`, `Movies/RescueCam`), acciones de Intent (`ACTION_LAUNCH_*`, `ACTION_OPEN_INTEGRATED_VIEWER`, `ACTION_QUICK_RECOVERY`, `SCAN_QR_CODE`), umbrales y cálculos geométricos puros. |
| [`PrivacyPolicyGuard.java`](../app/src/main/java/com/s23plus/camera/PrivacyPolicyGuard.java) | Guardia pura Java que audita título libre de marcas registradas ajenas, `applicationId` reverse-DNS neutral, `minSdk >= 29`, `targetSdk >= 36`, `allowBackup=false`, arquitectura cero-accesibilidad, permisos mínimos permitidos (sin `INTERNET`), rutas de almacenamiento, URL HTTPS de privacidad, descargo legal y resumen offline `buildOfflineDataSafetySummary()`. |
| [`SamsungModelDatabase.java`](../app/src/main/java/com/s23plus/camera/SamsungModelDatabase.java) | Catálogo heurístico offline (Galaxy S9–S25, FE, Note 9–20, Z Fold/Flip 1–6 y Serie A) con perfiles de sensores, soporte nativo de Video Pro, apertura variable, riesgo de bisagra y notas técnicas. |
| [`ShootingModeMap.java`](../app/src/main/java/com/s23plus/camera/ShootingModeMap.java) | Motor puro Java que detecta la generación de One UI (`2.x`–`8+`) y resuelve `ModeDescriptor` con variantes ordenadas de lanzamiento y respaldo (`PRO_PHOTO`, `PRO_VIDEO`, `QR_SCANNER`). |
| [`OneUiAssistantGuide.java`](../app/src/main/java/com/s23plus/camera/OneUiAssistantGuide.java) | Lógica pura del asistente guiado de 4 pasos adaptado por modelo y One UI para fijar *Ajustes para conservar* y *Tecla/Botón lateral (doble toque)* para abrir *Rescue Cam*, con progreso y serialización determinista. |
| [`CameraRecoveryEngine.java`](../app/src/main/java/com/s23plus/camera/CameraRecoveryEngine.java) | Motor puro de detección de retorno rápido/bloqueo HAL (`isSuspectedCrashReturn`, `isCamera2LockupError`, `isCameraErrorMessageLockup`) y planes de recuperación escalonada (`0`..`3`). |
| [`CameraViewerMath.java`](../app/src/main/java/com/s23plus/camera/CameraViewerMath.java) | Lógica pura de visor `Camera2`: estrategia de zoom (`CONTROL_ZOOM_RATIO` en API 30+ vs `SCALER_CROP_REGION`), compensación EV, modos de flash/linterna, temporizador, cuadrícula, apertura variable mecánica (`LENS_APERTURE` $f/1.5 \leftrightarrow f/2.4$), orientación por facing y selección de resolución de video. |
| [`VideoRecordingState.java`](../app/src/main/java/com/s23plus/camera/VideoRecordingState.java) | Máquina de estados pura y sincronizada para grabación MP4 (`IDLE` → `PREPARING` → `RECORDING` → `STOPPING` → `IDLE`), decisión de permiso `RECORD_AUDIO` con degradación limpia a video sin audio, formato de contador y duración mínima válida (`600 ms`). |
| [`DiagnosticProfileCodec.java`](../app/src/main/java/com/s23plus/camera/DiagnosticProfileCodec.java) | Codificador y parser recursivo descendente RFC-8259 en Java puro (sin `org.json`) para exportar/importar perfiles `.json` offline con validación estricta de esquema, límites de tamaño/sensores, claves duplicadas y lista blanca de acciones de Tile/Shortcut. `hasReliableScan` descarta revisiones anteriores a la `2.2.1`. |
| [`OneUiSystemBridge.java`](../app/src/main/java/com/s23plus/camera/OneUiSystemBridge.java) | Puente Android SDK para leer `SEM_PLATFORM_INT`, construir/lanzar variantes de `ShootingModeMap` con respaldo automático y abrir Ajustes de Cámara, Tecla Lateral o App Info. |
| [`SensorHealth.java`](../app/src/main/java/com/s23plus/camera/SensorHealth.java) | Clasificación de salud física (`HEALTHY`, `DAMAGED`, `HAL_PRIVATE`, `UNKNOWN`). |
| [`DiscoveredSensor.java`](../app/src/main/java/com/s23plus/camera/DiscoveredSensor.java) | Ficha descriptiva inmutable de cada sensor detectado (`facing`: `0 = BACK`, `1 = FRONT`). |
| [`SensorScanner.java`](../app/src/main/java/com/s23plus/camera/SensorScanner.java) | Escáner on-device: prueba cada cámara en un hilo y recibe la respuesta en otro (`SensorScannerCallbacks`), con deduplicación de IDs independientes. Cada lente debe abrir (límite de 2 s) y entregar una imagen (límite de 4 s). |
| [`LensProbe.java`](../app/src/main/java/com/s23plus/camera/LensProbe.java) | Resultado de probar una lente, en Java puro: funciona solo si llega una imagen; una cámara ocupada por otra app queda sin revisar. |
| [`RescueActionSpec.java`](../app/src/main/java/com/s23plus/camera/RescueActionSpec.java) | Especificación inmutable de tarjetas de acción y accesos directos (`FRONT_CAMERA`, `REAR_PRO_PHOTO`, `REAR_QR_DIRECT`, `REAR_PRO_VIDEO`). |
| [`SensorSelectionState.java`](../app/src/main/java/com/s23plus/camera/SensorSelectionState.java) | Lógica pura de elegibilidad de sensores sanos, saneamiento de selección y serialización determinista. Tras revisar, vuelve a elegir las lentes que antes no se podían usar (`selectionAfterScan`). |
| [`DynamicUiBuilder.java`](../app/src/main/java/com/s23plus/camera/DynamicUiBuilder.java) | Motor puro que genera tarjetas traseras (incluyendo `REAR_QR_DIRECT` sin accesibilidad), lista frontal activa, lista unificada de sensores públicos operativos para el visor (`getSelectablePublicViewerSensors`) y atajos dinámicos. |
| [`RescuePreferences.java`](../app/src/main/java/com/s23plus/camera/RescuePreferences.java) | Persistencia local en `SharedPreferences` (`camera_rescue_prefs`) para sensores seleccionados, acción del Quick Settings Tile, pasos del Asistente One UI y preferencias del visor universal. |
| [`RescueShortcutManager.java`](../app/src/main/java/com/s23plus/camera/RescueShortcutManager.java) | Publicación de App Shortcuts dinámicos (hasta 4) y solicitud de atajos fijados vía `ShortcutManager`. |
| [`CameraRescueTileService.java`](../app/src/main/java/com/s23plus/camera/CameraRescueTileService.java) | Servicio de Quick Settings Tile (`Rescue Cam`) compatible con Android 10–16+ desde la `v2.2.0` (usa `PendingIntent` en API 34+ y fallback heredado en API 29–33; la `v2.1.0` requiere Android 11+ / `minSdk = 30`). |
| [`UniversalCameraController.java`](../app/src/main/java/com/s23plus/camera/UniversalCameraController.java) | Controlador unificado `Camera2` + `MediaRecorder` para sensores frontales y traseros públicos operativos con zoom, EV, flash/linterna, apertura variable `LENS_APERTURE`, foto JPEG y video MP4 transaccional. |
| [`ViewfinderGridOverlay.java`](../app/src/main/java/com/s23plus/camera/ViewfinderGridOverlay.java) | Superposición ligera de guías de encuadre (`OFF`, `RULE_OF_THIRDS` 3x3 y `CROSSHAIR`) sin asignaciones en `onDraw`. |
| [`MediaStoreSaver.java`](../app/src/main/java/com/s23plus/camera/MediaStoreSaver.java) | Persistencia transaccional en `MediaStore` con `IS_PENDING`: fotografías JPEG en `Pictures/RescueCam` y sesiones de video MP4 (`PendingVideoSession`) en `Movies/RescueCam`. |
| [`MainActivity.java`](../app/src/main/java/com/s23plus/camera/MainActivity.java) | Coordina las tres pantallas (`BottomNavView.Section`), los permisos, el ciclo de vida de la cámara, los intents de atajos y panel rápido, la recuperación y el gesto Volver (`OnBackInvokedCallback` en API 33+). La cámara solo se abre con Cámara visible; una revisión interrumpida al salir de la app se descarta. |
| [`HomeState.java`](../app/src/main/java/com/s23plus/camera/HomeState.java) | Estado puro de Inicio: título, ayuda, lentes, acción principal y secundarias según permiso, fase de la revisión y presencia de la cámara de Samsung (`filterUsableSensors`). |
| [`LensNames.java`](../app/src/main/java/com/s23plus/camera/LensNames.java) | Nombres cortos de cada lente: Principal, Zoom, Gran angular, Frontal, Grupo de lentes. |
| [`FriendlyCopy.java`](../app/src/main/java/com/s23plus/camera/FriendlyCopy.java) | Textos cortos para la persona: acciones, pasos de la guía, errores de cámara y de video. |
| [`PreviewTransform.java`](../app/src/main/java/com/s23plus/camera/PreviewTransform.java) | Cálculo puro del encuadre de la vista previa sin deformarla, con rotación. |
| [`HomeScreen.java`](../app/src/main/java/com/s23plus/camera/HomeScreen.java) | Pantalla Inicio. Usa `LensDiagramView`. |
| [`LensDiagramView.java`](../app/src/main/java/com/s23plus/camera/LensDiagramView.java) | Dibujo de las lentes traseras con su estado. |
| [`CameraScreen.java`](../app/src/main/java/com/s23plus/camera/CameraScreen.java) | Pantalla Cámara: vista previa, disparo, video, zoom, panel y avisos. |
| [`SettingsScreen.java`](../app/src/main/java/com/s23plus/camera/SettingsScreen.java) | Pantalla Ajustes y sus páginas: botón lateral, accesos directos, lentes, copia y privacidad. |
| [`BottomNavView.java`](../app/src/main/java/com/s23plus/camera/BottomNavView.java) | Menú inferior; se bloquea al grabar y al revisar. |
| [`UiKit.java`](../app/src/main/java/com/s23plus/camera/UiKit.java) | Colores de BSCode, tipografía, botones, filas e insets compartidos. |
| [`CameraLensResolver.java`](../app/src/main/java/com/s23plus/camera/CameraLensResolver.java) | Elige qué lente puede abrir la pantalla Cámara y cómo se llama. |
| [`QuickTileCatalog.java`](../app/src/main/java/com/s23plus/camera/QuickTileCatalog.java) | Opciones del panel rápido y atajos según las lentes elegidas. |
| [`ProfileBackupIo.java`](../app/src/main/java/com/s23plus/camera/ProfileBackupIo.java) | Lectura y escritura acotada de la copia `.json` vía SAF. |
| [`TechnicalLog.java`](../app/src/main/java/com/s23plus/camera/TechnicalLog.java) | Últimos avisos técnicos y datos del teléfono para «Detalles técnicos». |
| [`WindowEdgeToEdge.java`](../app/src/main/java/com/s23plus/camera/WindowEdgeToEdge.java) | Barras del sistema transparentes y rotación de pantalla (API 29–36). |
| [`ProjectLinks.java`](../app/src/main/java/com/s23plus/camera/ProjectLinks.java) | Dirección fija para apoyar el proyecto. |
| [`ExternalLinkOpener.java`](../app/src/main/java/com/s23plus/camera/ExternalLinkOpener.java) | Abre enlaces en el navegador. |
