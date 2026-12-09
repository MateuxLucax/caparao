package dev.mateux.caparao.ui.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.ui.components.BrewModeGroup
import dev.mateux.caparao.ui.components.EmptyState
import dev.mateux.caparao.ui.components.EnergyHaze
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.PlanSketch
import dev.mateux.caparao.ui.components.TonalRow
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.ModeTheme
import dev.mateux.caparao.ui.theme.RowTitle
import dev.mateux.caparao.ui.theme.Spacing

@Composable
fun RecipesScreen(
    viewModel: RecipesViewModel,
    onOpen: (Recipe) -> Unit,
    onNew: (BrewMode) -> Unit,
    modifier: Modifier = Modifier,
    onBrew: (BrewMode) -> Unit = {},
) {
    val all by viewModel.recipes.collectAsStateWithLifecycle()
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val counts by viewModel.brewCounts.collectAsStateWithLifecycle()
    ModeTheme(mode) {
        Box(modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(horizontal = Spacing.larger)) {
                BrewModeGroup(mode, viewModel::show, Modifier.padding(vertical = Spacing.medium))
                val recipes = all?.get(mode) ?: return@Column
                if (recipes.isEmpty()) {
                    EmptyState(R.drawable.ic_menu_book, stringResource(R.string.no_recipes_title), Modifier.padding(top = Spacing.section))
                } else {
                    val top = favourite(recipes, counts)
                    val rest = recipes.filter { it.id != top?.id }
                    LazyColumn(
                        Modifier.testTag("recipes-list"),
                        contentPadding = PaddingValues(bottom = Spacing.fabClearance),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        top?.let { recipe ->
                            item(key = recipe.id) {
                                TopRecipe(recipe, counts[recipe.id] ?: 0, onOpen = { onOpen(recipe) }, onBrew = { viewModel.prepare(recipe); onBrew(recipe.mode) })
                            }
                        }
                        itemsIndexed(rest, key = { _, recipe -> recipe.id }) { index, recipe ->
                            RecipeRow(recipe, index, rest.size) { onOpen(recipe) }
                        }
                    }
                }
            }
            val description = stringResource(R.string.new_recipe)
            ExtendedFloatingActionButton(
                onClick = { onNew(mode) },
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.recipe_add_short)) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.larger).semantics { contentDescription = description },
            )
        }
    }
}

@Composable
private fun TopRecipe(recipe: Recipe, brews: Int, onOpen: () -> Unit, onBrew: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.medium).testTag("recipe-row-${recipe.id}"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
    ) {
        Box {
            EnergyHaze(HazeState.IDLE, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(72.dp))
            Column(Modifier.padding(Spacing.extraLarge), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                Text(
                    if (brews > 0) pluralStringResource(R.plurals.coffee_brew_count, brews, brews) else stringResource(R.string.recipe_not_brewed),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(recipe.name, style = MaterialTheme.typography.headlineSmall.merge(RowTitle), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.Bottom) {
                    HugeNumber(
                        Format.grams(recipe.targetYieldGrams, locale),
                        stringResource(if (recipe.mode == BrewMode.ESPRESSO) R.string.unit_grams else R.string.unit_ml),
                        Modifier.weight(1f).testTag("recipe-top-water"),
                        size = 52.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    PlanSketch(recipePlan(recipe), Modifier.size(96.dp, 40.dp).padding(bottom = Spacing.small))
                }
                Text(recipeSummary(recipe) + " · " + recipe.method, style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onBrew, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(top = Spacing.small).height(48.dp).testTag("recipe-top-brew")) {
                    Text(stringResource(R.string.recipe_brew))
                }
            }
        }
    }
}

@Composable
private fun RecipeRow(recipe: Recipe, index: Int, count: Int, onClick: () -> Unit) {
    TonalRow(Modifier.testTag("recipe-row-${recipe.id}"), index = index, count = count, onClick = onClick) {
        PlanSketch(recipePlan(recipe), Modifier.padding(end = Spacing.large).size(36.dp, 22.dp))
        Column(Modifier.weight(1f).padding(vertical = Spacing.large), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(recipe.name, style = MaterialTheme.typography.titleMedium.merge(RowTitle), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(recipeSummary(recipe), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(recipe.method, Modifier.padding(start = Spacing.medium), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun recipeSummary(recipe: Recipe): String {
    val locale = LocalConfiguration.current.locales[0]
    val dose = Format.grams(recipe.doseGrams, locale)
    val target = Format.grams(recipe.targetYieldGrams, locale)
    return when (recipe.mode) {
        BrewMode.FILTER, BrewMode.FRENCH_PRESS -> stringResource(R.string.recipe_summary_filter, dose, Format.ratio(recipe.targetRatio, locale), target)
        BrewMode.ESPRESSO -> {
            val min = recipe.targetMinMs
            val max = recipe.targetMaxMs
            if (min != null && max != null) {
                stringResource(R.string.recipe_summary_espresso, dose, target, (min / 1000).toString(), (max / 1000).toString())
            } else {
                stringResource(R.string.recipe_summary_espresso_no_window, dose, target)
            }
        }
    }
}
