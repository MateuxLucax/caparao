package dev.mateux.caparao.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.ui.components.PlanPoint
import dev.mateux.caparao.ui.components.planOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

class RecipesViewModel(
    repository: RecipeRepository,
    brews: Flow<List<Brew>> = flowOf(emptyList()),
    private val useRecipe: (BrewMode, String) -> Unit = { _, _ -> },
) : ViewModel() {
    val recipes: StateFlow<Map<BrewMode, List<Recipe>>?> = repository.recipes
        .map { all -> BrewMode.entries.associateWith { mode -> all.filter { it.mode == mode } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val brewCounts: StateFlow<Map<String, Int>> = brews
        .map { all -> all.mapNotNull(Brew::recipeId).groupingBy { it }.eachCount() }
        .onStart { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _mode = MutableStateFlow(BrewMode.FILTER)

    val mode: StateFlow<BrewMode> = _mode.asStateFlow()

    fun show(mode: BrewMode) {
        _mode.value = mode
    }

    fun prepare(recipe: Recipe) = useRecipe(recipe.mode, recipe.id)
}

internal fun favourite(recipes: List<Recipe>, counts: Map<String, Int>): Recipe? =
    recipes.maxWithOrNull(compareBy<Recipe> { counts[it.id] ?: 0 }.thenByDescending { recipes.indexOf(it) })

internal fun recipePlan(recipe: Recipe): List<PlanPoint> {
    val steps = planOf(recipe.steps)
    if (steps.size >= 2) return if (steps.first().atMs > 0) listOf(PlanPoint(0, 0.0)) + steps else steps
    return listOf(PlanPoint(0, 0.0), PlanPoint(recipe.targetMaxMs ?: recipe.targetMinMs ?: 30_000, recipe.targetYieldGrams))
}
