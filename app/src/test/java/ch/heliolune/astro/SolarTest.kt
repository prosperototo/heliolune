package ch.heliolune.astro

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class SolarTest {
    @Test
    fun juneSolsticeMatchesPythonReference() {
        val p = Solar.position(Instant.parse("2025-06-21T12:00:00Z"), 46.52, 8.10)
        assertEquals(66.114006, p.elevation, 0.001)
        assertEquals(197.511938, p.azimuth, 0.001)
        assertEquals(23.437986, p.declination, 0.001)
        assertEquals(-1.874593, p.equationOfTime, 0.001)
        assertEquals(0.262304, p.semiDiameter, 0.0001)
    }

    @Test
    fun decemberSolsticeMatchesPythonReference() {
        val p = Solar.position(Instant.parse("2025-12-21T12:00:00Z"), 46.52, 8.10)
        assertEquals(19.614355, p.elevation, 0.001)
        assertEquals(188.326290, p.azimuth, 0.001)
        assertEquals(-23.438296, p.declination, 0.001)
    }

    @Test
    fun morningMatchesPythonReference() {
        val p = Solar.position(Instant.parse("2025-04-05T06:30:00Z"), 46.52, 8.10)
        assertEquals(14.746009, p.elevation, 0.001)
        assertEquals(96.632189, p.azimuth, 0.001)
    }

    @Test
    fun equinoxEquatorNearZenith() {
        val p = Solar.position(Instant.parse("2025-03-20T12:00:00Z"), 0.0, 0.0)
        assertEquals(88.158792, p.elevation, 0.001)
        assertEquals(0.051878, p.declination, 0.001)
    }

    @Test
    fun southernHemisphereMatchesPythonReference() {
        val p = Solar.position(Instant.parse("2025-01-15T03:00:00Z"), -33.87, 151.21)
        assertEquals(72.298165, p.elevation, 0.001)
        assertEquals(312.647833, p.azimuth, 0.001)
    }
}
