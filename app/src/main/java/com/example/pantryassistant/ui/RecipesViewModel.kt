package com.example.pantryassistant.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pantryassistant.PantryApp
import com.example.pantryassistant.data.IngredientMatcher
import com.example.pantryassistant.data.IngredientStatus
import com.example.pantryassistant.data.RecipeDetail
import com.example.pantryassistant.data.RecipeRepository
import com.example.pantryassistant.data.RecipeSummary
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
    data class Loading(val ingredient: String) : RecipeListState
    data class Success(val ingredient: String, val recipes: List<RecipeSummary>) : RecipeListState
    data class Empty(val ingredient: String) : RecipeListState
    data class Error(val ingredient: String, val message: String) : RecipeListState
}

/** State of one recipe's detail screen. */
sealed interface RecipeDetailState {
    data object Loading : RecipeDetailState
    data class Success(val recipe: RecipeDetail, val ingredients: List<IngredientStatus>) : RecipeDetailState {
        val missing get() = ingredients.filter { !it.inPantry }
        val haveCount get() = ingredients.count { it.inPantry }
    }
    data class Error(val mealId: String, val message: String) : RecipeDetailState
}

class RecipesViewModel(private val repository: RecipeRepository) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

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

    /** Searches for the typed text, or for [ingredient] when a chip is tapped. */
    fun search(ingredient: String = _query.value) {
        val term = ingredient.trim()
        if (term.isEmpty()) return
        _query.value = term
        searchJob?.cancel() // a new search replaces one still running
        searchJob = viewModelScope.launch {
            _list.value = RecipeListState.Loading(term)
            _list.value = try {
                val recipes = repository.searchByIngredient(term)
                if (recipes.isEmpty()) RecipeListState.Empty(term) else RecipeListState.Success(term, recipes)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                RecipeListState.Error(term, errorMessage(e))
            }
        }
    }

    fun retrySearch() {
        (_list.value as? RecipeListState.Error)?.let { search(it.ingredient) }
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

    fun clearMessage() { _message.value = null }

    private fun errorMessage(e: Exception): String = when (e) {
        is IOException -> "Can't reach the recipe service. Check your internet connection and try again."
        is HttpException -> "The recipe service answered with error ${e.code()}. Try again in a moment."
        else -> "Something went wrong while loading recipes."
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PantryApp
                RecipesViewModel(app.recipeRepository)
            }
        }
    }
}
