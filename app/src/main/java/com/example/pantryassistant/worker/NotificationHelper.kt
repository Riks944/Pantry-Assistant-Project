package com.example.pantryassistant.worker

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.pantryassistant.MainActivity
import com.example.pantryassistant.R
import com.example.pantryassistant.location.Directions
import com.example.pantryassistant.location.LocationRules

object NotificationHelper {
    const val CHANNEL_ID = "low_stock_channel"
    const val EXTRA_OPEN_SHOPPING = "open_shopping_list"
    const val LOCATION_CHANNEL_ID = "location_channel"
    private const val NOTIFICATION_ID = 1001
    private const val LEFT_HOME_NOTIFICATION_ID = 1002
    private const val STORE_NOTIFICATION_ID = 1003

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.channel_description) }
        // A separate channel lets the user mute location reminders but keep low-stock alerts.
        val locationChannel = NotificationChannel(
            LOCATION_CHANNEL_ID,
            context.getString(R.string.location_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.location_channel_description) }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
        manager.createNotificationChannel(locationChannel)
    }

    private fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Tapping any of our notifications opens the shopping list. */
    private fun openShoppingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_SHOPPING, true)
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** "Leaving home? You still need: milk, eggs, rice" */
    @SuppressLint("MissingPermission") // checked by canNotify()
    fun showLeftHomeNotification(context: Context, itemsToBuy: List<String>) {
        if (!canNotify(context)) return
        val title = if (itemsToBuy.isEmpty()) "You left home" else
            context.resources.getQuantityString(R.plurals.left_home_title, itemsToBuy.size, itemsToBuy.size)
        val text = if (itemsToBuy.isEmpty()) "Your shopping list is empty." else
            "Don't forget: " + LocationRules.summarizeItems(itemsToBuy)
        notifyLocation(context, LEFT_HOME_NOTIFICATION_ID, title, text)
    }

    /**
     * "Lidl is nearby. You still need 3 items."
     * Kept neutral on purpose: if sponsored stores are added later, their promo
     * text belongs on the in-app Nearby screen, not in this system notification.
     */
    @SuppressLint("MissingPermission") // checked by canNotify()
    fun showStoreNearbyNotification(
        context: Context,
        storeName: String,
        itemsToBuy: List<String>,
        latitude: Double? = null,
        longitude: Double? = null,
    ) {
        if (!canNotify(context)) return
        val title = context.getString(R.string.store_nearby_title, storeName)
        val text = if (itemsToBuy.isEmpty()) "Your shopping list is empty." else
            "You still need: " + LocationRules.summarizeItems(itemsToBuy)
        // Tapping the notification opens walking directions to the store (when we know where it is).
        val tapIntent = if (latitude != null && longitude != null) {
            PendingIntent.getActivity(
                context, 1, Directions.intent(latitude, longitude),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        } else {
            openShoppingIntent(context)
        }
        notifyLocation(context, STORE_NOTIFICATION_ID, title, text, tapIntent)
    }

    @SuppressLint("MissingPermission") // callers check canNotify()
    private fun notifyLocation(
        context: Context,
        id: Int,
        title: String,
        text: String,
        tapIntent: PendingIntent = openShoppingIntent(context),
    ) {
        val notification = NotificationCompat.Builder(context, LOCATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tapIntent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    @SuppressLint("MissingPermission") // permission is checked at the top of the function
    fun showLowStockNotification(context: Context, itemNames: List<String>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_SHOPPING, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = context.resources.getQuantityString(R.plurals.low_stock_title, itemNames.size, itemNames.size)
        val text = itemNames.joinToString(", ")

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
