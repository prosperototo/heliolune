package ch.heliolune

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ch.heliolune.core.DayLightResult
import ch.heliolune.core.DaylightCalculator
import ch.heliolune.terrain.DemGrid
import ch.heliolune.terrain.Dhm25
import ch.heliolune.terrain.Dhm25RegionStore
import ch.heliolune.terrain.HorizonProfile
import ch.heliolune.terrain.Lv95
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

enum class DemoTerrain(val label: String) {
    FLAT("Plat"),
    MOUNTAIN_EAST("Montagne est"),
    MOUNTAIN_NORTH("Montagne nord")
}

data class HomeUiState(
    val latitude: String = "46.52",
    val longitude: String = "8.10",
    val date: LocalDate = LocalDate.now(),
    val terrain: DemoTerrain = DemoTerrain.FLAT,
    val demLabel: String = "Terrain de démonstration",
    val computing: Boolean = false,
    val importing: Boolean = false,
    val result: DayLightResult? = null,
    val error: String? = null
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
                uiState = uiState.copy(demLabel = "MNT25 swisstopo (région importée)")
            } catch (_: Exception) {
                regionFile.delete()
            }
        }
    }

    fun onLatitudeChange(value: String) {
        uiState = uiState.copy(latitude = value)
    }

    fun onLongitudeChange(value: String) {
        uiState = uiState.copy(longitude = value)
    }

    fun onDateChange(value: LocalDate) {
        uiState = uiState.copy(date = value)
    }

    fun onTerrainChange(value: DemoTerrain) {
        uiState = uiState.copy(terrain = value)
    }

    fun onError(message: String) {
        uiState = uiState.copy(error = message, importing = false)
    }

    fun useDemoTerrain() {
        realDem = null
        realDemOrigin = null
        profileCache.clear()
        uiState = uiState.copy(demLabel = "Terrain de démonstration")
    }

    fun importDhm25(zipFile: File) {
        val lat = uiState.latitude.toDoubleOrNull()
        val lon = uiState.longitude.toDoubleOrNull()
        if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            uiState = uiState.copy(error = "Coordonnées invalides")
            return
        }
        uiState = uiState.copy(importing = true, error = null)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val observer = Lv95.fromWgs84ToLv03(lat, lon)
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
                    demLabel = "MNT25 swisstopo (région de ${REGION_HALF_SIZE_M.toInt() / 1000} km autour de l'import)"
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    importing = false,
                    error = "Import MNT25 impossible : ${e.message}"
                )
            }
        }
    }

    fun calculate() {
        val lat = uiState.latitude.toDoubleOrNull()
        val lon = uiState.longitude.toDoubleOrNull()
        if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            uiState = uiState.copy(error = "Coordonnées invalides")
            return
        }
        val day = uiState.date
        val terrain = uiState.terrain
        val dem = realDem
        val origin = realDemOrigin
        uiState = uiState.copy(computing = true, error = null)
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val result = if (dem != null && origin != null) {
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
                    DaylightCalculator.forDate(profile, lat, lon, day)
                } else {
                    val demoDem = when (terrain) {
                        DemoTerrain.FLAT -> DemGrid.flat()
                        DemoTerrain.MOUNTAIN_EAST -> DemGrid.gaussianMountain(peakX = 5000.0, peakY = 0.0)
                        DemoTerrain.MOUNTAIN_NORTH -> DemGrid.gaussianMountain(peakX = 0.0, peakY = 5000.0)
                    }
                    val cacheKey = "$lat/$lon/${terrain.name}"
                    val profile = profileCache.getOrPut(cacheKey) {
                        HorizonProfile.compute(demoDem)
                    }
                    DaylightCalculator.forDate(profile, lat, lon, day)
                }
                uiState = uiState.copy(computing = false, result = result)
            } catch (e: Exception) {
                uiState = uiState.copy(computing = false, error = "Calcul impossible : ${e.message}")
            }
        }
    }
}
