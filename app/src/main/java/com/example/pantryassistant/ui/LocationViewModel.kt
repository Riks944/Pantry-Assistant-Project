package com.example.pantryassistant.ui

import android.annotation.SuppressLint
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pantryassistant.PantryApp
import com.example.pantryassistant.data.LocationPrefs
import com.example.pantryassistant.data.LocationSettings
import com.example.pantryassistant.data.NearbyStore
import com.example.pantryassistant.data.StoreSearchResult
import com.example.pantryassistant.location.GeofenceManager
import com.example.pantryassistant.worker.LocationReminderWorker
import com.example.pantryassistant.worker.NotificationHelper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Everything the Location settings screen shows. */
data class LocationUiState(
    val prefs: LocationPrefs = LocationPrefs(),
    val hasLocationPermission: Boolean = false,
    val hasBackgroundPermission: Boolean = false,
    val isFindingHome: Boolean = false,
    val isRefreshingStores: Boolean = false,
    val message: String? = null,
) {
    val permissionsReady: Boolean get() = hasLocationPermission && hasBackgroundPermission
}

/**
 * ViewModel for the location feature. It extends AndroidViewModel because it
 * needs a Context for SharedPreferences, location and WorkManager.
 */
class LocationViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PantryApp
    private val settings = app.locationSettings

    private val _state = MutableStateFlow(LocationUiState(prefs = settings.load()))
    val state: StateFlow<LocationUiState> = _state.asStateFlow()

    val stores: StateFlow<List<NearbyStore>> =
        app.storeRepository.stores.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refreshPermissions()
    }

    /** Called when the screen opens/resumes and after a permission dialog closes. */
    fun refreshPermissions() {
        val wasReady = _state.value.permissionsReady
        _state.update {
            it.copy(
                hasLocationPermission = GeofenceManager.hasForegroundLocation(app),
                hasBackgroundPermission = GeofenceManager.hasBackgroundLocation(app),
            )
        }
        // Permission was just granted: register the geofences the user already switched on.
        if (!wasReady && _state.value.permissionsReady) syncGeofences()
    }

    // ---- Home ----

    @SuppressLint("MissingPermission") // checked at the top
    fun setHomeToCurrentLocation() {
        if (!_state.value.hasLocationPermission) {
            showMessage("Allow location access first.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isFindingHome = true) }
            val location = try {
                LocationServices.getFusedLocationProviderClient(app)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .await()
            } catch (e: Exception) {
                null
            }
            _state.update { it.copy(isFindingHome = false) }
            if (location == null) {
                showMessage("Couldn't get your location. Is location turned on?")
            } else {
                settings.setHome(location.latitude, location.longitude)
                reloadAndSync()
                showMessage("Home saved.")
            }
        }
    }

    /** Called continuously while the slider moves: only updates the screen. */
    fun onRadiusChange(meters: Int) {
        _state.update { it.copy(prefs = it.prefs.copy(homeRadiusMeters = meters)) }
    }

    /** Called when the finger leaves the slider: save it and move the geofence. */
    fun onRadiusChangeFinished() {
        settings.setHomeRadius(_state.value.prefs.homeRadiusMeters)
        reloadAndSync()
    }

    fun resetRadius() {
        settings.setHomeRadius(LocationSettings.RECOMMENDED_HOME_RADIUS)
        reloadAndSync()
    }

    fun setLeaveHomeEnabled(enabled: Boolean) {
        settings.setLeaveHomeEnabled(enabled)
        reloadAndSync()
    }

    // ---- Supermarkets ----

    fun setStoreAlertsEnabled(enabled: Boolean) {
        settings.setStoreAlertsEnabled(enabled)
        _state.update { it.copy(prefs = settings.load()) }
        if (enabled) refreshStores() else syncGeofences()
    }

    /**
     * Looks up supermarkets around where the phone is right now and shows the
     * result on screen. (The daily LocationSyncWorker does the same in the background.)
     */
    fun refreshStores() {
        if (!_state.value.hasLocationPermission) {
            showMessage("Allow location access first (⚙ → Allow location).")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isRefreshingStores = true, message = "Looking for supermarkets near you…") }
            val result = findStoresHere()
            _state.update { it.copy(isRefreshingStores = false) }
            when {
                result == null -> {} // findStoresHere already showed the problem
                result.stores.isEmpty() -> showMessage("No supermarkets or mini markets found within 10 km on OpenStreetMap.")
                else -> {
                    val kind = if (result.includesMiniMarkets) "shops (incl. mini markets)" else "supermarkets"
                    val from = app.storeSource.lastUsed?.let { " (data: $it)" } ?: ""
                    val warning = app.storeSource.lastFailure?.let { "\nNote: $it" } ?: ""
                    showMessage("Found ${result.stores.size} $kind within ${result.radiusMeters / 1000} km$from.$warning")
                    syncGeofences()
                }
            }
        }
    }

    /** Returns what was found, or null (after showing a message) if something failed. */
    private suspend fun findStoresHere(): StoreSearchResult? {
        val point = currentLocation() ?: homePoint()
        if (point == null) {
            showMessage("Couldn't get your location. Is location turned on?")
            return null
        }
        return try {
            app.storeRepository.refresh(point.first, point.second)
        } catch (e: Exception) {
            // Show the real reason too, so problems can be diagnosed.
            showMessage("Couldn't load supermarkets from OpenStreetMap (${e.javaClass.simpleName}: ${e.message?.take(80)}). Try again in a minute.")
            null
        }
    }

    @SuppressLint("MissingPermission") // callers check hasLocationPermission
    private suspend fun currentLocation(): Pair<Double, Double>? = try {
        LocationServices.getFusedLocationProviderClient(app)
            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .await()
            ?.let { it.latitude to it.longitude }
    } catch (e: Exception) {
        null
    }

    private fun homePoint(): Pair<Double, Double>? {
        val prefs = settings.load()
        return if (prefs.homeLatitude != null && prefs.homeLongitude != null) prefs.homeLatitude to prefs.homeLongitude else null
    }

    // ---- Demo buttons ----

    fun testLeftHome() = LocationReminderWorker.enqueueLeftHome(app, force = true)

    /**
     * Shows the "store nearby" notification for the closest store we know.
     * If none is known yet, it looks them up first; if that fails too, it shows
     * a demo notification so the button always does something during a presentation.
     */
    fun testStoreNearby() {
        viewModelScope.launch {
            var closest = app.storeRepository.getCachedStores().minByOrNull { it.distanceMeters }
            if (closest == null && _state.value.hasLocationPermission) {
                showMessage("Looking for supermarkets near you…")
                closest = findStoresHere()?.stores?.minByOrNull { it.distanceMeters }
            }
            if (closest != null) {
                LocationReminderWorker.enqueueNearStore(app, closest.id, force = true)
                showMessage("Sent a test notification for ${closest.name}.")
            } else {
                NotificationHelper.showStoreNearbyNotification(app, "Demo Supermarket", app.repository.getItemsToBuy())
                showMessage("No real supermarket found yet, so this one is a demo.")
            }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    private fun showMessage(text: String) = _state.update { it.copy(message = text) }

    private fun reloadAndSync() {
        _state.update { it.copy(prefs = settings.load()) }
        syncGeofences()
    }

    private fun syncGeofences() {
        viewModelScope.launch {
            val error = GeofenceManager.sync(app, settings.load(), app.storeRepository.getCachedStores())
            if (error != null) showMessage(error)
        }
    }
}
