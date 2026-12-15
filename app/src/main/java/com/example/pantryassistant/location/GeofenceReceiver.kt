package com.example.pantryassistant.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.pantryassistant.worker.LocationReminderWorker
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

/**
 * Android calls this BroadcastReceiver when a geofence is crossed.
 * A receiver must finish quickly, so it only reads which circle was crossed
 * and hands the real work (Room + notification) to a WorkManager job.
 */
class GeofenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return

        val fences = event.triggeringGeofences ?: return
        for (fence in fences) {
            val storeId = GeofenceManager.storeIdFrom(fence.requestId)
            when {
                fence.requestId == GeofenceManager.HOME_ID &&
                    event.geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT ->
                    LocationReminderWorker.enqueueLeftHome(context)

                storeId != null && event.geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER ->
                    LocationReminderWorker.enqueueNearStore(context, storeId)
            }
        }
    }
}
