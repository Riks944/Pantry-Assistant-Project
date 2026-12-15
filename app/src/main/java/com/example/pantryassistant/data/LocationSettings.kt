package com.example.pantryassistant.data

import android.content.Context

/** What the user chose on the Location settings screen. */
data class LocationPrefs(
    val homeLatitude: Double? = null,
    val homeLongitude: Double? = null,
    val homeRadiusMeters: Int = LocationSettings.RECOMMENDED_HOME_RADIUS,
    val leaveHomeEnabled: Boolean = false,
    val storeAlertsEnabled: Boolean = false,
) {
    val hasHome: Boolean get() = homeLatitude != null && homeLongitude != null
}

/**
 * Small key-value settings stored with SharedPreferences (Storage deck):
 * a few numbers and switches don't need a Room table.
 */
class LocationSettings(context: Context) {
    private val prefs = context.getSharedPreferences("location_settings", Context.MODE_PRIVATE)

    fun load(): LocationPrefs {
        val hasHome = prefs.contains(KEY_HOME_LAT) && prefs.contains(KEY_HOME_LNG)
        return LocationPrefs(
            // SharedPreferences has no Double, so the coordinates are stored as Strings.
            homeLatitude = if (hasHome) prefs.getString(KEY_HOME_LAT, null)?.toDoubleOrNull() else null,
            homeLongitude = if (hasHome) prefs.getString(KEY_HOME_LNG, null)?.toDoubleOrNull() else null,
            homeRadiusMeters = prefs.getInt(KEY_HOME_RADIUS, RECOMMENDED_HOME_RADIUS),
            leaveHomeEnabled = prefs.getBoolean(KEY_LEAVE_HOME, false),
            storeAlertsEnabled = prefs.getBoolean(KEY_STORE_ALERTS, false),
        )
    }

    fun setHome(latitude: Double, longitude: Double) {
        prefs.edit()
            .putString(KEY_HOME_LAT, latitude.toString())
            .putString(KEY_HOME_LNG, longitude.toString())
            .apply()
    }

    fun setHomeRadius(meters: Int) {
        prefs.edit().putInt(KEY_HOME_RADIUS, meters.coerceIn(MIN_HOME_RADIUS, MAX_HOME_RADIUS)).apply()
    }

    fun setLeaveHomeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LEAVE_HOME, enabled).apply()
    }

    fun setStoreAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STORE_ALERTS, enabled).apply()
    }

    companion object {
        /** Android recommends at least 100–150 m so the geofence fires reliably. */
        const val RECOMMENDED_HOME_RADIUS = 150
        const val MIN_HOME_RADIUS = 100
        const val MAX_HOME_RADIUS = 1000

        private const val KEY_HOME_LAT = "home_lat"
        private const val KEY_HOME_LNG = "home_lng"
        private const val KEY_HOME_RADIUS = "home_radius"
        private const val KEY_LEAVE_HOME = "leave_home_enabled"
        private const val KEY_STORE_ALERTS = "store_alerts_enabled"
    }
}
