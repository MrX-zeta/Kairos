# Kairos

**Plataforma:** Android nativo (Kotlin y Jetpack Compose)
**Distribución:** APK en GitHub Releases. No se publica en Play Store.

En griego, *kairós* es el momento oportuno. Tú estudias; Kairos lleva el tiempo.

## Problema

Estudiar con el cronómetro del teléfono obliga a abrirlo, pausarlo para descansar y volver a reanudarlo. Cada cambio interrumpe, y al final no queda registro de cuánto se estudió ni de qué materia.

## Para quién

Estudiantes con clases entre semana y exámenes repartidos en varias materias. La usan en periodos cortos, muchas veces con el teléfono sobre la mesa y sin tocarlo durante la sesión.

## Qué hace

| Área | Función |
|---|---|
| **Inicio** | Cronómetro Pomodoro con pausa y salto entre concentración y descanso. Muestra la materia en curso y los exámenes cercanos. |
| **Sesiones** | Horario de lunes a viernes, materias, exámenes y sesiones programadas. |
| **Apuntes** | Fotos, PDF y PPTX de cada materia, por clase o en su temario, y el repaso que se deja listo en su cuaderno. |
| **Estadísticas** | Mapa de calor del mes, sesiones, días activos, tiempo de concentración y de descanso, y horas por materia. |
| **Ajustes** | Tiempos, avisos, sonido, vibración, pantalla encendida, idioma, apariencia, Classroom y Gemini Notebook. |

## Reglas del producto

**Cronómetro**
- Concentración: 5, 10, **25** o 50 minutos.
- Descanso: **5**, 10 o 15 minutos.
- Descanso largo: **15**, 20 o 30 minutos, después de cada 4 sesiones.
- Sigue corriendo con la app cerrada y se controla desde la notificación.

**Exámenes**
- Cada examen avisa 7 días antes y 1 día antes.
- En Inicio, el color es prioridad: alta (7 días o menos), media (8 a 21 días) o normal.

**Materias**
- La app propone un símbolo de dos letras y un color según el nombre. Ambos se pueden cambiar.
- Si el color sugerido ya está ocupado, propone el siguiente libre.
- Dos materias no se cruzan. Al guardar, la app dice con cuál choca y lleva a la hora. Una clase puede empezar cuando termina otra.
- Un cruce guardado antes de la 1.1.0 no bloquea la materia: se edita lo demás. Cambiar sus horas sí exige que no se crucen.
- El horario abre en hoy; en fin de semana, en lunes. El día que se elige dura hasta ir a otro destino o hasta el día siguiente.
- El reloj de «Empieza» abre donde termina la última clase de ese día, o en la hora de entrada más común; el de «Termina», una hora después. No se guarda nada hasta confirmar.

**Apuntes**
- Tienen su pestaña. Arriba está tu última clase, o la que está en curso; abajo, todas las materias. En Sesiones, tocar una materia la edita.
- Entran con la cámara, desde el teléfono o con «Compartir» de otra app. PDF y PPTX de hasta 200 MB, sin convertirlos.
- Nada se guarda hasta tocar «Guardar y continuar» o «Solo guardar». Desde otra app se propone la clase en curso o la última, y se puede cambiar la materia.
- Se quedan en el teléfono, sin ubicación y fuera de la copia de seguridad. Funcionan completos sin conectar una cuenta.
- Borrar un apunte lo borra del teléfono, no del cuaderno.

**Preparar repaso**
- Se prepara en el teléfono y se estudia en la computadora: Kairos deja en el cuaderno la guía y tu plan, y allá solo se escribe «Empecemos». La conversación no se puede iniciar desde Kairos.
- Son tres pasos: Apuntes, Qué sabes y Cuándo. Nada es obligatorio y nada se pierde al ir y volver.
- Sin ningún apunte ni temario, avisa una vez al llegar al paso 2 y ofrece agregar uno. Se puede seguir así.
- Se repasa la última clase o todo el parcial. Se propone el parcial si el examen está a 7 días o menos.
- Hay un borrador por materia, de hasta 4,000 caracteres, que se guarda solo. Al dejar listo el repaso queda usado: otro día se empieza de nuevo.
- Si el texto dice la fecha del examen, Kairos ofrece agregarla o cambiarla. Nunca la guarda solo, y se puede deshacer.
- «Avisarme para estudiar» crea una sesión programada. Otro repaso de la misma materia la mueve, no suma otra.
- Si nada cambió desde el último plan del día, no se sube otro. Los planes no se cuentan ni se ven como apuntes.
- «Estudiar ahora» copia «Empecemos», inicia la concentración sin reiniciar la que ya corre y abre el cuaderno.
- Sin conectar una cuenta, «Compartir» manda la guía, el plan y los apuntes.

**Apariencia**
- Un estilo, uno de sus tres colores y el modo: Sistema, Claro u Oscuro. De inicio: Kairos, Brasa, Oscuro.
- Son cuatro estilos y doce colores: Kairos, Cesio, Terminal y Linterna. Qué cambia cada uno está en [DESIGN.md](DESIGN.md#temas).
- Cambiar de estilo nunca mueve las cosas de lugar ni detiene el cronómetro.

**Classroom** (opcional)
- Solo lee: importa materias y busca exámenes en los anuncios del tablón. No ve tareas ni al profesor, que se escribe a mano.
- Tú marcas qué cursos se agregan y a qué materia va cada uno. Quitar un curso no borra la materia.
- Busca cada 6 horas con internet, al jalar en Materias y con «Sincronizar ahora», en los anuncios de los últimos 30 días.
- Un examen detectado nunca se guarda sin confirmación, y el que se descarta no vuelve.
- Google pide volver a entrar cada 7 días. Kairos avisa un día antes.
- Desconectar conserva materias y exámenes.
- La escuela puede bloquear la conexión. Todo lo demás funciona sin ella.

**Gemini Notebook** (opcional)
- Usa la cuenta personal; la escolar no puede. Es otra conexión: no toca la de Classroom.
- Al guardar un apunte, Kairos lo sube solo a un cuaderno por examen: «Informática forense · Parcial 1». Con internet, o solo con wifi.
- Cada cuaderno lleva el temario y la guía «Cómo estudiar», que le dice a Gemini cómo ayudarte. Cada repaso agrega «Mi plan», con su fecha y su hora.
- Caben 50 fuentes, con los planes. Con 45, avisa; al llenarse, crea otro.
- Mientras sube, una línea muestra cuánto falta.
- Si algo falla, dice por qué y deja reintentar. Nunca se borra del teléfono.
- Lo que quitas en Gemini Notebook se marca en Apuntes. No vuelve solo: tú decides si se sube otra vez.
- Sin conectar una cuenta, «Compartir» manda los apuntes con el menú de Android.
- Google pide volver a entrar cada 7 días. Kairos avisa un día antes.

## Principios

1. **No interrumpir.** Lo frecuente se resuelve con un toque o sin tocar nada.
2. **Sin conexión primero.** Los datos viven en el teléfono. Solo Classroom y Gemini Notebook usan internet.
3. **Siempre responder.** Toda acción tiene una respuesta visible y, si borra algo, se puede deshacer o se confirma.
4. **Pocos avisos.** Solo cambios de fase, sesiones programadas, exámenes y, con una cuenta de Google conectada, cuándo volver a entrar o qué no se pudo subir.
5. **Seria y clara.** Sin mascotas y sin publicidad.
6. **Acompaña, no califica.** Sin rachas, puntos, metas ni notas. Muestra lo hecho sin juzgarlo.

## Fuera del MVP

- Inteligencia artificial y algoritmos genéticos. La detección de exámenes usa reglas simples.
- Servidor propio, cuentas de Kairos y sincronización entre teléfonos.
- Analítica, publicidad y rastreo.
- Publicación en Play Store, iOS y tabletas.

## Idiomas

Español (castellano), inglés, francés, alemán y chino.

## El MVP está listo cuando

- Un ciclo de 4 sesiones termina con la app cerrada, con avisos a tiempo y registro correcto.
- Los avisos de examen llegan aunque el teléfono se haya reiniciado.
- Todo, salvo Classroom y Gemini Notebook, funciona en modo avión.
- La app se puede usar completa con TalkBack y con letra grande.
