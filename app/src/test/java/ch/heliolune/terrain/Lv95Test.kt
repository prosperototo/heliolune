package ch.heliolune.terrain

import org.junit.Assert.assertEquals
import org.junit.Test

class Lv95Test {
    @Test
    fun bernReferencePoint() {
        val point = Lv95.fromWgs84(46.95108288725514, 7.438632495247306)
        assertEquals(2600000.0, point.e, 1.5)
        assertEquals(1200000.0, point.n, 1.5)
    }

    @Test
    fun lv03IsLv95MinusFalseOffsets() {
        val lv95 = Lv95.fromWgs84(46.52, 8.10)
        val lv03 = Lv95.fromWgs84ToLv03(46.52, 8.10)
        assertEquals(lv95.e - 2000000.0, lv03.e, 1e-9)
        assertEquals(lv95.n - 1000000.0, lv03.n, 1e-9)
        assertEquals(650750.247, lv03.e, 0.01)
        assertEquals(152291.121, lv03.n, 0.01)
    }

    @Test
    fun inverseBernReferencePoint() {
        val (lat, lon) = Lv95.toWgs84(2600000.0, 1200000.0)
        assertEquals(46.95108288725514, lat, 1e-6)
        assertEquals(7.438632495247306, lon, 1e-6)
    }

    @Test
    fun inverseRoundTrip() {
        for ((lat, lon) in listOf(46.52 to 8.10, 46.0 to 7.0, 47.5 to 9.5, 45.9 to 6.5)) {
            val point = Lv95.fromWgs84(lat, lon)
            val (backLat, backLon) = Lv95.toWgs84(point.e, point.n)
            assertEquals(lat, backLat, 1e-6)
            assertEquals(lon, backLon, 1e-6)
            val lv03 = Lv95.fromWgs84ToLv03(lat, lon)
            val (backLat03, backLon03) = Lv95.toWgs84FromLv03(lv03.e, lv03.n)
            assertEquals(lat, backLat03, 1e-6)
            assertEquals(lon, backLon03, 1e-6)
        }
    }

    @Test
    fun parseSwissCoordinates() {
        assertEquals(2650750.25, Lv95.parseCoordinate("2'650'750.25")!!, 1e-9)
        assertEquals(1152291.121, Lv95.parseCoordinate("1'152'291.121")!!, 1e-9)
        assertEquals(650750.247, Lv95.parseCoordinate("650750.247")!!, 1e-9)
        assertEquals(650750.247, Lv95.parseCoordinate("650'750,247")!!, 1e-9)
        assertEquals(650750.0, Lv95.parseCoordinate(" 650 750 ")!!, 1e-9)
        assertEquals(null, Lv95.parseCoordinate("abc"))
    }

    @Test
    fun formatSwissCoordinates() {
        assertEquals("2'650'750.2", Lv95.formatSwiss(2650750.247))
        assertEquals("1'152'291.1", Lv95.formatSwiss(1152291.121))
        assertEquals(2650750.2, Lv95.parseCoordinate(Lv95.formatSwiss(2650750.247))!!, 1e-9)
    }
}
