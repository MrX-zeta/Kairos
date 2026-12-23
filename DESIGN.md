# Diseño de Kairos

Instrumento de precisión sobre fondo oscuro: un cronómetro que se lee de lejos y materias tratadas como elementos de la tabla periódica.

**Fuente visual:** [Figma](https://www.figma.com/design/iUIvlnRv8V5rITdFsXYpJV). Kit de marca `24:5072`, componentes `15:532`. Si este archivo y Figma no coinciden, manda Figma.

## Principios

- **El cronómetro es el protagonista.** Nada compite con él en Inicio.
- **Bento con jerarquía.** El tamaño de cada tarjeta dice su importancia.
- **Un color, un significado.** Concentración, descanso y examen nunca intercambian colores.
- **Elevación por luz.** Lo elevado es más claro que el fondo, con un filo superior tenue y una sombra negra. Sin brillos de color.

## Logotipo

Un disco de reloj donde la K es el hueco que cortan las manecillas. La porción derecha es la sesión y lleva el color de concentración.

- Espacio libre: un cuarto del diámetro.
- Ícono adaptativo: fondo `concentracion`, disco `sobreAcento`, dentro de la zona segura de 66 dp.
- No girar, no separar sus piezas y no cambiar la porción a otro color, salvo en una tinta.

## Color

### Temas

El usuario elige un estilo y uno de sus tres colores. El inicial es Kairos, Brasa. Sin color dinámico de Android.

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

Todos los pares de texto cumplen 4.5:1 o más.

### Materias

Iguales en los seis temas. El fondo llena la tarjeta; la tinta va en símbolo, profesor y horario; el nombre va en blanco.

| Color | Fondo | Tinta | Palabras que lo sugieren |
|---|---|---|---|
| Verde | `#12291D` | `#7FE0A3` | servidores, linux, sistemas |
| Turquesa | `#0E2C2E` | `#6FD6D0` | redes, seguridad, nube |
| Azul | `#132540` | `#8FBCFF` | datos, sql, análisis |
| Violeta | `#271B3D` | `#C9A6F5` | programación, inteligencia artificial, software |
| Rosa | `#3A1828` | `#F5A0C0` | idiomas, comunicación, diseño |
| Coral | `#3A1B15` | `#FF9C85` | electrónica, hardware, física |
| Ámbar | `#33260D` | `#F2C265` | cálculo, estadística, álgebra |
| Oliva | `#262B10` | `#C5D36B` | gestión, administración, proyectos, ética |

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
- **Área táctil:** 48 dp como mínimo. En una pantalla de 360 dp, las celdas del mapa de calor miden 47 y la separación completa el toque.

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
| **Jalar para actualizar** | Solo en Materias y con Classroom conectado. El indicador es una carátula pequeña. |

## Movimiento

- Splash: el logo crece de 85 a 100 %. Máximo 1.5 s en total.
- Pantallas: 250 ms. Las salidas son más cortas que las entradas.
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
| Cambio de fase | El color pasa de concentración a descanso en 400 ms. |
| Pausa y reanudar | El ícono cambia con fundido y escala desde 0.8 (180 ms). |
| Botones al tocar | Bajan a 0.97. |
| FAB | El signo gira a una X y las acciones suben en cascada. |
| Borrar o archivar | La fila sale y las demás suben con resorte. |
| Deslizar una fila | Al soltarla, sigue con la velocidad del dedo. |
| Cambio de materia | La tarjeta elegida va a su lugar con resorte y las demás se recorren. |
| Cambio de mes | Entra por el lado hacia el que se avanza, en el calendario y en Estadísticas. |
| Mapa de calor | Las semanas aparecen en orden, solo la primera vez que se abre. |

- Con «Quitar animaciones» activo, solo fundidos de hasta 100 ms.

## Textos

- Español claro, de tú, con mayúscula solo al inicio.
- Los botones dicen lo que hacen: «Guardar examen», no «Aceptar».
- Los errores dicen qué pasó y qué hacer.

## Pendiente

El modo claro no está diseñado. Mientras tanto la app es solo oscura y no muestra el interruptor.
