package com.example.pantryassistant

import com.example.pantryassistant.data.Category
import com.example.pantryassistant.data.IngredientMatcher
import com.example.pantryassistant.data.IngredientStatus
import com.example.pantryassistant.data.PantryItem
import com.example.pantryassistant.data.RecipeIngredient
import com.example.pantryassistant.data.RecipeRanking
import com.example.pantryassistant.data.RecipeSummary
import com.example.pantryassistant.data.toDetail
import com.example.pantryassistant.data.toSummaries
import com.example.pantryassistant.network.MealsResponse
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parsing and pantry matching for the recipes feature. The JSON samples are
 * hand-written in TheMealDB's documented format (idMeal, strMeal,
 * strIngredient1–20, strMeasure1–20).
 */
class RecipeParsingTest {
    private fun read(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private fun parse(json: String) = Gson().fromJson(json, MealsResponse::class.java)
    private fun item(name: String, qty: Int = 2) =
        PantryItem(name = name, quantity = qty, category = Category.OTHER)

    @Test fun filter_sample_parsesIntoSummaries() {
        val recipes = parse(read("mealdb_filter_sample.json")).toSummaries()
        assertEquals(listOf("Chicken Handi", "Chicken Congee"), recipes.map { it.name })
        assertEquals("52795", recipes.first().id)
    }

    @Test fun noResults_nullMeals_givesEmptyList() {
        assertTrue(parse("""{"meals":null}""").toSummaries().isEmpty())
        assertNull(parse("""{"meals":null}""").toDetail())
    }

    @Test fun lookup_sample_keepsOnlyFilledIngredientSlots() {
        val recipe = parse(read("mealdb_lookup_sample.json")).toDetail()!!
        assertEquals("Chicken Handi", recipe.name)
        assertEquals("Indian", recipe.area)
        assertEquals(6, recipe.ingredients.size) // slots 7–20 are empty or null
        assertEquals("1.2 kg", recipe.ingredients.first().measure)
    }

    @Test fun matching_ignoresCaseAndPlurals() {
        assertTrue(IngredientMatcher.matches("tomato", "Tomatoes"))
        assertTrue(IngredientMatcher.matches("EGGS", "egg"))
        assertTrue(IngredientMatcher.matches("Chicken", "Chicken Breast"))
        assertFalse(IngredientMatcher.matches("Rice", "Licorice"))
    }

    @Test fun compare_marksWhatIsInThePantry() {
        val recipe = parse(read("mealdb_lookup_sample.json")).toDetail()!!
        val pantry = listOf(item("Chicken"), item("Onions"), item("Garlic", qty = 0))
        val statuses = IngredientMatcher.compare(recipe, pantry)
        val have = statuses.filter { it.inPantry }.map { it.ingredient.name }
        assertEquals(listOf("Chicken", "Onion"), have) // garlic has quantity 0, so it is missing
    }

    @Test fun apiIngredient_usesUnderscores() {
        assertEquals("chicken_breast", IngredientMatcher.toApiIngredient("  Chicken   Breast "))
    }

    private fun recipe(id: String, name: String) = RecipeSummary(id, name, null)

    @Test fun combine_recipesUsingAllIngredientsComeFirst() {
        val handi = recipe("1", "Chicken Handi")
        val congee = recipe("2", "Chicken Congee")
        val pilaf = recipe("3", "Rice Pilaf")
        val results = RecipeRanking.combine(
            listOf(
                "chicken" to listOf(handi, congee),
                "rice" to listOf(congee, pilaf),
            )
        )
        assertEquals(listOf("Chicken Congee", "Chicken Handi", "Rice Pilaf"), results.map { it.recipe.name })
        assertEquals(listOf("chicken", "rice"), results.first().matched)
        assertEquals(listOf("chicken"), results[1].matched)
    }

    @Test fun combine_eachRecipeAppearsOnce() {
        val handi = recipe("1", "Chicken Handi")
        val results = RecipeRanking.combine(listOf("chicken" to listOf(handi), "onion" to listOf(handi)))
        assertEquals(1, results.size)
        assertEquals(2, results.single().matched.size)
    }

    @Test fun combine_noResults_isEmpty() {
        assertTrue(RecipeRanking.combine(listOf("chicken" to emptyList())).isEmpty())
    }

    @Test fun countFrom_plainCountsOnly() {
        assertEquals(4, IngredientMatcher.countFrom("4"))
        assertEquals(2, IngredientMatcher.countFrom("2 large"))
        assertEquals(1, IngredientMatcher.countFrom("1 chopped"))
        assertEquals(1, IngredientMatcher.countFrom("1/2"))
        assertEquals(null, IngredientMatcher.countFrom("300g"))
        assertEquals(null, IngredientMatcher.countFrom("300ml"))
        assertEquals(null, IngredientMatcher.countFrom("2 tsp"))
        assertEquals(null, IngredientMatcher.countFrom("3 cloves"))
        assertEquals(null, IngredientMatcher.countFrom("Handful"))
        assertEquals(null, IngredientMatcher.countFrom("2 x 400g tins"))
    }

    @Test fun shortBy_eggsExample() {
        val status = IngredientStatus(RecipeIngredient("Eggs", "4"), item("Eggs", qty = 1), needed = 4)
        assertTrue(status.notEnough)
        assertEquals(3, status.shortBy)
    }

    @Test fun shortBy_isZeroWhenEnoughOrNotCountable() {
        assertEquals(0, IngredientStatus(RecipeIngredient("Eggs", "4"), item("Eggs", qty = 6), needed = 4).shortBy)
        assertEquals(0, IngredientStatus(RecipeIngredient("Milk", "300ml"), item("Milk", qty = 1), needed = null).shortBy)
        assertEquals(0, IngredientStatus(RecipeIngredient("Eggs", "4"), null, needed = 4).shortBy)
    }
}
