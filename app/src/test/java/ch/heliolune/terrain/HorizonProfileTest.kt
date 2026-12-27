package ch.heliolune.terrain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HorizonProfileTest {
    @Test
    fun flatDemHorizonNearZero() {
        val profile = HorizonProfile.compute(DemGrid.flat(), maxDistance = 20000.0)
        assertTrue(profile.angles.all { abs(it) < 0.1 })
        assertEquals(-0.039041, profile.angles[0], 0.0001)
    }

    @Test
    fun easternMountainBlocksEastOnly() {
        val dem = DemGrid.gaussianMountain(
            base = 500.0,
            peakHeight = 2000.0,
            peakX = 5000.0,
            peakY = 0.0,
            sigma = 1000.0
        )
        val profile = HorizonProfile.compute(dem)
        assertEquals(22.176880, profile.angleAt(90.0), 0.01)
        assertEquals(-0.039126, profile.angleAt(270.0), 0.001)
        val bestIndex = profile.angles.indices.maxByOrNull { profile.angles[it] }!!
        assertEquals(90.0, profile.azimuths[bestIndex], 15.0)
    }

    @Test
    fun bilinearInterpolationAndBounds() {
        val dem = DemGrid.flat(height = 500.0, extent = 1000.0, resolution = 25.0)
        assertEquals(500.0, dem.heightAt(0.0, 0.0), 1e-9)
        assertEquals(500.0, dem.heightAt(12.5, -12.5), 1e-9)
        assertTrue(dem.heightAt(100000.0, 0.0).isNaN())
    }
}
