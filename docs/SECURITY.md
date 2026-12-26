# Seguridad de Kairos

## Quién entra

No hay cuentas, servidor ni inicio de sesión propio. Entra quien tiene el teléfono desbloqueado, y Android aísla los datos de la app.

El único inicio de sesión es el de **Google**, es opcional y ocurre en sus pantallas: la cuenta escolar para Classroom y la personal para Gemini Notebook. Kairos nunca ve la contraseña. El límite de intentos y la verificación en dos pasos también son de Google.

## Quién puede qué

| Quién | Puede | No puede |
|---|---|---|
| Dueño del teléfono | Todo | |
| Kairos en Classroom | Leer cursos y anuncios | Publicar, entregar tareas o ver calificaciones |
| Kairos en Gemini Notebook | Crear y ver los cuadernos de esa cuenta y agregarles apuntes, la guía y tu plan | Ver otra cosa de la cuenta, como Drive o el correo |
| Otras apps | Abrir Kairos y mandarle archivos con «Compartir» | Leer sus datos, guardar algo sin que toques «Guardar» o controlar el cronómetro |
| La cámara y el visor de documentos | Escribir la foto que pediste o leer el archivo que abriste, solo ese | Ver los demás apuntes |
| Administrador de la escuela | Bloquear la conexión | Ver los datos de Kairos |

## Permisos

| Permiso | Para |
|---|---|
| `POST_NOTIFICATIONS` | Cronómetro y avisos |
| `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_SPECIAL_USE` | Cronómetro con la app cerrada |
| `SCHEDULE_EXACT_ALARM` (hasta Android 12L) y `USE_EXACT_ALARM` (desde Android 13) | Terminar cada fase a tiempo |
| `RECEIVE_BOOT_COMPLETED` | Reprogramar avisos al reiniciar |
| `VIBRATE` | Vibrar al terminar |
| `INTERNET` | Solo Classroom y Gemini Notebook; sin conectar una cuenta no se usa |
| `ACCESS_NETWORK_STATE` y `WAKE_LOCK` | Los agrega WorkManager para trabajar en segundo plano solo con internet y sin que el teléfono se duerma a la mitad. El primero también dice si hay red antes de conectar |
| `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, propio de Kairos | Lo agrega AndroidX para que ninguna otra app mande avisos a sus receptores |

Las fotos y los archivos entran por la cámara, el selector de fotos y el de documentos del sistema: no hace falta permiso de cámara ni de almacenamiento.

Si se niega un permiso, la app explica qué deja de funcionar y sigue. En Classroom solo se piden `classroom.courses.readonly` y `classroom.announcements.readonly`. No incluyen el nombre del profesor, así que se escribe a mano. En Gemini Notebook, solo `notebook`.

La cuenta se elige en el selector de Android, que no pide permisos.

## Secretos

- La app **no contiene secretos**: un APK se puede abrir y leer. El identificador de cliente de Google no es secreto; un *client secret* nunca va en la app.
- La llave de firma y sus contraseñas viven fuera del repositorio, con respaldo. Si se pierde, no se podrá actualizar la app instalada.
- Los tokens de acceso los entrega Google Play Services al momento y no se guardan. Viajan en el encabezado o en el cuerpo, nunca en la dirección.
- De cada conexión se guarda en el teléfono el nombre de su cuenta, para pedir el permiso siempre a la misma. No va a la copia de seguridad ni a los registros.
- Reconectar y desconectar retiran el permiso en Google. Google lo quita de toda la app en esa cuenta: si las dos conexiones usan la misma, no se retira mientras quede una. Sin internet, desconectar limpia el teléfono y la pantalla dice cómo quitar el permiso en la cuenta.
- Si un secreto llega al repositorio, se revoca. Borrar el commit no basta.

## Lo que entra

No hay servidor que valide, así que valida la app, en el repositorio y no solo en la pantalla.

| Entrada | Regla |
|---|---|
| Nombre y profesor | Sin espacios sobrantes, hasta 80 caracteres; el nombre no puede quedar vacío |
| Símbolo | 1 o 2 letras |
| Horas de clase | Fin mayor que inicio, hasta 5 horas, y hasta dos por día. No se cruzan entre sí ni con las de otra materia, salvo un cruce de antes de la 1.1.0 mientras no cambien sus horas |
| Nombre de materia | No se repite, sin distinguir acentos, mayúsculas ni espacios |
| Examen | De hoy a un año |
| Sesiones programadas | 1 a 12 |
| Búsqueda | Hasta 80 caracteres; siempre con parámetros de Room, nunca SQL armado con texto |
| Respuestas de Classroom | Se tratan como texto no confiable: hasta 2 MB y 15 segundos, sin seguir redirecciones, campos opcionales y fechas de hoy a un año. Nunca crean un examen solas |
| Respuestas de Gemini Notebook | Los mismos límites. Un archivo solo se manda por `https` a `googleapis.com`, y sin el token. Del error solo se muestran el código y la causa, si es una constante de Google |
| Fotos y archivos, elegidos o de otra app | Solo direcciones `content://` que no sean de Kairos, hasta 50 a la vez y 200 MB cada uno, contados al copiar. El tipo se mira por dentro: solo fotos, PDF y PPTX. Su nombre solo se muestra, en una línea y hasta 120 caracteres; el archivo recibe uno al azar en la carpeta privada |
| Lo que escribes al preparar un repaso | Hasta 4,000 caracteres. Se queda en el teléfono hasta «Dejar listo»; entonces va tal cual a tu cuaderno, o a la app que elijas al compartir |
| Fotos | Se vuelven a escribir a 2048 px como máximo: se pierden la ubicación y los demás datos de la cámara |
| Intents y enlaces | Los propios y «Compartir»; cualquier dato extra desconocido se ignora |

## Componentes de Android

- De lo propio, solo `MainActivity` es `exported="true"`. Servicios y receptores van en `false`.
- Los apuntes se prestan por `FileProvider`, sin exportar: solo los que mandas o abres, y solo a la app que eliges.
- De las librerías queda exportado `SystemJobService`, de WorkManager: lo protege `BIND_JOB_SERVICE`, que solo tiene Android. Los demás se quitan del manifiesto.
- Los `PendingIntent` son explícitos e inmutables.
- Tráfico sin cifrar deshabilitado.
- Las cuentas falsas de Google y sus componentes solo existen en las compilaciones de prueba.
- El aviso de un posible examen dice materia y fecha, nunca el texto del anuncio.
- En la pantalla bloqueada, la notificación respeta la configuración de privacidad del teléfono.

## Nunca en los registros

Correos, tokens, nombres de profesores, texto de anuncios, nombres de materias, contenido de la base, ni rutas o valores de la llave de firma. En la versión publicada solo quedan errores, sin datos del usuario.

## Antes de publicar

Se repasa en cada versión.

- `git log` y `git ls-files` sin llaves, `.env` ni `client_secret*.json`.
- APK de *release*, firmado con la llave propia y sin `debuggable`.
- El manifiesto final solo tiene los permisos de esta tabla.
- Solo están exportados `MainActivity` y `SystemJobService`.
- Logcat limpio durante un ciclo completo y una sincronización.
- Dependencias sin vulnerabilidades conocidas.
- El release incluye el SHA-256 del APK.

## Reportar un problema

Escríbelo en privado al autor desde GitHub. No abras un issue público con los detalles.
