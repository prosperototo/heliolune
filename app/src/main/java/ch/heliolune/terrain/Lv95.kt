package ch.heliolune.terrain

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
}
