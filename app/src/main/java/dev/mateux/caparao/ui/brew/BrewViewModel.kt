package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.brew.prepSteps
import dev.mateux.caparao.brew.PrepStep
import android.os.SystemClock
import androidx.compose.animation.core.Easing
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras

import dev.mateux.caparao.brew.BrewPhase
import dev.mateux.caparao.brew.BrewPlan
import dev.mateux.caparao.brew.BrewSummary
import dev.mateux.caparao.brew.doseFitsScale
import dev.mateux.caparao.brew.BrewSession
import dev.mateux.caparao.brew.BrewTweak
import dev.mateux.caparao.brew.bagRecipeAdjustment
import dev.mateux.caparao.brew.FilterConfig
import dev.mateux.caparao.brew.ScaleCommand
import dev.mateux.caparao.brew.StepEvent
import dev.mateux.caparao.brew.TimedReading
import dev.mateux.caparao.data.diagnostics.DiagnosticBrewPhase
import dev.mateux.caparao.data.diagnostics.DiagnosticEvent
import dev.mateux.caparao.data.diagnostics.Diagnostics
import dev.mateux.caparao.data.diagnostics.NoDiagnostics
import dev.mateux.caparao.data.diagnostics.recordBrewPhase
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.BagRecipeAdjustmentReason
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.watch.WatchBrewState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * One brew in [mode]: the dose, then readings fed to the mode's [BrewSession], which decides when it starts and ends
 * and asks for tares; the result is saved as soon as it ends (#90).
 */
class BrewViewModel(
    private val mode: BrewMode,
    private val scale: ScaleSource,
    private val repository: BrewRepository,
    private val settings: SettingsStore,
    private val recipes: RecipeRepository,
    /** Monotonic, for the detector. */
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    /** Epoch, for the saved start time. */
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    /** Called once a brew is in the database (UploadScheduler.brewSaved). */
    private val onSaved: (String) -> Unit = {},
    /** Called when the Saved screen turns this brew's reminder on or off (#465). */
    private val onReminderChanged: (String, Boolean) -> Unit = { _, _ -> },
    /** Called when a saved brew is discarded, to cancel its upload and local rating reminder. */
    private val onDiscarded: suspend (String) -> Unit = {},
    /** Optional local diagnostic sink; it stores only fixed lifecycle and detector events. */
    private val diagnostics: Diagnostics = NoDiagnostics,
    /** Whether the system animates (ValueAnimator.areAnimatorsEnabled); with it off, the timer jumps to the saved time. */
    private val animations: () -> Boolean = { true },
    /** The coffee bags to pick from before weighing and on the summary (#291); null leaves the coffee step out. */
    private val coffeeBags: CoffeeBagRepository? = null,
    /** What each coffee changes in a recipe (#463); null brews every bag as the recipe says. */
    private val adjustments: BagRecipeAdjustmentRepository? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(BrewUiState(mode, prepSteps = shownPrepSteps()))
    val uiState: StateFlow<BrewUiState> = _uiState.asStateFlow()

    private val _alerts = MutableSharedFlow<GuideAlert>(extraBufferCapacity = 16)

    /** The guide's moments worth a vibration or a tone, with what Settings allows; the screen plays them. */
    val alerts: SharedFlow<GuideAlert> = _alerts.asSharedFlow()

    private val _watchAlerts = MutableSharedFlow<StepEvent>(extraBufferCapacity = 16)

    /** The guide moments the watch should vibrate for; AppContainer connects them to the watch link. */
    val watchAlerts: SharedFlow<StepEvent> = _watchAlerts.asSharedFlow()

    /** What the watch mirrors: the session's live run or the pre-brew flag, never the screen's state (#389). */
    val watchBrew: StateFlow<WatchBrewState?> =
        _uiState.map { it.toWatchBrew() }.stateIn(viewModelScope, SharingStarted.Eagerly, _uiState.value.toWatchBrew())

    /** Whether Settings lets the phone vibrate for the guide; the guide's alerts and the beans buzz both follow it. */
    val phoneVibrates: Boolean get() = settings.guideVibration && settings.guideVibrationOn.phone

    /** The Saved screen's local reminder preference; the notification is handled separately (#465). */
    val remindToRate: Boolean get() = settings.remindToRate

    fun setRemindToRate(enabled: Boolean) {
        settings.remindToRate = enabled
        _uiState.value.saved?.let { onReminderChanged(it.id, enabled) }
    }

    val ratingNotificationsPermissionAsked: Boolean get() = settings.ratingNotificationsPermissionAsked

    fun markRatingNotificationsPermissionAsked() {
        settings.ratingNotificationsPermissionAsked = true
    }

    /** Counts the steep on the phone's clock while the scale is gone (#221). */
    private var steepClockJob: Job? = null
    /** Counts the seconds without a scale before the brew starts; the screen keeps listening (#182). */
    private var scaleWatchJob: Job? = null

    private var job: Job? = null
    /** The timer rolling back to the saved time, before the summary opens (#197). */
    private var rollJob: Job? = null
    private var session: BrewSession? = null
    private val filterConfig = FilterConfig()
    private var brewPlan = BrewPlan.create(mode, null, settings.lastDose(mode), settings.targetRatio(mode), settings.lastSteepMs())

    /** Whether the recipe was chosen for this brew, by the user or by preselecting the last one. */
    private var recipeChosen = false
    /** The user picked a coffee on the coffee step, so going back to Dose and on keeps that pick (#291). */
    private var coffeeBagChosen = false
    /** The plan as the Dose step left it, before a coffee's adjustment; the coffee step builds this brew's plan from it. */
    private var basePlan: BrewPlan? = null
    private var adjustmentsJob: Job? = null
    private var bagAdjustments: Map<String, BagRecipeAdjustment> = emptyMap()
    /**
     * What this brew changed on its preparation screens (#568). Kept apart from [brewPlan], which stays as the dose,
     * coffee and recipe left it, so a plan rebuilt by an adjustment edit or a recipe update keeps these changes.
     */
    private var tweak = BrewTweak()
    /** The changes the save question was last answered for; the same ones are not asked about again. */
    private var tweakAnswered: BrewTweak? = null
    /** The dose chosen on the preparation step; the brew uses what the beans weighed, the coffee keeps this one. */
    private var chosenDose: Double? = null
    private var lastDiagnosticPhase: BrewPhase? = null

    /** The brew screen opened: start from the dose, listening to the scale. Does nothing while a brew is open. */
    fun begin() {
        if (job?.isActive == true) return
        reset()
        diagnostics.event(DiagnosticEvent.BrewScreenOpened)
        watchScale()
        job = viewModelScope.launch {
            launch { scale.readings.collect(::onReading) }
            launch { recipes.recipes.collect { all -> onRecipes(all.filter { it.mode == mode }) } }
            coffeeBags?.let { bags -> launch { bags.bags.collect { all -> _uiState.update { it.copy(bags = all.filterNot(CoffeeBag::finished)) } } } }
            scale.state.collect(::onScaleState)
        }
    }

    /** The screen closed: stop listening; the next [begin] starts over. */
    fun end() {
        diagnostics.event(DiagnosticEvent.BrewScreenClosed)
        job?.cancel()
        job = null
        reset()
    }

    /** On the dose step: follow [recipe], or none for a free brew. Its dose fills the dose field. */
    fun selectRecipe(recipe: Recipe?) {
        val state = _uiState.value
        if (state.step != BrewStep.DOSE) return
        if (brewPlan.editedForThisBrew && state.recipe?.id == recipe?.id) {
            settings.setLastRecipeId(mode, recipe?.id ?: SettingsStore.FREE_BREW)
            return
        }
        recipeChosen = true
        settings.setLastRecipeId(mode, recipe?.id ?: SettingsStore.FREE_BREW)
        apply(recipe)
    }

    /** Change this brew's water target in ml/g; recipe pours scale while their times and ratio stay fixed. */
    fun setFilterRecipeWater(grams: Double) {
        val state = _uiState.value
        if (state.step != BrewStep.DOSE || state.recipe == null) return
        val next = brewPlan.withWater(grams) ?: return
        usePlan(next)
    }

    /** Change this brew's dose while keeping its recipe ratio. */
    fun setFilterRecipeDose(grams: Double) {
        if (grams !in BrewLimits.DOSE_GRAMS) return
        setFilterRecipeWater(grams * _uiState.value.targetRatio)
    }

    /** On the dose step: brew at 1:[ratio]. A free brew remembers it for next time. */
    fun setRatio(ratio: Double) {
        if (_uiState.value.step != BrewStep.DOSE) return
        val clamped = ratio.coerceIn(BrewLimits.RATIO.start, BrewLimits.RATIO.endInclusive)
        if (_uiState.value.recipe == null) settings.setTargetRatio(mode, clamped)
        usePlan(brewPlan.withRatio(clamped))
    }

    /** On the dose step of a free French press: how long to steep; the next free one starts from it (#218). */
    fun setSteep(ms: Long) {
        val state = _uiState.value
        if (state.step != BrewStep.DOSE || mode != BrewMode.FRENCH_PRESS || state.recipe != null || ms !in BrewLimits.STEEP_MS) return
        settings.setLastSteepMs(ms)
        usePlan(brewPlan.withSteep(ms))
    }

    /** On the dose step: the dose to weigh, typed or from the water. */
    fun planDose(grams: Double) {
        if (_uiState.value.step != BrewStep.DOSE || grams <= 0) return
        usePlan(brewPlan.withDose(grams))
    }

    /**
     * From the dose to the coffee, when there are open bags (#291); otherwise straight to weighing the beans. The coffee
     * step opens with the bag last used selected.
     */
    fun weigh() {
        val state = _uiState.value
        if (state.step != BrewStep.DOSE || state.dose == null) return
        if (state.bags.isEmpty()) {
            beginWeighing()
            return
        }
        basePlan = brewPlan
        // Back from the coffee keeps the pick: the last bag used is only the first suggestion.
        _uiState.update {
            it.copy(
                step = BrewStep.COFFEE,
                bagId = if (coffeeBagChosen) it.bagId else (lastUsedBag(it.bags) ?: it.bags.first()).id,
                // A previous recipe's adjustment no longer applies until the watch re-emits for this one (#463 review).
                adjustment = null,
                adjustedBagIds = emptySet(),
            )
        }
        watchAdjustments()
    }

    /** Follows the open bags' adjustments for the chosen recipe while the coffee is picked, so an edit shows at once. */
    private fun watchAdjustments() {
        adjustmentsJob?.cancel()
        val state = _uiState.value
        val recipeId = brewPlan.recipe?.id
        if (adjustments == null || recipeId == null || mode == BrewMode.FRENCH_PRESS || state.bags.isEmpty()) {
            bagAdjustments = emptyMap()
            _uiState.update { it.copy(adjustedBagIds = emptySet(), adjustment = null) }
            return
        }
        val bagIds = state.bags.map { it.id }
        adjustmentsJob = viewModelScope.launch {
            combine(bagIds.map { adjustments.forBag(it) }) { perBag ->
                perBag.flatMap { it.toList() }
                    .filter { it.recipeId == recipeId && (it.grind != null || it.waterTempCelsius != null || it.doseGrams != null) }
                    .associateBy { it.bagId }
            }.collect { found ->
                bagAdjustments = found
                val current = _uiState.value
                val adjustment = found[current.bagId]
                // "Use the recipe" keeps the recipe even when the coffee's adjustment is saved during the brew (#568).
                if (current.step == BrewStep.PREPARE_PORTAFILTER && !current.followRecipe && current.activeAdjustment != adjustment) {
                    val plan = (basePlan ?: brewPlan).withAdjustment(adjustment)
                    // The weighed dose stays unless the adjustment's dose is what changed.
                    val weighed = current.dose?.takeIf { adjustment?.doseGrams == current.activeAdjustment?.doseGrams }
                    usePlan(weighed?.let(plan::withDose) ?: plan)
                }
                _uiState.update { it.copy(adjustedBagIds = found.keys, adjustment = adjustment) }
            }
        }
    }

    /** On the coffee step: brew this once as the recipe says, or with the coffee's adjustment again. */
    fun setFollowRecipe(follow: Boolean) {
        if (_uiState.value.step != BrewStep.COFFEE) return
        _uiState.update { it.copy(followRecipe = follow) }
    }

    /** On the coffee step: the bag this brew uses, or null for No bag. */
    fun selectBag(bagId: String?) {
        val state = _uiState.value
        if (state.step != BrewStep.COFFEE || bagId != null && state.bags.none { it.id == bagId }) return
        coffeeBagChosen = true
        _uiState.update { it.copy(bagId = bagId, adjustment = bagAdjustments[bagId], followRecipe = false) }
    }

    /** From the coffee to weighing the beans. */
    fun continueToBeans() {
        val state = _uiState.value
        if (state.step != BrewStep.COFFEE) return
        // The one place the plan takes the coffee's adjustment; the session is created from the plan as before.
        val base = basePlan ?: brewPlan
        val active = state.activeAdjustment
        usePlan(base.withAdjustment(active))
        _uiState.update { it.copy(adjustedDose = active?.doseGrams != null && brewPlan.doseGrams == active.doseGrams) }
        beginWeighing()
    }

    /**
     * Tares, so a container already on the scale isn't counted. Without the scale the step waits and the weighing opens by
     * itself once it connects (#182).
     */
    private fun beginWeighing() {
        val state = _uiState.value
        if ((state.step != BrewStep.DOSE && state.step != BrewStep.COFFEE) || state.dose == null) return
        if (!state.connected) {
            _uiState.update { it.copy(waitingForScale = true) }
            return
        }
        _uiState.update { it.copy(step = BrewStep.WEIGH, waitingForScale = false) }
        scale.tare()
    }

    /** The connection waited too long: ask the scale to try once more, and keep waiting for it (#182). */
    fun retryScale() {
        _uiState.update { it.copy(scaleTimedOut = false) }
        scale.stop()
        scale.start()
        watchScale()
    }

    /** Zero the scale, to weigh the beans without the container. */
    fun tare() = scale.tare()

    /** The dose was weighed: keep it and move espresso, filter or French press to preparation. */
    fun setDose(grams: Double) {
        if (_uiState.value.step != BrewStep.DOSE && _uiState.value.step != BrewStep.WEIGH) return
        if (_uiState.value.recipe == null) settings.setLastDose(mode, grams)
        brewPlan = brewPlan.withDose(grams)
        // A new weighing is the dose; a dose changed on the preparation screens before it no longer applies.
        tweak = tweak.copy(doseGrams = null)
        chosenDose = null
        if (mode == BrewMode.ESPRESSO || mode == BrewMode.FILTER || mode == BrewMode.FRENCH_PRESS) {
            usePlan(brewPlan)
            // Settings may have changed since the brew opened: each preparation walks the steps on now (#571).
            _uiState.update { it.copy(step = BrewStep.PREPARE_PORTAFILTER, dose = grams, prepSteps = shownPrepSteps()) }
            showPrep(0)
            return
        }
        armDetector(grams)
    }

    /** Next on a preparation screen (#567): the following one; the last screen arms with [ready] instead. */
    fun nextPrep() {
        val state = _uiState.value
        if (state.step != BrewStep.PREPARE_PORTAFILTER || state.prepIndex >= state.prepSteps.lastIndex || state.trimTo != null) return
        if (askToSave(state)) return
        showPrep(state.prepIndex + 1)
    }

    /** On the preparation step: the grinder number for this brew, typed or stepped (#568). */
    fun setGrind(value: Int) {
        if (_uiState.value.step != BrewStep.PREPARE_PORTAFILTER || brewPlan.recipe == null) return
        val grind = value.coerceIn(BrewLimits.GRIND)
        tweak = tweak.copy(grind = grind.takeIf { it != brewPlan.brewRecipe?.grind })
        usePlan(brewPlan)
    }

    /** One grinder number finer or coarser; a recipe without a number starts at 1. */
    fun stepGrind(by: Int) = setGrind((_uiState.value.recipe?.grind ?: 0) + by)

    /** One degree hotter or cooler for this brew; a recipe without a temperature has none to change. */
    fun stepTemp(by: Int) {
        if (_uiState.value.step != BrewStep.PREPARE_PORTAFILTER) return
        val current = _uiState.value.recipe?.waterTempCelsius ?: return
        val temp = (current + by).coerceIn(BrewLimits.TEMPERATURE_CELSIUS)
        tweak = tweak.copy(waterTempCelsius = temp.takeIf { it != brewPlan.brewRecipe?.waterTempCelsius })
        usePlan(brewPlan)
    }

    /**
     * A new dose for this brew, chosen on the preparation step (#568): the beans go back on the scale until they weigh
     * it, and [confirmDose] keeps it.
     */
    fun changeDose(grams: Double) {
        val state = _uiState.value
        if (state.step != BrewStep.PREPARE_PORTAFILTER || !doseFits(grams) || grams == state.dose) return
        // The trim moves the weight on the scale: the rinse counts again from where it ends.
        _uiState.update { it.copy(trimTo = grams, rinseFromGrams = null) }
    }

    /**
     * The beans were brought to the new dose and weigh [weighed], as the beans step keeps what the scale read: brew with
     * that. Saving to the coffee keeps the dose that was chosen. Nothing tares on its own here (#202).
     */
    fun confirmDose(weighed: Double) {
        val state = _uiState.value
        val chosen = state.trimTo ?: return
        if (state.step != BrewStep.PREPARE_PORTAFILTER || !doseFits(weighed)) return
        if (state.recipe == null) settings.setLastDose(mode, weighed)
        chosenDose = chosen
        tweak = tweak.copy(doseGrams = weighed)
        usePlan(brewPlan)
        _uiState.update { it.copy(trimTo = null, adjustedDose = it.activeAdjustment?.doseGrams == chosen).withRinseBaseline() }
    }

    private fun doseFits(grams: Double): Boolean = doseFitsScale(mode, grams, _uiState.value.targetRatio)

    /** Back from the new dose: the dose stays as it was. */
    fun cancelDose() = _uiState.update { it.copy(trimTo = null).withRinseBaseline() }

    /**
     * The answer to "Save to the coffee's adjustment?": [save] stores this brew's changes for the bag as a change by
     * hand; either way the brew keeps them and goes on to the next screen, or arms on the last.
     */
    fun answerSave(save: Boolean) {
        val state = _uiState.value
        if (state.savePrompt == null) return
        tweakAnswered = tweak
        _uiState.update { it.copy(savePrompt = null) }
        if (save) storeTweak(state)
        if (state.prepIndex >= state.prepSteps.lastIndex) ready() else nextPrep()
    }

    /** The question was dismissed without an answer: stay on this screen; Next asks again. */
    fun dismissSave() = _uiState.update { it.copy(savePrompt = null) }

    /** Shows the save question when this brew changed what the coffee brews with; true while it is open. */
    private fun askToSave(state: BrewUiState): Boolean {
        val prompt = pendingSave(state) ?: return false
        _uiState.update { it.copy(savePrompt = prompt) }
        return true
    }

    /**
     * What would change in the coffee's adjustment: only with a bag and a recipe, never for French press, and only for
     * changes not answered yet. Compared with what the brew started from, the adjustment in use or the recipe.
     */
    private fun pendingSave(state: BrewUiState): SavePrompt? {
        if (adjustments == null || mode == BrewMode.FRENCH_PRESS || state.bagId == null || tweak.isEmpty || tweak == tweakAnswered) return null
        val recipe = brewPlan.recipe ?: return null
        val base = state.activeAdjustment
        val fromGrind = base?.grind ?: recipe.grind
        val fromTemp = base?.waterTempCelsius ?: recipe.waterTempCelsius
        val fromDose = base?.doseGrams ?: recipe.doseGrams
        return SavePrompt(
            grind = tweak.grind?.takeIf { it != fromGrind }?.let { SavePrompt.Change(fromGrind, it) },
            temp = tweak.waterTempCelsius?.takeIf { it != fromTemp }?.let { SavePrompt.Change(fromTemp, it) },
            dose = chosenDose?.takeIf { tweak.doseGrams != null && it != fromDose }?.let { SavePrompt.Change(fromDose, it) },
        ).takeIf { it.grind != null || it.temp != null || it.dose != null }
    }

    /** Stores the changes over the bag's saved adjustment, even one this brew left out with "Use the recipe". */
    private fun storeTweak(state: BrewUiState) {
        val repository = adjustments ?: return
        val recipe = brewPlan.recipe ?: return
        val bagId = state.bagId ?: return
        val stored = state.adjustment
        val adjustment = bagRecipeAdjustment(
            bagId,
            recipe,
            grind = tweak.grind ?: stored?.grind ?: recipe.grind,
            waterTempCelsius = tweak.waterTempCelsius ?: stored?.waterTempCelsius ?: recipe.waterTempCelsius,
            doseGrams = chosenDose?.takeIf { tweak.doseGrams != null } ?: stored?.doseGrams ?: recipe.doseGrams,
            // A value changed by hand is no longer the tuned one.
            tuned = false,
        )
        viewModelScope.launch { repository.save(adjustment, wallClock(), BagRecipeAdjustmentReason.MANUAL) }
    }

    /** On the rinse screen: 10 g more or less water on the paper, for this brew only (#569). */
    fun stepRinseTarget(by: Int) {
        if (_uiState.value.step != BrewStep.PREPARE_PORTAFILTER) return
        _uiState.update { it.copy(rinseTargetGrams = (it.rinseTargetGrams + by * RINSE_STEP_GRAMS).coerceIn(RINSE_GRAMS)) }
    }

    /** The mode's preparation screens without those turned off in Settings (#571). */
    private fun shownPrepSteps(): List<PrepStep> = prepSteps(mode, settings.hiddenPrepSteps(mode))

    /**
     * Shows preparation screen [index]. Opening the rinse takes the weight on the scale as where its water counts from,
     * whichever way it is reached; any other screen lets it go (#569).
     */
    private fun showPrep(index: Int) = _uiState.update {
        it.copy(prepIndex = index.coerceIn(0, it.prepSteps.lastIndex.coerceAtLeast(0))).withRinseBaseline()
    }

    /**
     * Where the rinse's water counts from: the weight on the scale while the rinse is shown with the scale connected and
     * no new dose being weighed; otherwise none, and the next reading on the rinse sets it (#569).
     */
    private fun BrewUiState.withRinseBaseline(): BrewUiState {
        val onRinse = step == BrewStep.PREPARE_PORTAFILTER && trimTo == null && prepSteps.getOrNull(prepIndex) == PrepStep.RINSE
        return copy(rinseFromGrams = weightGrams.takeIf { onRinse && connected })
    }

    /**
     * Back one step before Live: Beans to Coffee (or to Dose without open bags), Coffee to Dose, Prepare to Beans (#185,
     * #291). The coffee picked and the checklist marks stay, and going forward again tares on Ready as before. Other
     * steps do nothing here; the screen closes the brew for them. Inside a preparation made of screens, Back walks
     * those first (#567).
     */
    fun backOneStep() {
        val state = _uiState.value
        if (state.step == BrewStep.PREPARE_PORTAFILTER && state.trimTo != null) {
            cancelDose()
            return
        }
        if (state.step == BrewStep.PREPARE_PORTAFILTER && state.prepIndex > 0) {
            showPrep(state.prepIndex - 1)
            return
        }
        val previous = when (state.step) {
            BrewStep.WEIGH -> if (state.bags.isEmpty()) BrewStep.DOSE else BrewStep.COFFEE
            BrewStep.COFFEE -> BrewStep.DOSE
            BrewStep.PREPARE_PORTAFILTER -> BrewStep.WEIGH
            else -> return
        }
        // Before the beans the plan is the Dose step's again; the coffee step applies the adjustment on the way forward.
        // The coffee or the recipe may change there too, so this brew's own changes start over (#568).
        if (state.step == BrewStep.WEIGH || state.step == BrewStep.COFFEE) {
            clearTweak()
            usePlan(basePlan ?: brewPlan)
        }
        if (previous == BrewStep.DOSE) {
            adjustmentsJob?.cancel()
            basePlan = null
        }
        // A wait for the scale belongs to the step it was waiting on.
        _uiState.update { it.copy(step = previous, waitingForScale = false, adjustedDose = if (previous == BrewStep.WEIGH) it.adjustedDose else false) }
    }

    /**
     * Back in Live (#287): drops the brew in progress and what was recorded, and returns to Prepare with the checklist
     * marks and the chosen recipe kept, on its last screen (#567). Nothing is saved or uploaded; the next Ready starts a
     * fresh brew.
     */
    fun restart() {
        if (_uiState.value.step != BrewStep.LIVE) return
        if (session?.phase == BrewPhase.BREWING || session?.phase == BrewPhase.PAUSED) {
            diagnostics.event(DiagnosticEvent.BrewInterrupted)
        }
        clearRun()
        _uiState.update {
            it.copy(
                step = BrewStep.PREPARE_PORTAFILTER,
                prepIndex = it.prepSteps.lastIndex.coerceAtLeast(0),
                rinseFromGrams = null,
                trimTo = null,
                savePrompt = null,
                phase = BrewPhase.WAITING_FOR_CUP,
                tareTimedOut = false,
                weightGrams = scale.reading.value?.weightGrams ?: 0.0,
                flowGramsPerSecond = 0.0,
                elapsedMs = 0,
                pauseRemainingMs = null,
                guide = null,
                freeSteps = emptyList(),
            )
                .clearSessionMarkers()
        }
        watchScale()
    }

    /** Ready on the preparation step: arm detection from the current scale weight. */
    fun ready() {
        val state = _uiState.value
        if (state.step != BrewStep.PREPARE_PORTAFILTER || state.trimTo != null) return
        val dose = state.dose ?: return
        // The question comes before arming, so the baseline is the weight once it is answered.
        if (askToSave(state)) return
        armDetector(dose, scale.reading.value)
    }

    private fun armDetector(grams: Double, espressoBaseline: ScaleReading? = null) {
        val state = _uiState.value
        val new = BrewSession(brewPlan.withTweak(tweak).withDose(grams), filterConfig)
        session = new
        scaleWatchJob?.cancel()
        scaleWatchJob = null
        _uiState.update { it.copy(step = BrewStep.LIVE, dose = grams, phase = new.phase) }
        diagnostics.event(DiagnosticEvent.BrewArmed)
        recordDiagnosticPhase(new.phase)
        // Espresso without a reading (Ready after a disconnect) takes the first one as its baseline.
        if (mode == BrewMode.ESPRESSO) {
            new.beginWaitingFromBaseline(espressoBaseline?.let { TimedReading(clock(), it) })
        } else {
            // The filter detector tares on its first reading; feed it the current one instead of waiting for a change.
            scale.reading.value?.let(::onReading)
        }
    }

    /** Espresso: the cup on the scale is already tared, skip waiting for it. */
    fun armNow() {
        val current = session ?: return
        val before = current.phase
        current.armNow(clock())?.also(::send)
        current.phaseEvents(before, current.phase).forEach(::alert)
        _uiState.update { it.copy(phase = current.phase) }
    }

    /** Taring timed out: asks for the tare once more. Does nothing outside the tare or while the scale is disconnected. */
    fun retryTare() {
        val current = session ?: return
        if (current.phase != BrewPhase.TARING || !_uiState.value.connected) return
        send(current.retryTare(clock()))
        _uiState.update { it.copy(tareTimedOut = false) }
    }

    /** Stop (espresso) or Done (filter); before the brew started, nothing is saved. */
    fun stop() = endBrew(DiagnosticEvent.BrewStopRequested)

    /** Ends the brew as Done does, recording [event] as why (a Done tap or a lift past the last pour). */
    private fun endBrew(event: DiagnosticEvent) {
        val current = session ?: return
        if (current.phase == BrewPhase.DONE) return
        diagnostics.event(event)
        current.stop(clock()).forEach(::alert)
        recordDiagnosticPhase(current.phase)
        finish()
    }

    /** Deletes the brew just saved. */
    fun discard() {
        val brew = _uiState.value.saved ?: return
        viewModelScope.launch {
            repository.delete(brew.id)
            onDiscarded(brew.id)
        }
        _uiState.update { it.copy(saved = null) }
    }

    private fun onReading(reading: ScaleReading) {
        val current = session
        if (current == null || current.phase == BrewPhase.DONE) {
            _uiState.update { state ->
                state.copy(weightGrams = reading.weightGrams).let { if (it.rinseFromGrams == null) it.withRinseBaseline() else it }
            }
            return
        }
        val state = current.onReading(TimedReading(clock(), reading))
        if (state.returnedToPreparation) {
            returnToPreparation(reading)
            return
        }
        state.command?.let(::send)
        // A lift once the water is past the last pour ends the brew at the lift, as Done would; before it, the brew pauses.
        if (state.filterLiftEndsBrew) {
            endBrew(DiagnosticEvent.BrewLiftEnded)
            return
        }
        recordDiagnosticPhase(state.phase)
        state.guideEvents.forEach(::alert)
        _uiState.update { it.withSessionState(state, current.guideSteps) }
        if (state.phase == BrewPhase.DONE) {
            finish()
        }
    }

    /** The filter or French press setup was lifted before the first water: let the user put it back without losing checklist marks. */
    private fun returnToPreparation(reading: ScaleReading) {
        session?.clearRun()
        session = null
        _uiState.update {
            it.copy(
                step = BrewStep.PREPARE_PORTAFILTER,
                phase = BrewPhase.WAITING_FOR_CUP,
                tareTimedOut = false,
                weightGrams = reading.weightGrams,
                flowGramsPerSecond = 0.0,
                elapsedMs = 0,
                guide = null,
            )
        }
        // Back on the last screen, where Ready is; never on the rinse (#569).
        showPrep(_uiState.value.prepSteps.lastIndex)
    }

    private fun onRecipes(list: List<Recipe>) {
        val state = _uiState.value
        // Before the brew, an edit elsewhere updates the chosen one; once it runs, the brew keeps what it started with.
        val savedRecipe = brewPlan.recipe?.let { chosen -> list.find { it.id == chosen.id } }
        if (savedRecipe != null) brewPlan = brewPlan.withSavedRecipe(savedRecipe, beforeBrew = state.step == BrewStep.DOSE)
        _uiState.update { it.copy(recipes = list) }
        usePlan(brewPlan)
        if (recipeChosen || state.step != BrewStep.DOSE) return
        recipeChosen = true
        usePlan(BrewPlan.preselected(mode, list, settings.lastRecipeId(mode), settings.lastDose(mode), settings.targetRatio(mode), settings.lastSteepMs()))
    }

    private fun apply(recipe: Recipe?) {
        usePlan(brewPlan.withRecipe(recipe, settings.lastDose(mode), settings.targetRatio(mode), settings.lastSteepMs()))
    }

    /** Brews with [plan] and shows it with this brew's own changes on top. */
    private fun usePlan(plan: BrewPlan) {
        brewPlan = plan
        val shown = plan.withTweak(tweak)
        _uiState.update {
            it.copy(
                recipe = shown.brewRecipe,
                dose = shown.doseGrams,
                targetRatio = shown.targetRatio,
                steepMs = shown.steepMs,
                tweak = tweak,
            )
        }
    }

    private fun clearTweak() {
        tweak = BrewTweak()
        chosenDose = null
        tweakAnswered = null
        _uiState.update { it.copy(tweak = tweak, trimTo = null, savePrompt = null) }
    }

    private fun onScaleState(state: ScaleState) {
        // A lost scale loses where the rinse counted from; the first reading back counts again (#569).
        _uiState.update { it.copy(connected = state is ScaleState.Connected).let { s -> if (s.connected) s else s.copy(rinseFromGrams = null) } }
        if (state is ScaleState.Connected) {
            scaleWatchJob?.cancel()
            scaleWatchJob = null
            _uiState.update { it.copy(scaleTimedOut = false) }
            // The dose that was waiting goes on to the weighing without another tap (#182).
            if (_uiState.value.waitingForScale) beginWeighing()
        } else if (scaleWatchJob == null) {
            // A flapping connection keeps the same ten seconds; only a fresh wait starts a new count.
            watchScale()
        }
        val current = session ?: return
        if (state is ScaleState.Connected) steepClockJob?.cancel()
        if (state is ScaleState.Failed) {
            current.onScaleLost(clock())
            if (current.phase == BrewPhase.BREWING) {
                keepSteepRunning()
            } else if (current.phase == BrewPhase.DONE && current.result?.interrupted == true) {
                diagnostics.event(DiagnosticEvent.BrewInterrupted)
                recordDiagnosticPhase(current.phase)
                finish()
            }
        }
    }

    /**
     * Before the brew the screen keeps listening: ten seconds without a connection and the step admits the scale
     * wasn't found, with Retry, while a scale that arrives later still goes on by itself (#182).
     */
    private fun watchScale() {
        scaleWatchJob?.cancel()
        scaleWatchJob = null
        val state = _uiState.value
        if (state.connected || state.step == BrewStep.LIVE || state.step == BrewStep.SUMMARY) return
        scaleWatchJob = viewModelScope.launch {
            delay(SCALE_WAIT_TIMEOUT_MS)
            if (!_uiState.value.connected) _uiState.update { it.copy(scaleTimedOut = true) }
        }
    }

    private fun alert(event: StepEvent) {
        val target = settings.guideVibrationOn
        val vibrate = phoneVibrates
        val sound = settings.guideSound
        if (settings.guideVibration && target.watch) _watchAlerts.tryEmit(event)
        if (vibrate || sound) _alerts.tryEmit(GuideAlert(event, vibrate, sound))
    }

    /**
     * The French press steep needs no scale: when the connection drops after the first water, the guide goes on
     * counting on the phone's clock until Done (#221). Reading-driven code resumes when the scale returns.
     */
    private fun keepSteepRunning() {
        val current = session ?: return
        if (current.guideSteps.isEmpty()) return
        steepClockJob?.cancel()
        steepClockJob = viewModelScope.launch {
            while (true) {
                delay(STEEP_CLOCK_MS)
                val state = current.onClock(clock())
                state.guideEvents.forEach(::alert)
                _uiState.update { it.withSessionClock(state) }
            }
        }
    }

    private fun send(command: ScaleCommand) = when (command) {
        ScaleCommand.TARE -> scale.tare()
    }

    private fun finish() {
        val done = session ?: return
        steepClockJob?.cancel()
        val result = done.finish()
        if (result == null) {
            _uiState.update { it.copy(step = BrewStep.SUMMARY, phase = BrewPhase.DONE, saved = null) }
            return
        }
        val detected = result.result
        val summary = result.summary
        diagnostics.event(DiagnosticEvent.BrewResultReady)
        val startedAt = wallClock() - (clock() - detected.startedAtMs)
        val recipe = _uiState.value.recipe
        // The bag picked on the coffee step: its id and name, so the summary and the coffee history agree.
        val bag = _uiState.value.let { state -> state.bags.find { it.id == state.bagId } }
        val brew = summary.toBrew(newId(), mode, startedAt, requireNotNull(_uiState.value.dose), detected.interrupted).copy(
            recipeId = recipe?.id,
            recipeName = recipe?.name,
            coffee = bag?.name,
            bagId = bag?.id,
            grind = recipe?.grind?.toString(),
            waterTempCelsius = recipe?.waterTempCelsius,
        )
        // Keep the live screen until the timer reaches the saved time, with the curve ready for the summary.
        _uiState.update { it.copy(phase = BrewPhase.DONE, saved = brew, curve = summary.curve) }
        openSummary(brew.durationMs)
        viewModelScope.launch {
            repository.save(brew, summary.curve)
            // After the insert, so the upload job always finds the brew.
            onSaved(brew.id)
        }
    }

    /**
     * Rolls the shown time to [savedMs], the time the summary and the saved brew show, then opens the summary. The
     * detector can end an espresso a few seconds after the shown time stopped (#197). Only espresso rolls; filter and
     * French press open the summary at once. With animations off, or when both show the same whole seconds, it opens
     * at once too.
     */
    private fun openSummary(savedMs: Long) {
        val from = _uiState.value.elapsedMs
        if (mode != BrewMode.ESPRESSO || !animations() || from / 1000 == savedMs / 1000) {
            showSummary(savedMs)
            return
        }
        rollJob = viewModelScope.launch {
            repeat(ROLL_FRAMES) { frame ->
                delay(ROLL_MS / ROLL_FRAMES)
                val eased = ROLL_EASING.transform((frame + 1).toFloat() / ROLL_FRAMES)
                _uiState.update { it.copy(elapsedMs = from + ((savedMs - from) * eased).toLong()) }
            }
            showSummary(savedMs)
        }
    }

    private fun showSummary(savedMs: Long) = _uiState.update { it.copy(step = BrewStep.SUMMARY, elapsedMs = savedMs) }

    /** Drops the brew in progress and everything recorded for it; the recipe and dose choices stay until [reset]. */
    private fun clearRun() {
        rollJob?.cancel()
        rollJob = null
        steepClockJob?.cancel()
        steepClockJob = null
        scaleWatchJob?.cancel()
        scaleWatchJob = null
        session?.clearRun()
        session = null
        lastDiagnosticPhase = null
    }

    private fun reset() {
        clearRun()
        recipeChosen = false
        coffeeBagChosen = false
        basePlan = null
        adjustmentsJob?.cancel()
        bagAdjustments = emptyMap()
        tweak = BrewTweak()
        tweakAnswered = null
        chosenDose = null
        brewPlan = BrewPlan.create(mode, null, settings.lastDose(mode), settings.targetRatio(mode), settings.lastSteepMs())
        _uiState.value = BrewUiState(
            mode,
            prepSteps = shownPrepSteps(),
            dose = settings.lastDose(mode),
            targetRatio = settings.targetRatio(mode),
            steepMs = settings.lastSteepMs(),
            connected = scale.state.value is ScaleState.Connected,
            weightGrams = scale.reading.value?.weightGrams ?: 0.0,
        )
    }

    private fun BrewUiState.toWatchBrew() = WatchBrewState(
        beforeBrew = step == BrewStep.DOSE || step == BrewStep.COFFEE,
        mode = mode,
        phase = if (step == BrewStep.SUMMARY || phase == BrewPhase.DONE) BrewPhase.DONE else phase,
        weightGrams = weightGrams,
        flowGramsPerSecond = flowGramsPerSecond,
        elapsedMs = elapsedMs,
        guide = guide,
        steps = steps,
        frenchPressRemoved = frenchPressRemoved,
    )

    /** The open bag a brew used most recently, or null when none has been used. */
    private fun lastUsedBag(bags: List<CoffeeBag>): CoffeeBag? =
        bags.mapNotNull { bag -> bag.lastBrewedAt?.let { bag to it } }.maxByOrNull { it.second }?.first

    private fun recordDiagnosticPhase(phase: BrewPhase) {
        if (phase == lastDiagnosticPhase) return
        lastDiagnosticPhase = phase
        val diagnosticPhase = when (phase) {
            BrewPhase.WAITING_FOR_CUP -> DiagnosticBrewPhase.WAITING_FOR_CUP
            BrewPhase.TARING -> DiagnosticBrewPhase.TARING
            BrewPhase.READY -> DiagnosticBrewPhase.READY
            BrewPhase.BREWING, BrewPhase.PAUSED -> DiagnosticBrewPhase.BREWING
            BrewPhase.DONE -> DiagnosticBrewPhase.DONE
        }
        diagnostics.recordBrewPhase(mode, diagnosticPhase)
    }

    companion object {
        /** One − or + on the rinse target. */
        private const val RINSE_STEP_GRAMS = 10.0

        /** The mode to brew, passed when the ViewModel is created. */
        val MODE = object : CreationExtras.Key<BrewMode> {}

        internal const val FRENCH_PRESS_ALERT_INTERVAL_MS = BrewSession.FRENCH_PRESS_ALERT_INTERVAL_MS

        /** How long a pre-brew step waits for the scale before offering the not-found card (#182). */
        internal const val SCALE_WAIT_TIMEOUT_MS = 10_000L

        private const val STEEP_CLOCK_MS = 250L

        /** The timer rolls back to the saved time over this long, in frames of [ROLL_MS] / [ROLL_FRAMES]. */
        private const val ROLL_MS = 600L
        private const val ROLL_FRAMES = 36
        private val ROLL_EASING: Easing = Motion.EmphasizedDecelerate
    }
}
