package ch.heliolune.export

import ch.heliolune.terrain.DemGrid
import ch.heliolune.terrain.HorizonProfile
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SunYearCalculatorTest {
    companion object {
        private val profile by lazy {
            HorizonProfile.compute(DemGrid.flat(), maxDistance = 20000.0)
        }
    }

    @Test
    fun fullYearMatchesPythonReferences() {
        var lastDone = -1
        var lastTotal = -1
        val rows = SunYearCalculator.compute(profile, 46.52, 8.10, 2025) { done, total ->
            lastDone = done
            lastTotal = total
        }
        assertEquals(365, rows.size)
        assertEquals(LocalDate.parse("2025-01-01"), rows.first().date)
        assertEquals(LocalDate.parse("2025-12-31"), rows.last().date)
        assertEquals(365, lastDone)
        assertEquals(365, lastTotal)

        fun row(date: String): SunDayRow = rows[LocalDate.parse(date).dayOfYear - 1]
        assertEquals("2025-01-01T07:11:00Z", row("2025-01-01").sunrise.toString())
        assertEquals("2025-01-01T15:51:00Z", row("2025-01-01").sunset.toString())
        assertEquals("2025-01-13T07:08:00Z", row("2025-01-13").sunrise.toString())
        assertEquals("2025-01-13T16:05:00Z", row("2025-01-13").sunset.toString())
        assertEquals("2025-06-21T03:34:00Z", row("2025-06-21").sunrise.toString())
        assertEquals("2025-06-21T19:25:00Z", row("2025-06-21").sunset.toString())
        assertEquals("2025-12-21T07:08:00Z", row("2025-12-21").sunrise.toString())
        assertEquals("2025-12-21T15:43:00Z", row("2025-12-21").sunset.toString())
        assertEquals("2025-12-31T07:11:00Z", row("2025-12-31").sunrise.toString())
        assertEquals("2025-12-31T15:50:00Z", row("2025-12-31").sunset.toString())
    }

    @Test
    fun leapYearHas366Rows() {
        val rows = SunYearCalculator.compute(
            profile, 46.52, 8.10, 2024, stepSeconds = 300
        )
        assertEquals(366, rows.size)
        assertEquals(LocalDate.parse("2024-02-29"), rows[59].date)
        assertEquals(LocalDate.parse("2024-12-31"), rows.last().date)
    }
}
