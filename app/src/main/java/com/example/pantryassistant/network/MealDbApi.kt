package com.example.pantryassistant.network

import com.google.gson.JsonElement
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * TheMealDB, a free recipe database (https://www.themealdb.com).
 * "1" in the base URL is the public test key, allowed for development and
 * educational use.
 */
interface MealDbApi {
    /** Recipes whose main ingredient is [ingredient], e.g. "chicken_breast". Summaries only. */
    @GET("filter.php")
    suspend fun filterByIngredient(@Query("i") ingredient: String): MealsResponse

    /** One full recipe: instructions plus up to 20 ingredients and measures. */
    @GET("lookup.php")
    suspend fun lookup(@Query("i") mealId: String): MealsResponse

    companion object {
        private const val BASE_URL = "https://www.themealdb.com/api/json/v1/1/"

        private val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        fun create(): MealDbApi = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(MealDbApi::class.java)
    }
}

/**
 * Both endpoints answer `{"meals": [...]}`. When nothing is found the value is
 * not a list (null), so it is kept as a raw [JsonElement] and read safely in
 * `Recipe.kt`.
 */
data class MealsResponse(val meals: JsonElement? = null)
