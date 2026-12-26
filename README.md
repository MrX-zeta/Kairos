# Kairos

App de Android para estudiar con Pomodoro: lleva el tiempo, tus materias, tus exámenes y tus apuntes. En griego, *kairós* es el momento oportuno.

![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white) ![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white) ![Android](https://img.shields.io/badge/Android-9%20o%20posterior-3DDC84?logo=android&logoColor=white) ![Licencia](https://img.shields.io/badge/licencia-MIT-111111)

<p align="center"><img src="docs/readme/estilos.png" alt="El cronómetro en los cuatro estilos de Kairos: Kairos, Cesio, Terminal y Linterna" width="100%"></p>

**[Descargar Kairos 1.1.0](https://github.com/MrX-zeta/Kairos/releases/tag/v1.1.0)** · Gratis, sin anuncios y sin cuenta.

---

## Problema que resuelve

- **El cronómetro del teléfono interrumpe:** hay que abrirlo, pausarlo para descansar y volver a reanudarlo.
- **Al final no queda registro** de cuánto estudiaste ni de qué materia.
- **Los exámenes se avisan en un anuncio** y se pierden entre los demás.
- **Los apuntes quedan en la galería,** lejos del momento de repasar.

---

## Qué hace

- **Cronómetro:** concentración y descanso, con la app cerrada y control desde la notificación.
- **Materias y horario:** cada materia con su color y su símbolo, de lunes a viernes.
- **Exámenes:** aviso 7 días y 1 día antes.
- **Apuntes:** fotos, PDF y PPTX por clase, o en el temario.
- **Preparar repaso:** en tres pasos eliges los apuntes, dices qué sabes y qué te confunde, y cuándo es el examen.
- **Estadísticas:** mapa de calor del mes y horas por materia.
- **Apariencia:** cuatro estilos, doce colores y modo claro u oscuro.
- **Idiomas:** español, inglés, francés, alemán y chino.

<p align="center">
  <img src="docs/readme/apuntes.png" alt="Apuntes: la última clase y todas las materias" width="24%">
  <img src="docs/readme/repaso.png" alt="Preparar repaso: qué sabes y qué te confunde" width="24%">
  <img src="docs/readme/listo.png" alt="Repaso listo para estudiar en la computadora" width="24%">
  <img src="docs/readme/estadisticas.png" alt="Estadísticas del mes" width="24%">
</p>

Kairos acompaña, no califica: no hay rachas, puntos ni metas.

### Con una cuenta de Google (opcional)

- **Classroom:** busca exámenes en los anuncios y propone agregarlos. Solo lee, y nada se guarda sin tu confirmación.
- **Gemini Notebook:** sube tus apuntes a un cuaderno por examen, con una guía y tu plan. En la computadora escribes «Empecemos» y Gemini te ayuda a estudiar con ellos.

> Por ahora, estas dos funciones solo sirven con las cuentas agregadas al proyecto de Google de Kairos. Todo lo demás funciona completo sin ellas.

---

## Instalar

Necesitas Android 9 o posterior.

1. Descarga `Kairos-1.1.0.apk` del [release `v1.1.0`](https://github.com/MrX-zeta/Kairos/releases/tag/v1.1.0) en el teléfono y ábrelo.
2. Si Android lo pide, permite instalar apps desde tu navegador.

Para comprobar la descarga:

- SHA-256 del APK: `d6c9b55b1d900e40c393efa0902b89bafab5c75210b13e442e5b554cc1d7c06e`
- SHA-256 del certificado de firma: `48ced17ebfce8c60da17ff378d4ce85e50dba086298f022ad965a96dbb3d3e91`

---

## Tus datos

- **No hay servidor, analítica ni publicidad.** Todo vive en tu teléfono y, si la usas, en la copia de seguridad de Android. Las fotos y los archivos de tus apuntes no van en esa copia.
- **Internet solo se usa** para Classroom y Gemini Notebook, si conectas una cuenta.
- **Kairos no ve tu contraseña de Google** ni guarda tokens: de eso se encarga Google Play Services.
- **Las fotos pierden su ubicación** y los demás datos de la cámara al guardarse.

Permisos, validaciones y cómo reportar un problema: [docs/SECURITY.md](docs/SECURITY.md).

---

## Cómo está hecha

Un solo módulo, MVVM y flujo unidireccional. Kotlin, Jetpack Compose, Material 3, Room, DataStore y WorkManager.

```mermaid
flowchart LR
    UI[Inicio] -- órdenes --> E[TimerEngine]
    NO[Notificación] -- órdenes --> E
    AL[Alarma exacta] -- fin de fase --> E
    E -- guarda --> S[(DataStore)]
    E -- fase terminada --> R[(Room)]
    E -- estado --> UI
    E -- estado --> NO
```

Código en `app/src/main/java/com/luis/kairos/`:

| Carpeta | Para qué sirve |
|---|---|
| `core/timer` | Motor del cronómetro, servicio y notificación |
| `core/reminders` | Avisos de exámenes y sesiones programadas |
| `core/data` y `core/database` | Repositorios, ajustes y Room |
| `core/notes` y `core/notebook` | Archivos de los apuntes y su subida a Gemini Notebook |
| `core/classroom` y `core/google` | Lectura de anuncios, detección de exámenes y conexiones |
| `core/designsystem` | Estilos, colores, movimiento y componentes |
| `feature/*` | Una carpeta por área de la app |

### Decisiones técnicas

- **La verdad es la hora de fin, no un contador.** El cronómetro termina a tiempo aunque Android cierre la app o el teléfono se reinicie.
- **Nada se sube dos veces.** El nombre de cada apunte se guarda antes de mandarlo; si se corta, primero se busca en el cuaderno.
- **Los exámenes se detectan con reglas simples** en el teléfono: una palabra y una fecha en la misma oración.
- **Sin servidor ni inyección de dependencias con librería.** Las dependencias se arman a mano en `AppContainer`.
- **Un estilo nuevo no toca las pantallas.** Lo que cambia se decide en los componentes de `core/designsystem`.

### Documentación

| Documento | Contenido |
|---|---|
| [PRODUCT.md](docs/PRODUCT.md) | Qué hace y con qué reglas |
| [DESIGN.md](docs/DESIGN.md) | Colores, letra, movimiento y componentes |
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | Paquetes, cronómetro, avisos y conexiones |
| [DATABASE.md](docs/DATABASE.md) | Tablas, índices y migraciones |
| [SECURITY.md](docs/SECURITY.md) | Permisos, secretos y validaciones |
| [TESTING.md](docs/TESTING.md) y [CODE_STYLE.md](docs/CODE_STYLE.md) | Pruebas y estilo de código |
| [publicar.md](docs/publicar.md) | Firmar y publicar una versión |

---

## Desarrollo local

Necesitas Android Studio compatible con AGP 9.5.3 y el Android SDK 37. Gradle descarga el JDK que le hace falta.

```bash
git clone https://github.com/MrX-zeta/Kairos.git
cd Kairos
./gradlew assembleDebug
```

En Windows, usa `.\gradlew.bat`. La compilación de prueba no necesita ninguna llave y trae cuentas falsas de Google para probar Classroom y Gemini Notebook ([cómo usarlas](docs/TESTING.md#google-sin-una-cuenta)).

**Pruebas:** 274 unitarias y 128 instrumentadas.

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew connectedDebugAndroidTest   # con un emulador
```

`connectedDebugAndroidTest` puede borrar los datos de Kairos: no la corras en el teléfono donde usas la app.

---

## Cómo se construyó

El diseño se hizo en Figma. Claude ayudó con el diseño, la arquitectura y las revisiones, y Claude Code escribió el código y sus pruebas. Las ideas, las decisiones y las pruebas en el teléfono son del autor.

---

## Autor

**Brian Luis Ruiz Pérez** · [@MrX-zeta](https://github.com/MrX-zeta)

Proyecto personal, sin fines comerciales. No está afiliado a Google.

**Créditos:** tipografías Inter, Space Grotesk, JetBrains Mono y Big Shoulders Display (SIL OFL); íconos de [Lucide](https://lucide.dev) (ISC). Sus licencias están en [`app/src/main/assets/licenses`](app/src/main/assets/licenses).

**Licencia:** MIT. Ver [LICENSE](LICENSE).
