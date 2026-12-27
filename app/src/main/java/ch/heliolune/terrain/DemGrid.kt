package ch.heliolune.terrain

import kotlin.math.exp
import kotlin.math.floor

class DemGrid(
    val heights: FloatArray,
    val nrows: Int,
    val ncols: Int,
    val resolution: Double,
    val x0: Double,
    val y0: Double
) {
    fun heightAt(x: Double, y: Double): Double {
        val fx = (x - x0) / resolution - 0.5
        val fy = (y0 + nrows * resolution - y) / resolution - 0.5
        val ix = floor(fx).toInt()
        val iy = floor(fy).toInt()
        if (ix < 0 || iy < 0 || ix + 1 >= ncols || iy + 1 >= nrows) {
            return Double.NaN
        }
        val dx = fx - ix
        val dy = fy - iy
        val h00 = heights[iy * ncols + ix].toDouble()
        val h01 = heights[iy * ncols + ix + 1].toDouble()
        val h10 = heights[(iy + 1) * ncols + ix].toDouble()
        val h11 = heights[(iy + 1) * ncols + ix + 1].toDouble()
        return h00 * (1 - dx) * (1 - dy) +
            h01 * dx * (1 - dy) +
            h10 * (1 - dx) * dy +
            h11 * dx * dy
    }

    companion object {
        fun fromFunction(
            func: (Double, Double) -> Double,
            extent: Double = 25000.0,
            resolution: Double = 25.0
        ): DemGrid {
            val n = (2 * extent / resolution).toInt() + 1
            val heights = FloatArray(n * n)
            for (row in 0 until n) {
                val y = extent - row * resolution
                for (col in 0 until n) {
                    val x = -extent + col * resolution
                    heights[row * n + col] = func(x, y).toFloat()
                }
            }
            return DemGrid(
                heights = heights,
                nrows = n,
                ncols = n,
                resolution = resolution,
                x0 = -extent - resolution / 2.0,
                y0 = -extent - resolution / 2.0
            )
        }

        fun flat(
            height: Double = 500.0,
            extent: Double = 30000.0,
            resolution: Double = 25.0
        ): DemGrid = fromFunction({ _, _ -> height }, extent, resolution)

        fun gaussianMountain(
            base: Double = 500.0,
            peakHeight: Double = 2000.0,
            peakX: Double = 5000.0,
            peakY: Double = 0.0,
            sigma: Double = 2000.0,
            extent: Double = 25000.0,
            resolution: Double = 25.0
        ): DemGrid = fromFunction({ x, y ->
            val dx = x - peakX
            val dy = y - peakY
            base + peakHeight * exp(-(dx * dx + dy * dy) / (2.0 * sigma * sigma))
        }, extent, resolution)
    }
}
