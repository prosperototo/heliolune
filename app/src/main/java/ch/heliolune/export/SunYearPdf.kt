package ch.heliolune.export

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SunYearMetadata(
    val year: Int,
    val positionLabel: String,
    val latitude: Double,
    val longitude: Double,
    val zone: ZoneId = ZoneOffset.UTC,
    val zoneLabel: String = "UTC",
    val generatedAt: Instant
)

object SunYearPdf {
    private const val PAGE_WIDTH = 595.0
    private const val PAGE_HEIGHT = 842.0
    private const val MARGIN = 36.0
    private const val ROW_HEIGHT = 16.0
    private const val FIRST_ROW_BASELINE = 696.0
    private const val LAST_ROW_BASELINE = 46.0
    private const val ROWS_PER_PAGE = ((FIRST_ROW_BASELINE - LAST_ROW_BASELINE) / ROW_HEIGHT).toInt() + 1
    private val CP1252 = java.nio.charset.Charset.forName("windows-1252")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.FRANCE)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    private val generatedFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.FRANCE)

    fun build(rows: List<SunDayRow>, metadata: SunYearMetadata): ByteArray {
        require(rows.isNotEmpty()) { "Le tableau annuel est vide" }
        val pages = rows.chunked(ROWS_PER_PAGE)
        val contents = pages.mapIndexed { index, pageRows ->
            pageContent(pageRows, index, pages.size, metadata)
        }
        return assemble(contents)
    }

    private fun pageContent(
        rows: List<SunDayRow>,
        pageIndex: Int,
        pageCount: Int,
        metadata: SunYearMetadata
    ): ByteArray {
        val content = PdfContent()
        content.text(MARGIN, 800.0, 16, "Année solaire ${metadata.year}")
        content.text(MARGIN, 782.0, 9, "Position : ${metadata.positionLabel}")
        content.text(
            MARGIN, 768.0, 8,
            "WGS84 : ${String.format(Locale.US, "%.5f", metadata.latitude)}, " +
                "${String.format(Locale.US, "%.5f", metadata.longitude)} — Heures : ${metadata.zoneLabel}"
        )
        content.text(
            MARGIN, 754.0, 8,
            "Relief : MNT25 swisstopo (terrain nu) — Généré le " +
                metadata.generatedAt.atZone(metadata.zone).format(generatedFormatter)
        )
        content.text(MARGIN, 724.0, 9, "Date")
        content.text(220.0, 724.0, 9, "Lever du soleil (${metadata.zoneLabel})")
        content.text(400.0, 724.0, 9, "Coucher du soleil (${metadata.zoneLabel})")
        content.line(MARGIN, 714.0, PAGE_WIDTH - MARGIN, 714.0)

        rows.forEachIndexed { index, row ->
            val baseline = FIRST_ROW_BASELINE - index * ROW_HEIGHT
            content.text(MARGIN, baseline, 8, row.date.format(dateFormatter))
            content.text(220.0, baseline, 8, formatEvent(row.sunrise, row.date, metadata.zone))
            content.text(400.0, baseline, 8, formatEvent(row.sunset, row.date, metadata.zone))
            content.line(MARGIN, baseline - 11.0, PAGE_WIDTH - MARGIN, baseline - 11.0)
        }
        content.text(280.0, 24.0, 8, "Page ${pageIndex + 1}/$pageCount")
        return content.bytes()
    }

    private fun formatEvent(time: Instant?, day: LocalDate, zone: ZoneId): String {
        if (time == null) return "—"
        val zoned = time.atZone(zone)
        val suffix = when {
            zoned.toLocalDate().isBefore(day) -> " (veille)"
            zoned.toLocalDate().isAfter(day) -> " (lendemain)"
            else -> ""
        }
        return zoned.format(timeFormatter) + suffix
    }

    private fun assemble(contents: List<ByteArray>): ByteArray {
        val pageCount = contents.size
        val fontObject = 3 + pageCount * 2
        val objects = mutableMapOf<Int, ByteArray>()
        objects[1] = ascii("<< /Type /Catalog /Pages 2 0 R >>")
        val kids = contents.indices.joinToString(" ") { "${3 + it * 2} 0 R" }
        objects[2] = ascii("<< /Type /Pages /Kids [$kids] /Count $pageCount >>")
        contents.forEachIndexed { index, content ->
            val pageObject = 3 + index * 2
            val contentObject = pageObject + 1
            objects[pageObject] = ascii(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] " +
                    "/Resources << /Font << /F1 $fontObject 0 R >> >> /Contents $contentObject 0 R >>"
            )
            val stream = ByteArrayOutputStream()
            stream.write(ascii("<< /Length ${content.size} >>\nstream\n"))
            stream.write(content)
            stream.write(ascii("\nendstream"))
            objects[contentObject] = stream.toByteArray()
        }
        objects[fontObject] = ascii(
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
        )

        val output = ByteArrayOutputStream()
        output.write(ascii("%PDF-1.4\n"))
        val offsets = IntArray(fontObject + 1)
        for (id in 1..fontObject) {
            offsets[id] = output.size()
            output.write(ascii("$id 0 obj\n"))
            output.write(objects.getValue(id))
            output.write(ascii("\nendobj\n"))
        }
        val xrefOffset = output.size()
        output.write(ascii("xref\n0 ${fontObject + 1}\n"))
        output.write(ascii("0000000000 65535 f \n"))
        for (id in 1..fontObject) {
            output.write(ascii("${offsets[id].toString().padStart(10, '0')} 00000 n \n"))
        }
        output.write(
            ascii(
                "trailer\n<< /Size ${fontObject + 1} /Root 1 0 R >>\n" +
                    "startxref\n$xrefOffset\n%%EOF\n"
            )
        )
        return output.toByteArray()
    }

    private fun ascii(value: String): ByteArray = value.toByteArray(StandardCharsets.US_ASCII)

    private class PdfContent {
        private val output = ByteArrayOutputStream()

        fun text(x: Double, y: Double, size: Int, value: String) {
            writeAscii("BT /F1 $size Tf 1 0 0 1 ${number(x)} ${number(y)} Tm (")
            val bytes = value.toByteArray(SunYearPdf.CP1252)
            for (byte in bytes) {
                val unsigned = byte.toInt() and 0xFF
                if (unsigned == 40 || unsigned == 41 || unsigned == 92) {
                    output.write(92)
                }
                if (unsigned == 10 || unsigned == 13) {
                    output.write(32)
                } else {
                    output.write(unsigned)
                }
            }
            writeAscii(") Tj ET\n")
        }

        fun line(x1: Double, y1: Double, x2: Double, y2: Double) {
            writeAscii(
                "0.5 w 0.75 0.75 0.75 RG ${number(x1)} ${number(y1)} m " +
                    "${number(x2)} ${number(y2)} l S\n"
            )
        }

        fun bytes(): ByteArray = output.toByteArray()

        private fun writeAscii(value: String) {
            output.write(SunYearPdf.ascii(value))
        }

        private fun number(value: Double): String = String.format(Locale.US, "%.2f", value)
    }
}
