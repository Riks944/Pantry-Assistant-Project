package com.example.pantryassistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pantryassistant.ui.theme.pantryTopBarColors
import com.example.pantryassistant.data.NearbyStore

/**
 * List of supermarkets around the user. This is also where paid placements
 * would appear later: sponsored stores are sorted first and clearly labelled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyStoresScreen(
    stores: List<NearbyStore>,
    alertsEnabled: Boolean,
    isRefreshing: Boolean,
    message: String?,
    onDismissMessage: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onDirections: (NearbyStore) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                colors = pantryTopBarColors(),
                title = { Text("Nearby supermarkets") },
                actions = {
                    IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                        Icon(Icons.Default.Refresh, contentDescription = "Look for supermarkets again")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Location reminder settings")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
            message?.let {
                Card(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(it, Modifier.weight(1f))
                        TextButton(onClick = onDismissMessage) { Text("OK") }
                    }
                }
            }
            if (!alertsEnabled) {
                Card(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Location reminders are off", fontWeight = FontWeight.Bold)
                        Text("Set your home and switch on reminders to be notified when you leave home or pass a supermarket.")
                        Button(onClick = onOpenSettings, modifier = Modifier.padding(top = 8.dp)) {
                            Text("Set up reminders")
                        }
                    }
                }
            }
            if (stores.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "No supermarkets found yet.\nTap ⟳ to look around your current location.",
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        // The list is sorted by distance, so the closest non-sponsored store is the nearest one.
                        val nearest = stores.filter { !it.isSponsored }.minByOrNull { it.distanceMeters } ?: stores.first()
                        Button(onClick = { onDirections(nearest) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Directions, contentDescription = null)
                            Text("  Take me to the nearest (${nearest.name})")
                        }
                    }
                    items(stores, key = { it.id }) { store -> StoreCard(store, onDirections = { onDirections(store) }) }
                    item {
                        Text(
                            "Store data © OpenStreetMap contributors",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreCard(store: NearbyStore, onDirections: () -> Unit) {
    Card(onClick = onDirections, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Storefront, contentDescription = null)
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(store.name, style = MaterialTheme.typography.titleMedium)
                Text(formatDistance(store.distanceMeters), style = MaterialTheme.typography.bodyMedium)
                // Ad space for later: only sponsored stores have these.
                if (store.isSponsored) {
                    Text("Sponsored", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                store.promoText?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            IconButton(onClick = onDirections) {
                Icon(Icons.Default.Directions, contentDescription = "Directions to ${store.name}")
            }
        }
    }
}

private fun formatDistance(meters: Int): String =
    if (meters < 1000) "$meters m away" else "%.1f km away".format(meters / 1000.0)
