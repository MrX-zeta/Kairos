package com.luis.kairos.core.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Los límites del vaivén, por mareo y epilepsia, sobre la función que dibuja. Una unidad es 1 dp en un teléfono. */
class LanternClockTest {
    private val curves = LanternCurves()
    private val times = List(600) { it * 0.5f }

    /** Las curvas como van en ese momento. */
    private fun at(time: Float, calm: Float = 1f): List<List<Offset>> {
        curves.move(time, calm)
        return List(CURVES) { curve -> List(CURVE_STEPS) { curves.point(curve, it) } }
    }

    private fun farthest(a: List<Offset>, b: List<Offset>) = a.zip(b).maxOf { (from, to) -> (to - from).getDistance() }

    @Test
    fun `ninguna curva pasa de 6 dp por segundo`() {
        val step = 0.05f
        val fastest = times.maxOf { time -> at(time).zip(at(time + step)).maxOf { (from, to) -> farthest(from, to) / step } }
        assertTrue("$fastest dp por segundo", fastest in 1f..6f)
    }

    @Test
    fun `se mueven hasta 10 dp afuera y 2 dp junto al centro`() {
        val still = at(0f, calm = 0f)
        val outside = times.maxOf { farthest(still.first(), at(it).first()) }
        val inside = times.maxOf { farthest(still.last(), at(it).last()) }
        assertTrue("afuera $outside", outside <= 10f)
        assertTrue("junto al centro $inside", inside <= 2f)
    }

    @Test
    fun `las curvas nunca se tocan`() {
        val closest = times.filter { it % 5 == 0f }.minOf { time ->
            at(time).zipWithNext().minOf { (outer, inner) ->
                outer.withIndex().minOf { (step, point) ->
                    (-12..12).minOf { point.distanceTo(inner[(step + it).mod(CURVE_STEPS)], inner[(step + it + 1).mod(CURVE_STEPS)]) }
                }
            }
        }
        assertTrue("$closest dp entre dos curvas", closest > CURVE_WIDTH)
    }

    @Test
    fun `en una pantalla ancha se mueven menos`() {
        val still = at(3f, calm = 0f).first()
        assertTrue(farthest(still, at(3f, calm = 0.5f).first()) < farthest(still, at(3f).first()) * 0.6f)
    }

    @Test
    fun `la malla lleva el grosor de cada curva, con un pixel de borde suave`() {
        val mesh = CurveMesh()
        val curves = LanternCurves().apply { move(3f) }
        repeat(CURVES) { curve -> mesh.trace(curve, 4f, Color.White) { curves.point(curve, it) } }
        fun corner(at: Int) = Offset(mesh.places[at * 2], mesh.places[at * 2 + 1])
        repeat(CURVES * CURVE_STEPS) {
            val middle = curves.point(it / CURVE_STEPS, it % CURVE_STEPS)
            listOf(2.5f, 1.5f, 1.5f, 2.5f).forEachIndexed { corner, reach ->
                assertEquals(reach, (corner(it * 4 + corner) - middle).getDistance(), 0.01f)
            }
            assertEquals(5f, (corner(it * 4) - corner(it * 4 + 3)).getDistance(), 0.01f)
        }
    }

    /** Al segmento de [a] a [b]. */
    private fun Offset.distanceTo(a: Offset, b: Offset): Float {
        val along = b - a
        val part = (((x - a.x) * along.x + (y - a.y) * along.y) / along.getDistanceSquared()).coerceIn(0f, 1f)
        return (this - a - along * part).getDistance()
    }
}
