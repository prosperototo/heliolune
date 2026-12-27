package ch.heliolune

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.heliolune.core.DayLightResult
import ch.heliolune.map.SwissMapScreen
import ch.heliolune.ui.theme.HelioLuneTheme
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HelioLuneTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen()
                }
            }
        }
    }
}

private val dateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRANCE)

private val timeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC)

private fun formatDuration(minutes: Double): String {
    val hours = (minutes / 60).toInt()
    val mins = (minutes - hours * 60).toInt()
    return "${hours}h ${mins.toString().padStart(2, '0')}"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(homeViewModel: HomeViewModel = viewModel()) {
    val state = homeViewModel.uiState
    var showDatePicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val copy = File(context.cacheDir, "dhm25-import.zip")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    copy.outputStream().use { output -> input.copyTo(output) }
                }
                homeViewModel.importDhm25(copy)
            } catch (e: Exception) {
                homeViewModel.onError("Lecture du ZIP impossible : ${e.message}")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "HelioLune",
            style = MaterialTheme.typography.headlineLarge
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Prédiction de la durée d'ensoleillement et de l'éclairage lunaire " +
                "à partir du MNT swisstopo 25 m. Calculs effectués hors ligne sur l'appareil.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = state.latitude,
            onValueChange = homeViewModel::onLatitudeChange,
            label = { Text(text = "Latitude") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = state.longitude,
            onValueChange = homeViewModel::onLongitudeChange,
            label = { Text(text = "Longitude") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = { showDatePicker = true }) {
            Text(text = "Date du calcul : ${state.date.format(dateFormatter)}")
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Source du MNT : ${state.demLabel}",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed"))
            },
            enabled = !state.importing
        ) {
            Text(text = "Importer le MNT25 (ZIP swisstopo)")
        }
        if (state.importing) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Import en cours, lecture de la grille complète…")
        }
        if (state.demLabel != "Terrain de démonstration") {
            TextButton(onClick = homeViewModel::useDemoTerrain) {
                Text(text = "Revenir au terrain de démonstration")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Terrain de démonstration (utilisé sans import MNT25)",
            style = MaterialTheme.typography.bodyMedium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DemoTerrain.entries.forEach { terrain ->
                FilterChip(
                    selected = state.terrain == terrain,
                    onClick = { homeViewModel.onTerrainChange(terrain) },
                    label = { Text(text = terrain.label) }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = homeViewModel::calculate,
            enabled = !state.computing
        ) {
            Text(text = "Calculer")
        }
        if (state.computing) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator()
        }
        state.error?.let { error ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = error, color = MaterialTheme.colorScheme.error)
        }
        state.result?.let { result ->
            Spacer(modifier = Modifier.height(24.dp))
            ResultSection(result)
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Carte swisstopo (tuiles en cache hors ligne)",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        val mapLat = state.latitude.toDoubleOrNull() ?: 46.52
        val mapLon = state.longitude.toDoubleOrNull() ?: 8.10
        key(mapLat, mapLon) {
            SwissMapScreen(
                latitude = mapLat,
                longitude = mapLon,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.date
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            homeViewModel.onDateChange(
                                Instant.ofEpochMilli(millis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate()
                            )
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(text = "OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(text = "Annuler")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun ResultSection(result: DayLightResult) {
    val sunrise = result.sunriseUtc
    val sunset = result.sunsetUtc
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Ensoleillement : ${formatDuration(result.sunshineMinutes)}",
            style = MaterialTheme.typography.titleLarge
        )
        if (sunrise != null && sunset != null) {
            Text(
                text = "Premier soleil direct : ${timeFormatter.format(sunrise)} UTC, " +
                    "dernier : ${timeFormatter.format(sunset)} UTC"
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "Lune au-dessus de l'horizon : ${formatDuration(result.moonVisibleMinutes)}")
        Text(
            text = "Éclairage lunaire (nuit, pondéré par la phase) : " +
                formatDuration(result.moonlightMinutes)
        )
    }
}
