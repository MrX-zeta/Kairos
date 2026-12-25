# Arquitectura de Kairos

App Android de un solo módulo (`:app`), con MVVM y flujo unidireccional: el estado baja de las ViewModel a las pantallas y los eventos suben como llamadas. No hay servidor.

> Describe la arquitectura objetivo. Cada parte se construye en su tarea.

## Tecnologías

| Para | Se usa |
|---|---|
| Interfaz | Jetpack Compose y Material 3 |
| Navegación | Navigation Compose |
| Datos | Room y DataStore |
| Cronómetro | Servicio en primer plano y alarmas exactas |
| Recordatorios | AlarmManager |
| Revisión de Classroom y subida de apuntes | WorkManager |
| Dependencias | A mano, con `AppContainer` |

## Paquetes

Código en `app/src/main/java/com/luis/kairos/`.

| Paquete | Responsabilidad |
|---|---|
| `core/designsystem` | Temas, tipografía, formas, movimiento y componentes reutilizables |
| `core/database` | Room: entidades, DAO y migraciones |
| `core/data` | Repositorios, ajustes, lo que se guarda de un repaso y sugerencia de símbolo y color |
| `core/timer` | Motor del cronómetro, servicio y notificación |
| `core/reminders` | Avisos de exámenes y sesiones programadas |
| `core/google` | Cuentas de Google: permiso, conexión y lectura por internet |
| `core/classroom` | Lectura de Classroom y detección de exámenes |
| `core/notes` | Fotos y archivos de los apuntes: copia, revisión y limpieza |
| `core/notebook` | Gemini Notebook, donde viven los cuadernos, y el texto de «Mi plan» |
| `navigation` | Rutas y barra inferior |
| `feature/*` | `home`, `sessions`, `notes`, `exams`, `search`, `stats`, `settings` y `onboarding` |

## Dependencias entre capas

```mermaid
flowchart TD
    N[navigation] --> F["feature/*"]
    F --> C["core/data y core/timer"]
    F --> D[core/designsystem]
    C --> B[core/database]
    R[core/reminders] --> C
    G["core/classroom y core/notebook"] --> C
    G --> O[core/google]
```

- `core` nunca depende de `feature`.
- Una `feature` no conoce a otra ni a `navigation`: recibe lambdas para navegar.
- Las pantallas no tocan DAO, DataStore ni alarmas. Pasan por un repositorio o por el motor.
- `KairosApp` crea un solo `AppContainer`. Cada ViewModel recibe solo lo que usa.

## Estado de una pantalla

Cada pantalla tiene un `UiState` inmutable expuesto como `StateFlow`. Lo que ocurre una sola vez, como un snackbar, también forma parte del estado y se marca como atendido.

## Cronómetro

La verdad es **la hora de fin guardada**, no un contador que resta segundos.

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

1. Al iniciar, `TimerEngine` guarda la fase y la hora de fin, programa la alarma y arranca el servicio.
2. La interfaz calcula lo que falta con esa hora. Si no está visible, nadie cuenta.
3. La notificación usa la cuenta regresiva del sistema; no se actualiza cada segundo.
4. La alarma cierra la fase, la registra una sola vez y pasa a la siguiente, según el ajuste de inicio automático.
5. Al pausar se guarda lo que falta y se cancela la alarma.
6. Terminar el ciclo en pausa registra la fase incompleta y deja el cronómetro detenido en la sesión 1.
7. Si el proceso muere, al volver se lee lo guardado. Si la fase ya terminó, se cierra con su hora real de fin.

**Relojes:** dentro de un mismo arranque se usa `elapsedRealtime`, que ignora los cambios de hora. Tras reiniciar el teléfono se usa la hora del sistema.

**Alarmas:** el cronómetro usa alarmas exactas. De Android 9 a 11 usa `setAlarmClock`, que no se retrasa en reposo aunque muestre un ícono. Los recordatorios no la usan.

`TimerEngine` recibe el reloj como parámetro para poder probarlo sin esperar.

## Recordatorios

Un examen programa hasta dos alarmas: 7 días y 1 día antes, a las 18:00. Se recalculan al guardar, editar, archivar o borrar, y también al reiniciar el teléfono, actualizar la app o cambiar la hora o la zona. Recalcular dos veces da el mismo resultado.

`ReminderScheduler` guarda hasta qué momento atendió los avisos. Si el teléfono estaba apagado, al volver manda los que tocaron desde entonces: el de un examen, solo el mismo día; el de una sesión, hasta 60 minutos tarde. No repite ninguno ni manda uno anterior a la creación del examen. Los interruptores de Ajustes silencian sin cambiar lo elegido en cada examen, y un aviso silenciado cuenta como atendido.

## Cuentas de Google

Classroom usa la cuenta escolar y Gemini Notebook, la personal. Cada conexión tiene su cuenta, su permiso y su DataStore: leer, renovar o desconectar una no toca a la otra.

| Pieza | Hace |
|---|---|
| `GoogleAuth` | Abre el selector de cuentas de Android, pide el permiso a Google Play Services y devuelve un token de una hora, que no se guarda |
| `GoogleHttp` | Peticiones con `HttpURLConnection` y `org.json`, con límite de tiempo y tamaño |
| `GoogleConnection` | Conecta, reconecta y desconecta. Es la única que toca el token |
| `GoogleStore` | Estado y cuenta de una conexión |

- Un token rechazado se pide otra vez una sola vez. Si Google ya no lo da, la conexión queda en «Vuelve a entrar» y se avisa.
- Google retira el permiso de toda la app en una cuenta. Si las dos conexiones usan la misma, no se retira mientras quede una.
- Una conexión de antes de recordar la cuenta sigue funcionando: Google responde con la que ya tenía.
- En las compilaciones de prueba, `DebugGoogle` cambia a Google por cuentas falsas. No existe en el *release*.

## Gemini Notebook

La API está en vista previa: todas sus rutas viven en `NotebookClient`. Una cuenta que no puede usar los cuadernos no queda conectada, y la pantalla dice por qué con el código de Google. Conectar solo lee; no crea nada.

| Pieza | Hace |
|---|---|
| `NotebookClient` | Crea cuadernos, lee sus fuentes y sube archivos por partes |
| `NotebookConnection` | La conexión personal |
| `NotebookUploader` | Sube lo pendiente, de uno en uno, espera a que Google lo lea y mira qué sigue en el cuaderno |
| `UploadMeter` | Cuántos bytes van de cada tanda. En memoria, con 5 avisos por segundo como máximo |
| `NotebookTexts` | Nombres de cuadernos y fuentes, la guía «Cómo estudiar» y «Mi plan», en el idioma de la app |
| `StudyPlan` | Lo que lleva «Mi plan». Lo arma Kairos, sin inteligencia artificial |
| `NotebookWorker` | Lo llama con internet, o solo con wifi. Sobrevive a cerrar la app y a reiniciar |

- **Nada se sube dos veces.** El nombre de cada apunte se guarda antes de mandarlo. Si se corta sin respuesta, primero se busca ese nombre en el cuaderno; un archivo a medias sigue donde iba.
- **Un cuaderno por examen.** El siguiente se crea con el primer apunte después del examen, con la guía y el temario. A un cuaderno de antes se le agrega la guía nueva una sola vez. Con 50 fuentes sigue en «Parcial 1 (2)».
- Van 3 segundos entre una subida y otra, por el límite de 20 por minuto.
- Sin internet o con Google caído se reintenta solo, hasta 6 veces. Si Google cerró la conexión, se espera a que vuelvas a entrar. Lo demás queda en «falló» con su código, y se puede reintentar.
- **Lo que se quita allá se marca aquí.** Al abrir los apuntes de una materia, y al volver a ellos, se leen las fuentes del cuaderno de ahora. Lo que ya no está pasa a `REMOVED`: sigue en el teléfono y solo se vuelve a subir si se pide. Un plan que se quitó no vuelve. Si falta una página, no hay internet o Google da un error, nada cambia; algo recién subido tiene 2 minutos para salir en la lista. Un cuaderno borrado, o que la cuenta conectada no puede ver, se olvida.

## Apuntes

`NoteFiles` es la única que toca `files/notes`. Todo entra igual, venga de la cámara, de un selector o de otra app: se copia al momento, porque el permiso para leerlo es prestado; se mira por dentro, y las fotos se vuelven a escribir más chicas. `NoteRepository` guarda la fila cuando se toca «Guardar y continuar» o «Solo guardar»: antes de eso, un archivo es solo uno sin apunte, y se borra al salir.

Las celdas usan una versión reducida, con un límite de memoria. La completa solo se lee al abrirla.

**Preparar repaso** es una sola pantalla con tres pasos. El primero usa `NewNotesViewModel`, igual que «Compartir»; los otros dos, `StudyViewModel`. Al dejarlo listo:

1. `NoteRepository.savePlan` escribe «Mi plan» en `files/notes` como un apunte de tipo `PLAN`. Así usa la misma cola, los mismos reintentos y la misma protección contra duplicados. Va al final: después de los apuntes y de la guía.
2. `StudyRepository` marca el borrador como usado y crea o mueve la sesión programada. `ReminderScheduler` le pregunta cuáles salieron de un repaso, para que su aviso diga «Abre tu cuaderno y escribe «Empecemos»».
3. «Repaso listo» solo mira cómo va el plan. No manda nada más.

El borrador se guarda medio segundo después de la última tecla y al salir. La fecha del examen la busca `detectExam`, el mismo de los anuncios de Classroom.

## Classroom

Opcional y de solo lectura. Un trabajo periódico revisa los anuncios cuando hay internet, busca palabras y fechas, y guarda una **sugerencia**. Nunca crea un examen por su cuenta. Si falla o la escuela lo bloquea, el resto de la app no se entera.

| Pieza | Hace |
|---|---|
| `ClassroomClient` | Lee cursos y anuncios |
| `ClassroomConnection` | La conexión escolar |
| `ExamDetector` | Reglas simples: palabra y fecha en la misma oración |
| `ClassroomSync` | Revisa los cursos enlazados y guarda lo que encuentra |
| `ClassroomWorker` | La llama cada 6 horas. Solo existe con la cuenta conectada y la detección encendida |

- Un curso sin permiso se salta. Sin internet o con Google caído, se espera a la siguiente revisión.

## Dónde vive cada dato

| Dato | Lugar |
|---|---|
| Materias, horario, exámenes, sesiones e historial | Room ([DATABASE.md](DATABASE.md)) |
| Archivos de los apuntes | `files/notes`, sin copia de seguridad |
| Ajustes y apariencia | DataStore `kairos_settings` |
| Cronómetro en curso | DataStore `kairos_timer` |
| Avisos atendidos | DataStore `kairos_reminders` |
| Borradores usados y sesiones que salieron de un repaso | DataStore `kairos_study` |
| Conexión con Classroom | DataStore `kairos_classroom` |
| Conexión con Gemini Notebook | DataStore `kairos_notebook` |
| Permiso de Google | Lo administra Google Play Services; Kairos no guarda tokens |

## Decisiones que no se cambian sin acuerdo

Un solo módulo, sin Hilt, sin servidor, sin color dinámico y sin librerías nuevas para resolver unas cuantas líneas.
