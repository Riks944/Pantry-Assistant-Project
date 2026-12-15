package com.example.pantryassistant.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.pantryassistant.data.LocationPrefs
import com.example.pantryassistant.data.NearbyStore
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await

/**
 * Registers the circles ("geofences") that Android watches for us:
 * - one around home, triggered when we EXIT it (leaving-home reminder)
 * - one around each nearby supermarket, triggered when we ENTER it
 *
 * Android tracks these itself, so the app doesn't need to run in the background.
 * When a circle is crossed, Android sends a broadcast to [GeofenceReceiver].
 */
object GeofenceManager {
    const val HOME_ID = "home"
    private const val STORE_PREFIX = "store:"

    fun storeRequestId(storeId: Long) = "$STORE_PREFIX$storeId"

    /** Returns the store id for a store geofence, or null for the home geofence. */
    fun storeIdFrom(requestId: String): Long? =
        if (requestId.startsWith(STORE_PREFIX)) requestId.removePrefix(STORE_PREFIX).toLongOrNull() else null

    fun hasForegroundLocation(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Android 10+ needs a separate "Allow all the time" permission for geofences to fire in the background. */
    fun hasBackgroundLocation(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            hasForegroundLocation(context)
        }

    /** The broadcast Android sends when a geofence is crossed. Must be MUTABLE so Android can add the event details. */
    private fun geofencePendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, GeofenceReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )

    /**
     * Removes all our geofences and adds back the ones the settings ask for.
     * Returns null on success or a short error message for the UI.
     */
    @SuppressLint("MissingPermission") // checked with hasForegroundLocation/hasBackgroundLocation below
    suspend fun sync(context: Context, prefs: LocationPrefs, stores: List<NearbyStore>): String? {
        val client = LocationServices.getGeofencingClient(context)
        runCatching { client.removeGeofences(geofencePendingIntent(context)).await() }

        val fences = mutableListOf<Geofence>()
        if (prefs.leaveHomeEnabled && prefs.homeLatitude != null && prefs.homeLongitude != null) {
            fences += Geofence.Builder()
                .setRequestId(HOME_ID)
                .setCircularRegion(prefs.homeLatitude, prefs.homeLongitude, prefs.homeRadiusMeters.toFloat())
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_EXIT)
                .build()
        }
        if (prefs.storeAlertsEnabled) {
            stores.take(LocationRules.MAX_STORE_GEOFENCES).forEach { store ->
                fences += Geofence.Builder()
                    .setRequestId(storeRequestId(store.id))
                    .setCircularRegion(store.latitude, store.longitude, LocationRules.STORE_GEOFENCE_RADIUS)
                    .setExpirationDuration(Geofence.NEVER_EXPIRE)
                    .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                    .build()
            }
        }
        if (fences.isEmpty()) return null
        if (!hasForegroundLocation(context) || !hasBackgroundLocation(context)) {
            return "Location permission \"Allow all the time\" is needed"
        }

        val request = GeofencingRequest.Builder()
            // 0 = don't fire just because we're already inside/outside when the circle is added.
            .setInitialTrigger(0)
            .addGeofences(fences)
            .build()
        return try {
            client.addGeofences(request, geofencePendingIntent(context)).await()
            null
        } catch (e: Exception) {
            // Most common cause: location is switched off in the quick settings.
            "Couldn't start location reminders. Is location turned on?"
        }
    }
}
