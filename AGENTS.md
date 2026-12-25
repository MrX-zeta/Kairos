# Instrucciones para agentes

## El proyecto

Kairos es una app nativa de Android para estudiar con Pomodoro: cronómetro, materias, exámenes y estadísticas. Kotlin, Compose, Room y DataStore, en un solo módulo y sin servidor.

- **Arquitecto:** decide, diseña y escribe la tarea.
- **Desarrollador (tú):** implementa la tarea, etapa por etapa, y reporta.
- **Brian:** prueba en el teléfono y decide qué se publica.

## En Claude Code

- Este archivo se carga desde `CLAUDE.md`.
- Usa el plugin **ponytail** en nivel **full** en todas las tareas. No lo bajes ni lo apagues.
- Si la tarea toca la interfaz, carga `/impeccable`, `/ui-ux-pro-max` y `/figma:figma-design-to-code`.
- Si la tarea lleva movimiento, carga `/animate` para construirlo e `/improve-animations` para auditarlo. Están pensadas para web: aplica sus criterios con las API de animación de Compose.
- Si una skill o Figma no están disponibles, dilo en el reporte y sigue con `DESIGN.md`. No inventes lo que falta.
- Responde breve y en español.

## Antes de tocar algo, lee

1. `ai/handoff/siguiente.md`, siempre y completo.
2. Solo el documento que la tarea necesite:

| Si tocas | Lee |
|---|---|
| Reglas o alcance | [PRODUCT.md](PRODUCT.md) |
| Interfaz | [DESIGN.md](DESIGN.md) |
| Paquetes, cronómetro o avisos | [ARCHITECTURE.md](ARCHITECTURE.md) |
| Room o DataStore | [DATABASE.md](DATABASE.md) |
| Permisos, red, manifiesto o entradas | [SECURITY.md](SECURITY.md) |
| Cualquier código | [CODE_STYLE.md](CODE_STYLE.md) y [TESTING.md](TESTING.md) |

3. El grafo, `ai/context/knowledge-graph.json`, buscando con Grep el id que se cite. Nunca completo.

La carpeta `ai/` es local y no está en el repositorio. Si no existe, pide la tarea antes de empezar.

## Cómo se trabaja

1. Crea la rama que indica la tarea, siempre desde `development` actualizada.
2. Busca lo que ya existe antes de escribir algo nuevo.
3. Haz el cambio más pequeño que cumpla completo.
4. Prueba la lógica nueva y corre las órdenes de `TESTING.md`.
5. Haz commits atómicos en español y sube tu rama.
6. Si todo pasa, únela a `development` con `git merge --no-ff`, comprueba que compila y sube `development`.

Si trabajas con subagentes, solo el agente principal une ramas, usa el emulador y escribe el reporte.

Si dos fuentes se contradicen, mandan en este orden: la tarea, el grafo, Figma en lo visual y los documentos. Anota la contradicción en el reporte. Si te bloquea, detente y pregunta.

## Nunca

- Commits con `Co-Authored-By` ni pies generados.
- Tocar `main`, crear etiquetas o publicar releases: eso lo decide Brian.
- `git push --force`, `reset --hard` sobre ramas compartidas o borrar ramas remotas.
- Leer, imprimir o subir `local.properties`, llaves, `.env` o `client_secret*.json`.
- Editar el grafo o `siguiente.md`: son del arquitecto.
- Agregar funciones, librerías o permisos que la tarea no pide.
- Borrar o debilitar una prueba para que pase.
- Decir que algo funciona sin haberlo comprobado.

## Al terminar

1. Revisa la lista «Está hecho cuando» de [TESTING.md](TESTING.md) y la de la tarea.
2. Comprueba con `git status` que no quedó nada suelto ni aparece `ai/`, y que `development` está subida.
3. Reemplaza `ai/handoff/reporte.md` con su plantilla llena, en máximo una página: qué hiciste, dónde, qué comprobaste, qué no y tus dudas.
4. Detente. La siguiente tarea la escribe el arquitecto.
