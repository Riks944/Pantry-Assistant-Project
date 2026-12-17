package com.example.pantryassistant.data

import com.example.pantryassistant.network.MealDbApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first

/**
 * Recipes from TheMealDB, compared with what is in the pantry.
 * Network errors are not caught here: they reach the ViewModel, which turns
 * them into an Error state with a Retry button.
 */
class RecipeRepository(
    private val api: MealDbApi,
    private val pantryRepository: PantryRepository,
) {
    val pantryItems = pantryRepository.pantryItems

    /**
     * Recipes that use [ingredient]. The API only knows its own spelling
     * ("eggs", not "egg"), so if nothing is found the singular/plural form
     * is tried once as well.
     */
    suspend fun searchByIngredient(ingredient: String): List<RecipeSummary> {
        val first = IngredientMatcher.toApiIngredient(ingredient)
        val results = api.filterByIngredient(first).toSummaries()
        if (results.isNotEmpty()) return results
        val other = if (first.endsWith("s")) first.dropLast(1) else first + "s"
        return api.filterByIngredient(other).toSummaries()
    }

    /**
     * Recipes for several ingredients. One request per ingredient runs at the same
     * time (async), then [RecipeRanking.combine] merges them: recipes that use all
     * the ingredients first. If any request fails, the whole search fails, and the
     * ViewModel shows the Error state with Retry.
     */
    suspend fun searchByIngredients(ingredients: List<String>): List<RecipeMatch> = coroutineScope {
        val perIngredient = ingredients
            .map { ingredient -> async { ingredient to searchByIngredient(ingredient) } }
            .awaitAll()
        RecipeRanking.combine(perIngredient)
    }

    /** The full recipe, or null if the API no longer has it. */
    suspend fun getRecipe(id: String): RecipeDetail? = api.lookup(id).toDetail()

    /**
     * Puts the extra amount still needed on the shopping list, e.g. "Eggs × 3"
     * when the recipe needs 4 and the pantry has 1, or "Milk 100 ml" when it
     * needs 300 ml and the pantry has 200 ml. Uses the pantry item's category
     * and unit. Returns false if it was already on the list with enough.
     */
    suspend fun addShortageToShoppingList(status: IngredientStatus): Boolean {
        val pantryItem = status.pantryItem ?: return false
        if (status.shortBy <= 0) return false
        return pantryRepository.addOrRaiseShoppingItem(pantryItem.name, status.shortBy, pantryItem.category, pantryItem.unit)
    }

    /**
     * Puts the missing ingredients on the shopping list, skipping any that are
     * already on it and not yet bought. Returns how many were added.
     */
    suspend fun addMissingToShoppingList(missing: List<RecipeIngredient>): Int {
        val alreadyOnList = pantryRepository.shoppingItems.first()
            .filter { !it.purchased }
            .map { IngredientMatcher.normalize(it.name) }
            .toSet()
        val toAdd = missing
            .distinctBy { IngredientMatcher.normalize(it.name) }
            .filter { IngredientMatcher.normalize(it.name) !in alreadyOnList }
        toAdd.forEach { pantryRepository.addManualShoppingItem(it.name, 1) }
        return toAdd.size
    }
}
