package ch.heliolune.map

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import ch.heliolune.terrain.Lv95
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SwissMapScreen(latitude: Double, longitude: Double, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cache = remember { SwissTileCache(File(context.filesDir, "swiss-tiles")) }
    val observer = remember(latitude, longitude) { Lv95.fromWgs84ToLv03(latitude, longitude) }
    var center by remember { mutableStateOf(observer) }
    var zoom by remember { mutableStateOf(20) }
    var viewSize by remember { mutableStateOf(IntSize(1, 1)) }
    var bitmaps by remember { mutableStateOf<Map<TileCoord, ImageBitmap?>>(emptyMap()) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(center, zoom, viewSize) {
        if (viewSize.width <= 1 || viewSize.height <= 1) return@LaunchedEffect
        val visible = SwissMapMath.visibleTiles(
            center.e, center.n, zoom,
            viewSize.width.toDouble(), viewSize.height.toDouble()
        )
        val loaded = withContext(Dispatchers.IO) {
            visible.associate { positioned ->
                val bytes = cache.get(positioned.coord)
                positioned.coord to bytes?.let {
                    BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap()
                }
            }
        }
        bitmaps = loaded
    }

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .onSizeChanged { viewSize = it }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        val res = SwissMapMath.resolution(zoom)
                        center = Lv95.Point(center.e - pan.x * res, center.n + pan.y * res)
                        if (zoomChange > 1.2f && zoom < SwissMapMath.MAX_ZOOM) {
                            zoom++
                        } else if (zoomChange < 0.8f && zoom > 14) {
                            zoom--
                        }
                    }
                }
        ) {
            val res = SwissMapMath.resolution(zoom)
            val leftE = center.e - size.width / 2.0 * res
            val topN = center.n + size.height / 2.0 * res
            bitmaps.forEach { (coord, bitmap) ->
                if (bitmap != null && coord.zoom == zoom) {
                    val leftPx = ((SwissMapMath.tileLeftE(coord) - leftE) / res).toInt()
                    val topPx = ((topN - SwissMapMath.tileTopN(coord)) / res).toInt()
                    drawImage(
                        image = bitmap,
                        dstOffset = IntOffset(leftPx, topPx),
                        dstSize = IntSize(SwissMapMath.TILE_SIZE, SwissMapMath.TILE_SIZE)
                    )
                }
            }
            val markerX = ((observer.e - leftE) / res).toFloat()
            val markerY = ((topN - observer.n) / res).toFloat()
            drawCircle(Color.Red, radius = 8.dp.toPx(), center = Offset(markerX, markerY))
            drawCircle(Color.White, radius = 3.dp.toPx(), center = Offset(markerX, markerY))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { if (zoom > 14) zoom-- }) { Text(text = "−") }
            TextButton(onClick = { if (zoom < SwissMapMath.MAX_ZOOM) zoom++ }) { Text(text = "+") }
            TextButton(onClick = { center = observer }) { Text(text = "Centrer") }
            TextButton(
                onClick = {
                    val coords = SwissMapMath.prefetchCoords(observer.e, observer.n, 10000.0, 18..20)
                    status = "Téléchargement de ${coords.size} tuiles…"
                    scope.launch(Dispatchers.IO) {
                        cache.prefetch(coords) { done, total ->
                            status = "Tuiles $done/$total"
                        }
                    }
                }
            ) {
                Text(text = "Hors ligne")
            }
        }
        if (status.isNotEmpty()) {
            Text(text = status)
        }
        Text(text = "Zoom $zoom — ${SwissMapMath.resolution(zoom)} m/px, fond swisstopo (LV03)")
    }
}
