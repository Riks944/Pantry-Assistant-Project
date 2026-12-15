package com.example.pantryassistant.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A supermarket near the user, cached in Room so the Nearby screen works offline
 * and the geofence worker can look a store up by id.
 *
 * [isSponsored] and [promoText] are the "ad space" hooks: today every store comes
 * from OpenStreetMap so they are always false/null. A future paid source would
 * fill them in (see [StoreSource]).
 */
@Entity(tableName = "nearby_stores")
data class NearbyStore(
    @PrimaryKey val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** Distance from the point we searched around, in meters. */
    val distanceMeters: Int,
    val isSponsored: Boolean = false,
    val promoText: String? = null,
    /** When we last showed a "store nearby" notification for this store (millis). 0 = never. */
    val lastNotifiedAt: Long = 0,
)
