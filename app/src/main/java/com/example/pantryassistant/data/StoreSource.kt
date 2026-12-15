package com.example.pantryassistant.data

import com.example.pantryassistant.location.LocationRules
import com.example.pantryassistant.network.Circle
import com.example.pantryassistant.network.GooglePlace
import com.example.pantryassistant.network.LatLng
import com.example.pantryassistant.network.LocationRestriction
import com.example.pantryassistant.network.NearbyRequest
import com.example.pantryassistant.network.NominatimApi
import com.example.pantryassistant.network.NominatimPlace
import com.example.pantryassistant.network.OverpassApi
import com.example.pantryassistant.network.OverpassElement
import com.example.pantryassistant.network.PlacesApi

/**
 * Anything that can list supermarkets around a point.
 *
 * Today the stores come from OpenStreetMap ([NominatimStoreSource], with
 * [OverpassStoreSource] as a backup). The "ad space" idea plugs in here later:
 * a `SponsoredStoreSource` that asks your own server which shops paid for a
 * placement and returns them with `isSponsored = true` and a `promoText`.
 * [StoreRepository] merges all sources, so the UI and the workers don't change.
 */
interface StoreSource {
    /** [includeMiniMarkets] also returns convenience stores ("mini markets"), used when no supermarket is near. */
    suspend fun findStores(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        includeMiniMarkets: Boolean = false,
    ): List<NearbyStore>
}

/**
 * Tries each source in order and returns the first non-empty answer.
 * Returns an empty list if every source answered "nothing here", and throws only if all of them failed.
 */
class FirstWorkingSource(private val sources: List<StoreSource>) : StoreSource {
    /** Which source gave the last answer, and why earlier ones failed (shown on screen to help debugging). */
    var lastUsed: String? = null
        private set
    var lastFailure: String? = null
        private set

    override suspend fun findStores(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        includeMiniMarkets: Boolean,
    ): List<NearbyStore> {
        var lastError: Exception? = null
        var anyAnswered = false
        lastFailure = null
        for (source in sources) {
            try {
                val found = source.findStores(latitude, longitude, radiusMeters, includeMiniMarkets)
                lastUsed = source.javaClass.simpleName.removeSuffix("StoreSource")
                if (found.isNotEmpty()) return found
                anyAnswered = true
            } catch (e: Exception) {
                lastError = e
                if (lastFailure == null) {
                    lastFailure = "${source.javaClass.simpleName.removeSuffix("StoreSource")}: ${e.message?.take(60)}"
                }
            }
        }
        if (anyAnswered) return emptyList()
        throw lastError ?: IllegalStateException("No store source configured")
    }
}

/** Google Places: the most complete data (same shops as Google Maps). Needs an API key. */
class GooglePlacesStoreSource(
    private val apiKey: String,
    private val api: PlacesApi = PlacesApi.create(),
) : StoreSource {
    override suspend fun findStores(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        includeMiniMarkets: Boolean,
    ): List<NearbyStore> {
        val types = listOf("supermarket", "grocery_store") +
            if (includeMiniMarkets) listOf("convenience_store") else emptyList()
        val request = NearbyRequest(
            includedTypes = types,
            locationRestriction = LocationRestriction(Circle(LatLng(latitude, longitude), radiusMeters.toDouble())),
        )
        return api.searchNearby(apiKey = apiKey, request = request).places.orEmpty()
            .mapNotNull { it.toStore(latitude, longitude) }
    }
}

/** Overpass: precise "every supermarket within X meters" query. */
class OverpassStoreSource(private val api: OverpassApi = OverpassApi.create()) : StoreSource {
    override suspend fun findStores(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        includeMiniMarkets: Boolean,
    ): List<NearbyStore> {
        val query = LocationRules.buildSupermarketQuery(latitude, longitude, radiusMeters, includeMiniMarkets)
        var lastError: Exception? = null
        // Try each Overpass server in turn and use the first answer we get.
        for (server in OverpassApi.SERVERS) {
            try {
                return api.query(server, query).elements.mapNotNull { it.toStore(latitude, longitude) }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("No Overpass server answered")
    }
}

/** Nominatim: text search for "supermarket" inside a box around the user. */
class NominatimStoreSource(private val api: NominatimApi = NominatimApi.create()) : StoreSource {
    override suspend fun findStores(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        includeMiniMarkets: Boolean,
    ): List<NearbyStore> {
        val box = LocationRules.boundingBox(latitude, longitude, radiusMeters)
        // "supermarket" and "convenience store" are search phrases Nominatim maps to those shop types.
        val places = api.search("supermarket", box).filter { it.type == "supermarket" } +
            if (includeMiniMarkets) api.search("convenience store", box).filter { it.type == "convenience" } else emptyList()
        return places
            .mapNotNull { it.toStore(latitude, longitude) }
            .filter { it.distanceMeters <= radiusMeters }
    }
}

/** Turns one Overpass result into our [NearbyStore]. Public so it can be unit tested. */
fun OverpassElement.toStore(fromLat: Double, fromLng: Double): NearbyStore? {
    val storeLat = lat ?: center?.lat ?: return null
    val storeLng = lon ?: center?.lon ?: return null
    // Prefer the English name when the map has one (many shops in Lebanon are named in Arabic).
    val name = tags?.get("name:en") ?: tags?.get("name") ?: tags?.get("brand") ?: "Supermarket"
    return NearbyStore(
        // Nodes and ways can share ids in OpenStreetMap, so ways get a negative id.
        id = if (type == "node") id else -id,
        name = name,
        latitude = storeLat,
        longitude = storeLng,
        distanceMeters = LocationRules.distanceMeters(fromLat, fromLng, storeLat, storeLng).toInt(),
    )
}

fun NominatimPlace.toStore(fromLat: Double, fromLng: Double): NearbyStore? {
    val storeLat = lat?.toDoubleOrNull() ?: return null
    val storeLng = lon?.toDoubleOrNull() ?: return null
    return NearbyStore(
        id = if (osm_type == "node") osm_id else -osm_id, // same id scheme as Overpass
        name = name?.takeIf { it.isNotBlank() } ?: "Supermarket",
        latitude = storeLat,
        longitude = storeLng,
        distanceMeters = LocationRules.distanceMeters(fromLat, fromLng, storeLat, storeLng).toInt(),
    )
}

fun GooglePlace.toStore(fromLat: Double, fromLng: Double): NearbyStore? {
    val point = location ?: return null
    return NearbyStore(
        // Google ids are text ("ChIJ..."); our table uses numbers, so we turn the text into a stable number.
        id = LocationRules.stableId(id),
        name = displayName?.text?.takeIf { it.isNotBlank() } ?: "Supermarket",
        latitude = point.latitude,
        longitude = point.longitude,
        distanceMeters = LocationRules.distanceMeters(fromLat, fromLng, point.latitude, point.longitude).toInt(),
    )
}
