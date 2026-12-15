package com.example.pantryassistant.location

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Opens walking directions in Google Maps (or any maps app) with an implicit Intent.
 * We don't draw a map ourselves, so no Maps SDK or API key is needed.
 */
object Directions {
    fun intent(latitude: Double, longitude: Double): Intent {
        // Google's public "Maps URLs" format. If Google Maps isn't installed it opens in the browser.
        val uri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=walking"
        )
        return Intent(Intent.ACTION_VIEW, uri)
    }

    fun open(context: Context, latitude: Double, longitude: Double) {
        context.startActivity(intent(latitude, longitude).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
