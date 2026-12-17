package com.example.pantryassistant.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.pantryassistant.data.IngredientStatus
import com.example.pantryassistant.data.QuantityUnit
import com.example.pantryassistant.data.formatQuantity
import com.example.pantryassistant.ui.RecipeDetailState

/**
 * One recipe: each ingredient marked as in your pantry or missing, and a
 * button that puts the missing ones on the shopping list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeDetailScreen(
    state: RecipeDetailState,
    message: String?,
    onDismissMessage: () -> Unit,
    onAddMissing: () -> Unit,
    onAddShortage: (IngredientStatus) -> Unit,
    onAddAllShortages: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHost.showSnackbar(message)
            onDismissMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        (state as? RecipeDetailState.Success)?.recipe?.name ?: "Recipe",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                RecipeDetailState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is RecipeDetailState.Error -> CenteredMessage(
                    icon = Icons.Default.CloudOff,
                    text = state.message,
                    actionLabel = "Retry",
                    onAction = onRetry,
                )
                is RecipeDetailState.Success -> RecipeContent(state, onAddMissing, onAddShortage, onAddAllShortages)
            }
        }
    }
}

@Composable
private fun RecipeContent(
    state: RecipeDetailState.Success,
    onAddMissing: () -> Unit,
    onAddShortage: (IngredientStatus) -> Unit,
    onAddAllShortages: () -> Unit,
) {
    val recipe = state.recipe
    val missingCount = state.missing.size
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item {
            AsyncImage(
                model = recipe.imageUrl,
                contentDescription = recipe.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)),
            )
            Text(
                recipe.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 12.dp),
            )
            val subtitle = listOfNotNull(recipe.category, recipe.area).joinToString(" · ")
            if (subtitle.isNotEmpty()) {
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (missingCount == 0 && state.notEnough.isEmpty()) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "You have ${state.haveCount} of ${state.ingredients.size} ingredients",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (missingCount == 0 && state.notEnough.isEmpty()) {
                        Text("Everything is in your pantry. Time to cook!")
                    } else if (missingCount == 0) {
                        Text("Nothing is missing, but you don't have enough of everything (see below).")
                    } else {
                        Button(onClick = onAddMissing, modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null)
                            Text(
                                if (missingCount == 1) "  Add 1 missing item to shopping list"
                                else "  Add $missingCount missing items to shopping list",
                            )
                        }
                    }
                }
            }
        }

        // Suggestion: in the pantry, but not as many as the recipe needs.
        if (state.notEnough.isNotEmpty()) {
            item { NotEnoughCard(state.notEnough, onAddShortage, onAddAllShortages) }
        }

        item { SectionTitle("Ingredients") }
        items(state.ingredients) { status -> IngredientRow(status) }

        if (recipe.instructions.isNotBlank()) {
            item {
                SectionTitle("Instructions")
                Text(recipe.instructions, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Recipe from TheMealDB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun NotEnoughCard(
    shortages: List<IngredientStatus>,
    onAddShortage: (IngredientStatus) -> Unit,
    onAddAll: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Not enough for this recipe", style = MaterialTheme.typography.titleMedium)
            Text(
                "Add the rest to your shopping list?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            shortages.forEach { status ->
                val name = status.pantryItem?.name ?: status.ingredient.name
                val item = status.pantryItem
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Recipe needs ${status.needed?.label()}, you have " +
                                (item?.let { formatQuantity(it.quantity, it.unit) } ?: "0"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    FilledTonalButton(onClick = { onAddShortage(status) }) {
                        Text("Add ${formatQuantity(status.shortBy, item?.unit ?: QuantityUnit.PIECES)}")
                    }
                }
            }
            if (shortages.size > 1) {
                OutlinedButton(onClick = onAddAll, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text("Add all ${shortages.size}")
                }
            }
        }
    }
}

@Composable
private fun IngredientRow(status: IngredientStatus) {
    // Three cases: enough in the pantry, in the pantry but not enough, missing.
    val (icon, label, tint) = when {
        status.notEnough -> Triple(Icons.Default.Error, "Not enough", MaterialTheme.colorScheme.tertiary)
        status.inPantry -> Triple(Icons.Default.CheckCircle, "In your pantry", MaterialTheme.colorScheme.primary)
        else -> Triple(Icons.Default.RemoveCircleOutline, "Missing", MaterialTheme.colorScheme.error)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = label, tint = tint)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(status.ingredient.name, style = MaterialTheme.typography.bodyLarge)
            val detail = buildString {
                append(status.ingredient.measure)
                status.pantryItem?.let {
                    if (isNotEmpty()) append(" · ")
                    append("you have ${formatQuantity(it.quantity, it.unit)}")
                    if (status.notEnough) append(" · need ${formatQuantity(status.shortBy, it.unit)} more")
                    // e.g. 300 ml needed but milk is counted in pieces: say how to compare.
                    if (status.amountNotComparable) append(" · set its unit to compare")
                }
                if (status.pantryItem == null) {
                    if (isNotEmpty()) append(" · ")
                    append("missing")
                }
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
