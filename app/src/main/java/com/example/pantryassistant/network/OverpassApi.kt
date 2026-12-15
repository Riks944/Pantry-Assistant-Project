package com.example.pantryassistant.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * Overpass is a free, read-only API for OpenStreetMap data. No API key needed.
 * We send a small query ("supermarkets within X meters of this point") and get JSON back.
 */
interface OverpassApi {
    /** [url] is the full address of one Overpass server (see [SERVERS]). */
    @FormUrlEncoded
    @POST
    suspend fun query(@Url url: String, @Field("data") query: String): OverpassResponse

    companion object {
        private const val BASE_URL = "https://overpass-api.de/"

        /**
         * Public Overpass servers. The main one is sometimes busy, so we try the
         * next one if a request fails.
         */
        val SERVERS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        )

        fun create(): OverpassApi {
            // Overpass asks apps to identify themselves, so we add a User-Agent header
            // to every request with an OkHttp interceptor.
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(OsmHttp.client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(OverpassApi::class.java)
        }
    }
}

/** Gson maps the JSON response onto these data classes. */
data class OverpassResponse(val elements: List<OverpassElement> = emptyList())

data class OverpassElement(
    val id: Long,
    val type: String? = null,
    // Shops mapped as a point ("node") have lat/lon; buildings ("way") have a center instead.
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OverpassCenter? = null,
    val tags: Map<String, String>? = null,
)

data class OverpassCenter(val lat: Double, val lon: Double)
