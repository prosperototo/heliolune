package ch.heliolune.core

import ch.heliolune.terrain.DemGrid
import ch.heliolune.terrain.HorizonProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DaylightTest {
    companion object {
        private val flatProfile by lazy {
            HorizonProfile.compute(DemGrid.flat(), maxDistance = 20000.0)
        }
    }

    @Test
    fun flatSummerSolsticeMatchesPythonReference() {
        val r = DaylightCalculator.forDate(flatProfile, 46.52, 8.10, LocalDate.parse("2025-06-21"))
        assertEquals(952.0, r.sunshineMinutes, 1.0)
        assertEquals("2025-06-21T03:34:00Z", r.sunriseUtc.toString())
        assertEquals("2025-06-21T19:25:00Z", r.sunsetUtc.toString())
        assertEquals(890.0, r.moonVisibleMinutes, 1.0)
        assertEquals(51.2, r.moonlightMinutes, 0.5)
        assertEquals("2025-06-21T00:13:00Z", r.moonriseUtc.toString())
        assertEquals("2025-06-21T15:02:00Z", r.moonsetUtc.toString())
    }

    @Test
    fun flatWinterSolsticeMatchesPythonReference() {
        val r = DaylightCalculator.forDate(flatProfile, 46.52, 8.10, LocalDate.parse("2025-12-21"))
        assertEquals(516.0, r.sunshineMinutes, 1.0)
        assertEquals(1.5, r.moonlightMinutes, 0.5)
        assertEquals("2025-12-21T08:40:00Z", r.moonriseUtc.toString())
        assertEquals("2025-12-21T16:41:00Z", r.moonsetUtc.toString())
    }

    @Test
    fun fullMoonNightHasSignificantMoonlight() {
        val r = DaylightCalculator.forDate(flatProfile, 46.52, 8.10, LocalDate.parse("2025-01-13"))
        assertEquals(903.1, r.moonlightMinutes, 1.0)
    }

    @Test
    fun moonAlreadyUpAtMidnightReportsActualTransitions() {
        val r = DaylightCalculator.forDate(flatProfile, 46.52, 8.10, LocalDate.parse("2025-01-13"))
        assertEquals(LocalDate.parse("2025-01-13"), r.day)
        assertEquals("2025-01-12T14:06:00Z", r.moonriseUtc.toString())
        assertEquals("2025-01-14T07:56:00Z", r.moonsetUtc.toString())
        assertEquals("2025-01-13T07:08:00Z", r.sunriseUtc.toString())
        assertEquals("2025-01-13T16:05:00Z", r.sunsetUtc.toString())
    }

    @Test
    fun newMoonNightHasAlmostNoMoonlight() {
        val r = DaylightCalculator.forDate(flatProfile, 46.52, 8.10, LocalDate.parse("2025-01-29"))
        assertTrue(r.moonlightMinutes < 1.0)
        assertEquals("2025-01-29T07:17:00Z", r.moonriseUtc.toString())
        assertEquals("2025-01-29T16:18:00Z", r.moonsetUtc.toString())
    }

    @Test
    fun easternMountainReducesSunshineAndDelaysSunrise() {
        val profile = HorizonProfile.compute(DemGrid.gaussianMountain(peakX = 5000.0, peakY = 0.0))
        val r = DaylightCalculator.forDate(profile, 46.52, 8.10, LocalDate.parse("2025-06-21"))
        assertEquals(822.0, r.sunshineMinutes, 1.0)
        assertEquals("2025-06-21T05:46:00Z", r.sunriseUtc.toString())
        assertEquals("2025-06-21T19:27:00Z", r.sunsetUtc.toString())
    }
}
