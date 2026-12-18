# Pantry Assistant 🥕

An Android app (Kotlin, Jetpack Compose) that keeps track of what is in your home pantry, builds the shopping list for you, reminds you to shop at the right place and time, and suggests recipes from what you already have.

- **Download the APK:** [Releases page](https://github.com/Riks944/Pantry-Assistant-Project/releases/latest) (`app-debug.apk`, Android 8.0+)
- **Demo video:** on the same [Releases page](https://github.com/Riks944/Pantry-Assistant-Project/releases/latest), as a backup for the live demonstration
- **Course topic:** Final Project, Topic 4, *Home Pantry and Shopping Assistant*

---

## 1. Project idea and intended users

**Problem.** Households forget what they already have, notice too late that something is running low, and buy things twice. Shopping lists written on paper are forgotten at home, and nobody remembers them when walking past a supermarket.

**Idea.** The pantry is the single source of truth. When an item runs low, it goes on the shopping list automatically. The phone reminds you of the list when you leave home or pass a supermarket. And when you wonder what to cook, the app finds recipes that use what you have and adds only the missing ingredients to the list.

**Intended users.**
- **Families and shared households:** one kitchen, several people, things bought twice.
- **Students and roommates:** shopping on a budget, wanting to know what is really running out.
- **Anyone who shops weekly:** wants the list ready, and a nudge at the right moment.

## 2. Team members and contributions

| Member | GitHub | Main contributions |
|---|---|---|
| Ricardo Salloum | [@Riks944](https://github.com/Riks944) | App base and architecture (Room, repository, ViewModels, navigation); pantry and shopping list with automatic low-stock list; restocking bought items; low-stock reminder (WorkManager + notifications); **"What can I cook?" recipes** (Retrofit, several ingredients, "not enough" suggestions); shopping-list categories and Room migration 2→3; README, automatic build and presentation |
| AntoineMaxcici | [@AntoineMaxcici](https://github.com/AntoineMaxcici) | App base and architecture (Room, repository, ViewModels, navigation); pantry and shopping list with automatic low-stock list; restocking bought items; low-stock reminder (WorkManager + notifications); **Location-based shopping reminders**: geofences, `GeofenceReceiver` / `BootReceiver`, `LocationReminderWorker` and `LocationSyncWorker`, store search (Google Places, OpenStreetMap Nominatim and Overpass), Room migration 1→2, Nearby tab with Google Maps directions, location settings and permissions, location unit tests |

The work is visible in the [commit history](https://github.com/Riks944/Pantry-Assistant-Project/commits/main) and the [pull requests](https://github.com/Riks944/Pantry-Assistant-Project/pulls?q=is%3Apr): each feature or fix was developed on its own branch and merged through a pull request (#1 to #6).

## 3. Main features implemented

**Pantry**
- Add and edit items with name, category, quantity, **unit** (pieces, g, kg, ml or L) and a "low when ≤" threshold, with form validation.
- Categories: Produce, Dairy, Meat & Fish, Grains & Pasta, Canned Goods, Snacks, Beverages, Spices & Condiments, Other.
- +/– buttons (1 piece, 100 g, 100 ml, 1 kg or 1 L at a time), filter chips by category or "low stock only", mark an item as low by hand, delete with confirmation.

**Shopping list (built automatically)**
- An item goes on the list when it is low, with a suggested amount (enough to reach 2× the threshold), and leaves the list when restocked.
- Extra items can be typed in. Every item has a category (guessed from the name for extra items): filter chips and category headings.
- Tick items while shopping, then **Move bought items to pantry**: quantities go up (matched by name for extra items) and a message shows what changed ("Milk: 1 → 4").

**Reminders**
- **Low-stock check** every 12 hours in the background (🔔 runs it now): a notification lists the low items and opens the shopping list.
- **Leaving home:** when you leave the home circle (100–1000 m, 150 m recommended) with items to buy.
- **Supermarket nearby:** within 150 m of a supermarket, with walking directions in Google Maps; at most once per store every 3 h and once every 30 min overall.
- **Nearby tab:** the supermarkets found around you, with distance and directions.

**"What can I cook?" recipes**
- Pick one or more pantry items (or type ingredients, up to 5) → recipes from [TheMealDB](https://www.themealdb.com), those using **all** the ingredients first.
- Each recipe marks every ingredient as in the pantry, **not enough** or missing. Amounts are compared with units: "4" eggs, "300ml" or "2 tbsp" of milk, "500g" or "1 lb" of flour are converted to pieces, millilitres or grams (e.g. needs 300 ml of milk, you have 200 ml → not enough, 100 ml more).
- One tap adds the missing ingredients, or **Add 3** / **Add 100 ml** tops up what is not enough, to the shopping list in the right category and unit.

**End-to-end example:** Recipes screen → `RecipesViewModel` → `RecipeRepository` → Retrofit (TheMealDB) + Room (pantry) → result on screen → shopping list updated in Room → Shopping tab and badge update.

## 4. Technologies and Android concepts used

| Concept | Where |
|---|---|
| Kotlin (data classes, sealed interfaces, extensions, coroutines) | Whole app |
| Jetpack Compose + Material 3 (dark mode, dynamic color) | `ui/screens/`, `ui/theme/Theme.kt` |
| Navigation Compose (bottom bar, routes with arguments) | `ui/AppNavigation.kt` (`item/{itemId}`, `recipe/{mealId}`) |
| ViewModel / MVVM, StateFlow, `combine`, `stateIn` | `PantryViewModel`, `RecipesViewModel`, `LocationViewModel` |
| Coroutines (`viewModelScope`, `suspend`, `async`/`awaitAll`) | Repositories and ViewModels |
| Room (3 tables, foreign key, unique index, migrations 1→2→3→4, transactions) | `data/PantryDatabase.kt`, DAOs |
| Retrofit + Gson + OkHttp | `network/` (TheMealDB, Google Places, Nominatim, Overpass) |
| Coil (images from URLs) | Recipe photos |
| WorkManager (periodic + one-time, constraints, retry) | `worker/` |
| Notifications (two channels, PendingIntents, deep link) | `worker/NotificationHelper.kt` |
| BroadcastReceivers (geofences, boot) | `location/GeofenceReceiver.kt`, `BootReceiver.kt` |
| Geofencing / Fused Location (Google Play services) | `location/GeofenceManager.kt` |
| Runtime permissions (notifications, fine + background location) | `MainActivity.kt`, `LocationSettingsScreen.kt` |
| SharedPreferences | `data/LocationSettings.kt` |
| Implicit Intents | `location/Directions.kt` (Google Maps) |
| Secure practice: API key outside Git | `local.properties` → `BuildConfig.MAPS_API_KEY` |
| Unit tests (JUnit) | `app/src/test/` (5 test classes) |

## 5. Setup and run instructions

**Install the APK (quickest)**
1. Download `app-debug.apk` from the [Releases page](https://github.com/Riks944/Pantry-Assistant-Project/releases/latest) on an Android phone (Android 8.0 or newer).
2. Open it and allow "Install unknown apps" for your browser or file manager when asked.

**Build from source**
1. Clone: `git clone https://github.com/Riks944/Pantry-Assistant-Project.git`
2. Open the folder in **Android Studio** (Ladybug or newer) and let Gradle sync (Gradle 8.9, AGP 8.7, Kotlin 2.0, with the JDK bundled in Android Studio).
3. Choose a phone or emulator (API 26+) and press **Run ▶**.
4. Optional, for better supermarket data: create a Google **Places API (New)** key and add `MAPS_API_KEY=your-key` to `local.properties` (never committed). Without a key the app uses OpenStreetMap.
5. Run the unit tests: right-click `app/src/test` ▸ **Run 'Tests in…'**, or `./gradlew testDebugUnitTest`.

**First use**
- Allow notifications (Android 13+).
- Location reminders: **Nearby** tab → ⚙ → allow location, then "Allow all the time" in the system settings → *Use my current location as home* → switch the reminders on. The *Leaving home* and *Store nearby* buttons show the notifications without walking.
- Emulator: set a location in *Extended controls ▸ Location*. Geofences can take 1–3 minutes to fire.

## 6. Known limitations and future improvements

| Limitation | Future improvement |
|---|---|
| Amounts can't be compared across kinds: a recipe's "1 cup of flour" (a volume) against flour kept in grams, or "300 ml" of milk against milk counted in pieces (the recipe then says "set its unit to compare"). Measures like "3 cloves" or "a handful" are not compared. | A table of densities per ingredient (1 cup of flour ≈ 120 g). |
| Missing recipe ingredients are added with quantity 1. | Use the recipe's count when there is one; keep the measure as a note. |
| The free recipe API filters by one ingredient per request (max 5 picked); one failed request fails the search. | Show partial results; a paid key allows multi-ingredient search. |
| Categories of extra items are guessed from a keyword list and cannot be changed by hand. | Let the user pick or correct the category. |
| Geofences can fire late, and some phones' battery savers delay them. | Ask to exclude the app from battery optimisation. |
| Stores are refreshed once a day around the last known location (20 closest). | Refresh when the phone moves far from the last search. |
| OpenStreetMap store data can be incomplete; Google Places needs a paid key. | Sponsored/partner store source (hooks `isSponsored`, `promoText` already exist). |
| Settings use SharedPreferences. | Move to DataStore. |
| No UI tests; the recipe JSON test samples are hand-written. | Compose UI tests and recorded API responses. |
| One phone only; no sync between household members (out of the brief's scope). | Optional cloud sync. |

---

## Architecture

```
Compose screens ──▶ ViewModels (StateFlow) ──▶ Repositories ──▶ Room (pantry, shopping list, stores)
      ▲                                              │       └─▶ Retrofit (TheMealDB, Google Places, OpenStreetMap)
      └──────────── Flow: data changes come back up ─┘
Background: WorkManager (low-stock check, location sync/reminders) ─▶ notifications
Geofence crossed ─▶ GeofenceReceiver ─▶ LocationReminderWorker ─▶ notification
```

## Project structure
```
app/src/main/java/com/example/pantryassistant/
├── PantryApp.kt / MainActivity.kt   App setup, theme, permissions, deep link from notifications
├── data/        Room entities and DAOs, PantryDatabase (v3), repositories (Pantry, Store, Recipe),
│                Recipe parsing + IngredientMatcher, QuantityUnit, CategoryGuesser, LocationSettings, store sources
├── network/     Retrofit: MealDbApi, PlacesApi, NominatimApi, OverpassApi, OsmHttp
├── location/    GeofenceManager, GeofenceReceiver, BootReceiver, Directions, LocationRules
├── worker/      LowStockWorker, LocationSyncWorker, LocationReminderWorker, NotificationHelper
└── ui/          AppNavigation, PantryViewModel, RecipesViewModel, LocationViewModel, theme/, screens/
app/src/test/    PantryItemTest, RecipeParsingTest, CategoryGuesserTest, LocationRulesTest, StoreParsingTest
```

## Demo script (live demonstration)
1. **Pantry:** add "Eggs", Dairy, quantity 3, low at 1. Tap **–** twice: Eggs turns low and appears on the Shopping tab with a badge.
2. **Shopping:** add an extra item "Butter" (it lands under Dairy). Tick Eggs, tap **Move bought items to pantry**: "Eggs: 1 → 4".
3. **Recipes:** select two pantry chips, **Find recipes**, open one: see in pantry / not enough / missing; tap **Add 3** and **Add missing items**.
4. **Units:** add "Milk", Dairy, unit *Millilitres (ml)*, quantity 200. In Recipes pick Milk, open a recipe that uses e.g. 300ml of milk: it shows **Not enough · need 100 ml more**; tap **Add 100 ml**.
5. **Location:** Nearby tab → ⚙ → *Leaving home* and *Store nearby* test buttons; tap the store notification to open directions.
6. Close and reopen the app: everything is still there (Room).
