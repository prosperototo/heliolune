package ch.heliolune.terrain

import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipFile

object Dhm25 {
    data class GridHeader(
        val ncols: Int,
        val nrows: Int,
        val xllCorner: Double,
        val yllCorner: Double,
        val cellSize: Double,
        val nodata: Double
    )

    fun <T> withAsciiGrid(zipFile: File, block: (InputStream) -> T): T {
        val zip = ZipFile(zipFile)
        try {
            val entry = zip.entries().toList().firstOrNull { it.name.lowercase().endsWith(".asc") }
                ?: throw IllegalArgumentException("Aucune grille ASCII dans ${zipFile.name}")
            return zip.getInputStream(entry).use(block)
        } finally {
            zip.close()
        }
    }

    fun readHeader(reader: BufferedReader): GridHeader {
        val values = mutableMapOf<String, Double>()
        repeat(6) {
            val parts = reader.readLine().trim().split(Regex("\\s+"))
            values[parts[0].lowercase()] = parts[1].toDouble()
        }
        return GridHeader(
            ncols = values.getValue("ncols").toInt(),
            nrows = values.getValue("nrows").toInt(),
            xllCorner = values.getValue("xllcorner"),
            yllCorner = values.getValue("yllcorner"),
            cellSize = values.getValue("cellsize"),
            nodata = values["nodata_value"] ?: -9999.0
        )
    }

    fun extractRegion(
        input: InputStream,
        observerE: Double,
        observerN: Double,
        halfSize: Double
    ): DemGrid {
        val reader = BufferedReader(InputStreamReader(input, Charsets.US_ASCII), 1 shl 20)
        val header = readHeader(reader)
        val cell = header.cellSize
        val col0 = maxOf(0, ((observerE - halfSize - header.xllCorner) / cell).toInt() - 1)
        val col1 = minOf(header.ncols, ((observerE + halfSize - header.xllCorner) / cell).toInt() + 2)
        val northEdge = header.yllCorner + header.nrows * cell
        val row0 = maxOf(0, ((northEdge - (observerN + halfSize)) / cell).toInt() - 1)
        val row1 = minOf(header.nrows, ((northEdge - (observerN - halfSize)) / cell).toInt() + 2)
        if (col1 <= col0 || row1 <= row0) {
            throw IllegalArgumentException("La position est hors de la grille DHM25")
        }
        val outRows = row1 - row0
        val outCols = col1 - col0
        val heights = FloatArray(outRows * outCols)
        for (r in 0 until header.nrows) {
            val line = reader.readLine() ?: break
            if (r < row0) continue
            if (r >= row1) break
            val cells = line.trim().split(Regex("\\s+"))
            for (c in col0 until col1) {
                val value = cells[c].toFloat()
                heights[(r - row0) * outCols + (c - col0)] =
                    if (value.toDouble() == header.nodata) Float.NaN else value
            }
        }
        return DemGrid(
            heights = heights,
            nrows = outRows,
            ncols = outCols,
            resolution = cell,
            x0 = header.xllCorner + col0 * cell - observerE,
            y0 = header.yllCorner + (header.nrows - row1) * cell - observerN
        )
    }
}
