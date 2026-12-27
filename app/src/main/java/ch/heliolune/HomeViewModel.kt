package ch.heliolune

import android.annotation.SuppressLint
import android.app.Application
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ch.heliolune.core.DayLightResult
import ch.heliolune.core.DaylightCalculator
import ch.heliolune.export.SunYearCalculator
import ch.heliolune.export.SunYearMetadata
import ch.heliolune.export.SunYearPdf
import ch.heliolune.terrain.DemGrid
import ch.heliolune.terrain.Dhm25
import ch.heliolune.terrain.Dhm25RegionStore
import ch.heliolune.terrain.HorizonProfile
import ch.heliolune.terrain.Lv95
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

enum class CoordFormat(val label: String) {
    WGS84("WGS84"),
    LV95("LV95"),
    LV03("LV03")
}

data class GeoPosition(val latitude: Double, val longitude: Double)

data class HomeUiState(
    val coord1: String = "46.52",
    val coord2: String = "8.10",
    val coordFormat: CoordFormat = CoordFormat.WGS84,
    val date: LocalDate = LocalDate.now(),
    val demLabel: String = "Aucun MNT25 importé",
    val hasRealDem: Boolean = false,
    val computing: Boolean = false,
    val importing: Boolean = false,
    val exporting: Boolean = false,
    val exportProgress: Int = 0,
    val exportTotal: Int = 0,
    val result: DayLightResult? = null,
    val error: String? = null,
    val info: String? = null
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val REGION_HALF_SIZE_M = 10000.0
        private const val REGION_FILE = "dhm25-region.bin"
    }

    var uiState by mutableStateOf(HomeUiState())
        private set

    private var realDem: DemGrid? = null
    private var realDemOrigin: Lv95.Point? = null
    private val profileCache = mutableMapOf<String, HorizonProfile>()

    init {
        val regionFile = File(getApplication<Application>().filesDir, REGION_FILE)
        if (regionFile.exists()) {
            try {
                val saved = Dhm25RegionStore.load(regionFile)
                realDem = saved.dem
                realDemOrigin = Lv95.Point(saved.originE, saved.originN)
                uiState = uiState.copy(
                    demLabel = "MNT25 swisstopo (région importée)",
                    hasRealDem = true
                )
            } catch (_: Exception) {
                regionFile.delete()
            }
        }
    }

    fun onCoord1Change(value: String) {
        uiState = uiState.copy(coord1 = value)
    }

    fun onCoord2Change(value: String) {
        uiState = uiState.copy(coord2 = value)
    }

    fun onDateChange(value: LocalDate) {
        uiState = uiState.copy(date = value)
    }

    fun onError(message: String) {
        uiState = uiState.copy(error = message, importing = false, exporting = false, info = null)
    }

    fun resolvePosition(): GeoPosition? {
        val first = Lv95.parseCoordinate(uiState.coord1) ?: return null
        val second = Lv95.parseCoordinate(uiState.coord2) ?: return null
        val (lat, lon) = when (uiState.coordFormat) {
            CoordFormat.WGS84 -> first to second
            CoordFormat.LV95 -> Lv95.toWgs84(first, second)
            CoordFormat.LV03 -> Lv95.toWgs84FromLv03(first, second)
        }
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return GeoPosition(lat, lon)
    }

    fun onFormatChange(format: CoordFormat) {
        val current = resolvePosition()
        if (current == null) {
            uiState = uiState.copy(coordFormat = format)
            return
        }
        val (first, second) = when (format) {
            CoordFormat.WGS84 -> current.latitude to current.longitude
            CoordFormat.LV95 -> {
                val p = Lv95.fromWgs84(current.latitude, current.longitude)
                p.e to p.n
            }
            CoordFormat.LV03 -> {
                val p = Lv95.fromWgs84ToLv03(current.latitude, current.longitude)
                p.e to p.n
            }
        }
        uiState = uiState.copy(
            coordFormat = format,
            coord1 = formatCoordinate(format, first),
            coord2 = formatCoordinate(format, second)
        )
    }

    private fun formatCoordinate(format: CoordFormat, value: Double): String =
        if (format == CoordFormat.WGS84) {
            String.format(Locale.US, "%.6f", value)
        } else {
            Lv95.formatSwiss(value)
        }

    @SuppressLint("MissingPermission")
    fun useCurrentPosition() {
        val app = getApplication<Application>()
        val manager = app.getSystemService(LocationManager::class.java)
        if (manager == null) {
            uiState = uiState.copy(error = "Localisation indisponible sur cet appareil")
            return
        }
        val providers = try {
            manager.getProviders(true)
        } catch (e: SecurityException) {
            uiState = uiState.copy(error = "Permission de localisation requise")
            return
        }
        if (providers.isEmpty()) {
            uiState = uiState.copy(error = "Activez la localisation (GPS) sur l'appareil")
            return
        }
        val last = providers.mapNotNull { provider ->
            try {
                manager.getLastKnownLocation(provider)
            } catch (e: SecurityException) {
                null
            }
        }.maxByOrNull { it.time }
        if (last != null) {
            setGpsPosition(last)
            return
        }
        val provider = if (providers.contains(LocationManager.GPS_PROVIDER)) {
            LocationManager.GPS_PROVIDER
        } else {
            providers.first()
        }
        try {
            manager.requestSingleUpdate(provider, object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    setGpsPosition(location)
                }

                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                override fun onProviderEnabled(provider: String) = Unit

                override fun onProviderDisabled(provider: String) = Unit
            }, null)
            uiState = uiState.copy(info = "Acquisition GPS en cours…", error = null)
        } catch (e: SecurityException) {
            uiState = uiState.copy(error = "Permission de localisation requise")
        }
    }

    private fun setGpsPosition(location: Location) {
        uiState = uiState.copy(
            coordFormat = CoordFormat.WGS84,
            coord1 = String.format(Locale.US, "%.6f", location.latitude),
            coord2 = String.format(Locale.US, "%.6f", location.longitude),
            info = "Position GPS acquise (précision ${location.accuracy.toInt()} m)",
            error = null
        )
    }

    fun importDhm25(zipFile: File) {
        val position = resolvePosition()
        if (position == null) {
            uiState = uiState.copy(error = "Coordonnées invalides")
            return
        }
        uiState = uiState.copy(importing = true, error = null)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val observer = Lv95.fromWgs84ToLv03(position.latitude, position.longitude)
                val dem = Dhm25.withAsciiGrid(zipFile) { input ->
                    Dhm25.extractRegion(input, observer.e, observer.n, REGION_HALF_SIZE_M)
                }
                val regionFile = File(getApplication<Application>().filesDir, REGION_FILE)
                Dhm25RegionStore.save(dem, observer.e, observer.n, regionFile)
                realDem = dem
                realDemOrigin = observer
                profileCache.clear()
                uiState = uiState.copy(
                    importing = false,
                    demLabel = "MNT25 swisstopo (région de ${REGION_HALF_SIZE_M.toInt() / 1000} km autour de l'import)",
                    hasRealDem = true
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    importing = false,
                    error = "Import MNT25 impossible : ${e.message}"
                )
            }
        }
    }

    fun exportYear(output: Uri) {
        val position = resolvePosition()
        if (position == null) {
            uiState = uiState.copy(error = "Coordonnées invalides")
            return
        }
        val dem = realDem
        val origin = realDemOrigin
        if (dem == null || origin == null) {
            uiState = uiState.copy(error = "Importez le MNT25 (ZIP swisstopo) pour exporter")
            return
        }
        val lat = position.latitude
        val lon = position.longitude
        val year = uiState.date.year
        val positionLabel = "${uiState.coordFormat.label} : ${uiState.coord1} / ${uiState.coord2}"
        val observer = Lv95.fromWgs84ToLv03(lat, lon)
        val localX = observer.e - origin.e
        val localY = observer.n - origin.n
        if (dem.heightAt(localX, localY).isNaN()) {
            uiState = uiState.copy(error = "Position hors de la région MNT25 importée")
            return
        }
        uiState = uiState.copy(exporting = true, exportProgress = 0, exportTotal = 0, error = null, info = null)
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val cacheKey = "$lat/$lon/MNT25"
                val profile = profileCache.getOrPut(cacheKey) {
                    HorizonProfile.compute(dem, localX, localY)
                }
                val rows = SunYearCalculator.compute(profile, lat, lon, year, ZoneOffset.UTC) { done, total ->
                    uiState = uiState.copy(exportProgress = done, exportTotal = total)
                }
                val metadata = SunYearMetadata(
                    year = year,
                    positionLabel = positionLabel,
                    latitude = lat,
                    longitude = lon,
                    zone = ZoneOffset.UTC,
                    zoneLabel = "UTC",
                    generatedAt = Instant.now()
                )
                val pdf = SunYearPdf.build(rows, metadata)
                val stream = getApplication<Application>().contentResolver.openOutputStream(output, "wt")
                    ?: throw IllegalStateException("Destination PDF indisponible")
                stream.use { it.write(pdf) }
                uiState = uiState.copy(
                    exporting = false,
                    info = "Export « Année solaire $year » enregistré"
                )
            } catch (e: Exception) {
                uiState = uiState.copy(exporting = false, error = "Export impossible : ${e.message}")
            }
        }
    }

    fun calculate() {
        val position = resolvePosition()
        if (position == null) {
            uiState = uiState.copy(error = "Coordonnées invalides")
            return
        }
        val dem = realDem
        val origin = realDemOrigin
        if (dem == null || origin == null) {
            uiState = uiState.copy(error = "Importez le MNT25 (ZIP swisstopo) pour lancer le calcul")
            return
        }
        val lat = position.latitude
        val lon = position.longitude
        val day = uiState.date
        uiState = uiState.copy(computing = true, error = null)
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val observer = Lv95.fromWgs84ToLv03(lat, lon)
                val localX = observer.e - origin.e
                val localY = observer.n - origin.n
                if (dem.heightAt(localX, localY).isNaN()) {
                    uiState = uiState.copy(
                        computing = false,
                        error = "Position hors de la région MNT25 importée"
                    )
                    return@launch
                }
                val cacheKey = "$lat/$lon/MNT25"
                val profile = profileCache.getOrPut(cacheKey) {
                    HorizonProfile.compute(dem, localX, localY)
                }
                val result = DaylightCalculator.forDate(profile, lat, lon, day)
                uiState = uiState.copy(computing = false, result = result)
            } catch (e: Exception) {
                uiState = uiState.copy(computing = false, error = "Calcul impossible : ${e.message}")
            }
        }
    }
}
