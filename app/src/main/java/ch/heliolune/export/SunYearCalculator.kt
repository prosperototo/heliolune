package ch.heliolune.export

import ch.heliolune.astro.Frames
import ch.heliolune.astro.Solar
import ch.heliolune.terrain.HorizonProfile
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class SunDayRow(
    val date: LocalDate,
    val sunrise: Instant?,
    val sunset: Instant?
)

object SunYearCalculator {
    private data class Transition(val time: Instant, val visible: Boolean)

    fun compute(
        profile: HorizonProfile,
        latitude: Double,
        longitude: Double,
        year: Int,
        zone: ZoneId = ZoneOffset.UTC,
        stepSeconds: Long = 60,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): List<SunDayRow> {
        require(stepSeconds > 0) { "Le pas de calcul doit être positif" }
        val firstDay = LocalDate.of(year, 1, 1)
        val lastDay = LocalDate.of(year, 12, 31)
        val totalDays = lastDay.dayOfYear
        val firstVisible = arrayOfNulls<Instant>(totalDays)
        val lastVisible = arrayOfNulls<Instant>(totalDays)
        val transitions = mutableListOf<Transition>()
        val windowStart = firstDay.atStartOfDay(zone).toInstant().minusSeconds(86400)
        val windowEnd = lastDay.plusDays(1).atStartOfDay(zone).toInstant().plusSeconds(86400)
        val totalSeconds = Duration.between(windowStart, windowEnd).seconds
        val nSteps = (totalSeconds / stepSeconds).toInt()
        var previousVisible: Boolean? = null
        var lastProgressDay = -1

        for (i in 0 until nSteps) {
            val time = windowStart.plusSeconds(i * stepSeconds)
            val sun = Solar.position(time, latitude, longitude)
            val apparent = sun.elevation + Frames.refractionCorrection(sun.elevation) + sun.semiDiameter
            val visible = apparent > profile.angleAt(sun.azimuth)
            val currentDay = time.atZone(zone).toLocalDate()

            if (currentDay.year == year) {
                val index = currentDay.dayOfYear - 1
                if (visible) {
                    if (firstVisible[index] == null) firstVisible[index] = time
                    lastVisible[index] = time
                }
                if (currentDay.dayOfYear != lastProgressDay) {
                    lastProgressDay = currentDay.dayOfYear
                    onProgress?.invoke(lastProgressDay - 1, totalDays)
                }
            }
            if (previousVisible != null && visible != previousVisible) {
                transitions.add(
                    Transition(
                        time = if (visible) time else time.minusSeconds(stepSeconds),
                        visible = visible
                    )
                )
            }
            previousVisible = visible
        }
        onProgress?.invoke(totalDays, totalDays)

        return List(totalDays) { index ->
            val date = firstDay.plusDays(index.toLong())
            val first = firstVisible[index]
            val last = lastVisible[index]
            if (first == null || last == null) {
                SunDayRow(date, null, null)
            } else {
                val sunrise = transitions.lastOrNull {
                    it.visible && !it.time.isAfter(first)
                }?.time
                val sunset = transitions.firstOrNull {
                    !it.visible && !it.time.isBefore(last)
                }?.time
                SunDayRow(date, sunrise, sunset)
            }
        }
    }
}
