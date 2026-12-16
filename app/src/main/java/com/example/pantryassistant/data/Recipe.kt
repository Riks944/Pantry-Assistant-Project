package com.example.pantryassistant.data

import com.example.pantryassistant.network.MealsResponse
import com.google.gson.JsonObject
import java.util.Locale

/** One result in the recipe list. */
data class RecipeSummary(
    val id: String,
    val name: String,
    val imageUrl: String?,
)

/** One line of a recipe's ingredient list, e.g. "Chicken Breast" + "2 fillets". */
data class RecipeIngredient(
    val name: String,
    val measure: String,
)

/** A full recipe from TheMealDB. */
data class RecipeDetail(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val category: String?,
    val area: String?,
    val instructions: String,
    val ingredients: List<RecipeIngredient>,
)

/** A recipe ingredient compared with the pantry. */
data class IngredientStatus(
    val ingredient: RecipeIngredient,
    /** The pantry item that covers it, or null when it is missing. */
    val pantryItem: PantryItem?,
    /**
     * How many the recipe needs, when its measure is a plain count ("4", "2 large").
     * Null for weights and volumes ("300g", "2 tsp"): those can't be compared with
     * the pantry, which stores numbers of items.
     */
    val needed: Int? = null,
) {
    val inPantry: Boolean get() = pantryItem != null

    /** How many more to buy: the recipe needs 4 eggs, the pantry has 1 → 3. Otherwise 0. */
    val shortBy: Int
        get() {
            val have = pantryItem?.quantity ?: return 0
            val need = needed ?: return 0
            return (need - have).coerceAtLeast(0)
        }

    /** In the pantry but fewer than the recipe needs. */
    val notEnough: Boolean get() = shortBy > 0
}

// ---------- Parsing (pure Kotlin, unit-tested in RecipeParsingTest) ----------

/** The `meals` array as JSON objects; empty when the API found nothing. */
private fun MealsResponse.mealObjects(): List<JsonObject> {
    val element = meals ?: return emptyList()
    if (!element.isJsonArray) return emptyList()
    return element.asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
}

/** Reads a field as text; null for a missing, JSON-null or blank value. */
private fun JsonObject.text(key: String): String? {
    val value = get(key) ?: return null
    if (value.isJsonNull) return null
    return value.asString.trim().takeIf { it.isNotEmpty() }
}

fun MealsResponse.toSummaries(): List<RecipeSummary> =
    mealObjects().mapNotNull { meal ->
        val id = meal.text("idMeal") ?: return@mapNotNull null
        val name = meal.text("strMeal") ?: return@mapNotNull null
        RecipeSummary(id = id, name = name, imageUrl = meal.text("strMealThumb"))
    }

fun MealsResponse.toDetail(): RecipeDetail? {
    val meal = mealObjects().firstOrNull() ?: return null
    val id = meal.text("idMeal") ?: return null
    // Ingredients come in 20 numbered slots; unused slots are empty or null.
    val ingredients = (1..20).mapNotNull { n ->
        val name = meal.text("strIngredient$n") ?: return@mapNotNull null
        RecipeIngredient(name = name, measure = meal.text("strMeasure$n").orEmpty())
    }
    return RecipeDetail(
        id = id,
        name = meal.text("strMeal") ?: "Recipe",
        imageUrl = meal.text("strMealThumb"),
        category = meal.text("strCategory"),
        area = meal.text("strArea"),
        instructions = meal.text("strInstructions").orEmpty(),
        ingredients = ingredients,
    )
}

// ---------- Matching recipe ingredients with the pantry ----------

object IngredientMatcher {
    /**
     * Lowercase, punctuation removed, single spaces, each word made singular:
     * "Chicken Breasts" → "chicken breast", "Tomatoes" → "tomato".
     */
    fun normalize(name: String): String =
        name.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ") { singular(it) }

    private fun singular(word: String): String = when {
        word.length > 4 && word.endsWith("oes") -> word.dropLast(2) // tomatoes → tomato
        word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1) // eggs → egg
        else -> word
    }

    /**
     * True when the pantry item and the recipe ingredient name the same food.
     * Whole words count, so "Chicken" matches "Chicken Breast" (and the
     * other way round), but "Rice" does not match "Licorice".
     */
    fun matches(pantryName: String, ingredientName: String): Boolean {
        val p = normalize(pantryName)
        val i = normalize(ingredientName)
        if (p.isEmpty() || i.isEmpty()) return false
        return p == i || " $i ".contains(" $p ") || " $p ".contains(" $i ")
    }

    /** Each ingredient with the pantry item that covers it (only items with quantity > 0). */
    fun compare(recipe: RecipeDetail, pantry: List<PantryItem>): List<IngredientStatus> {
        val inStock = pantry.filter { it.quantity > 0 }
        return recipe.ingredients.map { ingredient ->
            IngredientStatus(
                ingredient = ingredient,
                pantryItem = inStock.firstOrNull { matches(it.name, ingredient.name) },
                needed = countFrom(ingredient.measure),
            )
        }
    }

    /** Words that make a measure a weight, volume or container rather than a number of items. */
    private val units = setOf(
        "g", "gr", "gram", "grams", "kg", "mg", "ml", "l", "cl", "dl", "litre", "litres", "liter", "liters",
        "tsp", "tsps", "teaspoon", "teaspoons", "tbsp", "tbsps", "tbs", "tblsp", "tablespoon", "tablespoons",
        "cup", "cups", "oz", "ounce", "ounces", "lb", "lbs", "pound", "pounds", "pint", "pints", "quart",
        "pinch", "pinches", "dash", "handful", "handfuls", "clove", "cloves", "slice", "slices", "can", "cans",
        "tin", "tins", "jar", "jars", "packet", "packets", "pack", "packs", "bag", "bags", "bunch", "bunches",
        "sprig", "sprigs", "stick", "sticks", "sheet", "sheets", "drop", "drops", "splash", "knob", "cm", "inch",
    )

    /**
     * The number of items a measure asks for, or null if it isn't a plain count.
     * "4" → 4, "2 large" → 2, "1 chopped" → 1, "1/2" → 1 (rounded up),
     * but "300g", "2 tsp", "3 cloves" and "Handful" → null.
     */
    fun countFrom(measure: String): Int? {
        val text = measure.trim().lowercase(Locale.ROOT)
        val match = Regex("^(\\d+/\\d+|\\d+(?:[.,]\\d+)?)(.*)$").find(text) ?: return null
        val number = match.groupValues[1].let { n ->
            if ("/" in n) n.substringBefore("/").toDouble() / n.substringAfter("/").toDouble()
            else n.replace(',', '.').toDouble()
        }
        val words = match.groupValues[2].lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        // "300g" leaves "g" as the first word; "2 x 400g tins" contains "400g".
        if (words.any { it in units || Regex("^\\d+(g|kg|ml|l|oz|lb)$").matches(it) }) return null
        val count = kotlin.math.ceil(number).toInt()
        return count.takeIf { it > 0 }
    }

    /**
     * The value TheMealDB expects for `filter.php?i=`: lowercase with
     * underscores, e.g. "Chicken Breast" → "chicken_breast".
     */
    fun toApiIngredient(name: String): String =
        name.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), "_")
}

// ---------- Several ingredients at once ----------

/** A recipe found for one or more of the selected ingredients. */
data class RecipeMatch(
    val recipe: RecipeSummary,
    /** The selected ingredients this recipe uses, in the order they were selected. */
    val matched: List<String>,
)

object RecipeRanking {
    /**
     * Combines one search per ingredient into one list. The free API can only
     * filter by one ingredient, so the app searches each one and merges here:
     * a recipe found for 2 of the 3 ingredients appears once, with both listed.
     * Recipes that use the most selected ingredients come first, then A–Z.
     */
    fun combine(perIngredient: List<Pair<String, List<RecipeSummary>>>): List<RecipeMatch> {
        val recipes = LinkedHashMap<String, RecipeSummary>()
        val matched = LinkedHashMap<String, MutableList<String>>()
        for ((ingredient, results) in perIngredient) {
            for (recipe in results) {
                recipes.getOrPut(recipe.id) { recipe }
                val list = matched.getOrPut(recipe.id) { mutableListOf() }
                if (ingredient !in list) list += ingredient
            }
        }
        return recipes.values
            .map { RecipeMatch(it, matched.getValue(it.id)) }
            .sortedWith(compareByDescending<RecipeMatch> { it.matched.size }.thenBy { it.recipe.name.lowercase() })
    }
}
