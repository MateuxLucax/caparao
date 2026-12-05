package dev.mateux.caparao.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.brew.BrewViewModel
import dev.mateux.caparao.ui.brews.BrewDetailViewModel
import dev.mateux.caparao.ui.brews.BrewRatingViewModel
import dev.mateux.caparao.ui.brews.BrewSuggestionViewModel
import dev.mateux.caparao.ui.coffees.BagForm
import dev.mateux.caparao.ui.coffees.CoffeeAdjustmentViewModel
import dev.mateux.caparao.ui.coffees.CoffeeBagDetailViewModel
import dev.mateux.caparao.ui.coffees.CoffeeEditorViewModel
import dev.mateux.caparao.ui.recipes.RecipeEditorViewModel

class AppViewModels(
    val factory: ViewModelProvider.Factory,
    val brew: (BrewMode) -> BrewViewModel,
    val brewDetail: (String) -> BrewDetailViewModel,
    val brewRating: (String) -> BrewRatingViewModel,
    val brewSuggestion: (String) -> BrewSuggestionViewModel,
    val coffeeBag: (String) -> CoffeeBagDetailViewModel,
    val coffeeEditor: (SavedStateHandle, BagForm) -> CoffeeEditorViewModel,
    val coffeeAdjustment: (CoffeeAdjustmentViewModel.Target) -> CoffeeAdjustmentViewModel,
    val recipeEditor: (RecipeEditorViewModel.Target) -> RecipeEditorViewModel,
    val watchBrew: (BrewViewModel) -> AutoCloseable = { AutoCloseable {} },
)
