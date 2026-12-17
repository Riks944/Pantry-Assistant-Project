package com.example.pantryassistant.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pantryassistant.PantryApp
import com.example.pantryassistant.data.IngredientMatcher
import com.example.pantryassistant.data.IngredientStatus
import com.example.pantryassistant.data.QuantityUnit
import com.example.pantryassistant.data.RecipeDetail
import com.example.pantryassistant.data.RecipeMatch
import com.example.pantryassistant.data.RecipeRepository
import com.example.pantryassistant.data.formatQuantity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

/** State of the recipe list. A sealed interface: the screen shows exactly one of these. */
sealed interface RecipeListState {
    /** Nothing searched yet. */
    data object Idle : RecipeListState
    data class Loading(val ingredients: List<String>) : RecipeListState
    data class Success(val ingredients: List<String>, val matches: List<RecipeMatch>) : RecipeListState {
        /** Recipes that use every selected ingredient (they are listed first). */
        val usingAll get() = matches.count { it.matched.size == ingredients.size }
    }
    data class Empty(val ingredients: List<String>) : RecipeListState
    data class Error(val ingredients: List<String>, val message: String) : RecipeListState
}

/** State of one recipe's detail screen. */
sealed interface RecipeDetailState {
    data object Loading : RecipeDetailState
    data class Success(val recipe: RecipeDetail, val ingredients: List<IngredientStatus>) : RecipeDetailState {
        val missing get() = ingredients.filter { !it.inPantry }
        /** In the pantry, but fewer than the recipe needs (e.g. 1 egg of 4). */
        val notEnough get() = ingredients.filter { it.notEnough }
        val haveCount get() = ingredients.count { it.inPantry }
    }
    data class Error(val mealId: String, val message: String) : RecipeDetailState
}

class RecipesViewModel(private val repository: RecipeRepository) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** The ingredients the user picked (chips or typed), in the order they were picked. */
    private val _selected = MutableStateFlow<List<String>>(emptyList())
    val selected: StateFlow<List<String>> = _selected.asStateFlow()

    private val _list = MutableStateFlow<RecipeListState>(RecipeListState.Idle)
    val list: StateFlow<RecipeListState> = _list.asStateFlow()

    /** Pantry items in stock, offered as one-tap search suggestions. */
    val suggestions: StateFlow<List<String>> = repository.pantryItems
        .map { items -> items.filter { it.quantity > 0 }.map { it.name }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The loaded recipe before it is compared with the pantry. */
    private sealed interface Loaded {
        data object Loading : Loaded
        data class Done(val recipe: RecipeDetail) : Loaded
        data class Failed(val mealId: String, val message: String) : Loaded
    }

    private val loaded = MutableStateFlow<Loaded>(Loaded.Loading)

    /**
     * Combined with the pantry Flow, so the have/missing marks update by
     * themselves if the pantry changes while the recipe is open.
     */
    val detail: StateFlow<RecipeDetailState> = combine(loaded, repository.pantryItems) { state, pantry ->
        when (state) {
            Loaded.Loading -> RecipeDetailState.Loading
            is Loaded.Failed -> RecipeDetailState.Error(state.mealId, state.message)
            is Loaded.Done -> RecipeDetailState.Success(state.recipe, IngredientMatcher.compare(state.recipe, pantry))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecipeDetailState.Loading)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var searchJob: Job? = null
    private var detailJob: Job? = null

    fun onQueryChange(value: String) { _query.value = value }

    /** Pantry chip tapped: select it, or unselect it if it was already selected. */
    fun toggleIngredient(name: String) {
        val current = _selected.value
        val existing = current.firstOrNull { it.equals(name, ignoreCase = true) }
        _selected.value = when {
            existing != null -> current - existing
            current.size >= MAX_INGREDIENTS -> current // the chips are disabled at the limit
            else -> current + name.trim()
        }
    }

    /** "+" or keyboard Done in the text field: adds the typed ingredient and clears the field. */
    fun addTypedIngredient() {
        val name = _query.value.trim()
        if (name.isEmpty()) return
        val current = _selected.value
        if (current.size < MAX_INGREDIENTS && current.none { it.equals(name, ignoreCase = true) }) {
            _selected.value = current + name
        }
        _query.value = ""
    }

    fun removeIngredient(name: String) { _selected.value = _selected.value - name }

    fun clearSelection() { _selected.value = emptyList() }

    /**
     * "Find recipes": searches for every selected ingredient. Text still in the field
     * is added first, so typing "rice" and tapping the button works too.
     */
    fun search() {
        addTypedIngredient()
        val terms = _selected.value
        if (terms.isEmpty()) return
        searchJob?.cancel() // a new search replaces one still running
        searchJob = viewModelScope.launch {
            _list.value = RecipeListState.Loading(terms)
            _list.value = try {
                val matches = repository.searchByIngredients(terms)
                if (matches.isEmpty()) RecipeListState.Empty(terms) else RecipeListState.Success(terms, matches)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                RecipeListState.Error(terms, errorMessage(e))
            }
        }
    }

    fun retrySearch() {
        (_list.value as? RecipeListState.Error)?.let {
            _selected.value = it.ingredients
            search()
        }
    }

    fun openRecipe(mealId: String) {
        val current = loaded.value
        if (current is Loaded.Done && current.recipe.id == mealId) return // already loaded
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            loaded.value = Loaded.Loading
            loaded.value = try {
                repository.getRecipe(mealId)?.let { Loaded.Done(it) }
                    ?: Loaded.Failed(mealId, "This recipe is no longer available.")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Loaded.Failed(mealId, errorMessage(e))
            }
        }
    }

    fun retryRecipe() {
        (loaded.value as? Loaded.Failed)?.let {
            loaded.value = Loaded.Loading
            openRecipe(it.mealId)
        }
    }

    fun addMissingToShoppingList() {
        val state = detail.value as? RecipeDetailState.Success ?: return
        viewModelScope.launch {
            val added = repository.addMissingToShoppingList(state.missing.map { it.ingredient })
            _message.value = when (added) {
                0 -> "Those ingredients are already on your shopping list."
                1 -> "Added 1 ingredient to your shopping list."
                else -> "Added $added ingredients to your shopping list."
            }
        }
    }

    /** "Add 3" on a not-enough ingredient: puts the extra amount on the shopping list. */
    fun addShortage(status: IngredientStatus) {
        viewModelScope.launch {
            val name = status.pantryItem?.name ?: status.ingredient.name
            _message.value = if (repository.addShortageToShoppingList(status)) {
                val unit = status.pantryItem?.unit ?: QuantityUnit.PIECES
                "Added ${formatQuantity(status.shortBy, unit)} of $name to your shopping list."
            } else {
                "$name is already on your shopping list."
            }
        }
    }

    /** "Add all": every not-enough ingredient at once. */
    fun addAllShortages() {
        val state = detail.value as? RecipeDetailState.Success ?: return
        viewModelScope.launch {
            val added = state.notEnough.count { repository.addShortageToShoppingList(it) }
            _message.value = if (added == 0) "Those amounts are already on your shopping list."
            else "Added the extra amounts for $added ingredients to your shopping list."
        }
    }

    fun clearMessage() { _message.value = null }

    private fun errorMessage(e: Exception): String = when (e) {
        is IOException -> "Can't reach the recipe service. Check your internet connection and try again."
        is HttpException -> "The recipe service answered with error ${e.code()}. Try again in a moment."
        else -> "Something went wrong while loading recipes."
    }

    companion object {
        /** Each ingredient is one request to the free API, so a search is kept to 5. */
        const val MAX_INGREDIENTS = 5

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PantryApp
                RecipesViewModel(app.recipeRepository)
            }
        }
    }
}
