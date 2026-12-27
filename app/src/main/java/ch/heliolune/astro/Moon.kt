package ch.heliolune.astro

import java.time.Instant
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class MoonPosition(
    val elevation: Double,
    val azimuth: Double,
    val distanceKm: Double,
    val illuminatedFraction: Double,
    val phaseAngle: Double,
    val semiDiameter: Double,
    val raGeocentric: Double,
    val decGeocentric: Double
)

object Moon {
    const val MOON_RADIUS_KM = 1737.4
    const val EARTH_RADIUS_SCHLYTER_KM = 6378.14
    const val MOON_INCLINATION_DEG = 5.1454

    private fun sinDeg(deg: Double): Double = sin(Math.toRadians(deg))

    private fun cosDeg(deg: Double): Double = cos(Math.toRadians(deg))

    fun geocentricEcliptic(instant: Instant): DoubleArray {
        val d = Frames.julianDay(instant) - 2451543.5
        val n = 125.1228 - 0.0529538083 * d
        val w = 318.0634 + 0.1643573223 * d
        val mm = Frames.mod(115.3654 + 13.0649929509 * d, 360.0)
        val ms = Frames.mod(356.0470 + 0.9856002585 * d, 360.0)
        val ws = 282.9404 + 4.70935e-5 * d
        val ls = ms + ws
        val lm = n + w + mm
        val elong = lm - ls
        val f = lm - n

        val e = 0.054900
        val a = 60.2666
        var eccentricAnomaly = mm + Math.toDegrees(e * sinDeg(mm) * (1.0 + e * cosDeg(mm)))
        for (i in 0 until 10) {
            val delta = (eccentricAnomaly - Math.toDegrees(e * sinDeg(eccentricAnomaly)) - mm) /
                (1.0 - e * cosDeg(eccentricAnomaly))
            eccentricAnomaly -= delta
            if (kotlin.math.abs(delta) < 1e-10) break
        }
        val xv = a * (cosDeg(eccentricAnomaly) - e)
        val yv = a * sqrt(1.0 - e * e) * sinDeg(eccentricAnomaly)
        val v = Math.toDegrees(atan2(yv, xv))
        var r = hypot(xv, yv)

        val lonecl = v + w
        val xeclip = r * (cosDeg(n) * cosDeg(lonecl) -
            sinDeg(n) * sinDeg(lonecl) * cosDeg(MOON_INCLINATION_DEG))
        val yeclip = r * (sinDeg(n) * cosDeg(lonecl) +
            cosDeg(n) * sinDeg(lonecl) * cosDeg(MOON_INCLINATION_DEG))
        val zeclip = r * sinDeg(lonecl) * sinDeg(MOON_INCLINATION_DEG)
        var lon = Math.toDegrees(atan2(yeclip, xeclip))
        var lat = Math.toDegrees(atan2(zeclip, hypot(xeclip, yeclip)))

        lon += -1.274 * sinDeg(mm - 2 * elong) +
            0.658 * sinDeg(2 * elong) -
            0.186 * sinDeg(ms) -
            0.059 * sinDeg(2 * mm - 2 * elong) -
            0.057 * sinDeg(mm - 2 * elong + ms) +
            0.053 * sinDeg(mm + 2 * elong) +
            0.046 * sinDeg(2 * elong - ms) +
            0.041 * sinDeg(mm - ms) -
            0.035 * sinDeg(elong) -
            0.031 * sinDeg(mm + ms) -
            0.015 * sinDeg(2 * f - 2 * elong) +
            0.011 * sinDeg(mm - 4 * elong)
        lat += -0.173 * sinDeg(f - 2 * elong) -
            0.055 * sinDeg(mm - f - 2 * elong) -
            0.046 * sinDeg(mm + f - 2 * elong) +
            0.033 * sinDeg(f + 2 * elong) +
            0.017 * sinDeg(2 * mm + f)
        r += -0.58 * sinDeg(mm - 2 * elong) - 0.46 * sinDeg(2 * elong)

        return doubleArrayOf(Frames.mod(lon, 360.0), lat, r * EARTH_RADIUS_SCHLYTER_KM)
    }

    fun position(
        instant: Instant,
        latitude: Double,
        longitude: Double,
        observerHeightM: Double = 0.0
    ): MoonPosition {
        val jd = Frames.julianDay(instant)
        val ecliptic = geocentricEcliptic(instant)
        val lonEcl = ecliptic[0]
        val latEcl = ecliptic[1]
        val distKm = ecliptic[2]
        val d = jd - 2451543.5
        val eps = 23.4393 - 3.563e-7 * d
        val equatorial = Frames.eclipticToEquatorial(lonEcl, latEcl, eps)
        val ra = equatorial.ra
        val dec = equatorial.dec

        val theta = Math.toRadians(Frames.mod(Frames.gmstDegrees(jd) + longitude, 360.0))
        val phi = Math.toRadians(latitude)
        val e2 = 2 * Frames.EARTH_FLATTENING - Frames.EARTH_FLATTENING * Frames.EARTH_FLATTENING
        val hKm = observerHeightM / 1000.0
        val primeVertical = Frames.EARTH_RADIUS_KM / sqrt(1.0 - e2 * sin(phi) * sin(phi))
        val obsX = (primeVertical + hKm) * cos(phi) * cos(theta)
        val obsY = (primeVertical + hKm) * cos(phi) * sin(theta)
        val obsZ = (primeVertical * (1.0 - e2) + hKm) * sin(phi)
        val raR = Math.toRadians(ra)
        val decR = Math.toRadians(dec)
        val topoX = distKm * cos(decR) * cos(raR) - obsX
        val topoY = distKm * cos(decR) * sin(raR) - obsY
        val topoZ = distKm * sin(decR) - obsZ
        val distTopo = sqrt(topoX * topoX + topoY * topoY + topoZ * topoZ)
        val raT = Frames.mod(Math.toDegrees(atan2(topoY, topoX)), 360.0)
        val decT = Math.toDegrees(atan2(topoZ, hypot(topoX, topoY)))
        val hourAngle = Frames.mod(Math.toDegrees(theta) - raT + 180.0, 360.0) - 180.0
        val horizontal = Frames.horizontalFromEquatorial(latitude, hourAngle, decT)

        val sun = Solar.position(instant, latitude, longitude)
        val sunDistanceKm = sun.distanceAu * Solar.AU_KM
        val cosPsi = (cosDeg(latEcl) * cosDeg(lonEcl - sun.eclipticLongitude)).coerceIn(-1.0, 1.0)
        val sinPsi = sqrt(max(0.0, 1.0 - cosPsi * cosPsi))
        val phaseAngle = Math.toDegrees(
            atan2(sunDistanceKm * sinPsi, distKm - sunDistanceKm * cosPsi)
        )
        val illuminatedFraction = (1.0 + cosDeg(phaseAngle)) / 2.0
        val semiDiameter = Math.toDegrees(asin(MOON_RADIUS_KM / distTopo))

        return MoonPosition(
            elevation = horizontal.elevation,
            azimuth = horizontal.azimuth,
            distanceKm = distTopo,
            illuminatedFraction = illuminatedFraction,
            phaseAngle = phaseAngle,
            semiDiameter = semiDiameter,
            raGeocentric = ra,
            decGeocentric = dec
        )
    }
}
