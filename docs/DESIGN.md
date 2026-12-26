# Diseño de Kairos

Instrumento de precisión: un cronómetro que se lee de lejos y materias tratadas como elementos de la tabla periódica.

**Fuente visual:** [Figma](https://www.figma.com/design/iUIvlnRv8V5rITdFsXYpJV). Si este archivo y Figma no coinciden, manda Figma.

| Página | Qué tiene |
|---|---|
| Vistas · Oscuro (`87:7847`) y Vistas · Claro (`90:31255`) | Todas las pantallas en los cuatro estilos: Kairos, Cesio, Terminal y Linterna. **Es la referencia vigente** |
| Base y prototipo (`0:1`) | Kit de marca `24:5072`, componentes `15:532`, arranque, onboarding y prototipo |
| Descartadas (`14:826`) | Exploraciones. No se implementan |

## Principios

- **El cronómetro es el protagonista.** Nada compite con él en Inicio.
- **Bento con jerarquía.** El tamaño de cada tarjeta dice su importancia.
- **Un color, un significado.** Concentración, descanso y examen nunca intercambian colores.
- **Elevación por luz.** La luz viene de arriba a la izquierda, en claro y en oscuro. Sin brillos de color; la única excepción es el punto de luz de Linterna.
- **El avance es una barra por tramos.** Un tramo por sesión, en todos los estilos; cada uno solo cambia cómo la dibuja.
- **Acompaña, no califica.** Las estadísticas muestran lo hecho sin juzgarlo: sin rachas, puntos, metas ni notas. Un día vacío no se señala como falla.

## Logotipo

Un disco de reloj donde la K es el hueco que cortan las manecillas. La porción derecha es la sesión y lleva el color de concentración.

- Espacio libre: un cuarto del diámetro.
- Ícono adaptativo: fondo `concentracion`, disco `sobreAcento`, dentro de la zona segura de 66 dp.
- No girar, no separar sus piezas y no cambiar la porción a otro color, salvo en una tinta.

## Color

### Temas

El usuario elige un estilo y uno de sus tres colores. El inicial es Kairos, Brasa. Sin color dinámico de Android.

| Estilo | Idea | Colores | Qué cambia |
|---|---|---|---|
| **Kairos** | La carátula de un reloj | Brasa, Acero, Hueso | Es la base de los demás |
| **Cesio** | Un bloque de color con una celda por minuto | Grupos, Línea azul, Oro pálido | El reloj |
| **Terminal** | Una hoja de texto que se escribe sola, con botones de arcade | Ámbar, Magenta, Menta | Letra, marcos, botones, barra inferior, mapa y títulos de toda la app |
| **Linterna** | Curvas de luz que se apagan conforme pasa el tiempo | Voluntad, Miedo, Esperanza | El reloj, la barra de sesiones y la letra de títulos, botones y símbolos |

Un estilo nunca cambia el lugar, el tamaño ni el texto de las cosas, ni los colores de las materias. Lo que cambia se decide en los componentes; ninguna pantalla pregunta qué estilo está activo. Lo que Terminal y Linterna no mencionan, lo heredan de Kairos.

Cada tema tiene su versión oscura y su versión clara. En Apariencia se elige Sistema, Claro u Oscuro; de inicio es Oscuro.

**Oscuro**

| Rol | Material 3 | Brasa | Acero | Hueso | Grupos | Línea azul | Oro pálido |
|---|---|---|---|---|---|---|---|
| Estilo | | Kairos | Kairos | Kairos | Cesio | Cesio | Cesio |
| fondo | `background` | `#0E0F0B` | `#0B0E12` | `#111111` | `#000000` | `#060911` | `#0F0E0B` |
| superficie | `surface` | `#191B15` | `#151A21` | `#1C1C1B` | `#161616` | `#111726` | `#1B1914` |
| elevada | `surfaceContainerHigh` | `#272A21` | `#212933` | `#2A2A28` | `#262626` | `#1D263B` | `#2A271F` |
| texto | `onSurface` | `#FFFFFF` | `#F2F6FA` | `#FAFAF7` | `#FFFFFF` | `#F3F6FF` | `#FBF8F0` |
| textoSecundario | `onSurfaceVariant` | `#A6AB9D` | `#98A5B3` | `#A5A49E` | `#A8A8A8` | `#9AA6C2` | `#ADA796` |
| concentracion | `primary` | `#FE813C` | `#9CC4F2` | `#EFE7D6` | `#B8FEA9` | `#7FB2FF` | `#E9D08F` |
| descanso | `secondary` | `#8C9A87` | `#E5C07B` | `#8FA3AD` | `#FFB35F` | `#F5D67B` | `#86B3AB` |
| examen | `tertiary` | `#D88087` | `#F08A7C` | `#E8785A` | `#AE7ED0` | `#FF8F7D` | `#E28672` |
| sobreAcento | `onPrimary`, `onSecondary`, `onTertiary` | `#14100C` | `#0A1018` | `#15140F` | `#0A0A0A` | `#060911` | `#14120C` |

| Rol | Ámbar | Magenta | Menta | Voluntad | Miedo | Esperanza |
|---|---|---|---|---|---|---|
| Estilo | Terminal | Terminal | Terminal | Linterna | Linterna | Linterna |
| fondo | `#0F0C07` | `#140A10` | `#07110F` | `#08120F` | `#0E1013` | `#081019` |
| superficie | `#1C170D` | `#21121B` | `#0F1F1C` | `#10201B` | `#191C20` | `#101C29` |
| elevada | `#2A2314` | `#321C29` | `#193029` | `#1B312A` | `#272C32` | `#1B2B3C` |
| texto | `#FFF6E0` | `#FFF0F7` | `#E9FAF5` | `#F0F7F2` | `#F5F6F7` | `#EFF6FC` |
| textoSecundario | `#B5A583` | `#BC9FAF` | `#8FB0A6` | `#9CB3A9` | `#A6ACB3` | `#9AAEC0` |
| concentracion | `#FFB52E` | `#FF7DB8` | `#7FD4C1` | `#5FE0B0` | `#EBDC55` | `#5CBDFF` |
| descanso | `#7FD4C1` | `#8FD8E8` | `#FFC46B` | `#E6C079` | `#8FB3C9` | `#F0C489` |
| examen | `#FF8370` | `#FF9A6B` | `#FF8F80` | `#FF8A66` | `#F58A7A` | `#FF8F86` |
| sobreAcento | `#191204` | `#1C0812` | `#04140F` | `#06120D` | `#13120A` | `#04101B` |

En oscuro, los colores de texto y de bloque son los mismos acentos.

**Claro**

El fondo va teñido de la paleta; nunca es blanco puro.

| Rol | En código | Brasa | Acero | Hueso | Grupos | Línea azul | Oro pálido |
|---|---|---|---|---|---|---|---|
| fondo | `background` | `#EAEAE0` | `#E3EBF1` | `#EDE9E1` | `#E7EBE7` | `#E5EAF3` | `#EFE9DB` |
| superficie | `surface` | `#F6F6EF` | `#F1F6FB` | `#F8F5F0` | `#F4F6F4` | `#F2F6FD` | `#F9F6EB` |
| elevada | `surfaceContainerHigh` | `#DDDDD0` | `#D4DEE6` | `#E1DCD1` | `#D9DED9` | `#D6DCE9` | `#E3DCC9` |
| texto | `onSurface` | `#1B1B14` | `#161B20` | `#1D1A14` | `#191B19` | `#171B21` | `#1E1A10` |
| textoSecundario | `onSurfaceVariant` | `#606055` | `#586068` | `#635F55` | `#5D605D` | `#5A5F6A` | `#655F4F` |
| concentracion | `primary` | `#DE5D04` | `#3A89CE` | `#4B4130` | `#1F9939` | `#3D84EA` | `#A47F21` |
| descanso | `secondary` | `#748B6E` | `#AC7D1C` | `#3E6474` | `#C47000` | `#9F8216` | `#4E9085` |
| examen | `tertiary` | `#D35E79` | `#DB5D54` | `#A43F23` | `#A86BD2` | `#DF5A4B` | `#CF654D` |
| sobreAcento | `onPrimary`, `onSecondary`, `onTertiary` | `#14100C` | `#0A1018` | `#FCFAF6` | `#0A0A0A` | `#060911` | `#14120C` |
| concentracionTexto | `primaryText` | `#A14302` | `#1D62A0` | `#4B4130` | `#006E25` | `#1D5BC0` | `#795B04` |
| descansoTexto | `secondaryText` | `#51654C` | `#7E5900` | `#3E6474` | `#8E5000` | `#755C04` | `#266A60` |
| examenTexto | `tertiaryText` | `#A33B5A` | `#AA3930` | `#A43F23` | `#7F47A4` | `#AE3426` | `#A0422D` |
| concentracionBloque | `primaryBlock` | `#DE5D04` | `#3A89CE` | `#4B4130` | `#92EA98` | `#95C0FF` | `#E6C77C` |
| descansoBloque | `secondaryBlock` | `#748B6E` | `#AC7D1C` | `#3E6474` | `#FEBB71` | `#F1D680` | `#93CBC0` |

| Rol | Ámbar | Magenta | Menta | Voluntad | Miedo | Esperanza |
|---|---|---|---|---|---|---|
| Estilo | Terminal | Terminal | Terminal | Linterna | Linterna | Linterna |
| fondo | `#EFE9DB` | `#F5E4EA` | `#DCEEE9` | `#E1EDE7` | `#EBEAE0` | `#E2EBF2` |
| superficie | `#F9F5ED` | `#FDF3F6` | `#EEF9F6` | `#F1F8F4` | `#F7F6F0` | `#F1F7FB` |
| elevada | `#E3DBC8` | `#EBD5DD` | `#CAE2DC` | `#D1E0D9` | `#DEDCCE` | `#D1DEE7` |
| texto | `#1C1912` | `#1F171A` | `#121C19` | `#131C18` | `#1B1A12` | `#131A20` |
| textoSecundario | `#615C50` | `#66585D` | `#51605C` | `#526059` | `#5E5D50` | `#535E67` |
| concentracion | `#B17A05` | `#D55793` | `#079681` | `#04976E` | `#A67E04` | `#228CCB` |
| descanso | `#269380` | `#198FA4` | `#B17A11` | `#A48038` | `#3D8CB6` | `#A97B39` |
| examen | `#D75F4E` | `#C9693A` | `#D06558` | `#D46340` | `#CC6657` | `#CE635C` |
| sobreAcento | `#191204` | `#1C0812` | `#04140F` | `#06120D` | `#13120A` | `#04101B` |
| concentracionTexto | `#7E5602` | `#A82C6C` | `#006C5C` | `#036D4F` | `#785A00` | `#026496` |
| descansoTexto | `#036B5B` | `#026777` | `#825700` | `#7C5901` | `#06658E` | `#815609` |
| examenTexto | `#A93527` | `#9E420A` | `#A33D32` | `#A73A14` | `#A13F33` | `#A33C38` |

Todos los pares de texto cumplen 4.5:1 o más, en ambos modos, y las marcas sobre `fondo` y `superficie`, 3:1 o más.

**El acento en un texto usa su versión de texto,** y sobre `elevada` también en íconos, puntos y marcas. El vivo rellena botones, reloj y mapa de calor o dibuja un ícono sobre `fondo` y `superficie`; el de bloque es el fondo del reloj de Cesio. Sobre un relleno del color del texto va `superficie` en claro y `sobreAcento` en oscuro (`inverseOnSurface`).

- **Bloques:** en Linterna son el acento vivo. En Terminal claro conservan los tres acentos del modo oscuro, siempre dentro de un borde de `texto`, que es el que los separa del fondo.
- **Borde de Terminal:** `textoSecundario` en oscuro y `texto` en claro.
- El nombre y los colores de Linterna son un guiño. Todo lo demás es propio: nada de faroles, anillos, emblemas ni frases de ninguna serie.

### Materias

Iguales en todos los temas. El fondo llena la tarjeta; la tinta va en símbolo, profesor y horario; el nombre va en blanco sobre oscuro y en `#1B1B18` sobre claro.

| Color | Fondo oscuro | Tinta oscuro | Fondo claro | Tinta claro | Palabras que lo sugieren |
|---|---|---|---|---|---|
| Verde | `#12291D` | `#7FE0A3` | `#BDE4CA` | `#036639` | servidores, linux, sistemas |
| Turquesa | `#0E2C2E` | `#6FD6D0` | `#AFE5E4` | `#056363` | redes, seguridad, nube |
| Azul | `#132540` | `#8FBCFF` | `#C3DBFE` | `#1956AB` | datos, sql, análisis |
| Violeta | `#271B3D` | `#C9A6F5` | `#E0D1F8` | `#6F3EA4` | programación, inteligencia artificial, software |
| Rosa | `#3A1828` | `#F5A0C0` | `#F8CBDB` | `#9B2760` | idiomas, comunicación, diseño |
| Coral | `#3A1B15` | `#FF9C85` | `#FBCDC2` | `#9F301B` | electrónica, hardware, física |
| Ámbar | `#33260D` | `#F2C265` | `#EFD5B1` | `#795001` | cálculo, estadística, álgebra |
| Oliva | `#262B10` | `#C5D36B` | `#D5DFB6` | `#535F01` | gestión, administración, proyectos, ética |

Las palabras específicas ganan: «Administración de servidores» es verde por *servidores*, no oliva por *administración*.

### Estados

Eliminar `#C93A3A` y archivar `#5C5F66`, ambos con texto blanco. El color nunca es la única señal: siempre lo acompaña un texto o un ícono.

## Tipografía

**Inter** para la interfaz y el reloj de estilo Kairos. **Space Grotesk Bold** solo para símbolos, cifras y el reloj de estilo Cesio. Terminal y Linterna traen la suya. Todas con licencia OFL y empaquetadas en la app. El chino usa la fuente del sistema, con los mismos marcos.

| Uso | Fuente | Tamaño / línea |
|---|---|---|
| Reloj Kairos | Inter Light | 84 / 92 |
| Reloj Cesio | Space Grotesk Bold | 132 / 132 |
| Símbolo de materia | Space Grotesk Bold | 40 a 44 / 48 a 52 |
| Título de pantalla | Inter Semi Bold | 28 |
| Título de subpantalla | Inter Semi Bold | 22 |
| Botón y título de tarjeta | Inter Semi Bold | 17 |
| Texto | Inter Regular | 16 |
| Dato | Inter Medium | 14 |
| Etiqueta mínima | Inter Medium | 13 |

Los números que cambian usan cifras tabulares (`tnum`) para que no brinquen.

### Letra de Terminal y Linterna

| Estilo | Fuente | Uso |
|---|---|---|
| Terminal | JetBrains Mono | Todo. La interfaz va en minúsculas: baja la primera letra de cada oración. Los nombres van como se escribieron: materias, profesores, archivos, cuentas, lo que cita un anuncio, siglas, y Kairos, Google, Classroom y Gemini. Es solo visual: TalkBack lee el texto original |
| Linterna | Big Shoulders Display ExtraBold | Cifras y símbolos |
| Linterna | Big Shoulders Display Bold | Títulos, botones y el rótulo del reloj, que va en mayúsculas |
| Linterna | Inter | Lo demás |

Las notificaciones conservan la letra del sistema y solo toman el acento.

## Forma y espacio

- **Esquinas:** reloj 30, tarjetas y botones 22, controles chicos 16, pestañas 14.
- **Espacio:** 8 entre tarjetas, 16 de margen, 24 entre secciones.
- **Relieve:** lo elevado lleva cuatro capas. Solo es decoración: el contraste y los estados no dependen de él. El bloque del reloj de Cesio va plano.
- **Área táctil:** 48 dp como mínimo. Las celdas del mapa de calor miden 48 × 42 y la separación completa el alto. En una pantalla de 360 dp, un día mide 47 al tocarlo; en un mes de seis columnas, 44 de ancho.

### Relieve

| Capa | Posición y radio | Oscuro | Claro |
|---|---|---|---|
| Sombra | 5, 8 · 20 | negro 55 % | `#1C1C14` 15 % |
| Luz | −3, −3 · 10 | blanco 6 % | blanco 85 % |
| Filo interior | 1, 1 · 1 | blanco 13 %; vivo 35 % | blanco 90 %; vivo 30 % |
| Sombra interior | −2, −3 · 6 | negro 26 %; vivo 12 % | `#1C1C14` 7 %; vivo 14 % |

«Vivo» es un relleno de acento, de examen o del color del texto.

### Forma de Terminal

- **Brutalismo ligero:** esquinas rectas, borde de 2 y sin relieve suave.
- **Los botones y las tarjetas que se tocan** llevan sombra dura de 4, sin difuminar y del color de su borde. Lo que solo informa va sin sombra; también las pestañas, los campos, los interruptores, las filas de una lista y la barra inferior.
- El título de una tarjeta va sobre su borde. Lo elegido va en bloque relleno.
- Los círculos se vuelven cuadros: casillas, interruptores, colores y FAB.
- Una materia con nombre largo usa hasta tres líneas; las dos tarjetas de su fila crecen parejas.

Linterna conserva las esquinas y el relieve de Kairos.

## Componentes

| Componente | Reglas |
|---|---|
| **Reloj Kairos** | Carátula de 100 marcas. Se apagan conforme pasa el tiempo; cada cuarta marca es más larga. En pausa, las marcas pasan a `textoSecundario` y «Terminar ciclo» toma el lugar de «Después, …». |
| **Reloj Cesio** | Bloque de color con una celda por minuto. En pausa, el bloque conserva el color de su fase, suavizado sobre `elevada` (45 % en claro y 30 % en oscuro), con texto y celdas en `texto`; «Terminar ciclo» toma el lugar de los minutos. |
| **Botones de sesión** | 76 de alto. Pausa o Reanudar en `texto`; Descanso o Concentrarme en `elevada`. |
| **Elemento** | Tarjeta de Inicio: sesiones, símbolo, nombre y dato. Estados: ahora, alta, media y normal. Tocar la de ahora la quita. |
| **Materia** | Bloque para el horario y celda para la lista, con su color. |
| **Apunte** | Celda de 121 × 150 en tres columnas, dos con letra grande. La foto va recortada y sin sombra; el documento, en `elevada`, con su tipo y su nombre. Tocar lo abre y mantener pregunta si se elimina. Si no se pudo subir, lleva el ícono de aviso; si se quitó del cuaderno, una nube tachada: «Solo en tu teléfono». |
| **Franja del cuaderno** | Arriba de los apuntes de una materia, en `elevada`: ícono, estado y una acción. Dice qué espera, qué se subió y qué falló. Mientras Gemini lee, el ícono es el orbe. Mientras sube no lleva ícono ni acción: el porcentaje y una línea de 4 con la pista en `textoSecundario` al 30 %, que avanza con lo ya mandado y nunca retrocede. En Terminal es `[####··]` y en Linterna lleva un punto de luz en la punta. Lo que se quitó del cuaderno va en una segunda línea, con «Volver a subir». TalkBack anuncia al empezar y al terminar, no cada porcentaje. |
| **Campo que crece** | «¿Qué sabes y qué te confunde?»: sin tope de renglones. Vacío enseña, en `textoSecundario`, frases que solo guían; TalkBack lee la pregunta y la ayuda, no las frases. La pantalla se desplaza y el cursor queda a la vista sobre el teclado. Al llegar al límite de caracteres, lo dice. |
| **Pestaña Apuntes** | «Tu última clase», con cámara, archivo y «Preparar repaso»; debajo, todas las materias en las celdas de Sesiones, con sus apuntes y, al pie, lo más útil. Una materia abre una sola lista: la franja, la fila Temario si ya hay uno y las clases por fecha, con los mismos tres botones fijos abajo, también sin apuntes. «Guardar en» dice si es de una clase o del temario. |
| **Pasos** | «Preparar repaso»: tres círculos de 28, cuadros en Terminal, que crecen con la letra, unidos por una línea de 2. Los hechos llevan palomita y se tocan para volver; el actual va en `concentracion` y su nombre en `texto`. TalkBack dice «Paso 2 de 3, Qué sabes». |
| **Orbe de lectura** | 32 dp, en la versión de texto del acento, junto a «Gemini los está leyendo». Cada estilo dibuja el suyo: en Kairos, un globo de puntos que recorre una luz; en Cesio, un cubo de Rubik redondo que se revuelve y se resuelve; en Terminal, el mismo globo escrito con `·`, `+` y `#`; en Linterna, un globo de celdas con la misma luz. Es adorno para TalkBack. |
| **Fecha encontrada** | La franja del cuaderno, bajo el campo: «¿Examen el jueves 4 feb?» y «Agregar», o «Cambiar» si ya había otra. |
| **Navegación** | Cuatro destinos con ícono y etiqueta: Inicio, Sesiones, Apuntes y Estadísticas. Si un nombre no cabe, se encoge; nunca se corta. El activo usa `concentracion` y una píldora superior. |
| **FAB** | Círculo de 56. Se abre en tres acciones con etiqueta: sesión, examen y materia. |
| **Snackbar** | Ícono, una línea y acción. Sube en 250 ms y se va a los 4 s. |
| **Mapa de calor** | Una columna por semana, de lunes a domingo. Celdas de hasta 48 × 42 con 6 de separación; el ancho que sobra se reparte entre las columnas. Si la columna es más angosta, el alto baja en proporción; con seis columnas se queda en el de cinco, para no perder toque. |
| **Calendario** | Un mes, de lunes a domingo. Filas de 48 dp con una marca de 40. |
| **Exámenes anteriores** | Fila al final de la lista, solo si hay. Cada uno lleva Eliminar y, si se archivó y aún no pasa, Recuperar. |
| **Diálogo** | Título, texto breve y dos botones sobre fondo oscurecido. El principal va en rojo si borra o pierde algo; si no, en `concentracion`. Con una sola salida lleva un botón, a todo lo ancho. Se cierra con Atrás, con Esc y al tocar fuera. |
| **Deslizar** | A la izquierda aparecen Archivar y Eliminar. Las mismas acciones existen para TalkBack. |
| **Buscador** | Sugerencias con la coincidencia en negrita y búsquedas recientes. |
| **Esqueletos** | Solo donde se espera a la red. Aparecen tras 150 ms, duran al menos 300 ms y miden lo mismo que lo que llega. Lo local solo reserva su espacio. TalkBack dice «Cargando» una vez. |
| **Jalar para actualizar** | Solo en Materias y con Classroom conectado. El indicador es una carátula pequeña. |

### Componentes de Terminal y Linterna

| Componente | Terminal | Linterna |
|---|---|---|
| **Reloj** | Hoja de 50 × 30 letras: una por segundo. Repite el nombre de la materia, como se escribió, y las cifras se forman con `#` | 25 curvas alrededor de las cifras; se apaga una por cada 1/25 de la fase. Un punto de luz marca la que sigue |
| **Sesiones** | `[######] [##····]` | La barra de Kairos, con un punto de luz en la punta del tramo actual |
| **Título de pantalla** | `> estadísticas_`. En una pantalla de detalle, volver o cerrar ocupa el lugar de `>` | Igual que en Kairos |
| **Barra inferior** | Solo palabras, con un bloque de acento | Igual, con un resplandor leve en el indicador |
| **Mapa de calor** | Bloques de un tono con la orilla pixelada. El día elegido va entre `[ ]`, a 2 de distancia por los cuatro lados | Igual que en Kairos |
| **Horas por materia** | `[####····]` | Igual que en Kairos |
| **Examen** | Se marca con `!`, además del color | Igual que en Kairos |

**Apariencia** muestra los cuatro estilos en dos columnas, con su reloj quieto como vista previa, después los tres colores del estilo elegido y al final el modo.

### Respuesta al tocar

Cada elemento da **una sola** respuesta. Empieza al bajar el dedo y no se dispara al desplazar una lista. Se elige en el componente, con `Touch`.

| Elemento | Respuesta |
|---|---|
| Botón principal, FAB, Pausa y Descanso | Baja a 0.97 y su sombra se acorta |
| Tarjetas y filas que abren algo o eligen materia | Cambian un poco de tono |
| Botones de solo ícono o de texto, y días del calendario | Onda recortada a su forma |
| Pestañas, días del horario y barra inferior | Nada: responde el indicador al moverse. Solo viaja al tocar: el horario abre ya en hoy |
| Interruptores y opciones | Solo su propio cambio |

Con teclado, el foco siempre se ve.

## Movimiento

- Splash: el logo crece de 85 a 100 %. Máximo 1.5 s en total.
- Pantallas: 250 ms al entrar y 180 al salir. Las salidas son más cortas que las entradas.
- Pestañas, días, meses y destinos: 200 ms al entrar y 90 al salir. Lo que se ve muchas veces al día es casi instantáneo.
- Curvas, tiempos y resortes salen de `KairosMotion`. Se animan posición, escala, giro y opacidad, leídos al dibujar.
- Resorte sin rebote, rigidez 400. El rebote se reserva para el onboarding.
- Nada se anima solo por adorno: cada movimiento explica un cambio o confirma una acción.
- Todo se puede interrumpir y sigue desde donde va.

### Onboarding

Se ve una sola vez, así que puede durar más. Cada ilustración entra una vez y queda quieta; el texto y los botones están disponibles desde el primer momento.

| Pantalla | Qué se mueve |
|---|---|
| 1 · El tiempo | Las marcas de la carátula se encienden en orden (700 ms) mientras la manecilla gira a su lugar. |
| 2 · Las materias | Las celdas entran en cascada, con 40 ms entre una y otra, opacidad y 12 dp de subida. |
| 3 · Los exámenes | Aparece el calendario; luego se marcan los dos avisos y al final el examen, con un rebote sutil. |

Al deslizar, la ilustración sigue al dedo, un poco más lenta que el texto. La píldora de progreso se estira hacia el paso nuevo.

### Dentro de la app

| Dónde | Movimiento |
|---|---|
| Marcas del reloj | Se apagan una por una, con fundido de 200 ms. |
| Indicador de barra, pestañas, días y modo | Uno solo, que viaja con resorte. El texto y el ícono cambian de color a la par. |
| Pestañas, días y destinos | El contenido entra 24 dp desde el lado hacia el que se avanza, con fundido. |
| Detalle, como Ajustes | Entra desde el final y sale por ahí mismo. |
| Formularios y Buscar | Suben desde abajo y al cerrar bajan. El gesto de volver muestra esa misma salida. |
| Pasos de «Preparar repaso» | El contenido entra 24 dp desde el lado hacia el que se avanza y la línea se llena con resorte. |
| Orbe de lectura | Una vuelta dura 11 s en Kairos y Linterna, y 12 en Cesio; en Terminal no gira, cambian sus letras. La luz pasa cada 2.8 s y cada giro del cubo dura 0.65. Sin destellos. Corre solo si se ve; con las animaciones desactivadas queda quieto. |
| Cambio de fase | El color pasa de concentración a descanso en 400 ms. |
| Cambio de tema o de modo | Todo cambia a la vez, sin animación. |
| Pausa y reanudar | El ícono cambia con fundido y escala desde 0.8 (180 ms), y el reloj cambia de color a la par. |
| Botones al tocar | Bajan a 0.97. |
| FAB | El signo gira a una X y las acciones suben en cascada. |
| Borrar o archivar | La fila sale y las demás suben con resorte. |
| Deslizar una fila | Al soltarla, sigue con la velocidad del dedo. |
| Cambio de materia | La tarjeta elegida va a su lugar con resorte y las demás se recorren. |
| Cambio de mes | Entra por el lado hacia el que se avanza, en el calendario y en Estadísticas. |
| Mapa de calor | Cada vez que se entra, las celdas se encienden en diagonal hasta su nivel, en 450 ms en total. No se repite al elegir un día, cambiar de mes, girar o volver a la app. |

- Con «Quitar animaciones» activo, solo fundidos de hasta 100 ms.

### Movimiento de Terminal y Linterna

| Dónde | Terminal | Linterna |
|---|---|---|
| Al tocar | La pieza se hunde 4 en diagonal sobre su sombra (90 ms), se queda abajo mientras se mantiene y vuelve al soltar (90 ms), sin rebote | Como en Kairos |
| Al entrar | El título se escribe: 45 ms por letra y 420 como máximo. El contenido no lo espera | La luz sale del centro y enciende las curvas |
| Mientras corre | Una letra por segundo | Las curvas ondulan despacio y el punto respira cada 4 s |
| Fin de fase | Una franja diagonal revuelve las letras y limpia la hoja (1.1 s) | Una onda sale del centro y repinta todo (1.1 s) |
| Pausa | Se apaga y el cursor se detiene | Se atenúa y todo queda quieto |

**Para no marear ni afectar a personas con epilepsia:** las curvas se mueven a 6 dp por segundo como máximo, sin giro ni zoom, y nunca se tocan; las cifras no se mueven. El fin de fase es un solo cambio de luz, sin destellos. Con las animaciones del sistema desactivadas no hay vaivén, onda ni título que se escribe.

## Textos

- Español claro, de tú, con mayúscula solo al inicio.
- Los botones dicen lo que hacen: «Guardar examen», no «Aceptar».
- Los errores dicen qué pasó y qué hacer.
