package ch.heliolune.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwissMapMathTest {
    private val observerE = 650750.247
    private val observerN = 152291.121

    @Test
    fun resolutionsMatchCapabilities() {
        assertEquals(4000.0, SwissMapMath.resolution(0), 1e-6)
        assertEquals(10.0, SwissMapMath.resolution(20), 1e-6)
        assertEquals(0.25, SwissMapMath.resolution(27), 1e-9)
    }

    @Test
    fun tileCoordMatchesRealWmtmTile() {
        val coord = SwissMapMath.tileCoord(observerE, observerN, 20)
        assertEquals(TileCoord(20, 77, 90), coord)
        assertEquals(
            "https://wmts.geo.admin.ch/1.0.0/ch.swisstopo.pixelkarte-farbe/default/current/21781/20/77/90.jpeg",
            SwissMapMath.tileUrl(coord)
        )
    }

    @Test
    fun visibleTilesCoverViewport() {
        val tiles = SwissMapMath.visibleTiles(observerE, observerN, 20, 1000.0, 600.0)
        assertTrue(tiles.isNotEmpty())
        for (tile in tiles) {
            assertTrue(tile.leftPx > -256.0)
            assertTrue(tile.topPx > -256.0)
            assertTrue(tile.leftPx < 1000.0)
            assertTrue(tile.topPx < 600.0)
        }
        val res = SwissMapMath.resolution(20)
        val viewLeftE = observerE - 500.0 * res
        for (tile in tiles) {
            assertEquals(
                (SwissMapMath.tileLeftE(tile.coord) - viewLeftE) / res,
                tile.leftPx,
                1e-6
            )
        }
    }

    @Test
    fun prefetchCountsFor20kmRegion() {
        val coords = SwissMapMath.prefetchCoords(observerE, observerN, 10000.0, 18..20)
        assertEquals(coords.size, coords.distinct().size)
        assertTrue(coords.all { it.zoom in 18..20 })
        for (zoom in 18..20) {
            assertTrue(coords.contains(SwissMapMath.tileCoord(observerE - 10000.0, observerN + 10000.0, zoom)))
            assertTrue(coords.contains(SwissMapMath.tileCoord(observerE + 10000.0, observerN - 10000.0, zoom)))
        }
        println("tuiles a precharger: ${coords.size}")
    }

    @Test
    fun tileCoordClampedToMatrix() {
        val southWest = SwissMapMath.tileCoord(0.0, 0.0, 20)
        assertEquals(0, southWest.col)
        assertEquals(124, southWest.row)
        val northWest = SwissMapMath.tileCoord(0.0, 9000000.0, 20)
        assertEquals(0, northWest.row)
        assertEquals(0, northWest.col)
    }
}
