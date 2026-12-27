package ch.heliolune.astro

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class MoonTest {
    @Test
    fun fullMoonMatchesPythonReference() {
        val m = Moon.position(Instant.parse("2025-01-13T22:27:00Z"), 46.52, 8.10)
        assertEquals(0.998416, m.illuminatedFraction, 0.0001)
        assertEquals(64.289488, m.elevation, 0.001)
        assertEquals(138.638200, m.azimuth, 0.001)
    }

    @Test
    fun newMoonMatchesPythonReference() {
        val m = Moon.position(Instant.parse("2025-01-29T12:36:00Z"), 46.52, 8.10)
        assertEquals(0.001125, m.illuminatedFraction, 0.0001)
        assertEquals(20.134893, m.elevation, 0.001)
        assertEquals(192.707001, m.azimuth, 0.001)
    }

    @Test
    fun juneMoonMatchesPythonReference() {
        val m = Moon.position(Instant.parse("2025-06-21T12:00:00Z"), 46.52, 8.10)
        assertEquals(28.075593, m.elevation, 0.001)
        assertEquals(264.169517, m.azimuth, 0.001)
        assertEquals(0.209214, m.illuminatedFraction, 0.0001)
        assertEquals(359486.295, m.distanceKm, 1.0)
        assertEquals(32.597188, m.raGeocentric, 0.001)
        assertEquals(16.868718, m.decGeocentric, 0.001)
    }
}
