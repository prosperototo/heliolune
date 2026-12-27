package ch.heliolune.map

import kotlin.math.floor

data class TileCoord(val zoom: Int, val row: Int, val col: Int)

data class PositionedTile(val coord: TileCoord, val leftPx: Double, val topPx: Double)

object SwissMapMath {
    const val TILE_SIZE = 256
    const val LAYER = "ch.swisstopo.pixelkarte-farbe"
    const val TOP_LEFT_E = 420000.0
    const val TOP_LEFT_N = 350000.0
    const val MIN_ZOOM = 0
    const val MAX_ZOOM = 27

    private val SCALES = doubleArrayOf(
        14285714.285714287, 13392857.142857144, 12500000.000000002, 11607142.857142858,
        10714285.714285715, 9821428.571428573, 8928571.42857143, 8035714.285714286,
        7142857.142857144, 6250000.000000001, 5357142.857142857, 4464285.714285715,
        3571428.571428572, 2678571.4285714286, 2321428.571428572, 1785714.285714286,
        892857.142857143, 357142.85714285716, 178571.42857142858, 71428.57142857143,
        35714.28571428572, 17857.14285714286, 8928.57142857143, 7142.857142857143,
        5357.142857142858, 3571.4285714285716, 1785.7142857142858, 892.8571428571429
    )

    private val MATRIX_WIDTHS = intArrayOf(
        1, 1, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 4, 8, 19, 38, 94, 188, 375, 750,
        938, 1250, 1875, 3750, 7500
    )

    private val MATRIX_HEIGHTS = intArrayOf(
        1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2, 3, 5, 13, 25, 63, 125, 250, 500,
        625, 834, 1250, 2500, 5000
    )

    fun resolution(zoom: Int): Double {
        require(zoom in MIN_ZOOM..MAX_ZOOM) { "Zoom $zoom hors limites" }
        return SCALES[zoom] * 0.00028
    }

    fun tileUrl(coord: TileCoord): String =
        "https://wmts.geo.admin.ch/1.0.0/$LAYER/default/current/21781/" +
            "${coord.zoom}/${coord.row}/${coord.col}.jpeg"

    fun tileCoord(e: Double, n: Double, zoom: Int): TileCoord {
        val res = resolution(zoom)
        val col = floor((e - TOP_LEFT_E) / (res * TILE_SIZE)).toInt()
            .coerceIn(0, MATRIX_WIDTHS[zoom] - 1)
        val row = floor((TOP_LEFT_N - n) / (res * TILE_SIZE)).toInt()
            .coerceIn(0, MATRIX_HEIGHTS[zoom] - 1)
        return TileCoord(zoom, row, col)
    }

    fun tileLeftE(coord: TileCoord): Double =
        TOP_LEFT_E + coord.col * resolution(coord.zoom) * TILE_SIZE

    fun tileTopN(coord: TileCoord): Double =
        TOP_LEFT_N - coord.row * resolution(coord.zoom) * TILE_SIZE

    fun visibleTiles(
        centerE: Double,
        centerN: Double,
        zoom: Int,
        viewWidthPx: Double,
        viewHeightPx: Double
    ): List<PositionedTile> {
        val res = resolution(zoom)
        val leftE = centerE - viewWidthPx / 2.0 * res
        val topN = centerN + viewHeightPx / 2.0 * res
        val first = tileCoord(leftE, topN, zoom)
        val last = tileCoord(leftE + viewWidthPx * res, topN - viewHeightPx * res, zoom)
        val tiles = mutableListOf<PositionedTile>()
        for (row in first.row..last.row) {
            for (col in first.col..last.col) {
                val coord = TileCoord(zoom, row, col)
                tiles.add(
                    PositionedTile(
                        coord,
                        leftPx = (tileLeftE(coord) - leftE) / res,
                        topPx = (topN - tileTopN(coord)) / res
                    )
                )
            }
        }
        return tiles
    }

    fun prefetchCoords(
        centerE: Double,
        centerN: Double,
        halfSize: Double,
        zooms: IntRange
    ): List<TileCoord> {
        val coords = mutableListOf<TileCoord>()
        for (zoom in zooms) {
            val first = tileCoord(centerE - halfSize, centerN + halfSize, zoom)
            val last = tileCoord(centerE + halfSize, centerN - halfSize, zoom)
            for (row in first.row..last.row) {
                for (col in first.col..last.col) {
                    coords.add(TileCoord(zoom, row, col))
                }
            }
        }
        return coords
    }
}
