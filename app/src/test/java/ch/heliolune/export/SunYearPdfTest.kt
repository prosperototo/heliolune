package ch.heliolune.export

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SunYearPdfTest {
    private val metadata = SunYearMetadata(
        year = 2025,
        positionLabel = "WGS84 : 46.52 / 8.10",
        latitude = 46.52,
        longitude = 8.10,
        generatedAt = Instant.parse("2025-06-21T12:00:00Z")
    )

    @Test
    fun pdfContainsTitleRowsAndDayOffsets() {
        val rows = listOf(
            SunDayRow(
                LocalDate.parse("2025-01-01"),
                Instant.parse("2025-01-01T07:11:00Z"),
                Instant.parse("2025-01-01T15:51:00Z")
            ),
            SunDayRow(
                LocalDate.parse("2025-01-13"),
                Instant.parse("2025-01-12T14:06:00Z"),
                Instant.parse("2025-01-14T07:56:00Z")
            )
        )
        val pdf = SunYearPdf.build(rows, metadata)
        val text = String(pdf, Charsets.ISO_8859_1)
        assertTrue(text.startsWith("%PDF-1.4"))
        assertTrue(text.contains("Année solaire 2025"))
        assertTrue(text.contains("01.01.2025"))
        assertTrue(text.contains("13.01.2025"))
        assertTrue(text.contains("07:11"))
        assertTrue(text.contains("veille"))
        assertTrue(text.contains("lendemain"))
        assertTrue(text.contains("/Count 1"))
        assertTrue(text.trimEnd().endsWith("%%EOF"))
    }

    @Test
    fun annualTableIsPaginated() {
        val firstDay = LocalDate.parse("2025-01-01")
        val firstInstant = Instant.parse("2025-01-01T07:00:00Z")
        val rows = List(365) { index ->
            SunDayRow(
                firstDay.plusDays(index.toLong()),
                firstInstant.plusSeconds(index * 86400L),
                firstInstant.plusSeconds(index * 86400L + 3600L)
            )
        }
        val text = String(SunYearPdf.build(rows, metadata), Charsets.ISO_8859_1)
        assertTrue(text.contains("/Count 9"))
        assertTrue(text.contains("Page 9/9"))
        assertTrue(text.contains("31.12.2025"))
    }
}
