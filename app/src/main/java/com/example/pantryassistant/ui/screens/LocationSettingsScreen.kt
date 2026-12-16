package com.example.pantryassistant.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.pantryassistant.ui.theme.pantryTopBarColors
import com.example.pantryassistant.data.LocationSettings
import com.example.pantryassistant.ui.LocationUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSettingsScreen(
    state: LocationUiState,
    onPermissionsChanged: () -> Unit,
    onSetHome: () -> Unit,
    onRadiusChange: (Int) -> Unit,
    onRadiusChangeFinished: () -> Unit,
    onResetRadius: () -> Unit,
    onLeaveHomeChange: (Boolean) -> Unit,
    onStoreAlertsChange: (Boolean) -> Unit,
    onTestLeftHome: () -> Unit,
    onTestStore: () -> Unit,
    onDismissMessage: () -> Unit,
    onBack: () -> Unit,
) {
    // Step 1: normal location permission (popup).
    val foregroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onPermissionsChanged() }
    // Step 2: background location. On Android 11+ this opens the system settings page
    // where the user picks "Allow all the time".
    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onPermissionsChanged() }

    // The user may change permissions in system settings and come back, so check again on resume.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { onPermissionsChanged() }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = pantryTopBarColors(),
                title = { Text("Location reminders") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.message?.let { message ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(message, Modifier.weight(1f))
                        TextButton(onClick = onDismissMessage) { Text("OK") }
                    }
                }
            }

            if (!state.permissionsReady) {
                PermissionCard(
                    state = state,
                    onAllowLocation = {
                        foregroundLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    },
                    onAllowBackground = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                        }
                    },
                )
            }

            // ---- Home ----
            SectionCard(title = "Reminder when I leave home") {
                Text(
                    if (state.prefs.hasHome) "Home is set." else "Stand at home and tap the button to save it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = onSetHome,
                    enabled = state.hasLocationPermission && !state.isFindingHome,
                ) {
                    Text(
                        when {
                            state.isFindingHome -> "Finding your location…"
                            state.prefs.hasHome -> "Update home to my current location"
                            else -> "Use my current location as home"
                        }
                    )
                }

                val radius = state.prefs.homeRadiusMeters
                Text(
                    "Distance from home: $radius m" +
                        if (radius == LocationSettings.RECOMMENDED_HOME_RADIUS) " (recommended)" else "",
                    fontWeight = FontWeight.Medium,
                )
                Slider(
                    value = radius.toFloat(),
                    onValueChange = { onRadiusChange(roundTo50(it)) },
                    onValueChangeFinished = onRadiusChangeFinished,
                    valueRange = LocationSettings.MIN_HOME_RADIUS.toFloat()..LocationSettings.MAX_HOME_RADIUS.toFloat(),
                    // 100 to 1000 in steps of 50 m = 17 stops between the two ends.
                    steps = 17,
                )
                Text(
                    "Bigger house or garden? Raise it so you aren't reminded while still at home. " +
                        "Very small circles (under 150 m) can miss the moment you leave.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (radius != LocationSettings.RECOMMENDED_HOME_RADIUS) {
                    TextButton(onClick = onResetRadius) {
                        Text("Reset to ${LocationSettings.RECOMMENDED_HOME_RADIUS} m")
                    }
                }
                SwitchRow(
                    label = "Remind me when I leave home",
                    checked = state.prefs.leaveHomeEnabled,
                    enabled = state.permissionsReady && state.prefs.hasHome,
                    onCheckedChange = onLeaveHomeChange,
                )
            }

            // ---- Supermarkets ----
            SectionCard(title = "Supermarkets nearby") {
                Text(
                    "Get a notification when you walk past a supermarket and your shopping list isn't empty. " +
                        "At most once every 3 hours per store.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                SwitchRow(
                    label = "Tell me when a supermarket is nearby",
                    checked = state.prefs.storeAlertsEnabled,
                    enabled = state.permissionsReady,
                    onCheckedChange = onStoreAlertsChange,
                )
                Text(
                    "Store data © OpenStreetMap contributors",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            // ---- Demo ----
            SectionCard(title = "Try it without walking") {
                Text(
                    "Shows the notifications right away, for testing and presentations.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row {
                    OutlinedButton(onClick = onTestLeftHome) { Text("Leaving home") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = onTestStore, enabled = !state.isRefreshingStores) { Text("Store nearby") }
                }
            }
        }
    }
}

private fun roundTo50(value: Float): Int = (value / 50f).roundToInt() * 50

@Composable
private fun PermissionCard(
    state: LocationUiState,
    onAllowLocation: () -> Unit,
    onAllowBackground: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Location access needed", fontWeight = FontWeight.Bold)
            if (!state.hasLocationPermission) {
                Text("Step 1: allow the app to use your location so it can save your home.")
                Button(onClick = onAllowLocation) { Text("Allow location") }
            } else {
                Text(
                    "Step 2: reminders work while the app is closed only if location is set to " +
                        "\"Allow all the time\". Your location stays on your phone."
                )
                Button(onClick = onAllowBackground) { Text("Open location settings") }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
