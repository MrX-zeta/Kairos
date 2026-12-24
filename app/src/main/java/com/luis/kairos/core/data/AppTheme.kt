package com.luis.kairos.core.data

/** El estilo cambia el cronómetro; el resto de la app es igual en ambos. */
enum class AppStyle { KAIROS, CESIUM }

/** [SYSTEM] sigue al teléfono. DataStore guarda su nombre: no se renombran. */
enum class AppMode { SYSTEM, LIGHT, DARK }

/** Los seis temas. DataStore guarda su nombre: no se renombran. */
enum class AppTheme(val style: AppStyle) {
    EMBER(AppStyle.KAIROS),
    STEEL(AppStyle.KAIROS),
    BONE(AppStyle.KAIROS),
    GROUPS(AppStyle.CESIUM),
    BLUE_LINE(AppStyle.CESIUM),
    PALE_GOLD(AppStyle.CESIUM),
}
