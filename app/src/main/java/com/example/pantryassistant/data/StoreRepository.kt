package com.example.pantryassistant.data

import com.example.pantryassistant.location.LocationRules
import kotlinx.coroutines.flow.Flow

/** Fetches supermarkets from every [StoreSource] and caches them in Room. */
class StoreRepository(
    private val dao: NearbyStoreDao,
    private val sources: List<StoreSource>,
) {
    val stores: Flow<List<NearbyStore>> = dao.observeAll()

    suspend fun getStore(id: Long): NearbyStore? = dao.getById(id)

    suspend fun getCachedStores(): List<NearbyStore> = dao.getAll()

    suspend fun markNotified(id: Long, time: Long) = dao.setLastNotified(id, time)

    /**
     * Looks for supermarkets around the point: 2 km, then 5 km, then 10 km.
     * If there are still none, it accepts mini markets (convenience stores) too.
     * Keeps the closest ones and saves them. Throws if the network call fails.
     */
    suspend fun refresh(latitude: Double, longitude: Double): StoreSearchResult {
        for (miniMarkets in listOf(false, true)) {
            for (radius in LocationRules.STORE_SEARCH_RADII) {
                val found = sources.flatMap { it.findStores(latitude, longitude, radius, miniMarkets) }
                if (found.isNotEmpty()) {
                    val picked = LocationRules.pickStores(found, dao.getAll(), LocationRules.MAX_STORE_GEOFENCES)
                    dao.deleteAll()
                    dao.insertAll(picked)
                    return StoreSearchResult(picked, radius, miniMarkets)
                }
            }
        }
        return StoreSearchResult(emptyList(), LocationRules.STORE_SEARCH_RADII.last(), includesMiniMarkets = true)
    }
}

/** What a search found and how far it had to look. */
data class StoreSearchResult(
    val stores: List<NearbyStore>,
    val radiusMeters: Int,
    val includesMiniMarkets: Boolean,
)
