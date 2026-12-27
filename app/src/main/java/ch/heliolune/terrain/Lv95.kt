package ch.heliolune.terrain

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max

object Lv95 {
    data class Point(val e: Double, val n: Double)

    fun fromWgs84(latitude: Double, longitude: Double): Point {
        val latAux = (latitude * 3600.0 - 169028.66) / 10000.0
        val lonAux = (longitude * 3600.0 - 26782.5) / 10000.0
        val e = 2600072.37 +
            211455.93 * lonAux -
            10938.51 * lonAux * latAux -
            0.36 * lonAux * latAux * latAux -
            44.54 * lonAux * lonAux * lonAux
        val n = 1200147.07 +
            308807.10 * latAux +
            3745.25 * lonAux * lonAux +
            76.63 * latAux * latAux -
            194.56 * lonAux * lonAux * latAux +
            119.79 * latAux * latAux * latAux
        return Point(e, n)
    }

    fun fromWgs84ToLv03(latitude: Double, longitude: Double): Point {
        val lv95 = fromWgs84(latitude, longitude)
        return Point(lv95.e - 2000000.0, lv95.n - 1000000.0)
    }

    fun toWgs84(e: Double, n: Double): Pair<Double, Double> {
        var lat = 46.951082887 + (n - 1200000.0) / 111000.0
        var lon = 7.438632495 + (e - 2600000.0) / (111000.0 * cos(Math.toRadians(46.95)))
        for (iteration in 0 until 20) {
            val p = fromWgs84(lat, lon)
            val dE = p.e - e
            val dN = p.n - n
            if (max(abs(dE), abs(dN)) < 1e-6) break
            val h = 1e-5
            val pLon = fromWgs84(lat, lon + h)
            val pLat = fromWgs84(lat + h, lon)
            val a = (pLat.e - p.e) / h
            val b = (pLon.e - p.e) / h
            val c = (pLat.n - p.n) / h
            val d = (pLon.n - p.n) / h
            val det = a * d - b * c
            if (abs(det) < 1e-12) break
            val dLat = (dE * d - b * dN) / det
            val dLon = (a * dN - dE * c) / det
            lat -= dLat
            lon -= dLon
        }
        return lat to lon
    }

    fun toWgs84FromLv03(e: Double, n: Double): Pair<Double, Double> =
        toWgs84(e + 2000000.0, n + 1000000.0)

    fun parseCoordinate(text: String): Double? {
        val cleaned = text
            .replace("'", "")
            .replace("’", "")
            .replace(" ", "")
            .replace(" ", "")
            .replace(" ", "")
            .replace(",", ".")
        return cleaned.toDoubleOrNull()
    }

    fun formatSwiss(value: Double): String {
        val raw = String.format(java.util.Locale.US, "%.1f", value)
        val dot = raw.indexOf('.')
        val intPart = raw.substring(0, dot)
        val decPart = raw.substring(dot)
        val sign = if (intPart.startsWith("-")) "-" else ""
        val digits = intPart.removePrefix("-")
        val grouped = digits.reversed().chunked(3).joinToString("'").reversed()
        return sign + grouped + decPart
    }
}
