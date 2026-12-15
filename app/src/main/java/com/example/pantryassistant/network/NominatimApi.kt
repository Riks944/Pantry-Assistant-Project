package com.example.pantryassistant.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Nominatim is OpenStreetMap's search service. We use it as a backup when
 * Overpass is busy: "find 'supermarket' inside this box".
 */
interface NominatimApi {
    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        /** "left,top,right,bottom" in longitude/latitude. */
        @Query("viewbox") viewbox: String,
        @Query("bounded") bounded: Int = 1,
        @Query("format") format: String = "jsonv2",
        @Query("limit") limit: Int = 40,
    ): List<NominatimPlace>

    companion object {
        fun create(): NominatimApi = Retrofit.Builder()
            .baseUrl("https://nominatim.openstreetmap.org/")
            .client(OsmHttp.client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NominatimApi::class.java)
    }
}

/** Nominatim sends lat/lon as Strings, so we convert them ourselves. */
data class NominatimPlace(
    val osm_type: String? = null,
    val osm_id: Long = 0,
    val lat: String? = null,
    val lon: String? = null,
    val category: String? = null,
    val type: String? = null,
    val name: String? = null,
)
