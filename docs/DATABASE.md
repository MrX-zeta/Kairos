# Base de datos de Kairos

**Motor:** Room sobre SQLite, en el teléfono. **Archivo:** `kairos.db`. **Versión:** 3.

> La versión 2 agrega `exam_suggestions`, para Classroom. La 3, `notes`, `notebooks` y `drafts`, para los apuntes.

## Nombres

- Tablas en inglés, plural y `snake_case`: `class_times`.
- Entidades en singular con `Entity`: `ClassTimeEntity`. DAO con `Dao`: `ClassTimeDao`.
- Columnas en `snake_case`. Llaves foráneas: `subject_id`.
- Índices con el nombre que genera Room.

## Tipos

| Dato | Se guarda como |
|---|---|
| Identificador | `INTEGER` autogenerado |
| Momento exacto (`*_at`) | Milisegundos UTC |
| Fecha sin hora (`date`, `local_date`) | Día epoch (`LocalDate.toEpochDay`) |
| Hora del día (`*_minute`) | Minutos desde medianoche, 0 a 1439 |
| Duración (`*_ms`) | Milisegundos |
| Enumeración | Texto con su nombre, nunca su posición |

Las clases y los exámenes usan fecha y hora locales: «martes a las 9:00» sigue siendo a las 9:00 aunque cambie la zona horaria.

## Relaciones

```mermaid
erDiagram
    subjects ||--o{ class_times : "tiene horario"
    subjects ||--o{ exams : tiene
    subjects ||--o{ planned_sessions : programa
    subjects |o--o{ session_log : registra
    subjects ||--o{ exam_suggestions : recibe
    subjects ||--o{ notes : guarda
    subjects ||--o{ notebooks : "sube a"
    subjects ||--o{ drafts : repasa
    exams |o--o{ notebooks : prepara
    exams |o--o{ drafts : prepara
    notebooks |o--o{ notes : contiene
```

## Tablas

### `subjects` · materias
| Columna | Tipo | Notas |
|---|---|---|
| `id` | INTEGER | Llave primaria |
| `name` | TEXT | 1 a 80 caracteres |
| `symbol` | TEXT | 1 o 2 letras |
| `color` | TEXT | Uno de los 8 colores de materia |
| `teacher` | TEXT, opcional | Hasta 80 caracteres |
| `classroom_course_id` | TEXT, opcional | Único. El curso de donde llegan sus anuncios; quitar el enlace no borra la materia |
| `created_at` | INTEGER | |

### `class_times` · horario
| Columna | Tipo | Notas |
|---|---|---|
| `id` | INTEGER | Llave primaria |
| `subject_id` | INTEGER | Se borra con la materia |
| `day_of_week` | INTEGER | 1 lunes a 7 domingo; la interfaz muestra lunes a viernes, cada día con hasta 2 clases |
| `start_minute`, `end_minute` | INTEGER | El fin es mayor que el inicio |

### `exams` · exámenes
| Columna | Tipo | Notas |
|---|---|---|
| `id` | INTEGER | Llave primaria |
| `subject_id` | INTEGER | Se borra con la materia |
| `date` | INTEGER | |
| `start_minute` | INTEGER, opcional | |
| `remind_week`, `remind_day` | INTEGER | Encendidos por defecto |
| `archived_at` | INTEGER, opcional | Archivado si tiene valor |
| `created_at` | INTEGER | |

### `planned_sessions` · sesiones programadas
| Columna | Tipo | Notas |
|---|---|---|
| `id` | INTEGER | Llave primaria |
| `subject_id` | INTEGER | Se borra con la materia |
| `date`, `start_minute` | INTEGER | |
| `session_count` | INTEGER | 1 a 12 |
| `notify` | INTEGER | |

### `session_log` · historial
| Columna | Tipo | Notas |
|---|---|---|
| `id` | INTEGER | Llave primaria |
| `subject_id` | INTEGER, opcional | Queda vacío si se borra la materia |
| `phase` | TEXT | `FOCUS`, `SHORT_BREAK` o `LONG_BREAK` |
| `started_at`, `ended_at` | INTEGER | |
| `local_date` | INTEGER | Día local en que empezó |
| `planned_ms` | INTEGER | Duración elegida |
| `active_ms` | INTEGER | Tiempo real, sin pausas |
| `completed` | INTEGER | Falso si se saltó o se terminó el ciclo en pausa |

### `exam_suggestions` · detectados en Classroom
| Columna | Tipo | Notas |
|---|---|---|
| `announcement_id` | TEXT | Llave primaria, «curso/anuncio»; evita repetir una sugerencia |
| `subject_id` | INTEGER | Se borra con la materia |
| `detected_date` | INTEGER, opcional | |
| `excerpt` | TEXT, opcional | Hasta 200 caracteres; se vacía al decidir |
| `status` | TEXT | `PENDING`, `ACCEPTED` o `DISMISSED` |
| `published_date` | INTEGER | Día en que se publicó, con la hora del teléfono |
| `created_at` | INTEGER | |

Decidir sobre una sugerencia decide por todos los anuncios de esa materia y ese día. Las decididas se quedan para no proponerlas otra vez. Las que ya tienen un examen ese día no se muestran, y desconectar Classroom borra las pendientes.

### `notes` · apuntes
| Columna | Tipo | Notas |
|---|---|---|
| `id` | INTEGER | Llave primaria |
| `subject_id` | INTEGER | Se borra con la materia |
| `kind` | TEXT | `CLASS`, `SYLLABUS` o `PLAN`. Los planes no se cuentan ni se ven como apuntes |
| `date` | INTEGER | Día de la clase; en el temario y en un plan, el día en que se agregó |
| `file` | TEXT | Único. Nombre al azar dentro de `files/notes` |
| `type` | TEXT | `PHOTO`, `PDF`, `PPTX` o `TEXT`, solo para un plan |
| `name` | TEXT, opcional | El que traía un documento, o «Mi plan» con su fecha y su hora; las fotos no lo guardan |
| `upload` | TEXT | `WAITING`, `SENDING`, `PROCESSING`, `READY`, `FAILED` o `REMOVED`, si se subió y ya no está en el cuaderno |
| `notebook_id` | INTEGER, opcional | Cuaderno al que se sube |
| `title` | TEXT, opcional | Su nombre en el cuaderno; se guarda antes de subirlo, para no repetirlo |
| `source_id` | TEXT, opcional | Su identificador en Gemini Notebook |
| `upload_link` | TEXT, opcional | Dónde seguir una subida a medias; se borra al terminar |
| `error` | TEXT, opcional | Código del último fallo |
| `created_at` | INTEGER | |

Borrar un apunte o su materia borra también su archivo. Al abrir la app se limpian los archivos sin apunte de hace más de 7 días y los apuntes sin archivo, como los que llegan de una copia de seguridad.

### `notebooks` · cuadernos de Gemini Notebook
| Columna | Tipo | Notas |
|---|---|---|
| `id` | INTEGER | Llave primaria |
| `subject_id` | INTEGER | Se borra con la materia; el cuaderno se queda en Google |
| `exam_id` | INTEGER, opcional | Queda vacío si se borra el examen |
| `remote_id` | TEXT | Su identificador en Gemini Notebook |
| `name` | TEXT | «Informática forense · Parcial 1» |
| `number`, `part` | INTEGER | Parcial, y parte si el anterior se llenó |
| `sources` | INTEGER | Fuentes que tenía la última vez que se leyó |
| `created_at` | INTEGER | |

### `drafts` · lo que se escribe al preparar un repaso
| Columna | Tipo | Notas |
|---|---|---|
| `id` | INTEGER | Llave primaria |
| `subject_id` | INTEGER | Se borra con la materia |
| `exam_id` | INTEGER, opcional | Ya no se usa; se borra con el examen |
| `date` | INTEGER, opcional | Ya no se usa |
| `text` | TEXT | Hasta 4,000 caracteres |

Uno por materia. Antes había uno por clase (`date`) y uno por examen (`exam_id`): se lee el más reciente, y al escribir se quitan los demás. Vacío, se borra. Las dos columnas se quedan para no migrar la base.

### `search_recents` · búsquedas recientes
| Columna | Tipo | Notas |
|---|---|---|
| `query` | TEXT | Llave primaria |
| `used_at` | INTEGER | Se conservan las últimas 8 |

## Índices

| Índice | Para |
|---|---|
| `subjects(classroom_course_id)`, único | No importar dos veces un curso |
| `class_times(subject_id)` | Borrado en cascada |
| `class_times(day_of_week, start_minute)` | Horario del día |
| `exams(subject_id)` | Borrado en cascada |
| `exams(date)` | Próximos exámenes |
| `planned_sessions(subject_id)` | Borrado en cascada |
| `planned_sessions(date, start_minute)` | Siguiente sesión |
| `session_log(started_at, phase)`, único | No registrar dos veces la misma fase |
| `session_log(local_date)` | Mapa de calor y resumen del mes |
| `session_log(subject_id)` | Horas por materia |
| `exam_suggestions(subject_id)` | Borrado en cascada |
| `notes(subject_id)`, `notes(notebook_id)` | Apuntes de una materia o de un cuaderno, y borrado en cascada |
| `notes(file)`, único | Un archivo es de un solo apunte |
| `notebooks(subject_id)`, `notebooks(exam_id)`, `drafts(subject_id)`, `drafts(exam_id)` | Borrado en cascada |

## Cómo se cuentan las estadísticas

- **Sesiones:** filas `FOCUS` completas.
- **Concentración y descanso:** suma de `active_ms`, aunque la fase se haya saltado.
- **Día activo:** al menos una sesión completa.
- Una sesión que cruza la medianoche cuenta para el día en que empezó.
- El historial de una materia borrada se conserva como «Sin materia».

## DataStore

- **`kairos_settings`:** tiempos, avisos, avisos de examen, sonido, vibración, pantalla encendida, inicio automático, estilo, color, modo (de inicio, oscuro) y onboarding visto. El idioma lo guarda Android; antes de Android 13, la app, en `kairos_language`.
- **`kairos_reminders`:** hasta qué momento se atendieron los avisos y cuáles ya tocaron.
- **`kairos_classroom`:** estado de la conexión, cuándo se autorizó, cuenta, última revisión y si se detectan exámenes. Sin token.
- **`kairos_notebook`:** lo mismo para Gemini Notebook, y si se sube solo con wifi.
- **`kairos_study`:** de cada materia, qué día se usó su borrador y qué sesión programó su último repaso.
- **`kairos_timer`:** fase, estado, hora de fin, tiempo restante, posición en el ciclo, materia y referencia del arranque.

## Migraciones

- `exportSchema = true`; los esquemas de `app/schemas` se suben al repositorio.
- Cada cambio de versión lleva su migración y su prueba.
- **Prohibido** `fallbackToDestructiveMigration`: borraría el historial.

## Datos delicados

| Dato | Cuidado |
|---|---|
| Nombres de profesores | No salen del teléfono ni van a los registros |
| Texto de anuncios | Solo un extracto, y se vacía al decidir |
| Hábitos de estudio | Sin analítica ni envío a nadie |
| Fotos y archivos de apuntes | En la carpeta privada, sin ubicación y fuera de la copia de seguridad |
| Cuentas de Google | Solo el nombre, en DataStore y fuera de la copia de seguridad |
| Tokens de Google | No se guardan |

La copia de seguridad de Android incluye la base, los ajustes y `kairos_study`, para no perder el historial al cambiar de teléfono. El cronómetro en curso, los avisos atendidos, los archivos de los apuntes y las conexiones con Google se excluyen: en otro teléfono hay que volver a entrar.
