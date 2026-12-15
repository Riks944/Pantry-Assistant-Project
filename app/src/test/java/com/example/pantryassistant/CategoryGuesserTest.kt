package com.example.pantryassistant

import com.example.pantryassistant.data.Category
import com.example.pantryassistant.data.CategoryGuesser
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryGuesserTest {
    private fun guess(name: String) = CategoryGuesser.guess(name)

    @Test fun recipeIngredients_fromTheScreenshot() {
        assertEquals(Category.SPICES, guess("Baking Powder"))
        assertEquals(Category.DAIRY, guess("Butter"))
        assertEquals(Category.GRAINS, guess("Cornmeal"))
        assertEquals(Category.DAIRY, guess("Eggs"))
        assertEquals(Category.DAIRY, guess("Mozzarella"))
        assertEquals(Category.DAIRY, guess("Queso Fresco"))
        assertEquals(Category.SPICES, guess("Salt"))
    }

    @Test fun lastWordNamesTheThing() {
        assertEquals(Category.CANNED, guess("Chicken Stock"))
        assertEquals(Category.SPICES, guess("White Wine Vinegar"))
        assertEquals(Category.MEAT, guess("Chicken Breasts"))
        assertEquals(Category.SPICES, guess("Olive Oil"))
    }

    @Test fun longerPhraseWinsAtTheSameWord() {
        assertEquals(Category.SNACKS, guess("Peanut Butter"))
        assertEquals(Category.PRODUCE, guess("Red Pepper"))
        assertEquals(Category.SPICES, guess("Black Pepper"))
        assertEquals(Category.PRODUCE, guess("Garlic Clove"))
        assertEquals(Category.CANNED, guess("Coconut Milk"))
    }

    @Test fun unknownNames_goToOther() {
        assertEquals(Category.OTHER, guess("Birthday candles"))
        assertEquals(Category.OTHER, guess(""))
    }
}
