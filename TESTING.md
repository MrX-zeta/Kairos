# Pruebas de Kairos

## Lo que no puede fallar nunca

1. **El tiempo.** El cronómetro termina a su hora con la app cerrada, la pantalla apagada o el teléfono en reposo.
2. **El registro.** Cada fase se guarda una sola vez, con su duración real.
3. **Los exámenes.** Los avisos llegan 7 días y 1 día antes, también después de reiniciar.
4. **Los datos.** Actualizar la app nunca borra materias, exámenes ni historial.
5. **Sin internet.** Todo funciona en modo avión, salvo Classroom.

Un error en esta lista detiene cualquier otra tarea.

## Qué se prueba

| Qué | Cómo | Casos obligados |
|---|---|---|
| Motor del cronómetro | Unitaria, con reloj falso | Pausar, reanudar, saltar, 4 sesiones y descanso largo, proceso muerto, fin mientras estaba cerrada, cambio de hora, reinicio |
| Recordatorios | Unitaria | Fecha pasada, edición, archivado, cambio de zona, recalcular dos veces |
| Símbolo y color sugeridos | Unitaria | Acentos, mayúsculas, palabra específica contra general, color ocupado, 8 ocupados |
| Prioridad | Unitaria | 0, 7, 8, 21 y 22 días |
| Estadísticas | Unitaria y DAO | Medianoche, mes sin datos, fase saltada, materia borrada |
| Detección de exámenes | Unitaria | Fechas en español, sin año, sin fecha, «examen» que no es aviso |
| Validaciones | Unitaria | Los límites de [SECURITY.md](SECURITY.md) |
| DAO y migraciones | Instrumentada | Cascadas, únicos y cada salto de versión |
| Pantallas | Compose | Acciones principales, estado vacío, error y letra al 200 % |
| Contraste | Unitaria | Los pares de [DESIGN.md](DESIGN.md) en los 6 temas y 8 materias |

No se prueban Compose, Room ni getters. No se persigue un porcentaje de cobertura.

## Reglas

- Cada error corregido deja una prueba que fallaba antes del arreglo.
- Nada de `Thread.sleep` ni de la hora real: se inyecta el reloj.
- Una prueba que falla a veces se arregla o se borra; no se repite hasta que pase.
- No se cambia una prueba solo para que pase sin explicarlo en el reporte.
- El nombre dice qué se espera: `pausar conserva el tiempo restante`.

## Órdenes

En PowerShell. En macOS, Linux o Git Bash, usa `./gradlew`.

```powershell
.\gradlew.bat assembleDebug               # compila
.\gradlew.bat testDebugUnitTest           # pruebas unitarias
.\gradlew.bat lintDebug                   # Android Lint
.\gradlew.bat connectedDebugAndroidTest   # instrumentadas, con teléfono o emulador

# Una sola clase
.\gradlew.bat testDebugUnitTest --tests "com.luis.kairos.core.timer.TimerEngineTest"

# Teléfono en reposo
adb shell dumpsys battery unplug
adb shell dumpsys deviceidle force-idle
adb shell dumpsys deviceidle unforce
adb shell dumpsys battery reset
```

## Emulador

Se usa el emulador `Kairos` (Pixel 7, API 36), abierto **dentro de Android Studio**. Desde la terminal se controla con `adb`; no hace falta abrir otro.

- La lógica se prueba con unitarias. El emulador es para DAO, migraciones y pantallas, al cerrar cada etapa.
- Se corre la clase que corresponde, no toda la suite.
- Un solo agente lo usa a la vez.
- Si se vuelve lento, se sigue este orden: reiniciar `adb`, reiniciar el dispositivo con `adb reboot` y, como último recurso, abrirlo fuera de Android Studio.

`connectedDebugAndroidTest` puede desinstalar la app y borrar sus datos. No se corre en el teléfono donde se usa Kairos a diario.

## Pruebas a mano

En un teléfono real, antes de cada release y cuando la tarea toque esa parte.

**Cronómetro**
- [ ] Sesión de 25 min con la pantalla apagada: avisa a tiempo.
- [ ] Cerrar la app desde recientes: la notificación sigue y sus botones responden.
- [ ] Llamada, otra app en pantalla completa y ahorro de batería.
- [ ] Reiniciar a media sesión.
- [ ] Sonido y vibración con el teléfono en silencio y en No molestar.

**Exámenes**
- [ ] Un examen con aviso cercano llega y abre la pantalla correcta.
- [ ] Reiniciar antes del aviso: también llega.

**Uso general**
- [ ] Modo avión.
- [ ] TalkBack en Inicio, Exámenes y formularios.
- [ ] Letra al 200 % y «Quitar animaciones».
- [ ] Los 5 idiomas sin textos cortados.
- [ ] Android 9 y la versión más nueva disponible.
- [ ] Instalar encima de la versión anterior conserva los datos.

## Está hecho cuando

- [ ] Cumple todo lo que pide `ai/handoff/siguiente.md`.
- [ ] Compilación, pruebas unitarias y lint pasan sin avisos nuevos.
- [ ] La lógica nueva tiene su prueba.
- [ ] Se vio en teléfono o emulador, o el reporte dice que falta.
- [ ] El reporte distingue lo comprobado de lo que no.
