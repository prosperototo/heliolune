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
}
