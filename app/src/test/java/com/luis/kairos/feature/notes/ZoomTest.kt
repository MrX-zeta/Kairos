package com.luis.kairos.feature.notes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomTest {
    private val screen = Size(1000f, 2000f)

    /** Llena el ancho y deja 500 arriba y abajo. */
    private val photo = Size(1000f, 1000f)

    @Test
    fun el_punto_bajo_los_dedos_no_se_mueve() {
        val zoom = Zoom().moved(Offset(700f, 1000f), Offset.Zero, 3f, screen, photo)
        assertEquals(3f, zoom.scale)
        // El punto estaba 200 a la derecha del centro: ahora está a 600, y la foto se corre 400 para que siga en 200.
        assertEquals(Offset(-400f, 0f), zoom.offset)
    }

    @Test
    fun no_se_sale_de_la_pantalla_ni_se_aleja_de_mas() {
        val far = Zoom().moved(Offset(500f, 1000f), Offset(9_000f, 9_000f), 3f, screen, photo)
        assertEquals(Offset(1000f, 500f), far.offset)
        val back = far.moved(Offset(0f, 0f), Offset(50f, 50f), 0.1f, screen, photo)
        assertEquals(1f to 0f, back.scale to back.offset.getDistance())
        assertEquals(6f, far.moved(Offset(0f, 0f), Offset.Zero, 50f, screen, photo).scale)
    }
}
