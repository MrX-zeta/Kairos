# Pruebas de Kairos

## Lo que no puede fallar nunca

1. **El tiempo.** El cronómetro termina a su hora con la app cerrada, la pantalla apagada o el teléfono en reposo.
2. **El registro.** Cada fase se guarda una sola vez, con su duración real.
3. **Los exámenes.** Los avisos llegan 7 días y 1 día antes, también después de reiniciar.
4. **Los datos.** Actualizar la app nunca borra materias, exámenes ni historial.
5. **Sin internet.** Todo funciona en modo avión, salvo lo que habla con Google.

Un error en esta lista detiene cualquier otra tarea.

## Qué se prueba

| Qué | Cómo | Casos obligados |
|---|---|---|
| Motor del cronómetro | Unitaria, con reloj falso | Pausar, reanudar, saltar, 4 sesiones y descanso largo, proceso muerto, fin mientras estaba cerrada, cambio de hora, reinicio |
| Recordatorios | Unitaria | Fecha pasada, edición, archivado, cambio de zona, recalcular dos veces |
| Horario | Unitaria y Compose | Volver otro día abre en hoy desde el primer cuadro, cruce con otra materia, cruce de antes, clases que se tocan |
| Nombres en Terminal | Unitaria | Una y dos oraciones, nombre al inicio, sigla, alemán, comillas |
| Símbolo y color sugeridos | Unitaria | Acentos, mayúsculas, palabra específica contra general, color ocupado, 8 ocupados |
| Prioridad | Unitaria | 0, 7, 8, 21 y 22 días |
| Estadísticas | Unitaria y DAO | Medianoche, mes sin datos, fase saltada, materia borrada |
| Detección de exámenes | Unitaria | Fechas en español, sin año, sin fecha, «examen» que no es aviso |
| Conexión y revisión de Classroom | Unitaria, con cliente falso | Permiso vencido, sin internet, curso sin permiso, anuncio repetido, editado o ya decidido, desconectar a la mitad |
| Preparar repaso | Unitaria y DAO | Sin apuntes, con y sin examen, borrador usado otro día, borradores de una versión anterior, plan sin cambios, mover la sesión en lugar de sumar otra |
| Subida al cuaderno | Instrumentada, con cliente falso | Corte a la mitad, sin respuesta, fuente quitada, cuaderno lleno, el plan al final y una sola vez |
| Dos cuentas de Google | Unitaria, con cliente falso | Cada una con su cuenta, la misma en las dos, conexión vieja sin cuenta, cuenta que no sirve |
| Lectura de Google | Instrumentada, sin red | Páginas, campos vacíos, respuesta enorme o mal formada, causa del error |
| Validaciones | Unitaria | Los límites de [SECURITY.md](SECURITY.md) |
| DAO y migraciones | Instrumentada | Cascadas, únicos y cada salto de versión |
| Pantallas | Compose | Acciones principales, estado vacío, error y letra al 200 % |
| Contraste | Unitaria | Los pares de [DESIGN.md](DESIGN.md) en todos los temas que ya están en la app, en claro y en oscuro, y 8 materias |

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

Se usa el emulador `Pixel_7` (API 36), abierto **dentro de Android Studio**. Desde la terminal se controla con `adb`; no hace falta abrir otro.

- La lógica se prueba con unitarias. El emulador es para DAO, migraciones y pantallas, al cerrar cada etapa.
- Se corre la clase que corresponde, no toda la suite.
- Un solo agente lo usa a la vez.
- Si se vuelve lento, se sigue este orden: reiniciar `adb`, reiniciar el dispositivo con `adb reboot` y, como último recurso, abrirlo fuera de Android Studio.

### Google sin una cuenta

La compilación de prueba trae dos cuentas falsas, «escuela» y «personal», que se manejan con `adb`. Al cambiar entre las falsas y las reales hay que cerrar la app.

```powershell
$r = "com.luis.kairos/.DebugGoogleReceiver"
adb shell am broadcast -n $r --es do on              # «off» vuelve a Google
adb shell am broadcast -n $r --es do mode --es mode offline   # ok, noplay, blocked, off, expired, unopened, down o slow
adb shell am broadcast -n $r --es do mode --es use NOTEBOOK --es mode offline   # lo mismo para los cuadernos; además, broken (no lee el archivo) y cut (llega, pero sin respuesta)
adb shell am broadcast -n $r --es do fill --ei count 46   # llena los cuadernos
adb shell am broadcast -n $r --es do remove --ei count 2  # quita las dos últimas fuentes; «forget» borra los cuadernos
adb shell am broadcast -n $r --es do revoke          # como si Google cerrara las conexiones
adb shell "am broadcast -n $r --es do announce --es course c5 --es id a1 --es text 'Examen el 8 de enero' --ei ago 1"
```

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

**Classroom**, con la cuenta escolar
- [ ] Conectar, elegir materias y encontrar un examen de un anuncio.
- [ ] Reconectar mueve la fecha 7 días; pasados los 7 días, avisa y se puede volver a entrar.
- [ ] Desconectar conserva materias y exámenes, y quita a Kairos de la cuenta de Google.

**Gemini Notebook**, con la cuenta personal
- [ ] Conectar con Classroom ya conectado: los dos siguen conectados.
- [ ] Desconectar uno no toca al otro.
- [ ] Guardar fotos, un PDF y un PPTX: aparecen una sola vez en el cuaderno, con su nombre.
- [ ] Cerrar la app a media subida, o quitar el internet: termina sola al volver, y la línea sigue donde iba.
- [ ] Quitar en Gemini Notebook una fuente subida hace más de 2 minutos y volver a Kairos: se marca y «Volver a subir» la regresa una sola vez.
- [ ] Un PDF con contraseña dice por qué no se pudo leer.
- [ ] «Preparar repaso» deja «Cómo estudiar» y «Mi plan» en el cuaderno. En la computadora, «Empecemos» hace que Gemini tome el plan más reciente y siga la guía.
- [ ] Dos repasos distintos el mismo día dejan dos planes; uno igual no se sube otra vez.
- [ ] «Avisarme para estudiar» llega a su hora, y «Estudiar ahora» inicia la sesión y abre el cuaderno.

**Horario**
- [ ] Dejar elegido otro día, volver al día siguiente: abre en hoy sin que el indicador se mueva.

**Uso general**
- [ ] Modo avión.
- [ ] TalkBack en Inicio, Exámenes, Apuntes y formularios.
- [ ] Con unas 200 fotos en una materia, Apuntes se desplaza sin tirones.
- [ ] Letra al 200 % y «Quitar animaciones».
- [ ] Los 5 idiomas sin textos cortados.
- [ ] Android 9 y la versión más nueva disponible.
- [ ] Instalar encima de la versión anterior conserva los datos: materias, exámenes, apuntes, cuadernos y borradores.

## Está hecho cuando

- [ ] Cumple todo lo que pide la tarea.
- [ ] Compilación, pruebas unitarias y lint pasan sin avisos nuevos.
- [ ] La lógica nueva tiene su prueba.
- [ ] Se vio en teléfono o emulador, o el reporte dice que falta.
- [ ] El reporte distingue lo comprobado de lo que no.
