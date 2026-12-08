package dev.mateux.caparao.ui.brews

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.NotesForm
import dev.mateux.caparao.model.BrewSample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrewDetailUiState(
    val brew: Brew? = null,
    val samples: List<BrewSample> = emptyList(),
    val loading: Boolean = true,
    val notes: NotesForm? = null,
    val bags: List<CoffeeBag> = emptyList(),
    val recipe: Recipe? = null,
)

class BrewDetailViewModel(
    private val id: String,
    private val repository: BrewRepository,
    private val onEdited: (String) -> Unit = {},
    private val coffeeBags: CoffeeBagRepository? = null,
    private val onBrewDeleted: suspend (String) -> Unit = {},
    private val recipes: RecipeRepository? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(BrewDetailUiState())
    val uiState: StateFlow<BrewDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val samples = repository.samples(id)
            repository.observe(id)
                .collect { brew ->
                    val recipe = brew?.recipeId?.let { recipes?.get(it) }
                    _uiState.update { it.copy(brew = brew, samples = samples, loading = false, recipe = recipe) }
                }
        }
    }

    fun editNotes() {
        val brew = _uiState.value.brew ?: return
        viewModelScope.launch {
            val bags = coffeeBags?.bags?.first()?.filterNot(CoffeeBag::finished).orEmpty()
            _uiState.update { it.copy(notes = NotesForm.of(brew), bags = bags) }
        }
    }

    fun changeNotes(form: NotesForm) = _uiState.update { if (it.notes == null) it else it.copy(notes = form) }

    fun cancelNotes() = _uiState.update { it.copy(notes = null) }

    fun saveNotes() {
        val state = _uiState.value
        val brew = state.brew ?: return
        val form = state.notes?.takeIf { it.valid } ?: return
        val updated = form.applyTo(brew)
        viewModelScope.launch {
            if (updated != brew) {
                repository.updateNotes(updated)
                onEdited(id)
            }
            _uiState.update { it.copy(brew = repository.get(id), notes = null) }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(id)
            onBrewDeleted(id)
            onDeleted()
        }
    }
}
