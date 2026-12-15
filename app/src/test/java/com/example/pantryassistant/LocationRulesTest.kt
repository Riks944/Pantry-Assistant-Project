package com.example.pantryassistant

import com.example.pantryassistant.data.NearbyStore
import com.example.pantryassistant.location.GeofenceManager
import com.example.pantryassistant.location.LocationRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationRulesTest {
    private fun store(id: Long, distance: Int, sponsored: Boolean = false, lastNotified: Long = 0) =
        NearbyStore(id, "Store $id", 0.0, 0.0, distance, isSponsored = sponsored, lastNotifiedAt = lastNotified)

    @Test fun distance_oneDegreeLatitude_isAbout111km() {
        val d = LocationRules.distanceMeters(50.0, 4.0, 51.0, 4.0)
        assertEquals(111_195.0, d, 100.0)
    }

    @Test fun distance_samePoint_isZero() = assertEquals(0.0, LocationRules.distanceMeters(50.0, 4.0, 50.0, 4.0), 0.001)

    @Test fun pickStores_sortsByDistance_andLimits() {
        val picked = LocationRules.pickStores(listOf(store(1, 900), store(2, 100), store(3, 500)), emptyList(), 2)
        assertEquals(listOf(2L, 3L), picked.map { it.id })
    }

    @Test fun pickStores_sponsoredComeFirst() {
        val picked = LocationRules.pickStores(listOf(store(1, 100), store(2, 800, sponsored = true)), emptyList(), 5)
        assertEquals(2L, picked.first().id)
    }

    @Test fun pickStores_removesDuplicates_andKeepsCooldown() {
        val picked = LocationRules.pickStores(
            found = listOf(store(1, 100), store(1, 100)),
            previous = listOf(store(1, 100, lastNotified = 42)),
            max = 5,
        )
        assertEquals(1, picked.size)
        assertEquals(42L, picked.first().lastNotifiedAt)
    }

    @Test fun cooldown_blocksRepeatWithin3Hours() {
        val now = 10 * 60 * 60 * 1000L
        assertFalse(LocationRules.canNotifyStore(lastNotifiedAt = now - 60_000, now = now))
        assertTrue(LocationRules.canNotifyStore(lastNotifiedAt = now - LocationRules.STORE_COOLDOWN_MILLIS, now = now))
        assertTrue(LocationRules.canNotifyStore(lastNotifiedAt = 0, now = now))
    }

    @Test fun summarize_shortList_showsAll() = assertEquals("Milk, Eggs", LocationRules.summarizeItems(listOf("Milk", "Eggs")))

    @Test fun summarize_longList_isShortened() = assertEquals(
        "A, B, C, D and 2 more",
        LocationRules.summarizeItems(listOf("A", "B", "C", "D", "E", "F")),
    )

    @Test fun query_containsRadiusAndPoint() {
        val q = LocationRules.buildSupermarketQuery(50.85, 4.35, 2000)
        assertTrue(q.contains("around:2000,50.85,4.35"))
        assertTrue(q.contains("\"shop\"=\"supermarket\""))
    }

    @Test fun query_withMiniMarkets_includesConvenience() {
        val q = LocationRules.buildSupermarketQuery(50.85, 4.35, 5000, includeMiniMarkets = true)
        assertTrue(q.contains("supermarket|convenience"))
    }

    @Test fun anyStoreCooldown_is30Minutes() {
        val now = 10 * 60 * 60 * 1000L
        assertFalse(LocationRules.canNotifyAnyStore(now - 10 * 60_000, now))
        assertTrue(LocationRules.canNotifyAnyStore(now - 31 * 60_000, now))
    }

    @Test fun requestIds_roundTrip() {
        assertEquals(7L, GeofenceManager.storeIdFrom(GeofenceManager.storeRequestId(7)))
        assertEquals(-9L, GeofenceManager.storeIdFrom(GeofenceManager.storeRequestId(-9)))
        assertNull(GeofenceManager.storeIdFrom(GeofenceManager.HOME_ID))
    }
}
