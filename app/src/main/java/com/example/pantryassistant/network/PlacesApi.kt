package com.example.pantryassistant.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * Google Places API (New), "Nearby Search": the shops Google Maps knows around a point,
 * closest first. Needs an API key (see README). Docs:
 * https://developers.google.com/maps/documentation/places/web-service/nearby-search
 */
interface PlacesApi {
    @POST("v1/places:searchNearby")
    suspend fun searchNearby(
        @Header("X-Goog-Api-Key") apiKey: String,
        // Only ask for the fields we use: fewer fields = cheaper request.
        @Header("X-Goog-FieldMask") fieldMask: String = "places.id,places.displayName,places.location",
        @Body request: NearbyRequest,
    ): NearbyResponse

    companion object {
        fun create(): PlacesApi = Retrofit.Builder()
            .baseUrl("https://places.googleapis.com/")
            .client(OsmHttp.client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PlacesApi::class.java)
    }
}

// ---- Request (Gson turns these into the JSON body) ----

data class NearbyRequest(
    val includedTypes: List<String>,
    val locationRestriction: LocationRestriction,
    val maxResultCount: Int = 20,
    val rankPreference: String = "DISTANCE",
)

data class LocationRestriction(val circle: Circle)
data class Circle(val center: LatLng, val radius: Double)
data class LatLng(val latitude: Double, val longitude: Double)

// ---- Response ----

/** Google leaves "places" out entirely when nothing is found, so it can be null. */
data class NearbyResponse(val places: List<GooglePlace>?)

data class GooglePlace(
    val id: String,
    val displayName: DisplayName?,
    val location: LatLng?,
)

data class DisplayName(val text: String?)
