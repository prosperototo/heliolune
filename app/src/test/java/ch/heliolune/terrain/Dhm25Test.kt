package ch.heliolune.terrain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class Dhm25Test {
    private val gridText = """
        ncols 4
        nrows 3
        xllcorner 1000.0
        yllcorner 2000.0
        cellsize 25
        NODATA_value -9999
        10 11 12 13
        20 21 -9999 23
        30 31 32 33
    """.trimIndent() + "\n"

    private fun extract(observerE: Double, observerN: Double, halfSize: Double): DemGrid =
        Dhm25.extractRegion(
            ByteArrayInputStream(gridText.toByteArray()),
            observerE,
            observerN,
            halfSize
        )

    @Test
    fun fullGridExtraction() {
        val dem = extract(1050.0, 2037.5, 1000.0)
        assertEquals(3, dem.nrows)
        assertEquals(4, dem.ncols)
        assertEquals(25.0, dem.resolution, 1e-9)
        assertEquals(-50.0, dem.x0, 1e-9)
        assertEquals(-37.5, dem.y0, 1e-9)
        assertEquals(10.0, dem.heightAt(-37.5, 25.0), 1e-6)
        assertEquals(20.0, dem.heightAt(-37.5, 0.0), 1e-6)
        assertEquals(10.5, dem.heightAt(-25.0, 25.0), 1e-6)
        assertTrue(dem.heightAt(12.5, 0.0).isNaN())
        assertTrue(dem.heightAt(5000.0, 5000.0).isNaN())
    }

    @Test
    fun regionClipping() {
        val dem = extract(1010.0, 2010.0, 30.0)
        assertEquals(3, dem.nrows)
        assertEquals(3, dem.ncols)
        assertEquals(10.0, dem.heightAt(2.5, 52.5), 1e-6)
    }

    @Test
    fun zipInput() {
        val zipFile = File.createTempFile("dhm25-test", ".zip")
        zipFile.deleteOnExit()
        ZipOutputStream(zipFile.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("ASCII_GRID/dhm.asc"))
            zip.write(gridText.toByteArray())
            zip.closeEntry()
        }
        val dem = Dhm25.withAsciiGrid(zipFile) { input ->
            Dhm25.extractRegion(input, 1050.0, 2037.5, 1000.0)
        }
        assertEquals(10.0, dem.heightAt(-37.5, 25.0), 1e-6)
    }

    @Test
    fun regionStoreRoundTrip() {
        val dem = extract(1050.0, 2037.5, 1000.0)
        val file = File.createTempFile("dhm25-region", ".bin")
        file.deleteOnExit()
        Dhm25RegionStore.save(dem, 1050.0, 2037.5, file)
        val saved = Dhm25RegionStore.load(file)
        val loaded = saved.dem
        assertEquals(1050.0, saved.originE, 1e-9)
        assertEquals(2037.5, saved.originN, 1e-9)
        assertEquals(dem.nrows, loaded.nrows)
        assertEquals(dem.ncols, loaded.ncols)
        assertEquals(dem.x0, loaded.x0, 1e-9)
        assertEquals(dem.y0, loaded.y0, 1e-9)
        assertEquals(10.0, loaded.heightAt(-37.5, 25.0), 1e-6)
        assertTrue(loaded.heightAt(12.5, 0.0).isNaN())
    }
}
