package dev.mateux.caparao.ui.coffees

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.Recipe
import kotlinx.coroutines.flow.combine
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.data.local.CoffeeUseEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

data class RecipeAdjustment(val recipe: Recipe, val adjustment: BagRecipeAdjustment?)

val BagRecipeAdjustment.overrides: Boolean get() = grind != null || waterTempCelsius != null || doseGrams != null || tuned

class CoffeeBagDetailViewModel(
    private val id: String,
    private val bags: CoffeeBagRepository,
    brews: BrewRepository,
    recipes: RecipeRepository,
    private val adjustments: BagRecipeAdjustmentRepository,
) : ViewModel() {
    val bag: StateFlow<CoffeeBag?> = bags.observe(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val brews: StateFlow<List<Brew>> = brews.forBag(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val useEntries: StateFlow<List<CoffeeUseEntry>> = bags.useEntries(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun logUsed(grams: Int) {
        if (grams !in 1..(bag.value?.leftGrams?.toInt() ?: 0)) return
        viewModelScope.launch { bags.logUsed(id, grams, System.currentTimeMillis()) }
    }

    fun removeUseEntry(entry: CoffeeUseEntry) {
        viewModelScope.launch { bags.removeUseEntry(id, entry.id) }
    }

    fun restoreUseEntry(entry: CoffeeUseEntry) {
        viewModelScope.launch { bags.restoreUseEntry(id, entry) }
    }

    val recipeAdjustments: StateFlow<List<RecipeAdjustment>> =
        combine(brews.forBag(id), recipes.recipes, adjustments.forBag(id)) { brewed, all, adjusted ->
            (brewed.mapNotNull { it.recipeId } + adjusted.map { it.recipeId }).distinct().mapNotNull { recipeId ->
                all.firstOrNull { it.id == recipeId }?.let { recipe ->
                    RecipeAdjustment(recipe, adjusted.firstOrNull { it.recipeId == recipeId }?.takeIf { it.overrides })
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setFinished(finished: Boolean) {
        val current = bag.value ?: return
        viewModelScope.launch { bags.save(current.copy(finished = finished)) }
    }

    suspend fun copiedAdjustmentCount() = adjustments.forBag(id).first().count {
        it.grind != null || it.waterTempCelsius != null || it.doseGrams != null
    }

    fun delete() {
        viewModelScope.launch { bags.delete(id) }
    }
}
