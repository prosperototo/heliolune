package ch.heliolune.astro

import java.time.Instant
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan
import kotlin.math.acos

data class Equatorial(val ra: Double, val dec: Double)

data class Horizontal(val elevation: Double, val azimuth: Double)

object Frames {
    const val EARTH_RADIUS_KM = 6378.137
    const val EARTH_FLATTENING = 1.0 / 298.257223563

    fun mod(value: Double, base: Double): Double = ((value % base) + base) % base

    fun julianDay(instant: Instant): Double =
        (instant.epochSecond + instant.nano / 1e9) / 86400.0 + 2440587.5

    fun gmstDegrees(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        return mod(
            280.46061837 + 360.98564736629 * (jd - 2451545.0) +
                0.000387933 * t * t - t * t * t / 38710000.0,
            360.0
        )
    }

    fun eclipticToEquatorial(lonDeg: Double, latDeg: Double, obliquityDeg: Double): Equatorial {
        val lon = Math.toRadians(lonDeg)
        val lat = Math.toRadians(latDeg)
        val eps = Math.toRadians(obliquityDeg)
        val x = cos(lat) * cos(lon)
        val y = cos(lat) * sin(lon)
        val z = sin(lat)
        val ye = y * cos(eps) - z * sin(eps)
        val ze = y * sin(eps) + z * cos(eps)
        val ra = mod(Math.toDegrees(atan2(ye, x)), 360.0)
        val dec = Math.toDegrees(atan2(ze, hypot(x, ye)))
        return Equatorial(ra, dec)
    }

    fun horizontalFromEquatorial(
        latitudeDeg: Double,
        hourAngleDeg: Double,
        declinationDeg: Double
    ): Horizontal {
        val phi = Math.toRadians(latitudeDeg)
        val dec = Math.toRadians(declinationDeg)
        val ha = Math.toRadians(hourAngleDeg)
        val cosZen = (sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(ha)).coerceIn(-1.0, 1.0)
        val elevation = 90.0 - Math.toDegrees(acos(cosZen))
        val east = -cos(dec) * sin(ha)
        val north = cos(phi) * sin(dec) - sin(phi) * cos(dec) * cos(ha)
        val azimuth = mod(Math.toDegrees(atan2(east, north)), 360.0)
        return Horizontal(elevation, azimuth)
    }

    fun refractionCorrection(elevationDeg: Double): Double {
        val h = max(elevationDeg, -1.0)
        return 1.02 / tan(Math.toRadians(h + 10.3 / (h + 5.11))) / 60.0
    }
}
