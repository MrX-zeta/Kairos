# Diseño de Kairos

Instrumento de precisión: un cronómetro que se lee de lejos y materias tratadas como elementos de la tabla periódica.

**Fuente visual:** [Figma](https://www.figma.com/design/iUIvlnRv8V5rITdFsXYpJV). Kit de marca `24:5072`, componentes `15:532`. Si este archivo y Figma no coinciden, manda Figma.

## Principios

- **El cronómetro es el protagonista.** Nada compite con él en Inicio.
- **Bento con jerarquía.** El tamaño de cada tarjeta dice su importancia.
- **Un color, un significado.** Concentración, descanso y examen nunca intercambian colores.
- **Elevación por luz.** La luz viene de arriba a la izquierda, en claro y en oscuro. Sin brillos de color.

## Logotipo

Un disco de reloj donde la K es el hueco que cortan las manecillas. La porción derecha es la sesión y lleva el color de concentración.

- Espacio libre: un cuarto del diámetro.
- Ícono adaptativo: fondo `concentracion`, disco `sobreAcento`, dentro de la zona segura de 66 dp.
- No girar, no separar sus piezas y no cambiar la porción a otro color, salvo en una tinta.

## Color

### Temas

El usuario elige un estilo y uno de sus tres colores. El inicial es Kairos, Brasa. Sin color dinámico de Android.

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

Todos los pares de texto cumplen 4.5:1 o más, en ambos modos.

**El acento en un texto usa su versión de texto.** El vivo rellena botones, reloj y mapa de calor o dibuja un ícono; el de bloque es el fondo del reloj de Cesio. Sobre un relleno del color del texto va `superficie` en claro y `sobreAcento` en oscuro (`inverseOnSurface`).

### Materias

Iguales en los seis temas. El fondo llena la tarjeta; la tinta va en símbolo, profesor y horario; el nombre va en blanco sobre oscuro y en `#1B1B18` sobre claro.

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

**Inter** para la interfaz y el reloj de estilo Kairos. **Space Grotesk Bold** solo para símbolos, cifras y el reloj de estilo Cesio. Ambas con licencia OFL y empaquetadas en la app. El chino usa la fuente del sistema.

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

## Forma y espacio

- **Esquinas:** reloj 30, tarjetas y botones 22, controles chicos 16, pestañas 14.
- **Espacio:** 8 entre tarjetas, 16 de margen, 24 entre secciones.
- **Relieve:** lo elevado lleva cuatro capas. Solo es decoración: el contraste y los estados no dependen de él. El bloque del reloj de Cesio va plano.
- **Área táctil:** 48 dp como mínimo. En una pantalla de 360 dp, las celdas del mapa de calor miden 47 y la separación completa el toque.

### Relieve

| Capa | Posición y radio | Oscuro | Claro |
|---|---|---|---|
| Sombra | 5, 8 · 20 | negro 55 % | `#1C1C14` 15 % |
| Luz | −3, −3 · 10 | blanco 6 % | blanco 85 % |
| Filo interior | 1, 1 · 1 | blanco 13 %; vivo 35 % | blanco 90 %; vivo 30 % |
| Sombra interior | −2, −3 · 6 | negro 26 %; vivo 12 % | `#1C1C14` 7 %; vivo 14 % |

«Vivo» es un relleno de acento, de examen o del color del texto.

## Componentes

| Componente | Reglas |
|---|---|
| **Reloj Kairos** | Carátula de 100 marcas. Se apagan conforme pasa el tiempo; cada cuarta marca es más larga. En pausa, las marcas pasan a `textoSecundario` y «Terminar ciclo» toma el lugar de «Después, …». |
| **Reloj Cesio** | Bloque de color con una celda por minuto. En pausa, el bloque pasa a `elevada` y «Terminar ciclo» toma el lugar de los minutos. |
| **Botones de sesión** | 76 de alto. Pausa o Reanudar en `texto`; Descanso o Concentrarme en `elevada`. |
| **Elemento** | Tarjeta de Inicio: sesiones, símbolo, nombre y dato. Estados: ahora, alta, media y normal. Tocar la de ahora la quita. |
| **Materia** | Bloque para el horario y celda para la lista, con su color. |
| **Navegación** | Tres destinos con ícono y etiqueta. El activo usa `concentracion` y una píldora superior. |
| **FAB** | Círculo de 56. Se abre en tres acciones con etiqueta: sesión, examen y materia. |
| **Snackbar** | Ícono, una línea y acción. Sube en 250 ms y se va a los 4 s. |
| **Mapa de calor** | Una columna por semana, de lunes a viernes. Celdas cuadradas de hasta 48 dp; el ancho que sobra se reparte entre las columnas. |
| **Calendario** | Un mes, de lunes a domingo. Filas de 48 dp con una marca de 40. |
| **Exámenes anteriores** | Fila al final de la lista, solo si hay. Cada uno lleva Eliminar y, si se archivó y aún no pasa, Recuperar. |
| **Diálogo** | Título, texto breve y dos botones sobre fondo oscurecido. Se cierra con Atrás, con Esc y al tocar fuera. |
| **Deslizar** | A la izquierda aparecen Archivar y Eliminar. Las mismas acciones existen para TalkBack. |
| **Buscador** | Sugerencias con la coincidencia en negrita y búsquedas recientes. |
| **Esqueletos** | Solo donde se espera a la red. Aparecen tras 150 ms, duran al menos 300 ms y miden lo mismo que lo que llega. Lo local solo reserva su espacio. TalkBack dice «Cargando» una vez. |
| **Jalar para actualizar** | Solo en Materias y con Classroom conectado. El indicador es una carátula pequeña. |

### Respuesta al tocar

Cada elemento da **una sola** respuesta. Empieza al bajar el dedo y no se dispara al desplazar una lista. Se elige en el componente, con `Touch`.

| Elemento | Respuesta |
|---|---|
| Botón principal, FAB, Pausa y Descanso | Baja a 0.97 y su sombra se acorta |
| Tarjetas y filas que abren algo o eligen materia | Cambian un poco de tono |
| Botones de solo ícono o de texto, y días del calendario | Onda recortada a su forma |
| Pestañas, días del horario y barra inferior | Nada: responde el indicador al moverse |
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

## Textos

- Español claro, de tú, con mayúscula solo al inicio.
- Los botones dicen lo que hacen: «Guardar examen», no «Aceptar».
- Los errores dicen qué pasó y qué hacer.
