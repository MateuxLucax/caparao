package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.brew.StepEvent
import dev.mateux.caparao.data.diagnostics.Diagnostics
import dev.mateux.caparao.data.diagnostics.NoDiagnostics
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.FakeBagRecipeAdjustmentDao
import dev.mateux.caparao.ui.FakeBrewDao
import dev.mateux.caparao.ui.FakeCoffeeBagDao
import dev.mateux.caparao.ui.FakePreferences
import dev.mateux.caparao.ui.FakeRecipeDao
import dev.mateux.caparao.ui.FakeScaleSource
import dev.mateux.caparao.ui.MainDispatcherRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Rule

abstract class BrewViewModelHarness {
    @get:Rule
    val main = MainDispatcherRule()

    val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(null) }
    val dao = FakeBrewDao()
    val bagDao = FakeCoffeeBagDao()
    val bags = CoffeeBagRepository(bagDao)
    val settings = SettingsStore(FakePreferences())
    val recipes = RecipeRepository(FakeRecipeDao())
    val uploads = mutableListOf<String>()
    val watchAlerts = mutableListOf<StepEvent>()

    protected open fun adjustments() = BagRecipeAdjustmentRepository(FakeBagRecipeAdjustmentDao())

    fun viewModel(mode: BrewMode = BrewMode.ESPRESSO, diagnostics: Diagnostics = NoDiagnostics): BrewViewModel {
        val vm = BrewViewModel(
            mode, scale, BrewRepository(dao), settings.brew, settings.guide, settings.ratingReminder, recipes, bags, adjustments(),
            clock = { scale.nowMs }, wallClock = { 1_000_000 + scale.nowMs }, newId = { "brew-1" },
            onSaved = { id -> uploads += "saved $id, stored ${dao.brews.value.any { it.id == id }}" },
            onDiscarded = { id -> uploads += "discarded $id" },
            diagnostics = diagnostics,
        )
        CoroutineScope(Dispatchers.Main).launch { vm.watchAlerts.collect { watchAlerts += it } }
        return vm
    }

    fun begin(vm: BrewViewModel) {
        scale.hold(320.0, 0.2)
        vm.begin()
    }

    fun readyWithCup(vm: BrewViewModel) {
        vm.ready()
        scale.hold(320.0, 0.1)
        scale.hold(0.0, 1.0)
    }

    fun alertsFrom(vm: BrewViewModel): MutableList<GuideAlert> = collectAlerts(vm).first

    fun collectAlerts(vm: BrewViewModel): Pair<MutableList<GuideAlert>, Job> {
        val alerts = mutableListOf<GuideAlert>()
        return alerts to CoroutineScope(Dispatchers.Main).launch { vm.alerts.collect { alerts += it } }
    }

    fun espressoPastFirstDrop(vm: BrewViewModel, yieldTo: Double) {
        vm.begin()
        vm.setDose(18.0)
        vm.ready()
        scale.pour(0.0, 150.0, 0.5)
        scale.hold(150.0, 1.5)
        scale.hold(0.0, 1.0)
        scale.hold(0.0, 3.0)
        scale.pour(0.0, yieldTo, 3.0)
    }

    fun startBrew(vm: BrewViewModel, dose: Double) {
        begin(vm)
        vm.setDose(dose)
        readyWithCup(vm)
    }

    val v60 = Recipe(
        id = "v60", name = "V60", mode = BrewMode.FILTER, method = "V60", doseGrams = 15.0, targetRatio = 16.0,
        grind = 22, waterTempCelsius = 94, createdAt = 0, updatedAt = 0,
    )

    val twoPours = listOf(RecipeStep(StepKind.BLOOM, 40.0, 0), RecipeStep(StepKind.POUR, 100.0, 20_000))

    fun guidedFilter(
        steps: List<RecipeStep>,
        targetMinMs: Long? = null,
        targetMaxMs: Long? = null,
        pours: () -> Unit,
    ): Pair<BrewViewModel, List<GuideAlert>> {
        recipes.run { kotlinx.coroutines.runBlocking { save(v60.copy(steps = steps, targetMinMs = targetMinMs, targetMaxMs = targetMaxMs)) } }
        val vm = viewModel(BrewMode.FILTER)
        begin(vm)
        vm.selectRecipe(v60.copy(steps = steps, targetMinMs = targetMinMs, targetMaxMs = targetMaxMs))
        val (alerts, collecting) = collectAlerts(vm)
        vm.setDose(15.0)
        readyWithCup(vm)
        pours()
        collecting.cancel()
        return vm to alerts
    }
}
