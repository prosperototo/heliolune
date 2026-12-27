package ch.heliolune.terrain

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

data class SavedRegion(val dem: DemGrid, val originE: Double, val originN: Double)

object Dhm25RegionStore {
    private const val MAGIC = 0x48454C31

    fun save(dem: DemGrid, originE: Double, originN: Double, file: File) {
        DataOutputStream(file.outputStream().buffered()).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(dem.nrows)
            out.writeInt(dem.ncols)
            out.writeDouble(dem.resolution)
            out.writeDouble(dem.x0)
            out.writeDouble(dem.y0)
            out.writeDouble(originE)
            out.writeDouble(originN)
            out.writeInt(dem.heights.size)
            for (height in dem.heights) {
                out.writeFloat(height)
            }
        }
    }

    fun load(file: File): SavedRegion {
        DataInputStream(file.inputStream().buffered()).use { input ->
            require(input.readInt() == MAGIC) { "Format de région invalide" }
            val nrows = input.readInt()
            val ncols = input.readInt()
            val resolution = input.readDouble()
            val x0 = input.readDouble()
            val y0 = input.readDouble()
            val originE = input.readDouble()
            val originN = input.readDouble()
            val size = input.readInt()
            val heights = FloatArray(size) { input.readFloat() }
            return SavedRegion(DemGrid(heights, nrows, ncols, resolution, x0, y0), originE, originN)
        }
    }
}
