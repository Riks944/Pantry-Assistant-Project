package com.example.pantryassistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.pantryassistant.ui.theme.pantryTopBarColors
import com.example.pantryassistant.data.RecipeMatch
import com.example.pantryassistant.ui.RecipeListState

/**
 * "What can I cook?": pick one or more ingredients (pantry chips or typed),
 * then "Find recipes". Recipes that use all of them are listed first, then
 * the ones that use some of them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipesScreen(
    query: String,
    state: RecipeListState,
    suggestions: List<String>,
    selected: List<String>,
    maxSelected: Int,
    onQueryChange: (String) -> Unit,
    onAddTyped: () -> Unit,
    onToggleIngredient: (String) -> Unit,
    onRemoveIngredient: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    onOpenRecipe: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val atLimit = selected.size >= maxSelected
    fun isSelected(name: String) = selected.any { it.equals(name, ignoreCase = true) }

    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(colors = pantryTopBarColors(), title = { Text("What can I cook?") }) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text("Add an ingredient, e.g. rice") },
                singleLine = true,
                enabled = !atLimit,
                trailingIcon = {
                    IconButton(onClick = onAddTyped, enabled = query.isNotBlank() && !atLimit) {
                        Icon(Icons.Default.Add, contentDescription = "Add ingredient")
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAddTyped() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            // The chosen ingredients: tap one to remove it.
            if (selected.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Selected (${selected.size} of $maxSelected)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClearSelection) { Text("Clear") }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(selected) { name ->
                        InputChip(
                            selected = true,
                            onClick = { onRemoveIngredient(name) },
                            label = { Text(name) },
                            trailingIcon = {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remove $name",
                                    modifier = Modifier.size(InputChipDefaults.IconSize),
                                )
                            },
                        )
                    }
                }
            }

            // Pantry items in stock: tap to select or unselect.
            if (suggestions.isNotEmpty()) {
                Text(
                    "From your pantry",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(suggestions) { name ->
                        val chosen = isSelected(name)
                        FilterChip(
                            selected = chosen,
                            onClick = { onToggleIngredient(name) },
                            enabled = chosen || !atLimit,
                            label = { Text(name) },
                            leadingIcon = if (chosen) {
                                { Icon(Icons.Default.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                            } else null,
                        )
                    }
                }
            }

            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSearch()
                },
                enabled = selected.isNotEmpty() || query.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Default.Search, contentDescription = null)
                Text(
                    when (selected.size) {
                        0, 1 -> "  Find recipes"
                        else -> "  Find recipes with these ${selected.size}"
                    },
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state) {
                    RecipeListState.Idle -> CenteredMessage(
                        icon = Icons.Default.RestaurantMenu,
                        text = "Pick one or more ingredients from your pantry, or type them, then tap Find recipes.",
                    )
                    is RecipeListState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is RecipeListState.Empty -> CenteredMessage(
                        icon = Icons.Default.SearchOff,
                        text = "No recipes found for ${state.ingredients.joinToString(", ")}.\n" +
                            "Try simpler words, like \"chicken\" or \"rice\".",
                    )
                    is RecipeListState.Error -> CenteredMessage(
                        icon = Icons.Default.CloudOff,
                        text = state.message,
                        actionLabel = "Retry",
                        onAction = onRetry,
                    )
                    is RecipeListState.Success -> RecipeResults(state, onOpenRecipe)
                }
            }
        }
    }
}

@Composable
private fun RecipeResults(state: RecipeListState.Success, onOpenRecipe: (String) -> Unit) {
    val total = state.ingredients.size
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                when {
                    total == 1 -> "${state.matches.size} recipes with ${state.ingredients.first()}"
                    state.usingAll == 0 -> "No recipe uses all $total. These use some of them:"
                    else -> "${state.usingAll} recipes use all $total ingredients"
                },
                style = MaterialTheme.typography.titleSmall,
            )
        }
        state.matches.forEachIndexed { index, match ->
            // A heading where the recipes that use only some of the ingredients start.
            if (total > 1 && state.usingAll > 0 && index == state.usingAll) {
                item(key = "some-header") {
                    Text(
                        "These use some of them",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            item(key = match.recipe.id) {
                RecipeCard(match, total, onClick = { onOpenRecipe(match.recipe.id) })
            }
        }
        item {
            Text(
                "Recipes from TheMealDB",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RecipeCard(match: RecipeMatch, totalSelected: Int, onClick: () -> Unit) {
    val recipe = match.recipe
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = recipe.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
            )
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(recipe.name, style = MaterialTheme.typography.titleMedium)
                if (totalSelected > 1) {
                    Text(
                        "Uses ${match.matched.joinToString(", ")} · ${match.matched.size} of $totalSelected",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (match.matched.size == totalSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun CenteredMessage(
    icon: ImageVector,
    text: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null) {
                Button(onClick = onAction, modifier = Modifier.padding(top = 16.dp)) { Text(actionLabel) }
            }
        }
    }
}
