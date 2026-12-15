package com.example.pantryassistant.worker

import android.annotation.SuppressLint
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.pantryassistant.PantryApp
import com.example.pantryassistant.data.LocationPrefs
import com.example.pantryassistant.location.GeofenceManager
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Keeps the geofences up to date:
 * - once a day, looks up supermarkets around the user's last known location
 *   (Retrofit call) and saves them in Room
 * - then registers the home + store geofences again
 * Also runs after a reboot (without the network part) because Android clears geofences then.
 */
class LocationSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as PantryApp
        val prefs = app.locationSettings.load()
        var stores = app.storeRepository.getCachedStores()
        var failed = false

        // The daily run passes nothing, so it only searches when store alerts are on.
        // The "Refresh" button passes true, the boot receiver passes false.
        if (inputData.getBoolean(KEY_REFRESH, prefs.storeAlertsEnabled)) {
            // Search around where the phone is now; if that's unknown, around home.
            val point = lastKnownLocation() ?: homeOf(prefs)
            if (point != null) {
                try {
                    stores = app.storeRepository.refresh(point.first, point.second).stores
                } catch (e: Exception) {
                    failed = true // no internet or Overpass busy: keep the cached stores
                }
            }
        }

        GeofenceManager.sync(applicationContext, prefs, stores)
        return if (failed && runAttemptCount < 3) Result.retry() else Result.success()
    }

    private fun homeOf(prefs: LocationPrefs): Pair<Double, Double>? =
        if (prefs.homeLatitude != null && prefs.homeLongitude != null) prefs.homeLatitude to prefs.homeLongitude else null

    @SuppressLint("MissingPermission") // checked first
    private suspend fun lastKnownLocation(): Pair<Double, Double>? {
        if (!GeofenceManager.hasForegroundLocation(applicationContext)) return null
        return try {
            val location = LocationServices.getFusedLocationProviderClient(applicationContext).lastLocation.await()
            location?.let { it.latitude to it.longitude }
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        private const val KEY_REFRESH = "refresh_stores"
        private const val PERIODIC_NAME = "location_sync_daily"
        private const val ONE_TIME_NAME = "location_sync_now"

        /** Once a day, only when there is internet. KEEP avoids rescheduling on every launch. */
        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<LocationSyncWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        /** Runs right away, e.g. after a settings change or a reboot. */
        fun runNow(context: Context, refreshStores: Boolean) {
            val request = OneTimeWorkRequestBuilder<LocationSyncWorker>()
                .setInputData(workDataOf(KEY_REFRESH to refreshStores))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(ONE_TIME_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
