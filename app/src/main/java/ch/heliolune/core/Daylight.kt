package ch.heliolune.core

import ch.heliolune.astro.Frames
import ch.heliolune.astro.Moon
import ch.heliolune.astro.Solar
import ch.heliolune.terrain.HorizonProfile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class DayLightResult(
    val sunshineMinutes: Double,
    val moonVisibleMinutes: Double,
    val moonlightMinutes: Double,
    val sunriseUtc: Instant?,
    val sunsetUtc: Instant?,
    val moonriseUtc: Instant?,
    val moonsetUtc: Instant?
)

object DaylightCalculator {
    fun forDate(
        profile: HorizonProfile,
        latitude: Double,
        longitude: Double,
        day: LocalDate,
        stepSeconds: Double = 60.0,
        observerHeightM: Double = 0.0,
        includeSemiDiameter: Boolean = true,
        moonNightOnly: Boolean = true
    ): DayLightResult {
        val start = day.atStartOfDay(ZoneOffset.UTC).toInstant()
        val nSteps = (86400 / stepSeconds).toInt()
        val minutesPerStep = stepSeconds / 60.0
        var sunshine = 0.0
        var moonVisible = 0.0
        var moonlight = 0.0
        var sunrise: Instant? = null
        var sunset: Instant? = null
        var moonrise: Instant? = null
        var moonset: Instant? = null
        for (i in 0 until nSteps) {
            val t = start.plusSeconds((i * stepSeconds).toLong())
            val sun = Solar.position(t, latitude, longitude)
            var sunApparent = sun.elevation + Frames.refractionCorrection(sun.elevation)
            if (includeSemiDiameter) {
                sunApparent += sun.semiDiameter
            }
            val sunVisible = sunApparent > profile.angleAt(sun.azimuth)

            val moon = Moon.position(t, latitude, longitude, observerHeightM)
            var moonApparent = moon.elevation + Frames.refractionCorrection(moon.elevation)
            if (includeSemiDiameter) {
                moonApparent += moon.semiDiameter
            }
            val moonUp = moonApparent > profile.angleAt(moon.azimuth)

            if (sunVisible) {
                sunshine += minutesPerStep
                if (sunrise == null) sunrise = t
                sunset = t
            }
            if (moonUp) {
                if (moonrise == null) moonrise = t
                moonset = t
                moonVisible += minutesPerStep
                val sunBelowHorizon = sun.elevation + Frames.refractionCorrection(sun.elevation) < 0.0
                if (!moonNightOnly || sunBelowHorizon) {
                    moonlight += minutesPerStep * moon.illuminatedFraction
                }
            }
        }
        return DayLightResult(sunshine, moonVisible, moonlight, sunrise, sunset, moonrise, moonset)
    }
}
