package com.example.pantryassistant.location

import com.example.pantryassistant.data.NearbyStore
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The plain-Kotlin rules of the location feature, kept free of Android classes
 * so they can be unit tested (see LocationRulesTest).
 */
object LocationRules {
    /** How far around the user we look for supermarkets: 2 km first, wider if nothing is found. */
    val STORE_SEARCH_RADII = listOf(2_000, 5_000, 10_000)

    /** Radius of the circle around each supermarket. */
    const val STORE_GEOFENCE_RADIUS = 150f

    /** Android allows 100 geofences per app; we only need the closest few. */
    const val MAX_STORE_GEOFENCES = 20

    /** Don't notify about the same store more than once every 3 hours. */
    const val STORE_COOLDOWN_MILLIS = 3 * 60 * 60 * 1000L

    /** Don't show more than one "store nearby" notification every 30 minutes, whatever the store. */
    const val ANY_STORE_COOLDOWN_MILLIS = 30 * 60 * 1000L

    /** Overpass query: every supermarket (point or building) within [radius] meters. */
    fun buildSupermarketQuery(latitude: Double, longitude: Double, radius: Int, includeMiniMarkets: Boolean = false): String {
        val shop = if (includeMiniMarkets) "[\"shop\"~\"^(supermarket|convenience)$\"]" else "[\"shop\"=\"supermarket\"]"
        return "[out:json][timeout:25];" +
            "nwr$shop(around:$radius,$latitude,$longitude);" +
            "out center 50;"
    }

    /**
     * Turns a text id into a number that is always the same for the same text
     * (64-bit FNV-1a hash). Kept positive-or-negative as is; collisions are practically impossible.
     */
    fun stableId(text: String): Long {
        var hash = -0x340d631b7bdddcdbL // FNV offset basis
        for (c in text) {
            hash = hash xor c.code.toLong()
            hash *= 0x100000001b3L // FNV prime
        }
        return hash
    }

    /** "left,top,right,bottom" box around a point, as Nominatim's viewbox wants it. */
    fun boundingBox(latitude: Double, longitude: Double, radiusMeters: Int): String {
        val dLat = radiusMeters / 111_320.0
        val dLng = radiusMeters / (111_320.0 * cos(Math.toRadians(latitude)))
        return "${longitude - dLng},${latitude + dLat},${longitude + dLng},${latitude - dLat}"
    }

    /**
     * Combines stores from all sources: removes duplicates, puts sponsored
     * stores first and then the closest, keeps at most [max], and keeps the
     * "last notified" time of stores we already knew so the cooldown survives a refresh.
     */
    fun pickStores(found: List<NearbyStore>, previous: List<NearbyStore>, max: Int): List<NearbyStore> {
        val lastNotified = previous.associate { it.id to it.lastNotifiedAt }
        return found
            .distinctBy { it.id }
            .sortedWith(compareByDescending<NearbyStore> { it.isSponsored }.thenBy { it.distanceMeters })
            .take(max)
            .map { it.copy(lastNotifiedAt = lastNotified[it.id] ?: 0) }
    }

    fun canNotifyStore(lastNotifiedAt: Long, now: Long): Boolean =
        now - lastNotifiedAt >= STORE_COOLDOWN_MILLIS

    /** [lastAnyNotifiedAt] = the most recent notification for any store. */
    fun canNotifyAnyStore(lastAnyNotifiedAt: Long, now: Long): Boolean =
        now - lastAnyNotifiedAt >= ANY_STORE_COOLDOWN_MILLIS

    /** Straight-line distance between two coordinates (haversine formula), in meters. */
    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earthRadius = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        return earthRadius * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    /** "Milk, eggs, rice and 2 more" so the notification stays short. */
    fun summarizeItems(names: List<String>, maxShown: Int = 4): String {
        if (names.size <= maxShown) return names.joinToString(", ")
        return names.take(maxShown).joinToString(", ") + " and ${names.size - maxShown} more"
    }
}
