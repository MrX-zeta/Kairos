package com.luis.kairos.core.data

/** Cómo se dibujan los componentes. Cuáles cambian está en DESIGN.md; ninguna pantalla lo pregunta. */
enum class AppStyle { KAIROS, CESIUM, TERMINAL }

/** [SYSTEM] sigue al teléfono. DataStore guarda su nombre: no se renombran. */
enum class AppMode { SYSTEM, LIGHT, DARK }

/** Los temas, tres por estilo. DataStore guarda su nombre: no se renombran. */
enum class AppTheme(val style: AppStyle) {
    EMBER(AppStyle.KAIROS),
    STEEL(AppStyle.KAIROS),
    BONE(AppStyle.KAIROS),
    GROUPS(AppStyle.CESIUM),
    BLUE_LINE(AppStyle.CESIUM),
    PALE_GOLD(AppStyle.CESIUM),
    AMBER(AppStyle.TERMINAL),
    MAGENTA(AppStyle.TERMINAL),
    MINT(AppStyle.TERMINAL),
}
