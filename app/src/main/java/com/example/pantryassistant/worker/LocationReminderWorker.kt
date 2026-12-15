package com.example.pantryassistant.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.pantryassistant.PantryApp
import com.example.pantryassistant.location.LocationRules

/**
 * Started by [com.example.pantryassistant.location.GeofenceReceiver]. Reads the
 * shopping list from Room and shows the right notification. Same idea as
 * [LowStockWorker], only triggered by a location instead of a timer.
 */
class LocationReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as PantryApp
        val prefs = app.locationSettings.load()
        val itemsToBuy = app.repository.getItemsToBuy()
        // Demo buttons set "force" so you can see the notification without walking anywhere.
        val force = inputData.getBoolean(KEY_FORCE, false)

        when (inputData.getString(KEY_KIND)) {
            KIND_LEFT_HOME -> {
                if (!force && (!prefs.leaveHomeEnabled || itemsToBuy.isEmpty())) return Result.success()
                NotificationHelper.showLeftHomeNotification(applicationContext, itemsToBuy)
            }
            KIND_NEAR_STORE -> {
                val store = app.storeRepository.getStore(inputData.getLong(KEY_STORE_ID, 0)) ?: return Result.success()
                val now = System.currentTimeMillis()
                if (!force) {
                    if (!prefs.storeAlertsEnabled || itemsToBuy.isEmpty()) return Result.success()
                    if (!LocationRules.canNotifyStore(store.lastNotifiedAt, now)) return Result.success()
                    // In busy streets many shops are close together: one notification per 30 min is enough.
                    val lastAny = app.storeRepository.getCachedStores().maxOfOrNull { it.lastNotifiedAt } ?: 0
                    if (!LocationRules.canNotifyAnyStore(lastAny, now)) return Result.success()
                }
                NotificationHelper.showStoreNearbyNotification(
                    applicationContext, store.name, itemsToBuy, store.latitude, store.longitude,
                )
                app.storeRepository.markNotified(store.id, now)
            }
        }
        return Result.success()
    }

    companion object {
        private const val KEY_KIND = "kind"
        private const val KEY_STORE_ID = "store_id"
        private const val KEY_FORCE = "force"
        private const val KIND_LEFT_HOME = "left_home"
        private const val KIND_NEAR_STORE = "near_store"

        fun enqueueLeftHome(context: Context, force: Boolean = false) {
            enqueue(context, workDataOf(KEY_KIND to KIND_LEFT_HOME, KEY_FORCE to force))
        }

        fun enqueueNearStore(context: Context, storeId: Long, force: Boolean = false) {
            enqueue(context, workDataOf(KEY_KIND to KIND_NEAR_STORE, KEY_STORE_ID to storeId, KEY_FORCE to force))
        }

        private fun enqueue(context: Context, data: androidx.work.Data) {
            val request = OneTimeWorkRequestBuilder<LocationReminderWorker>().setInputData(data).build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
