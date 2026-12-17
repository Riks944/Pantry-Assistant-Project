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
     * How much the recipe needs, read from its measure: a count ("4 eggs"),
     * a weight ("300g", "1 lb") or a volume ("300ml", "2 tbsp", "1 cup").
     * Null when the measure can't be read ("Handful", "3 cloves", "to taste").
     */
    val needed: Amount? = null,
) {
    val inPantry: Boolean get() = pantryItem != null

    /**
     * True when both amounts are known but measure different things, e.g. the
     * recipe needs 300 ml of milk and the pantry counts milk in pieces. The app
     * can't tell if that is enough; giving the pantry item a unit (ml or L) fixes it.
     */
    val amountNotComparable: Boolean
        get() = pantryItem != null && needed != null && needed.kind != pantryItem.unit.kind

    /**
     * How much more to buy, in the pantry item's own unit, rounded up:
     * needs 4 eggs, has 1 → 3; needs 300 ml, has 200 ml → 100 (ml);
     * needs 1.5 L, has 1 L → 1 (L). Otherwise 0.
     */
    val shortBy: Int
        get() {
            val item = pantryItem ?: return 0
            val need = needed ?: return 0
            if (need.kind != item.unit.kind) return 0
            val missing = need.value - item.amount.value
            return if (missing > 1e-9) unitsToCover(missing, item.unit) else 0
        }

    /** In the pantry but less than the recipe needs. */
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
                needed = amountFrom(ingredient.measure),
            )
        }
    }

    /** Measure words that can be converted, with their value in grams or millilitres. */
    private val convertible: Map<String, Pair<AmountKind, Double>> = buildMap {
        fun add(kind: AmountKind, base: Double, vararg words: String) = words.forEach { put(it, kind to base) }
        add(AmountKind.WEIGHT, 1.0, "g", "gr", "gram", "grams", "gramme", "grammes")
        add(AmountKind.WEIGHT, 1000.0, "kg", "kgs", "kilo", "kilos", "kilogram", "kilograms")
        add(AmountKind.WEIGHT, 28.35, "oz", "ounce", "ounces")
        add(AmountKind.WEIGHT, 453.6, "lb", "lbs", "pound", "pounds")
        add(AmountKind.VOLUME, 1.0, "ml", "millilitre", "millilitres", "milliliter", "milliliters")
        add(AmountKind.VOLUME, 10.0, "cl")
        add(AmountKind.VOLUME, 100.0, "dl")
        add(AmountKind.VOLUME, 1000.0, "l", "litre", "litres", "liter", "liters")
        add(AmountKind.VOLUME, 5.0, "tsp", "tsps", "teaspoon", "teaspoons")
        add(AmountKind.VOLUME, 15.0, "tbsp", "tbsps", "tbs", "tblsp", "tablespoon", "tablespoons")
        add(AmountKind.VOLUME, 240.0, "cup", "cups")
        add(AmountKind.VOLUME, 568.0, "pint", "pints")
    }

    /** Measure words that have no fixed size, so the amount can't be compared. */
    private val unmeasurable = setOf(
        "mg", "pinch", "pinches", "dash", "handful", "handfuls", "clove", "cloves", "slice", "slices",
        "can", "cans", "tin", "tins", "jar", "jars", "packet", "packets", "pack", "packs", "bag", "bags",
        "bunch", "bunches", "sprig", "sprigs", "stick", "sticks", "sheet", "sheets", "drop", "drops",
        "splash", "knob", "cm", "inch", "quart", "fl",
    )

    /**
     * How much a measure asks for, or null if it can't be read.
     * "4" → 4 pieces, "2 large" → 2, "1/2" → 1 (rounded up),
     * "300ml" → 300 ml, "1 1/2 cups" → 360 ml, "2 tbsp" → 30 ml,
     * "500g" → 500 g, "1 lb" → 453.6 g,
     * but "3 cloves", "Handful", "to taste" and "2 x 400g tins" → null.
     */
    fun amountFrom(measure: String): Amount? {
        val text = measure.trim().lowercase(Locale.ROOT)
        val match = Regex("^(\\d+\\s+\\d+/\\d+|\\d+/\\d+|\\d+(?:[.,]\\d+)?)\\s*(.*)$").find(text) ?: return null
        val number = parseNumber(match.groupValues[1])
        if (number <= 0) return null
        val words = match.groupValues[2]
            .split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        val first = words.firstOrNull()
        convertible[first]?.let { (kind, base) -> return Amount(number * base, kind) }
        // "2 x 400g tins": the size is inside another measure, so it is unclear.
        if (words.any { it in unmeasurable || it in convertible || Regex("^\\d+[a-z]+$").matches(it) }) return null
        return Amount(kotlin.math.ceil(number), AmountKind.COUNT)
    }

    /** "4", "1.5", "1/2", "1 1/2". */
    private fun parseNumber(n: String): Double {
        val parts = n.trim().split(Regex("\\s+"))
        return parts.sumOf { part ->
            if ("/" in part) {
                val bottom = part.substringAfter("/").toDouble()
                if (bottom == 0.0) 0.0 else part.substringBefore("/").toDouble() / bottom
            } else {
                part.replace(',', '.').toDouble()
            }
        }
    }

    /** The number of items a measure asks for, or null if it isn't a plain count. */
    fun countFrom(measure: String): Int? =
        amountFrom(measure)?.takeIf { it.kind == AmountKind.COUNT }?.value?.toInt()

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
