# Rediseño de la interfaz de Rescue Cam

- **Estado:** pendiente de aprobación de Edgar
- **Pedido:** seguir las reglas de diseño de BSCode Gifts y la marca de BSCode Studio; que quede moderna, amigable, intuitiva y sin mucho texto.
- **Sale en:** `v2.2.0`. Añade las tareas 4A y 4B al plan `2026-12-26-v2.2.0-codigo-abierto.md`.

## 1. Por qué

La app es hoy una sola página con nueve tarjetas y unos veinte botones. Usa palabras como "ShootingMode 3", "ISP nativo" o "ID 56". Quien llega con la cámara dañada quiere dos cosas: saber qué sirve y tomar una foto.

## 2. Reglas

1. **Una acción principal por pantalla**, en azul.
2. **El color significa algo:** azul, acción; verde, sirve; naranja, atención. Siempre junto a una palabra.
3. **Títulos de hasta 5 palabras y ayudas de una línea.** Sin mayúsculas sostenidas, sin emojis como iconos y sin términos técnicos fuera de "Detalles técnicos".
4. **Nada técnico se pierde:** se mueve a "Detalles técnicos".
5. Botones de 48 dp o más, contraste AA, texto del sistema hasta 200 % sin cortes y TalkBack con etiquetas claras.

| Uso | Color |
|---|---|
| Fondo / superficie / botón secundario | `#0D1117` / `#161B22` / `#1C232C` |
| Línea | `#30363D` |
| Texto / texto secundario | `#E6EDF3` / `#9AA4AF` |
| Acción principal, con texto blanco | `#1F6FEB` |
| Icono o enlace azul, sobre `#132A4D` | `#8BB8FA` |
| Sirve, sobre `#12301B` | `#3FB950` |
| Atención, sobre `#3A2415` | `#F0883E` |
| Grabando | `#F85149` |

La letra es la del sistema, para no añadir archivos ni dependencias. Los iconos son vectores propios de 24 dp y trazo de 2.

## 3. Pantallas

Barra inferior con tres secciones: **Inicio**, **Cámara** y **Ajustes**. Volver lleva a Inicio y, desde Inicio, sale de la app.

### Inicio
- Nombre de la app y modelo del teléfono.
- **Dibujo de las lentes traseras:** un círculo por lente, con su nombre y estado. Es un esquema, no la posición real. Con más de cuatro lentes, la lista se desplaza con la página.
- Sin revisar: "Veamos qué lentes sirven", "Probamos cada una. Tarda unos segundos y no guarda fotos." y **Revisar mi cámara**.
- Revisando: el círculo activo avanza y el botón dice "Revisando…".
- Revisada: "2 de 3 lentes funcionan", **Tomar foto**, "Grabar video", "Leer un QR" y la fila "Destrabar la cámara".
- Casos distintos:

| Caso | Título | Acción principal |
|---|---|---|
| Todas sirven | Tus 3 lentes funcionan | Tomar foto |
| Ninguna trasera sirve | Ninguna lente trasera responde | Usar la cámara frontal |
| Falta el permiso de cámara | Necesitamos permiso para la cámara | Dar permiso |
| La revisión falla | No pudimos terminar la revisión | Intentar de nuevo |
| Sin la cámara de Samsung | (el que corresponda) | Abrir la cámara de Rescue Cam |

### Cámara
- La imagen ocupa la pantalla. Abajo: cambiar de lente, disparar y grabar. Sobre ellos, el zoom.
- Arriba: flash, temporizador y un botón que abre exposición, cuadrícula y apertura.
- Lo que el lente no permite no se muestra. La cámara se abre solo en esta sección y se cierra al salir.
- Mientras graba, se bloquean la barra inferior y el cambio de lente, y se ve el tiempo.

### Ajustes
| Grupo | Fila | Qué abre |
|---|---|---|
| Abrir más rápido | Botón lateral | El asistente actual, paso a paso |
| | Accesos directos | Atajo en inicio y función del panel rápido |
| Tu teléfono | Lentes | Elegir lentes, revisar otra vez y detalles técnicos |
| | Copia del diagnóstico | Guardar o restaurar el `.json` |
| El proyecto | Apoyar el proyecto | El navegador |
| | Privacidad | Resumen, política completa y aviso legal |

Al pie: versión, "Una app de BSCode" e "independiente de Samsung".

## 4. Enfoques

- **A. Cambiar solo colores y textos:** rápido, pero siguen las nueve tarjetas y los veinte botones.
- **B. Tres secciones en la misma actividad (elegido):** reutiliza el motor, los atajos y las preferencias; cambia solo cómo se presentan. Sin dependencias nuevas.
- **C. Rehacer con Jetpack Compose:** más moderno por dentro, pero añade dependencias, engorda la APK y obliga a probar todo de nuevo.

## 5. Cómo se construye

- `HomeState` (clase pura y probada): a partir de las lentes y sus estados devuelve título, ayuda, acción principal y filas. Todos los casos de la tabla de Inicio tienen prueba.
- `LensNames` (clase pura y probada): convierte cada sensor en "Principal", "Zoom", "Gran angular", "Frontal" o "Lente N".
- `UiKit`: colores, medidas, botones y filas en un solo lugar. `LensDiagramView` dibuja los círculos.
- `HomeScreen`, `CameraScreen` y `SettingsScreen` separan `MainActivity`, que conserva permisos, ciclo de vida y navegación.
- Los atajos, el panel rápido y los perfiles guardados siguen funcionando igual.

## 6. Fuera de alcance

Modo claro, tabletas con diseño propio, animaciones decorativas, inglés (llega en `v2.3.0`) y cambios en cómo se detectan o abren las lentes.

## 7. Cómo se comprueba

- Pruebas de `HomeState` y `LensNames`, más las 11 suites actuales.
- Capturas en emulador a 360 y 412 dp, con texto al 100 % y al 200 %.
- En el S23+ de Edgar: cada botón, girar el teléfono, llamada durante una grabación, atajos y panel rápido.
