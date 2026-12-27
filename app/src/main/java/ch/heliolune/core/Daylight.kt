package ch.heliolune.core

import ch.heliolune.astro.Frames
import ch.heliolune.astro.Moon
import ch.heliolune.astro.Solar
import ch.heliolune.terrain.HorizonProfile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class DayLightResult(
    val day: LocalDate,
    val sunshineMinutes: Double,
    val moonVisibleMinutes: Double,
    val moonlightMinutes: Double,
    val sunriseUtc: Instant?,
    val sunsetUtc: Instant?,
    val moonriseUtc: Instant?,
    val moonsetUtc: Instant?
)

object DaylightCalculator {
    private data class Transition(val time: Instant, val visible: Boolean)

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
        val dayStart = day.atStartOfDay(ZoneOffset.UTC).toInstant()
        val dayEnd = dayStart.plusSeconds(86400)
        val windowStart = dayStart.minusSeconds(86400)
        val nSteps = (3 * 86400 / stepSeconds).toInt()
        val minutesPerStep = stepSeconds / 60.0
        var sunshine = 0.0
        var moonVisible = 0.0
        var moonlight = 0.0
        var firstSunVisible: Instant? = null
        var lastSunVisible: Instant? = null
        var firstMoonVisible: Instant? = null
        var lastMoonVisible: Instant? = null
        val sunTransitions = mutableListOf<Transition>()
        val moonTransitions = mutableListOf<Transition>()
        var previousSun: Boolean? = null
        var previousMoon: Boolean? = null
        for (i in 0 until nSteps) {
            val t = windowStart.plusSeconds((i * stepSeconds).toLong())
            val inDay = !t.isBefore(dayStart) && t.isBefore(dayEnd)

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

            if (inDay) {
                if (sunVisible) {
                    sunshine += minutesPerStep
                    if (firstSunVisible == null) firstSunVisible = t
                    lastSunVisible = t
                }
                if (moonUp) {
                    moonVisible += minutesPerStep
                    if (firstMoonVisible == null) firstMoonVisible = t
                    lastMoonVisible = t
                    val sunBelowHorizon = sun.elevation + Frames.refractionCorrection(sun.elevation) < 0.0
                    if (!moonNightOnly || sunBelowHorizon) {
                        moonlight += minutesPerStep * moon.illuminatedFraction
                    }
                }
            }
            if (previousSun != null && sunVisible != previousSun) {
                sunTransitions.add(
                    Transition(if (sunVisible) t else t.minusSeconds(stepSeconds.toLong()), sunVisible)
                )
            }
            if (previousMoon != null && moonUp != previousMoon) {
                moonTransitions.add(
                    Transition(if (moonUp) t else t.minusSeconds(stepSeconds.toLong()), moonUp)
                )
            }
            previousSun = sunVisible
            previousMoon = moonUp
        }
        val (sunrise, sunset) = events(sunTransitions, firstSunVisible, lastSunVisible)
        val (moonrise, moonset) = events(moonTransitions, firstMoonVisible, lastMoonVisible)
        return DayLightResult(
            day = day,
            sunshineMinutes = sunshine,
            moonVisibleMinutes = moonVisible,
            moonlightMinutes = moonlight,
            sunriseUtc = sunrise,
            sunsetUtc = sunset,
            moonriseUtc = moonrise,
            moonsetUtc = moonset
        )
    }

    private fun events(
        transitions: List<Transition>,
        firstVisible: Instant?,
        lastVisible: Instant?
    ): Pair<Instant?, Instant?> {
        if (firstVisible == null || lastVisible == null) {
            return null to null
        }
        val rise = transitions.lastOrNull { it.visible && !it.time.isAfter(firstVisible) }?.time
        val set = transitions.firstOrNull { !it.visible && !it.time.isBefore(lastVisible) }?.time
        return rise to set
    }
}
