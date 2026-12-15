package com.example.pantryassistant.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** One OkHttp client shared by the OpenStreetMap services. */
object OsmHttp {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        // Overpass can take 10–20 s to answer; OkHttp's default 10 s read timeout is too short.
        .readTimeout(30, TimeUnit.SECONDS)
        // But never wait more than 30 s on one server before trying the next.
        .callTimeout(30, TimeUnit.SECONDS)
        // OpenStreetMap services ask apps to identify themselves with a User-Agent.
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "PantryAssistant-student-app/1.0")
                    .build()
            )
        }
        .build()
}
