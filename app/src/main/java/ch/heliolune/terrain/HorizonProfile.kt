package ch.heliolune.terrain

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin

class HorizonProfile(val azimuths: DoubleArray, val angles: DoubleArray) {
    fun angleAt(azimuth: Double): Double {
        val az = ((azimuth % 360.0) + 360.0) % 360.0
        val step = azimuths[1] - azimuths[0]
        val pos = (az - azimuths[0]) / step
        val base = floor(pos)
        val i0 = (((base.toInt() % azimuths.size) + azimuths.size) % azimuths.size)
        val i1 = (i0 + 1) % azimuths.size
        val frac = pos - base
        return angles[i0] * (1.0 - frac) + angles[i1] * frac
    }

    companion object {
        const val EARTH_RADIUS_M = 6371000.0

        fun compute(
            dem: DemGrid,
            obsX: Double = 0.0,
            obsY: Double = 0.0,
            observerHeight: Double = 1.7,
            azimuthStep: Double = 0.5,
            maxDistance: Double = 25000.0,
            refractionCoeff: Double = 0.13,
            curvature: Boolean = true
        ): HorizonProfile {
            val nBins = round(360.0 / azimuthStep).toInt()
            val azimuths = DoubleArray(nBins) { (it + 0.5) * azimuthStep }
            val step = max(dem.resolution / 2.0, 1.0)
            val nSteps = (maxDistance / step).toInt()
            val distances = DoubleArray(nSteps) { (it + 1) * step }
            val drop = DoubleArray(nSteps) { i ->
                if (curvature) {
                    distances[i] * distances[i] * (1.0 - refractionCoeff) / (2.0 * EARTH_RADIUS_M)
                } else {
                    0.0
                }
            }
            val eye = dem.heightAt(obsX, obsY) + observerHeight
            val angles = DoubleArray(nBins)
            for (k in 0 until nBins) {
                val rad = Math.toRadians(azimuths[k])
                val sinAz = sin(rad)
                val cosAz = cos(rad)
                var maxAngle = Double.NEGATIVE_INFINITY
                var any = false
                for (i in 0 until nSteps) {
                    val d = distances[i]
                    val h = dem.heightAt(obsX + d * sinAz, obsY + d * cosAz)
                    if (h.isNaN()) continue
                    any = true
                    val angle = Math.toDegrees(atan2(h - eye - drop[i], d))
                    if (angle > maxAngle) maxAngle = angle
                }
                angles[k] = if (any) maxAngle else 0.0
            }
            return HorizonProfile(azimuths, angles)
        }
    }
}
