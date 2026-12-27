package ch.heliolune.map

import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class SwissTileCache(private val root: File) {
    fun tileFile(coord: TileCoord): File = File(root, "${coord.zoom}/${coord.row}/${coord.col}.jpeg")

    fun read(coord: TileCoord): ByteArray? {
        val file = tileFile(coord)
        return if (file.exists()) file.readBytes() else null
    }

    fun write(coord: TileCoord, bytes: ByteArray) {
        val file = tileFile(coord)
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
    }

    fun get(coord: TileCoord): ByteArray? {
        read(coord)?.let { return it }
        return download(coord)
    }

    fun download(coord: TileCoord): ByteArray? {
        return try {
            val connection = URL(SwissMapMath.tileUrl(coord)).openConnection() as HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 20000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                val bytes = connection.inputStream.use { it.readBytes() }
                write(coord, bytes)
                bytes
            }
        } catch (_: Exception) {
            null
        }
    }

    fun prefetch(coords: List<TileCoord>, onProgress: (done: Int, total: Int) -> Unit) {
        var done = 0
        for (coord in coords) {
            if (read(coord) == null) {
                download(coord)
            }
            done++
            onProgress(done, coords.size)
        }
    }
}
