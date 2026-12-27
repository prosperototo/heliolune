package ch.heliolune.astro

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class SolarPosition(
    val elevation: Double,
    val azimuth: Double,
    val declination: Double,
    val equationOfTime: Double,
    val distanceAu: Double,
    val eclipticLongitude: Double,
    val semiDiameter: Double
)

object Solar {
    const val SUN_RADIUS_KM = 696000.0
    const val AU_KM = 149597870.7

    fun position(instant: Instant, latitude: Double, longitude: Double): SolarPosition {
        val jd = Frames.julianDay(instant)
        val t = (jd - 2451545.0) / 36525.0
        val l0 = Frames.mod(280.46646 + t * (36000.76983 + 0.0003032 * t), 360.0)
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val mR = Math.toRadians(m)
        val c = sin(mR) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2 * mR) * (0.019993 - 0.000101 * t) +
            sin(3 * mR) * 0.000289
        val trueLong = l0 + c
        val trueAnomaly = m + c
        val omega = 125.04 - 1934.136 * t
        val lam = trueLong - 0.00569 - 0.00478 * sin(Math.toRadians(omega))
        val e0 = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val eps = e0 + 0.00256 * cos(Math.toRadians(omega))
        val decl = Math.toDegrees(asin(sin(Math.toRadians(eps)) * sin(Math.toRadians(lam))))
        val y = tan(Math.toRadians(eps) / 2.0) * tan(Math.toRadians(eps) / 2.0)
        val l0R = Math.toRadians(l0)
        val eot = 4.0 * Math.toDegrees(
            y * sin(2 * l0R) -
                2.0 * e * sin(mR) +
                4.0 * e * y * sin(mR) * cos(2 * l0R) -
                0.5 * y * y * sin(4 * l0R) -
                1.25 * e * e * sin(2 * mR)
        )
        val utc = instant.atZone(ZoneOffset.UTC)
        val minutesUtc = utc.hour * 60 + utc.minute + utc.second / 60.0 + utc.nano / 60_000_000_000.0
        val trueSolarTime = Frames.mod(minutesUtc + eot + 4.0 * longitude, 1440.0)
        var hourAngle = trueSolarTime / 4.0 - 180.0
        if (hourAngle < -180.0) {
            hourAngle += 360.0
        }
        val horizontal = Frames.horizontalFromEquatorial(latitude, hourAngle, decl)
        val distanceAu = 1.000001018 * (1.0 - e * e) /
            (1.0 + e * cos(Math.toRadians(trueAnomaly)))
        val semiDiameter = Math.toDegrees(asin(SUN_RADIUS_KM / (distanceAu * AU_KM)))
        return SolarPosition(
            elevation = horizontal.elevation,
            azimuth = horizontal.azimuth,
            declination = decl,
            equationOfTime = eot,
            distanceAu = distanceAu,
            eclipticLongitude = Frames.mod(lam, 360.0),
            semiDiameter = semiDiameter
        )
    }
}
