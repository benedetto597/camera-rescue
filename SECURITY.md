# Política de Seguridad y Privacidad (`SECURITY.md`)

> **Aviso de Independencia:** *Rescue Cam: Sensor Recovery (`io.github.benedetto597.rescuecam`) es una herramienta de utilidad independiente sin afiliación ni respaldo de Samsung Electronics Co., Ltd.*

## 1. Principios de diseño seguro (`v2.2.0`)

`Rescue Cam: Sensor Recovery` está diseñada bajo los principios de **Mínimo Privilegio**, **Arquitectura Cero-Accesibilidad** y **Privacidad por Diseño**:

1. **100% offline (sin permiso de red):**
   - `AndroidManifest.xml` **no solicita `android.permission.INTERNET`**, `ACCESS_NETWORK_STATE` ni permisos de ubicación.
   - La app no puede transmitir imágenes, videos, diagnósticos ni telemetría fuera del dispositivo.
   - El botón de apoyo abre una página externa en tu navegador; la app sigue sin permiso de Internet y no envía ningún dato.
2. **Arquitectura cero-accesibilidad (sin `BIND_ACCESSIBILITY_SERVICE` ni overlays):**
   - Opera únicamente mediante APIs estándar de cámara (`Camera2`, `MediaRecorder`) e Intents públicos/nativos de cámara, sin servicios de accesibilidad, sin `TYPE_ACCESSIBILITY_OVERLAY` y sin `SYSTEM_ALERT_WINDOW`.
3. **Cero dependencias de terceros:**
   - El código fuente usa únicamente APIs estándar del Android SDK (`android.hardware.camera2`, `android.media.MediaRecorder`, `android.provider.MediaStore`, `android.service.quicksettings.TileService`). No incluye SDKs analíticos, publicitarios ni rastreadores.
4. **Almacenamiento local (`Scoped Storage` + SAF) y respaldo deshabilitado:**
   - Fotos JPEG en `Pictures/RescueCam` y videos MP4 en `Movies/RescueCam` mediante `MediaStore` con escritura transaccional (`IS_PENDING = 1 -> 0`), sin permisos amplios (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `MANAGE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES` ni `READ_MEDIA_VIDEO`).
   - Exportación e importación `.json` mediante Storage Access Framework (SAF) con parser RFC-8259 estricto y lista blanca de acciones en `DiagnosticProfileCodec`.
   - `android:allowBackup="false"` en `AndroidManifest.xml` para evitar copias automáticas en la nube de las preferencias locales.
5. **Política de firma y publicación:**
   - Todas las publicaciones a partir de `v2.2.0` usan una **clave única permanente**; no se generan claves temporales.
   - Ningún keystore privado (`.jks`, `.keystore`, `.p12`, `.pk8`, `.pem`) ni `keystore.properties` se rastrea en Git (`.gitignore`). En GitHub Actions, la clave se decodifica de forma temporal en `$RUNNER_TEMP` y se elimina en `if: always()`.
   - La publicación se detiene automáticamente si falta cualquier secreto de firma (`scripts/require-signing-env.sh`).
   - La huella SHA-256 pública del certificado permanente vive en [`app/signing-certificate.sha256`](app/signing-certificate.sha256) y cada APK publicada se verifica con [`scripts/verify-apk.sh`](scripts/verify-apk.sh) (firmante único, huella esperada, paquete, versión, `targetSdkVersion = 36`, no depurable y permisos permitidos).
6. **Política de privacidad estática:**
   - Disponible públicamente en [`docs/privacy-policy.html`](docs/privacy-policy.html) y en el diálogo offline dentro de la propia aplicación.

## 2. Cómo reportar una vulnerabilidad

Si encuentras un problema de seguridad, repórtalo de forma privada mediante **GitHub Security Advisories** en este repositorio:

- https://github.com/benedetto597/camera-rescue/security/advisories/new

No se usa correo electrónico personal para reportes. Incluye los pasos para reproducir el problema, la versión afectada y, si aplica, el modelo de dispositivo y versión de Android.
