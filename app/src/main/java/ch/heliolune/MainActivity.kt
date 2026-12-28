package ch.heliolune

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import java.time.LocalDate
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

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            homeViewModel.useCurrentPosition()
        } else {
            homeViewModel.onError("Permission de localisation refusée")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            homeViewModel.exportYear(uri)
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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CoordFormat.entries.forEach { format ->
                FilterChip(
                    selected = state.coordFormat == format,
                    onClick = { homeViewModel.onFormatChange(format) },
                    label = { Text(text = format.label) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        val (label1, label2) = when (state.coordFormat) {
            CoordFormat.WGS84 -> "Latitude" to "Longitude"
            CoordFormat.LV95 -> "E LV95 (ex. 2'650'750)" to "N LV95 (ex. 1'152'291)"
            CoordFormat.LV03 -> "E LV03 (ex. 650'750)" to "N LV03 (ex. 152'291)"
        }
        OutlinedTextField(
            value = state.coord1,
            onValueChange = homeViewModel::onCoord1Change,
            label = { Text(text = label1) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = state.coord2,
            onValueChange = homeViewModel::onCoord2Change,
            label = { Text(text = label2) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }) {
            Text(text = "Ma position (GPS)")
        }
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
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = homeViewModel::calculate,
                enabled = !state.computing && !state.exporting && state.hasRealDem
            ) {
                Text(text = "Calculer")
            }
            OutlinedButton(
                onClick = { exportLauncher.launch("annee-solaire-${state.date.year}.pdf") },
                enabled = !state.computing && !state.exporting && state.hasRealDem
            ) {
                Text(text = "Export")
            }
        }
        if (!state.hasRealDem) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Importez le MNT25 pour activer le calcul et l’export")
        }
        if (state.computing) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator()
        }
        if (state.exporting) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator()
            Text(text = "Export Année solaire : ${state.exportProgress}/${state.exportTotal} jours")
        }
        state.error?.let { error ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = error, color = MaterialTheme.colorScheme.error)
        }
        state.info?.let { info ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = info)
        }
        state.result?.let { result ->
            Spacer(modifier = Modifier.height(24.dp))
            ResultSection(result, state.date)
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Carte swisstopo (tuiles en cache hors ligne)",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        val position = homeViewModel.resolvePosition()
        val mapLat = position?.latitude ?: 46.52
        val mapLon = position?.longitude ?: 8.10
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

private fun formatEvent(label: String, time: Instant?, day: LocalDate): String {
    if (time == null) return "$label : —"
    val eventDay = time.atZone(ZoneOffset.UTC).toLocalDate()
    val suffix = when {
        eventDay.isBefore(day) -> " (veille)"
        eventDay.isAfter(day) -> " (lendemain)"
        else -> ""
    }
    return "$label : ${timeFormatter.format(time)} UTC$suffix"
}

@Composable
private fun ResultSection(result: DayLightResult, day: LocalDate) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Ensoleillement : ${formatDuration(result.sunshineMinutes)}",
            style = MaterialTheme.typography.titleLarge
        )
        Text(text = formatEvent("Premier soleil direct", result.sunriseUtc, day))
        Text(text = formatEvent("Dernier soleil direct", result.sunsetUtc, day))
        Text(text = formatEvent("Lever de lune (au-dessus du relief)", result.moonriseUtc, day))
        Text(text = formatEvent("Coucher de lune (sous le relief)", result.moonsetUtc, day))
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "Lune au-dessus de l'horizon : ${formatDuration(result.moonVisibleMinutes)}")
        Text(
            text = "Éclairage lunaire (nuit, pondéré par la phase) : " +
                formatDuration(result.moonlightMinutes)
        )
    }
}
