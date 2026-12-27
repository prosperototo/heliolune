package ch.heliolune.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SwissTileCacheTest {
    @Test
    fun writeReadRoundTrip() {
        val root = Files.createTempDirectory("tiles-test").toFile()
        val cache = SwissTileCache(root)
        val coord = TileCoord(20, 77, 90)
        assertNull(cache.read(coord))
        val bytes = byteArrayOf(1, 2, 3, 4)
        cache.write(coord, bytes)
        assertTrue(cache.tileFile(coord).exists())
        assertEquals(bytes.toList(), cache.read(coord)?.toList())
        root.deleteRecursively()
    }

    @Test
    fun cachePathStructure() {
        val cache = SwissTileCache(File("/tmp/tiles"))
        assertEquals(
            "/tmp/tiles/20/77/90.jpeg",
            cache.tileFile(TileCoord(20, 77, 90)).path
        )
    }
}
