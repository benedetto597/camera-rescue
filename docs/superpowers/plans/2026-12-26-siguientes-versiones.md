# Rescue Cam: lo que sigue después de la v2.2.1

> **Para quien lo ejecute:** usar superpowers:executing-plans, una parte a la vez. Los pasos usan casillas (`- [ ]`).

- **Estado:** planeado el 2026-12-26, sin empezar. Edgar pidió parar aquí.
- **Objetivo:** que otras personas puedan ayudar, que la app hable español e inglés y que llegue a F-Droid.
- **Diseño que implementa:** `docs/superpowers/specs/2026-12-25-open-source-donations-design.md` (4.7, 4.8 y 4.9).
- **Reemplaza** la parte 2 (tareas 8 y 9) de `2026-12-26-v2.2.0-codigo-abierto.md`.

| Parte | Entrega | ¿Cambia la app? | Cuándo |
|---|---|---|---|
| A | Abrir el proyecto a colaborar | No | Lo primero |
| B | `v2.3.0`: español e inglés, y reportar compatibilidad | Sí | Después de A |
| C | F-Droid | No | Desde el 2027-05-12 |
| D | Decisiones de Edgar | No | Inicios de 2027 |

## Reglas para todo el plan

- Sin permiso de Internet, sin dependencias nuevas, sin anuncios y sin costos.
- Ningún número de cuenta, clave ni correo personal en el repo.
- Unir a `main`, publicar, desplegar y etiquetar piden el sí de Edgar cada vez. Se sube solo la etiqueta concreta, nunca `git push --tags`.
- `minSdk = 29`, `applicationId` y clave de firma no cambian.
- Implementa Gemini, revisa Claude. Pruebas dirigidas al iterar y `bash scripts/test.sh` completo una vez por tarea.

## Qué puede salir mal

1. **La app decide leyendo frases en español.** `CameraRecoveryEngine.isCameraErrorMessageLockup` y `FriendlyCopy.cameraError` buscan palabras dentro de los mensajes internos. Si se traducen esos mensajes, deja de detectar bloqueos. Se quedan en español y nunca se muestran tal cual.
2. **Copias guardadas en otro idioma.** El `.json` incluye el nombre técnico del sensor. Una copia hecha en español debe restaurarse igual en un teléfono en inglés, y al revés.
3. **Textos que desaparecen solo en la versión final.** `isShrinkResources` borra los recursos que nadie nombra en el código. Hay que usar `R.string.x`, nunca `getIdentifier`.
4. **Teléfonos en otro idioma.** Portugués o francés deben ver inglés completo, sin mezclas.
5. **Texto más largo y letra al 200 %.** Ningún botón se corta en ninguno de los dos idiomas.

---

## Parte A — abrir el proyecto a colaborar

Rama `feat/colaboracion`. No genera versión nueva.

### A1. Guías y plantillas

**Crear:** `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `.github/ISSUE_TEMPLATE/{compatibilidad,error,config}.yml`, `.github/pull_request_template.md`, `.github/FUNDING.yml`.
**Modificar:** `README.md`, `docs/index.html`, `ProjectLinksTest.java`.

- [ ] `CONTRIBUTING.md`, en español con resumen en inglés: requisitos (JDK 17 y Android SDK 36), `bash scripts/test.sh`, reglas que no se negocian y cómo proponer un modelo nuevo.
- [ ] `CODE_OF_CONDUCT.md`: Contributor Covenant 2.1, con contacto por GitHub y sin correo personal.
- [ ] `compatibilidad.yml`, bilingüe, etiqueta `compatibilidad`. Obligatorios: modelo, versión de Android, versión de One UI, lente que falla y qué funciona (casillas: foto, video, QR y cámara de Rescue Cam). Opcional: adjuntar la copia `.json`, con la lista de lo que contiene.
- [ ] `error.yml`: qué pasó, qué esperabas, pasos y versión. `config.yml`: enlaces a la página y a la política de seguridad.
- [ ] `FUNDING.yml`, una sola entrada: `custom: ["https://benedetto597.github.io/camera-rescue/support.html"]`. F-Droid también la usa para verificar los donativos.
- [ ] En `docs/index.html`, «Cuéntame cómo te fue» abre `issues/new?template=compatibilidad.yml` y «Reportar un problema» abre `issues/new/choose`. Primero la prueba en `ProjectLinksTest`: la dirección exacta y que el archivo de la plantilla existe.
- [ ] Comprobar: `bash scripts/test.sh` pasa y los `.yml` se leen sin error. Ya unido, en GitHub: las plantillas se muestran y aparece «Sponsor».

### A2. Orden en el repo

- [ ] Quitar `dist/camera-rescue-v2.1.0.apk` de Git (con el sí de Edgar). No coincide con la publicada, que sigue en Releases.
- [ ] Poner la página como sitio del repo: `gh repo edit --homepage https://benedetto597.github.io/camera-rescue/` (con el sí de Edgar).
- [ ] Crear la etiqueta `compatibilidad`.
- [ ] **Edgar:** activar «Private vulnerability reporting» en Settings › Security. `SECURITY.md` ya manda ahí y hoy está apagado.

---

## Parte B — v2.3.0: dos idiomas

Rama `feat/idiomas-2.3.0`, `versionCode = 10`.

**Cómo está hoy:** no existe `strings.xml`. Los textos viven dentro de las clases y unas 116 comprobaciones de las pruebas comparan frases en español.

**Cómo queda:** las clases puras devuelven un identificador y sus datos; solo la capa de Android los convierte en texto. Así las pruebas siguen corriendo sin Android.

| Pieza | Tipo | Qué hace |
|---|---|---|
| `TextId` | enum puro | Un valor por texto visible. Su recurso es `name().toLowerCase(Locale.ROOT)` |
| `UiMessage` | clase pura inmutable, con `equals` | `static UiMessage of(TextId id, Object... args)`; un argumento puede ser otro `UiMessage` |
| `Texts` | clase de Android | `static String get(Context context, UiMessage message)`, con un `switch` explícito a `R.string.*` |
| `res/values/strings.xml` | recurso | Inglés, para cualquier idioma que no sea español |
| `res/values-es/strings.xml` | recurso | Español, idéntico al de la `v2.2.1` |

**Decisiones:** no hay selector de idioma dentro de la app; se usa el del teléfono y, desde Android 13, el de Ajustes por aplicación (`localeConfig`). No se traducen la copia `.json`, el registro técnico ni el contenido de «Detalles técnicos».

### B1. Base de textos

- [ ] Prueba `StringsParityTest` (pura; lee los archivos como texto): cada `TextId` existe en los dos `strings.xml` y en el `switch` de `Texts.java`; los dos idiomas usan los mismos marcadores (`%1$d`, `%1$s`); no sobra ninguna clave.
- [ ] Ver que falla, crear `TextId`, `UiMessage`, `Texts` y los dos archivos, y ver que pasa.
- [ ] `res/xml/locales_config.xml` con `en` y `es`, enlazado en el manifiesto.

### B2. Clases puras

- [ ] `HomeState`, `LensNames`, `FriendlyCopy`, `OneUiAssistantGuide` y los textos visibles de `CameraRecoveryEngine` devuelven `UiMessage`. Sus pruebas pasan a comparar identificadores, sin perder ningún caso.
- [ ] Prueba nueva: los mensajes internos que hoy disparan la recuperación la siguen disparando (riesgo 1).
- [ ] Prueba nueva en `DiagnosticProfileCodecTest`: una copia de la `v2.2.1` se restaura igual (riesgo 2).

### B3. Pantallas

- [ ] `HomeScreen`, `CameraScreen`, `SettingsScreen`, `BottomNavView`, `ExternalLinkOpener`, los avisos de `MainActivity`, los atajos, el panel rápido y las etiquetas de TalkBack usan `Texts`.
- [ ] El botón de apoyo abre `support.html?lang=es` o `?lang=en` según el idioma de la app. `ProjectLinksTest` comprueba las dos.
- [ ] Prueba: ninguna de esas clases contiene letras acentuadas ni `¿¡«` dentro de comillas, salvo en `technicalLog.record(...)`.

### B4. Reportar compatibilidad

- [ ] En Ajustes › Copia del diagnóstico, fila «Contar cómo te fue» con ayuda «Se abre GitHub; necesitas una cuenta.» Abre `ProjectLinks.COMPATIBILITY_REPORT_URL` = `https://github.com/benedetto597/camera-rescue/issues/new?template=compatibilidad.yml`.
- [ ] Prueba: dirección exacta y sin más parámetros. El modelo del teléfono no viaja en ella.

### B5. Ficha y página

- [ ] `fastlane/metadata/android/{en-US,es-ES}`: `title.txt` (30 caracteres), `short_description.txt` (80), `full_description.txt`, `changelogs/10.txt` (500) y capturas de Inicio, Cámara y Ajustes. La descripción dice que necesita la cámara de Samsung y que solo está comprobada en el S23+.
- [ ] La página en inglés usa la captura en inglés y pierde «The app is in Spanish for now». `README.md` y `docs/ROADMAP.md`, igual.
- [ ] `docs/releases/v2.3.0.md`.

### B6. Comprobar y publicar

- [ ] Emulador en inglés, español y portugués, con letra normal y al 200 %: las tres pantallas, sin cortes ni mezcla de idiomas. Cambiar el idioma con la app abierta no la cierra.
- [ ] APK final compilada por la CI (con R8): todos los textos aparecen (riesgo 3).
- [ ] **Edgar, S23+:** actualizar encima de la `v2.2.1`, conservar los ajustes y tomar foto y video en los dos idiomas.
- [ ] Con su sí: unir, etiqueta `v2.3.0` y `verify-apk.sh` sobre la APK descargada.

---

## Parte C — F-Droid

Solicitar desde el **2027-05-12**. La política pide 6 meses de desarrollo público, salvo que la app ya demuestre tener usuarios. Volver a leerla antes de empezar.

**Decisión: compilación reproducible con nuestra firma.** Si F-Droid firma con su clave, quien instale desde GitHub no podrá actualizar desde F-Droid sin desinstalar, justo el problema de la `v2.1.0`. Con `Binaries` y `AllowedAPKSigningKeys`, F-Droid publica nuestra misma APK.

- [ ] **C1.** Compilar dos veces la misma etiqueta en máquinas limpias, sin firmar, y comparar. Si difieren, corregir antes de seguir. Puede hacerse en cualquier momento.
- [ ] **C2.** Preparar `metadata/io.github.benedetto597.rescuecam.yml` para `fdroiddata`: licencia MIT, `Binaries` apuntando a GitHub Releases, `AllowedAPKSigningKeys` igual a `app/signing-certificate.sha256`, y la dependencia de la cámara de Samsung declarada.
- [ ] **C3.** `fdroid lint` y `fdroid build` en local, sin errores.
- [ ] **C4 (Edgar):** cuenta gratuita en GitLab y enviar la solicitud, diciendo que la app se hizo con ayuda de IA y revisión humana.

**Sin verificar:** si F-Droid pondrá un aviso por depender de la cámara de Samsung y si para entonces tendrá una regla sobre IA.

---

## Parte D — decisiones de Edgar

| Decisión | Fecha | Recomendación |
|---|---|---|
| Registrarse como desarrollador ante Google (25 USD, una vez, con identidad) | Antes del lanzamiento mundial de 2027 | No pagar por ahora, como se decidió. Si la gente deja de instalarla por la espera de un día, reconsiderarlo: es el único gasto que lo evita |
| Galaxy Store | Cuando quiera | Ver si acepta vendedores de Honduras sin costo. Por público, es la tienda que más conviene |
| Uptodown | Después de la `v2.3.0` | Revisar sus requisitos con la ficha en dos idiomas ya lista |

---

## Quién hace qué y en qué orden

1. **Claude junto a Gemini:** A1, B1 a B5, C1 y C2.
2. **Solo Claude:** A2, B6 en emulador y revisión de cada parte.
3. **Claude usando Chrome:** revisar requisitos de Galaxy Store y Uptodown.
4. **Solo Edgar:** el ajuste de seguridad de A2, la prueba en el S23+, C4, la parte D y el sí a cada unión y publicación.

**Orden:** A1 → A2 → B1 → B2 → B3 → B4 → B5 → B6 → C1 → C2 → C3 → C4. La parte D no bloquea nada.

**Siguiente paso exacto:** crear `feat/colaboracion` desde `main` y empezar A1.
