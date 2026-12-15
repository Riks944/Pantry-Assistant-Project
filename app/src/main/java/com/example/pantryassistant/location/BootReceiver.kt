package com.example.pantryassistant.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.pantryassistant.worker.LocationSyncWorker

/** Android forgets all geofences when the phone restarts, so we add them back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            LocationSyncWorker.runNow(context, refreshStores = false)
        }
    }
}
