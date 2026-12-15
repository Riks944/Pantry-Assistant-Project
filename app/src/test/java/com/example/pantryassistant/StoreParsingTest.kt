package com.example.pantryassistant

import com.example.pantryassistant.data.toStore
import com.example.pantryassistant.location.LocationRules
import com.example.pantryassistant.network.NearbyResponse
import com.example.pantryassistant.network.NominatimPlace
import com.example.pantryassistant.network.OverpassResponse
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parses real responses saved from the two OpenStreetMap services (Beirut, Dec 2026). */
class StoreParsingTest {
    private fun read(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun overpass_sample_parsesIntoStores() {
        val response = Gson().fromJson(read("overpass_sample.json"), OverpassResponse::class.java)
        val stores = response.elements.mapNotNull { it.toStore(33.8938, 35.5018) }
        assertTrue(stores.isNotEmpty())
        assertTrue(stores.all { it.distanceMeters in 0..1500 })
        // English name is preferred when the map has one.
        assertTrue(stores.any { it.name == "Hayak Market" })
    }

    @Test fun nominatim_sample_parsesIntoStores() {
        val type = object : TypeToken<List<NominatimPlace>>() {}.type
        val places: List<NominatimPlace> = Gson().fromJson(read("nominatim_sample.json"), type)
        val stores = places.mapNotNull { it.toStore(33.8938, 35.5018) }
        assertEquals(places.size, stores.size)
        assertTrue(stores.first().id < 0) // a "way" gets a negative id
        assertEquals("Ghandour", stores.first().name)
    }

    @Test fun googlePlaces_sample_parsesIntoStores() {
        val response = Gson().fromJson(read("places_sample.json"), NearbyResponse::class.java)
        val stores = response.places.orEmpty().mapNotNull { it.toStore(33.8938, 35.5018) }
        assertEquals(listOf("Spinneys", "Mini Market Abou Ali"), stores.map { it.name })
        assertTrue(stores[1].distanceMeters < 50)
    }

    @Test fun googlePlaces_emptyAnswer_hasNoPlaces() {
        val response = Gson().fromJson("{}", NearbyResponse::class.java)
        assertTrue(response.places.orEmpty().isEmpty())
    }

    @Test fun stableId_isStableAndDistinct() {
        assertEquals(LocationRules.stableId("ChIJabc"), LocationRules.stableId("ChIJabc"))
        assertTrue(LocationRules.stableId("ChIJabc") != LocationRules.stableId("ChIJabd"))
    }
}
