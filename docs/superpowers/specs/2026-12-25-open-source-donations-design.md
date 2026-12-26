# Rescue Cam abierta, por APK y con donativos — diseño

- **Fecha:** 2026-12-25
- **Estado:** aprobado por Edgar el 2026-12-26
- **Punto de partida:** `main` en `8b9f84d`, con la auditoría unida y `v2.2.0` preparada en el código, sin etiqueta ni Release.

## 1. Intención

Rescue Cam deja de apuntar a Google Play. Pasa a ser una app gratuita y de código abierto que cualquiera instala por APK, o desde tiendas que no cobren, para recuperar la cámara de un Galaxy con un sensor dañado. Quien quiera puede donar por Ko-fi, PayPal o transferencia bancaria en Honduras.

**Objetivos**

1. Que una persona sin conocimientos técnicos entienda si la app le sirve, la instale y la actualice sin perder nada.
2. Que donar sea fácil y no estorbe nunca.
3. Que el proyecto cueste $0.
4. Que otra persona pueda compilar, revisar y colaborar.

**Fuera de alcance:** cobros dentro de la app, anuncios, analítica, permiso de Internet, actualizador propio, pagar el registro de Google, unir el código con BSCode.

**Sería un fracaso aunque funcione si:** la app insiste con los donativos, promete modelos que nadie comprobó, o los números de cuenta terminan en un repo público.

## 2. Enfoques considerados

| Enfoque | A favor | En contra |
|---|---|---|
| **A. Repo aparte, marca BSCode, una página de donativos (elegido por Edgar)** | Los datos bancarios siguen fuera de Git; se cambian en un solo lugar | Un cambio pequeño en BSCode Gifts; no se sabe de qué app vino cada donativo, salvo que el donante lo escriba |
| B. Todo separado | Independencia total | Las cuentas quedarían en el repo público de Rescue Cam |
| C. Unir todo en BSCode | Una sola casa | Mezcla Android con una web privada; F-Droid necesita el código abierto en su propio repo |

## 3. Situación comprobada (2026-12-25)

- **La APK `v2.1.0` publicada está firmada con una clave temporal que ya no existe** (certificado `24a056b0…a184`). El registro de esa publicación lo dice: `[CI-EPHEMERAL-SIGN]`. La clave permanente (`F1:8C:AE:76…DB:17`) se configuró cuatro días después. Consecuencia: ninguna versión futura puede instalarse encima de `v2.1.0`; hay que desinstalarla antes. Afecta a poca gente: esa APK tenía 4 descargas al revisarla.
- El flujo de publicación sigue creando una clave temporal si falta un secreto, lleva la versión escrita a mano y sube todo lo que haya en `dist/`.
- La app no tiene permiso de Internet. Abrir el navegador no lo necesita.
- Los textos están escritos en español dentro de 13 clases; no hay archivos de textos.
- BSCode Gifts ya muestra Ko-fi, PayPal y tres cuentas (BAC, Ficohsa, Banco Atlántida) desde una configuración que no está en Git. Hoy solo aparecen dentro de sus pantallas de regalos; no hay una página propia de donativos.
- Solo hay un modelo comprobado en un teléfono real: el Galaxy S23+ (`SM-S916U1`).
- La auditoría ya bajó el mínimo a Android 10, sacó de Git cinco APK viejos (queda `camera-rescue-v2.1.0.apk`, que no coincide con la publicada) y creó la portada del sitio. No verificó la compilación con Gradle en esta PC.

## 4. Diseño

### 4.1 Página de donativos (repo `bscode-gifts`)

Ruta nueva: `/apoyar`. Usa el panel de donativos y la configuración que ya existen.

```text
  BSCode
  Apoya Rescue Cam
  La app es gratis y de código abierto. Si te sirvió,
  cualquier aporte ayuda a mantenerla.

  [ Apoyar en Ko-fi ]   [ Donar con PayPal ]

  ▸ Transferencia en Honduras
      Titular: …
      BAC              ••••  [copiar]
      Ficohsa          ••••  [copiar]
      Banco Atlántida  ••••  [copiar]

  Donar es voluntario: no compra nada, no da
  ventajas y no es reembolsable.
```

- `?app=rescue-cam` cambia el título y el texto. Sin valor, o con uno desconocido, muestra "Apoya los proyectos de BSCode". El valor recibido nunca se imprime en la página.
- `?lang=en` la muestra en inglés; por defecto, español. El resto del sitio sigue solo en español.
- Si la configuración no carga, muestra un error con botón de reintentar, nunca una página vacía.
- `noindex`: los números no deben salir en buscadores.
- Las pantallas de regalos no cambian.

### 4.2 Dirección fija de donativos (repo `camera-rescue`)

La app abre `https://benedetto597.github.io/camera-rescue/support.html?lang=es|en`, que redirige a `/apoyar?app=rescue-cam`. Si BSCode cambia de dirección, se edita ese archivo y las APK ya instaladas siguen funcionando. La página incluye un enlace visible por idioma por si la redirección falla, y no contiene cuentas. Mientras la app esté solo en español, abre siempre `lang=es`.

### 4.3 En la app

- Una tarjeta "Apoyar el proyecto" al final de la pantalla, antes de la de privacidad: una frase, el botón y "Una app de BSCode".
- Sin ventanas emergentes, avisos, contadores ni recordatorios. Ninguna función depende de donar.
- Si no hay navegador, muestra la dirección con un botón para copiarla.
- La tarjeta y la política de privacidad aclaran que el botón abre el navegador y que la app no envía nada.
- El nombre "Rescue Cam: Sensor Recovery" y el identificador `io.github.benedetto597.rescuecam` se mantienen.

### 4.4 Firma y publicación

- **La publicación se detiene si falta cualquier secreto de firma.** Se elimina la clave temporal.
- Después de firmar, compara la huella del certificado con la permanente, que es pública, y se detiene si no coincide.
- La versión sale de un solo lugar (`app/build.gradle.kts`) y debe coincidir con la etiqueta.
- Se compila con Gradle, igual que lo hará F-Droid.
- Cada Release lleva solo su APK y su `.sha256`.
- En cada cambio propuesto corren pruebas, lint y compilación. En repos públicos, GitHub no cobra esos minutos.
- La primera versión es `v2.2.0` (`versionCode 8`). Sus notas y el sitio avisan: quien tenga `v2.1.0` debe exportar su perfil, desinstalar e instalar de nuevo. Sus fotos y videos no se borran.

### 4.5 Limpieza de Google Play

- **Se quitan:** el flujo y el script del AAB, la guía de preparación, el kit de la ficha y el generador de gráficos de Play, y el bloque `bundle` de Gradle.
- **Se conserva con otro nombre:** la revisión que impide agregar Internet, accesibilidad u otros permisos. `PlayStoreCompliancePolicy` pasa a llamarse `PrivacyPolicyGuard`, sin las reglas propias de la tienda. El resumen de privacidad y el aviso legal que muestra la app también se conservan.
- **Se saca de Git:** el último APK de `dist/`, con el sí de Edgar.
- **Se mueven:** el icono y la imagen de portada, a la ficha de tiendas (4.7).
- **Se actualizan:** README, SECURITY, ROADMAP, arquitectura y política de privacidad.
- Los planes viejos en `docs/superpowers/` quedan como historial.

### 4.6 Sitio del proyecto

Se amplía la portada que creó la auditoría, en español e inglés, en este orden:

1. Qué arregla, con el síntoma que ve la gente: "Aviso: error de cámara".
2. Descargar.
3. Cómo instalar, paso a paso: permiso para instalar apps, Bloqueador automático de Samsung y verificación de Google desde 2027.
4. Modelos, en tres estados: comprobado, esperado sin comprobar, no funciona. Hoy solo el S23+ es "comprobado".
5. Cómo actualizar con Obtainium y cómo comprobar la huella de la firma.
6. Apoyar, reportar un problema, código fuente y privacidad.

### 4.7 Tiendas

| Canal | Decisión |
|---|---|
| GitHub Releases + Obtainium | Desde `v2.2.0` |
| F-Droid | Preparar ya; solicitar desde el 2027-05-12, cuando el repo cumpla los 6 meses públicos que piden. Declarar la dependencia de la cámara de Samsung |
| Galaxy Store | Edgar revisa si acepta vendedores de Honduras sin costo. Si sí, se diseña aparte |
| Uptodown | Revisar requisitos en su portal antes de decidir |
| IzzyOnDroid | No: rechaza apps hechas con IA y no se va a ocultar |
| Google Play | No |

La ficha (`fastlane/metadata/android/es-ES` y `en-US`) lleva título, descripciones, icono, capturas y novedades.

**Verificación de Google.** Desde 2027, instalar una app de un desarrollador no registrado en un Android certificado pedirá activar una vez un permiso avanzado, con un día de espera. Registrarse cuesta $25; la cuenta gratuita cubre 50 dispositivos. Decisión: no pagar y explicarlo en el sitio. Se revisa a inicios de 2027.

### 4.8 Colaboración

- `CONTRIBUTING.md`, código de conducta y plantillas para errores y compatibilidad.
- El reporte de compatibilidad pide modelo, versión de Android y One UI, qué lente falla y qué modos funcionan. La app ya exporta un perfil que la persona puede adjuntar; un botón abre el formulario en el navegador.
- `FUNDING.yml` apunta a la dirección fija de donativos.
- El README dice que el código se escribió con ayuda de IA y con revisión humana.
- Licencia: sigue MIT.

### 4.9 Idiomas

Inglés como respaldo y español para teléfonos en español. Los textos salen de las clases a archivos de recursos. Las clases de lógica pura devuelven identificadores, no frases, para seguir probándose sin Android. El perfil exportado no se traduce.

## 5. Entregas

Cada una se une por separado y se puede usar sola.

| # | Entrega | Repo | Depende de |
|---|---|---|---|
| 1 | Página `/apoyar` | `bscode-gifts` | Que se cierre el trabajo en curso en ese repo |
| 2 | `v2.2.0`: firma, publicación, limpieza, tarjeta de apoyo, dirección fija y portada | `camera-rescue` | 1 y la auditoría unida |
| 3 | Colaboración y reportes | `camera-rescue` | 2 |
| 4 | `v2.3.0`: dos idiomas y ficha para F-Droid | `camera-rescue` | 2 |

La firma va antes que los idiomas porque cada descarga nueva de `v2.1.0` es una persona más que tendrá que reinstalar.

## 6. Cómo se comprueba

- **Donativos:** pruebas de `/apoyar` con app conocida, desconocida y ausente, en los dos idiomas y con la configuración caída. Búsqueda en `camera-rescue` para confirmar que no hay números de cuenta.
- **App:** pruebas actuales, lint y la revisión de permisos: Internet sigue prohibido.
- **Publicación:** un ensayo sin secretos debe fallar. En la APK final, la huella coincide con la permanente. Una segunda APK con la misma clave se instala encima de la primera.
- **Sitio:** enlaces vivos y lectura en móvil, en claro y oscuro.
- **Teléfono real (Edgar, S23+):** instalar siguiendo solo la guía, tomar foto y video, abrir donativos.

## 7. Lo que solo puede hacer Edgar

1. Guardar dos copias de la clave de firma y su contraseña en lugares distintos. Sin ella no hay más actualizaciones.
2. Probar `v2.2.0` en el S23+ y tomar las capturas.
3. Dar el sí a cada unión, publicación y despliegue.
4. Crear las cuentas de tienda, si alguna resulta gratuita.

## 8. Decisiones tomadas en este documento, por confirmar

- Dirección fija intermedia en lugar de abrir BSCode directamente.
- Mantener el identificador actual de la app.
- `v2.2.0` sale solo en español; el inglés llega en `v2.3.0`.
- Declarar en el README la ayuda de IA.
- Ocultar `/apoyar` de los buscadores.

## 9. Sin verificar

- Que Galaxy Store acepte vendedores de Honduras, y los requisitos de Uptodown.
- Los textos exactos del Bloqueador automático en cada versión de One UI.
- La compilación con Gradle después de los cambios de la auditoría.
- Si F-Droid pondrá el aviso de dependencia no libre, y si tendrá una regla sobre IA para 2027.

## Fuentes

- [Verificación de desarrolladores de Android](https://developer.android.com/developer-verification/guides/faq)
- [Política de inclusión de F-Droid](https://f-droid.org/en/docs/Inclusion_Policy/)
- [Política de IzzyOnDroid](https://izzyondroid.org/docs/general/AppInclusionPolicy/)
- [Registro en Galaxy Store](https://developer.samsung.com/galaxy-store/prepare.html)
