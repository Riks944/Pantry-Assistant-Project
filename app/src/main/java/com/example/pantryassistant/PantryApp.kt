package com.example.pantryassistant

import android.app.Application
import com.example.pantryassistant.data.FirstWorkingSource
import com.example.pantryassistant.data.GooglePlacesStoreSource
import com.example.pantryassistant.data.StoreSource
import com.example.pantryassistant.data.LocationSettings
import com.example.pantryassistant.data.NominatimStoreSource
import com.example.pantryassistant.data.OverpassStoreSource
import com.example.pantryassistant.data.PantryDatabase
import com.example.pantryassistant.data.PantryRepository
import com.example.pantryassistant.data.RecipeRepository
import com.example.pantryassistant.data.StoreRepository
import com.example.pantryassistant.network.MealDbApi
import com.example.pantryassistant.worker.LocationSyncWorker
import com.example.pantryassistant.worker.LowStockWorker
import com.example.pantryassistant.worker.NotificationHelper

/** Simple manual dependency container. */
class PantryApp : Application() {
    val repository: PantryRepository by lazy {
        PantryRepository(PantryDatabase.getInstance(this))
    }

    /** Supermarkets near the user. Add more sources to the list (e.g. sponsored shops) later. */
    val storeSource: FirstWorkingSource by lazy { FirstWorkingSource(storeSources()) }

    val storeRepository: StoreRepository by lazy {
        StoreRepository(PantryDatabase.getInstance(this).nearbyStoreDao(), listOf(storeSource))
    }

    val locationSettings: LocationSettings by lazy { LocationSettings(this) }

    /** Recipes from TheMealDB, compared with the pantry ("What can I cook?"). */
    val recipeRepository: RecipeRepository by lazy { RecipeRepository(MealDbApi.create(), repository) }

    /**
     * Where shop data comes from, best first. Google Places (if an API key is set in
     * local.properties), then free OpenStreetMap: Nominatim, then Overpass.
     */
    private fun storeSources(): List<StoreSource> {
        val openStreetMap = listOf(NominatimStoreSource(), OverpassStoreSource())
        val key = BuildConfig.MAPS_API_KEY
        return if (key.isNotBlank()) listOf(GooglePlacesStoreSource(key)) + openStreetMap else openStreetMap
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
        LowStockWorker.schedulePeriodic(this)
        LocationSyncWorker.schedulePeriodic(this)
    }
}
