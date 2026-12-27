package ch.heliolune

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.heliolune.core.DayLightResult
import ch.heliolune.core.DaylightCalculator
import ch.heliolune.terrain.DemGrid
import ch.heliolune.terrain.HorizonProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
    val computing: Boolean = false,
    val result: DayLightResult? = null,
    val error: String? = null
)

class HomeViewModel : ViewModel() {
    var uiState by mutableStateOf(HomeUiState())
        private set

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

    fun calculate() {
        val lat = uiState.latitude.toDoubleOrNull()
        val lon = uiState.longitude.toDoubleOrNull()
        if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            uiState = uiState.copy(error = "Coordonnées invalides")
            return
        }
        val day = uiState.date
        val terrain = uiState.terrain
        uiState = uiState.copy(computing = true, error = null)
        viewModelScope.launch(Dispatchers.Default) {
            val dem = when (terrain) {
                DemoTerrain.FLAT -> DemGrid.flat()
                DemoTerrain.MOUNTAIN_EAST -> DemGrid.gaussianMountain(peakX = 5000.0, peakY = 0.0)
                DemoTerrain.MOUNTAIN_NORTH -> DemGrid.gaussianMountain(peakX = 0.0, peakY = 5000.0)
            }
            val profile = HorizonProfile.compute(dem)
            val result = DaylightCalculator.forDate(profile, lat, lon, day)
            uiState = uiState.copy(computing = false, result = result)
        }
    }
}
