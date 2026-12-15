package com.example.pantryassistant.data

/**
 * Guesses a pantry [Category] from an item's name, e.g. "Butter" → Dairy,
 * "Baking Powder" → Spices & Condiments, "Chicken Stock" → Canned Goods.
 *
 * Used for items that have no pantry item to copy a category from: recipe
 * ingredients and extra items typed on the shopping list.
 *
 * How it decides: every keyword found in the name (as whole words) is a
 * candidate. The one that ends latest wins, because in English the last
 * word names the thing ("chicken STOCK", "white wine VINEGAR"). If two end
 * at the same word, the longer keyword wins ("PEANUT BUTTER" beats "butter").
 */
object CategoryGuesser {

    private val keywords: Map<Category, List<String>> = mapOf(
        Category.PRODUCE to listOf(
            "onion", "spring onion", "scallion", "shallot", "leek", "garlic", "garlic clove", "ginger",
            "tomato", "cherry tomato", "potato", "sweet potato", "carrot", "celery", "cucumber",
            "lettuce", "spinach", "kale", "cabbage", "broccoli", "cauliflower", "courgette", "zucchini",
            "aubergine", "eggplant", "mushroom", "pumpkin", "squash", "beetroot", "pea", "green bean",
            "bean sprout", "sweetcorn", "corn on the cob", "avocado", "bell pepper", "red pepper",
            "green pepper", "yellow pepper", "chilli", "chili", "jalapeno", "parsley", "coriander",
            "cilantro", "basil", "mint", "dill", "chive", "lemon", "lime", "lemon juice", "lime juice",
            "orange", "apple", "banana", "pear", "peach", "mango", "pineapple", "grape", "strawberry",
            "raspberry", "blueberry", "berry", "cherry", "fruit", "vegetable", "salad",
        ),
        Category.DAIRY to listOf(
            "milk", "butter", "cheese", "cheddar", "mozzarella", "parmesan", "feta", "ricotta", "queso",
            "queso fresco", "cream", "double cream", "sour cream", "creme fraiche", "yogurt", "yoghurt",
            "egg", "buttermilk", "ghee", "mascarpone", "gruyere", "brie", "paneer", "halloumi",
        ),
        Category.MEAT to listOf(
            "chicken", "beef", "pork", "lamb", "mutton", "veal", "goat", "bacon", "ham", "sausage",
            "chorizo", "salami", "turkey", "duck", "mince", "steak", "liver", "fish", "salmon", "tuna",
            "cod", "haddock", "mackerel", "sardine", "anchovy", "prawn", "shrimp", "crab", "lobster",
            "mussel", "clam", "squid", "meat",
        ),
        Category.GRAINS to listOf(
            "rice", "pasta", "spaghetti", "penne", "macaroni", "lasagne", "noodle", "flour", "plain flour",
            "bread", "breadcrumb", "oat", "cornmeal", "polenta", "couscous", "quinoa", "bulgur", "barley",
            "semolina", "tortilla", "pastry", "puff pastry", "pita",
        ),
        Category.CANNED to listOf(
            "stock", "broth", "stock cube", "tomato puree", "tomato paste", "chopped tomato", "tinned",
            "canned", "chickpea", "lentil", "bean", "kidney bean", "black bean", "baked bean",
            "coconut milk", "coconut cream",
        ),
        Category.SPICES to listOf(
            "salt", "pepper", "black pepper", "cumin", "paprika", "turmeric", "cinnamon", "nutmeg",
            "oregano", "thyme", "rosemary", "bay leaf", "clove", "cardamom", "saffron", "chilli powder",
            "chili powder", "curry powder", "garam masala", "seasoning", "spice", "vanilla", "sugar",
            "honey", "syrup", "maple syrup", "vinegar", "soy sauce", "sauce", "ketchup", "mustard",
            "mayonnaise", "oil", "olive oil", "vegetable oil", "baking powder", "baking soda",
            "bicarbonate of soda", "yeast", "cornflour", "cornstarch", "sesame seed",
        ),
        Category.SNACKS to listOf(
            "chocolate", "biscuit", "cookie", "crisp", "cracker", "popcorn", "nut", "almond", "walnut",
            "peanut", "cashew", "pistachio", "hazelnut", "raisin", "peanut butter", "marshmallow",
        ),
        Category.BEVERAGES to listOf(
            "water", "juice", "coffee", "tea", "soda", "lemonade", "wine", "beer", "cider", "rum",
            "brandy", "vodka", "sake",
        ),
        Category.CLEANING to listOf(
            "detergent", "bleach", "dish soap", "washing up liquid", "sponge", "cleaner", "bin bag",
        ),
        Category.TOILETRIES to listOf(
            "shampoo", "soap", "toothpaste", "toothbrush", "deodorant", "tissue", "toilet paper",
        ),
    )

    /** Keywords split into normalized words, so "Eggs" and "egg" compare equal. */
    private val entries: List<Pair<List<String>, Category>> =
        keywords.flatMap { (category, words) ->
            words.map { IngredientMatcher.normalize(it).split(" ") to category }
        }

    fun guess(name: String): Category {
        val words = IngredientMatcher.normalize(name).split(" ").filter { it.isNotEmpty() }
        if (words.isEmpty()) return Category.OTHER
        var best: Category = Category.OTHER
        var bestEnd = -1
        var bestLength = 0
        for ((keyword, category) in entries) {
            val k = keyword.size
            for (start in 0..words.size - k) {
                if (words.subList(start, start + k) != keyword) continue
                val end = start + k - 1
                if (end > bestEnd || (end == bestEnd && k > bestLength)) {
                    best = category
                    bestEnd = end
                    bestLength = k
                }
            }
        }
        return best
    }
}
