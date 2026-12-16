# Pantry Assistant (Android, Kotlin)

Final project for **Topic 4: Home Pantry and Shopping Assistant**: an app for keeping track of household items so you don't buy things you already have.

## How to open and run
1. Unzip the folder and open it in Android Studio with **File ▸ Open ▸ PantryAssistant**. Use Android Studio Ladybug or newer.
2. Let Gradle sync finish. It downloads Gradle 8.9 and all dependencies.
3. Run the app on an emulator or phone running Android 8.0 (API 26) or newer.
4. On Android 13+, tap **Allow** when the app asks for notification permission.
5. For the location reminders, open the **Nearby** tab → ⚙ and follow the two permission steps (the second one is "Allow all the time").

## How the brief's requirements are covered

| Requirement | Where it is implemented |
|---|---|
| Create pantry items with quantity and category | `AddEditItemScreen` form (name, category dropdown, quantity, low-stock threshold) with validation in `PantryViewModel.save()` |
| Mark an item as low stock and add it to a shopping list | ⋮ menu → *Mark as low stock*, or the switch on the form. `PantryRepository.syncShoppingList()` adds the item to the shopping list automatically. An item also counts as low stock when its quantity drops to the threshold or below. |
| Persist pantry and shopping list locally | Room database (`PantryDatabase`, `PantryDao`, `ShoppingDao`), with a foreign key and cascade delete |
| One reminder / background check for low stock | `LowStockWorker` (WorkManager) runs every 12 hours and posts a notification listing the low items. Tapping the notification opens the shopping list. The 🔔 button runs the check immediately for a demo. |
| Midterm feature: add items, change quantity, see the resulting shopping list | The +/– buttons on each pantry card update Room, and the Shopping tab (with a badge count) updates right away |

**Technical emphasis covered:** forms, lists (`LazyColumn`), ViewModel state (`StateFlow`), Room, Navigation Compose (bottom bar plus an add/edit route with an argument), notifications and WorkManager.

**Scope boundary respected:** no barcode scanning, syncing, price comparison or online ordering.

## Extra features
- Filter chips for category and for low stock only
- Shopping list: check items off as you buy them, add extra items by hand, and use **Move bought items to pantry**, which adds the bought quantity back into the pantry and clears the low-stock flag
- Suggested amount to buy = enough to get back to 2× the threshold
- Material 3, dark mode, dynamic color

## Location reminders (feature)

Two reminders based on where you are:

1. **Leaving home.** Save your home with *Use my current location as home*, choose how far from home counts as "left" with the slider (100–1000 m, **150 m recommended**), and switch the reminder on. When you leave that circle you get "Heading out? 3 things to buy: Milk, Eggs, Rice". Nothing is shown when the shopping list is empty.
2. **Supermarket nearby.** The app looks up supermarkets within 2 km (widening to 5 and 10 km, then including mini markets, if nothing is found). Data comes from **Google Places** when an API key is set (see below), otherwise from free OpenStreetMap (Nominatim, then Overpass) and gets a notification when you come within 150 m of one while your list isn't empty. Each store notifies at most once every 3 hours, and at most one store notification every 30 minutes overall. The **Nearby** tab lists the stores it found. Tapping a store, the "Take me to the nearest" button or the store notification opens walking directions in Google Maps (an implicit `Intent` with a Google Maps URL, so no Maps SDK or API key).

**How it works:** both use *geofences*, circles that Android watches for us, so the app does not track location continuously.

```
Geofence crossed ─▶ GeofenceReceiver (BroadcastReceiver)
                    └▶ LocationReminderWorker (WorkManager) ─▶ Room: shopping list ─▶ notification

Daily / Refresh button / reboot ─▶ LocationSyncWorker
                    ├▶ StoreRepository.refresh() ─▶ OverpassStoreSource (Retrofit + Gson) ─▶ Room: nearby_stores
                    └▶ GeofenceManager.sync() ─▶ registers home + store geofences
```

| Course topic | Where it's used |
|---|---|
| BroadcastReceiver | `GeofenceReceiver`, `BootReceiver` (geofences are cleared on reboot) |
| WorkManager | `LocationReminderWorker` (one-time), `LocationSyncWorker` (daily, needs network) |
| Retrofit + Gson, OkHttp interceptor | `network/PlacesApi.kt` (POST with JSON body + headers), `network/NominatimApi.kt`, `network/OverpassApi.kt`, `network/OsmHttp.kt` |
| Room (new table + migration 1→2) | `NearbyStore`, `NearbyStoreDao`, `PantryDatabase.MIGRATION_1_2` |
| SharedPreferences | `LocationSettings` (home, radius, switches) |
| ViewModel + StateFlow | `LocationViewModel` |
| Notifications | `NotificationHelper` (separate "Location reminders" channel) |

**Permissions:** `ACCESS_FINE_LOCATION` (create geofences, find home), `ACCESS_BACKGROUND_LOCATION` (geofences fire while the app is closed; Android 11+ sends the user to settings for "Allow all the time"), `INTERNET` (store lookup), `RECEIVE_BOOT_COMPLETED` (restore geofences). Location is only asked for when the user opens the Location settings, not at app start.

**Ad space (designed for, not built):** `NearbyStore` has `isSponsored` and `promoText`, and stores come through the `StoreSource` interface. A future `SponsoredStoreSource` (your own server listing shops that paid) is added to the list in `PantryApp.storeRepository`. Sponsored stores are already sorted first and labelled "Sponsored" on the Nearby screen. The notification itself stays neutral, because Google Play restricts ads delivered through system notifications.

**Google Places API key (recommended, much better shop data in Lebanon):**
1. In [Google Cloud Console](https://console.cloud.google.com/) create a project, enable **Places API (New)**, and create an **API key** under *APIs & Services ▸ Credentials*. Nearby Search includes 5,000 free requests per month.
2. Open `local.properties` in the project root (next to `settings.gradle.kts`) and add a line: `MAPS_API_KEY=your-key-here`
3. Sync Gradle and run. `local.properties` is in `.gitignore`, so the key is never pushed to GitHub. The key reaches the code as `BuildConfig.MAPS_API_KEY`.

Without a key, or if Google fails, the app silently falls back to OpenStreetMap (`FirstWorkingSource`). The refresh message says which source answered, e.g. "(data: GooglePlaces)".

**Testing on an emulator:** use the *Try it without walking* buttons, or move the emulator with *Extended controls ▸ Location* (set a point outside the home circle). Geofences can take 1–3 minutes to fire.

## Recipes: "What can I cook?" (final-project feature)

A **Recipes** tab suggests meals that use what is already in your pantry.

1. Pick **one or more** ingredients (up to 5): tap pantry items under **From your pantry** or type them, then tap **Find recipes**. The free API filters by one ingredient per request, so the app searches each one in parallel and merges the results from [TheMealDB](https://www.themealdb.com): recipes that use **all** the ingredients come first, then those that use some ("Uses chicken, rice · 2 of 3").
2. Open a recipe. Every ingredient is marked ✔ **in your pantry** or ✖ **missing**, with "You have 4 of 6 ingredients" at the top.
3. Tap **Add N missing items to shopping list**. Ingredients already on the list are skipped.

| Part | File | Lesson |
|---|---|---|
| Retrofit service (`filter.php`, `lookup.php`) | `network/MealDbApi.kt` | Network data with Retrofit |
| Parsing + pantry matching (unit-tested) | `data/Recipe.kt`, `RecipeParsingTest.kt` | Kotlin, data classes |
| Repository (search, details, add missing to the list) | `data/RecipeRepository.kt` | MVVM, repository |
| Sealed UI states: Idle / Loading / Success / Empty / Error | `ui/RecipesViewModel.kt` | ViewModel, StateFlow |
| Screens with photos (Coil) | `ui/screens/RecipesScreen.kt`, `RecipeDetailScreen.kt` | Compose lists |
| Fourth bottom tab + `recipe/{mealId}` route | `ui/AppNavigation.kt` | Navigation |

Notes: the free test key `1` is for development and educational use. The free API filters by one ingredient at a time. Without internet the screen shows an error with a **Retry** button.

## Project structure
```
app/src/main/java/com/example/pantryassistant/
├── PantryApp.kt              Application: creates the repository, notification channel, schedules the worker
├── MainActivity.kt           Compose host, notification permission, deep link from the notification
├── data/
│   ├── PantryItem.kt         @Entity + Category enum + low-stock rules
│   ├── ShoppingItem.kt       @Entity (FK → PantryItem)
│   ├── PantryDao.kt          PantryDao + ShoppingDao
│   ├── Converters.kt         Category <-> String
│   ├── PantryDatabase.kt     Room database singleton (v2: + nearby_stores)
│   ├── NearbyStore.kt        @Entity + NearbyStoreDao: cached supermarkets
│   ├── StoreSource.kt        Interface + OverpassStoreSource (ads plug in here later)
│   ├── StoreRepository.kt    Merges sources, saves to Room
│   ├── LocationSettings.kt   SharedPreferences: home, radius, switches
│   └── PantryRepository.kt   Business logic (low stock ⇒ shopping list, restock)
├── ui/
│   ├── PantryViewModel.kt    UI state + form state + actions
│   ├── AppNavigation.kt      NavHost, bottom navigation (Pantry, Shopping, Nearby)
│   ├── LocationViewModel.kt  State + actions for the location screens
│   ├── screens/              PantryListScreen, AddEditItemScreen, ShoppingListScreen,
│   │                         NearbyStoresScreen, LocationSettingsScreen
│   └── theme/Theme.kt
├── location/
│   ├── GeofenceManager.kt    Registers home + store geofences, permission checks
│   ├── GeofenceReceiver.kt   BroadcastReceiver Android calls when a geofence is crossed
│   ├── BootReceiver.kt       Re-adds geofences after a reboot
│   ├── Directions.kt         Opens walking directions in Google Maps (implicit Intent)
│   └── LocationRules.kt      Plain-Kotlin rules (distance, cooldown, store ranking)
├── network/                  Retrofit interfaces: Google Places, OpenStreetMap (Nominatim, Overpass) + shared OkHttp client
└── worker/
    ├── LowStockWorker.kt     WorkManager background check
    ├── LocationReminderWorker.kt  Builds the leaving-home / store-nearby notification
    ├── LocationSyncWorker.kt Daily store lookup + geofence registration
    └── NotificationHelper.kt Channels + notifications
app/src/test/…/PantryItemTest.kt     Unit tests for the low-stock rules
app/src/test/…/LocationRulesTest.kt  Unit tests for the location rules
app/src/test/…/StoreParsingTest.kt   Parses saved real responses from both map services
```

## Demo script for presentation
1. Add "Milk", Dairy, quantity 3, low at 1.
2. Tap **–** twice. Milk turns *Low stock* and appears on the Shopping tab with a badge.
3. On "Rice", choose ⋮ → *Mark as low stock*. It is added to the shopping list.
4. Tap 🔔. A notification lists the low items, and tapping it opens the shopping list.
5. Check Milk on the shopping list, then tap **Move bought items to pantry**. Milk's quantity goes back up.
6. Close and reopen the app. Everything is still there (Room).
7. **Nearby** tab → ⚙: allow location, save home, drag the radius slider, switch both reminders on.
8. Tap *Leaving home* and *Store nearby* under *Try it without walking* to show both notifications.
