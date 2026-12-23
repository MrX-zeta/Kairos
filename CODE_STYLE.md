# Estilo de código de Kairos

## Herramientas

- **Formato:** estilo oficial de Kotlin (`kotlin.code.style=official`), con el formateador de Android Studio.
- **Revisión:** Android Lint, con `.\gradlew.bat lintDebug`.
- **Versiones:** solo en `gradle/libs.versions.toml`.
- Sin ktlint ni detekt por ahora.

## Idioma

Código en inglés. Comentarios, pruebas, commits y documentos en español. Los textos visibles van en `strings.xml`, con el español como idioma base.

## Nombres

| Qué | Forma | Ejemplo |
|---|---|---|
| Pantalla | `*Screen` | `HomeScreen` |
| ViewModel y su estado | `*ViewModel`, `*UiState` | `HomeViewModel`, `HomeUiState` |
| Componente reutilizable | `Kairos*` | `KairosSwitch`, `KairosSnackbar` |
| Componente de una pantalla | Nombre directo, `private` | `ExamRow` |
| Entidad y DAO | `*Entity`, `*Dao` | `ExamEntity`, `ExamDao` |
| Repositorio | `*Repository` | `ExamRepository` |
| Evento de un componente | `on` y verbo | `onDelete` |
| Texto | pantalla, elemento | `exams_delete_title` |
| Ícono | `ic_*` | `ic_skip` |

Los componentes de Figma se traducen así: Elemento es `PriorityCard`, Materia es `SubjectCard`, Botón de sesión es `SessionButton`.

## Compose

- El primer parámetro opcional es `modifier: Modifier = Modifier`.
- Una pantalla se divide en dos: la que conecta la ViewModel y la que solo recibe estado y lambdas. La segunda lleva `@Preview`.
- El estado se lee con `collectAsStateWithLifecycle`.
- Las listas usan `key`.
- Colores, fuentes, formas, espacios y duraciones salen de `KairosTheme`.
- Los botones de solo ícono llevan descripción; los íconos decorativos, `null`.

## Reglas

- Primero se reutiliza lo que hay; luego la plataforma; al final se escribe algo nuevo.
- `val` antes que `var`, y datos inmutables en el estado.
- Visibilidad mínima: `private` si nadie más lo usa.
- Los repositorios exponen `Flow` para leer y `suspend` para escribir.
- El reloj y los *dispatchers* se inyectan cuando la lógica depende de ellos.
- Tablas y tipos siguen [DATABASE.md](DATABASE.md).

## Comentarios

Explican **por qué**, no qué. Una línea basta. Los atajos dicen su límite:

```kotlin
// atajo: revisa todas las materias en memoria; cambiar a consulta si pasan de cientos
```

Sin código comentado y sin `TODO` sueltos: lo pendiente va al reporte.

## Errores

- Un error esperado es parte del resultado y se modela con un tipo sellado. Una excepción es para lo inesperado.
- Se captura el tipo concreto, en el punto donde se puede hacer algo.
- `CancellationException` siempre se vuelve a lanzar.
- El usuario ve qué pasó y qué hacer, nunca el mensaje técnico.
- Classroom puede fallar sin afectar al cronómetro ni a los datos.
- Los registros siguen la lista de [SECURITY.md](SECURITY.md).

## Nunca

- Hex, `dp` o duraciones repetidas dentro de una pantalla.
- `!!`, `GlobalScope`, `runBlocking` en la app o `Thread.sleep`.
- `catch` vacío.
- DAO o DataStore desde una pantalla.
- Una librería nueva sin que la tarea la pida.
- Interfaces con una sola implementación, salvo que una prueba la necesite.
- Capas, opciones o parámetros «para después».

## Commits

En español, en presente y con un solo tema: «Agrega los seis temas de color». Sin coautoría ni pies generados. Ramas: `feature/`, `fix/` o `docs/` y un nombre corto.
