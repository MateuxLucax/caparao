package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.brew.prepSteps
import dev.mateux.caparao.brew.PrepStep
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.brew.BrewPlan
import dev.mateux.caparao.brew.doseFitsScale
import dev.mateux.caparao.brew.BrewSession
import dev.mateux.caparao.brew.BrewDraft
import dev.mateux.caparao.brew.ScaleCommand
import dev.mateux.caparao.brew.StepEvent
import dev.mateux.caparao.brew.TimedReading
import dev.mateux.caparao.data.diagnostics.DiagnosticEvent
import dev.mateux.caparao.data.diagnostics.Diagnostics
import dev.mateux.caparao.data.diagnostics.NoDiagnostics
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.model.BagRecipeAdjustmentReason
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.BrewPrefs
import dev.mateux.caparao.data.local.GuidePrefs
import dev.mateux.caparao.data.local.RatingReminderPrefs
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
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

class BrewViewModel(
    private val mode: BrewMode,
    private val scale: ScaleSource,
    private val repository: BrewRepository,
    private val brewPrefs: BrewPrefs,
    private val guide: GuidePrefs,
    private val ratingReminder: RatingReminderPrefs,
    private val recipes: RecipeRepository,
    private val coffeeBags: CoffeeBagRepository,
    private val adjustments: BagRecipeAdjustmentRepository,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val onSaved: (String) -> Unit = {},
    private val onReminderChanged: (String, Boolean) -> Unit = { _, _ -> },
    private val onDiscarded: suspend (String) -> Unit = {},
    private val diagnostics: Diagnostics = NoDiagnostics,
) : ViewModel() {
    private val _uiState = MutableStateFlow(BrewUiState(mode, prepSteps = shownPrepSteps()))
    val uiState: StateFlow<BrewUiState> = _uiState.asStateFlow()

    private val _alerts = MutableSharedFlow<GuideAlert>(extraBufferCapacity = 16)

    val alerts: SharedFlow<GuideAlert> = _alerts.asSharedFlow()

    private val _watchAlerts = MutableSharedFlow<StepEvent>(extraBufferCapacity = 16)

    val watchAlerts: SharedFlow<StepEvent> = _watchAlerts.asSharedFlow()

    val watchBrew: StateFlow<WatchBrewState?> =
        _uiState.map { it.toWatchBrew() }.stateIn(viewModelScope, SharingStarted.Eagerly, _uiState.value.toWatchBrew())

    val phoneVibrates: Boolean get() = guide.guideVibration && guide.guideVibrationOn.phone

    val remindToRate: Boolean get() = ratingReminder.remindToRate

    fun setRemindToRate(enabled: Boolean) {
        ratingReminder.remindToRate = enabled
        _uiState.value.saved?.let { onReminderChanged(it.id, enabled) }
    }

    val ratingNotificationsPermissionAsked: Boolean get() = ratingReminder.ratingNotificationsPermissionAsked

    fun markRatingNotificationsPermissionAsked() {
        ratingReminder.ratingNotificationsPermissionAsked = true
    }

    private var steepClockJob: Job? = null
    private var scaleWatchJob: Job? = null

    private var job: Job? = null
    private var session: BrewSession? = null
    private val draft = BrewDraft(freshPlan())

    private var recipeChosen = false
    private var coffeeBagChosen = false
    private var adjustmentsJob: Job? = null
    private var lastDiagnosticPhase: BrewPhase? = null

    fun begin() {
        if (job?.isActive == true) return
        reset()
        diagnostics.event(DiagnosticEvent.BrewScreenOpened)
        watchScale()
        job = viewModelScope.launch {
            launch { scale.readings.collect(::onReading) }
            launch { recipes.recipes.collect { all -> onRecipes(all.filter { it.mode == mode }) } }
            launch { coffeeBags.bags.collect { all -> _uiState.update { it.copy(bags = all.filterNot(CoffeeBag::finished)) } } }
            scale.state.collect(::onScaleState)
        }
    }

    fun end() {
        diagnostics.event(DiagnosticEvent.BrewScreenClosed)
        job?.cancel()
        job = null
        reset()
    }

    fun selectRecipe(recipe: Recipe?) {
        val state = _uiState.value
        if (state.step != BrewStep.DOSE) return
        if (draft.plan.editedForThisBrew && state.recipe?.id == recipe?.id) {
            brewPrefs.setLastRecipeId(mode, recipe?.id ?: BrewPrefs.FREE_BREW)
            return
        }
        recipeChosen = true
        brewPrefs.setLastRecipeId(mode, recipe?.id ?: BrewPrefs.FREE_BREW)
        apply(recipe)
    }

    fun setFilterRecipeWater(grams: Double) {
        val state = _uiState.value
        if (state.step != BrewStep.DOSE || state.recipe == null) return
        val next = draft.plan.withWater(grams) ?: return
        usePlan(next)
    }

    fun setFilterRecipeDose(grams: Double) {
        if (grams !in BrewLimits.DOSE_GRAMS) return
        setFilterRecipeWater(grams * _uiState.value.targetRatio)
    }

    fun setRatio(ratio: Double) {
        if (_uiState.value.step != BrewStep.DOSE) return
        val clamped = ratio.coerceIn(BrewLimits.RATIO.start, BrewLimits.RATIO.endInclusive)
        if (_uiState.value.recipe == null) brewPrefs.setTargetRatio(mode, clamped)
        usePlan(draft.plan.withRatio(clamped))
    }

    fun setSteep(ms: Long) {
        val state = _uiState.value
        if (state.step != BrewStep.DOSE || mode != BrewMode.FRENCH_PRESS || state.recipe != null || ms !in BrewLimits.STEEP_MS) return
        brewPrefs.setLastSteepMs(ms)
        usePlan(draft.plan.withSteep(ms))
    }

    fun planDose(grams: Double) {
        if (_uiState.value.step != BrewStep.DOSE || grams <= 0) return
        usePlan(draft.plan.withDose(grams))
    }

    fun weigh() {
        val state = _uiState.value
        if (state.step != BrewStep.DOSE || state.dose == null) return
        if (state.bags.isEmpty()) {
            beginWeighing()
            return
        }
        draft.startCoffee()
        _uiState.update {
            it.copy(
                step = BrewStep.COFFEE,
                bagId = if (coffeeBagChosen) it.bagId else (lastUsedBag(it.bags) ?: it.bags.first()).id,
                adjustment = null,
                adjustedBagIds = emptySet(),
            )
        }
        watchAdjustments()
    }

    private fun watchAdjustments() {
        adjustmentsJob?.cancel()
        val state = _uiState.value
        val recipeId = draft.plan.recipe?.id
        if (recipeId == null || mode == BrewMode.FRENCH_PRESS || state.bags.isEmpty()) {
            draft.bagAdjustments = emptyMap()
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
                draft.bagAdjustments = found
                val current = _uiState.value
                val adjustment = found[current.bagId]
                if (current.step == BrewStep.PREPARE_PORTAFILTER && !current.followRecipe && current.activeAdjustment != adjustment) {
                    val plan = draft.withAdjustment(adjustment)
                    val weighed = current.dose?.takeIf { adjustment?.doseGrams == current.activeAdjustment?.doseGrams }
                    usePlan(weighed?.let(plan::withDose) ?: plan)
                }
                _uiState.update { it.copy(adjustedBagIds = found.keys, adjustment = adjustment) }
            }
        }
    }

    fun setFollowRecipe(follow: Boolean) {
        if (_uiState.value.step != BrewStep.COFFEE) return
        _uiState.update { it.copy(followRecipe = follow) }
    }

    fun selectBag(bagId: String?) {
        val state = _uiState.value
        if (state.step != BrewStep.COFFEE || bagId != null && state.bags.none { it.id == bagId }) return
        coffeeBagChosen = true
        _uiState.update { it.copy(bagId = bagId, adjustment = draft.bagAdjustments[bagId], followRecipe = false) }
    }

    fun continueToBeans() {
        val state = _uiState.value
        if (state.step != BrewStep.COFFEE) return
        val active = state.activeAdjustment
        usePlan(draft.withAdjustment(active))
        _uiState.update { it.copy(adjustedDose = active?.doseGrams != null && draft.plan.doseGrams == active.doseGrams) }
        beginWeighing()
    }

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

    fun retryScale() {
        _uiState.update { it.copy(scaleTimedOut = false) }
        scale.stop()
        scale.start()
        watchScale()
    }

    fun tare() = scale.tare()

    fun setDose(grams: Double) {
        if (_uiState.value.step != BrewStep.DOSE && _uiState.value.step != BrewStep.WEIGH) return
        if (_uiState.value.recipe == null) brewPrefs.setLastDose(mode, grams)
        draft.weighed(grams)
        if (mode == BrewMode.ESPRESSO || mode == BrewMode.FILTER || mode == BrewMode.FRENCH_PRESS) {
            usePlan(draft.plan)
            _uiState.update { it.copy(step = BrewStep.PREPARE_PORTAFILTER, dose = grams, prepSteps = shownPrepSteps()) }
            showPrep(0)
            return
        }
        armDetector(grams)
    }

    fun nextPrep() {
        val state = _uiState.value
        if (state.step != BrewStep.PREPARE_PORTAFILTER || state.prepIndex >= state.prepSteps.lastIndex || state.trimTo != null) return
        if (askToSave(state)) return
        showPrep(state.prepIndex + 1)
    }

    fun setGrind(value: Int) {
        if (_uiState.value.step != BrewStep.PREPARE_PORTAFILTER || draft.plan.recipe == null) return
        draft.setGrind(value)
        usePlan(draft.plan)
    }

    fun stepGrind(by: Int) = setGrind((_uiState.value.recipe?.grind ?: 0) + by)

    fun stepTemp(by: Int) {
        if (_uiState.value.step != BrewStep.PREPARE_PORTAFILTER) return
        val current = _uiState.value.recipe?.waterTempCelsius ?: return
        draft.stepTemp(current, by)
        usePlan(draft.plan)
    }

    fun changeDose(grams: Double) {
        val state = _uiState.value
        if (state.step != BrewStep.PREPARE_PORTAFILTER || !doseFits(grams) || grams == state.dose) return
        _uiState.update { it.copy(trimTo = grams, rinseFromGrams = null) }
    }

    fun confirmDose(weighed: Double) {
        val state = _uiState.value
        val chosen = state.trimTo ?: return
        if (state.step != BrewStep.PREPARE_PORTAFILTER || !doseFits(weighed)) return
        if (state.recipe == null) brewPrefs.setLastDose(mode, weighed)
        draft.confirmDose(chosen, weighed)
        usePlan(draft.plan)
        _uiState.update { it.copy(trimTo = null, adjustedDose = it.activeAdjustment?.doseGrams == chosen).withRinseBaseline() }
    }

    private fun doseFits(grams: Double): Boolean = doseFitsScale(mode, grams, _uiState.value.targetRatio)

    fun cancelDose() = _uiState.update { it.copy(trimTo = null).withRinseBaseline() }

    fun answerSave(save: Boolean) {
        val state = _uiState.value
        if (state.savePrompt == null) return
        draft.answered()
        _uiState.update { it.copy(savePrompt = null) }
        if (save) storeTweak(state)
        if (state.prepIndex >= state.prepSteps.lastIndex) ready() else nextPrep()
    }

    fun dismissSave() = _uiState.update { it.copy(savePrompt = null) }

    private fun askToSave(state: BrewUiState): Boolean {
        val prompt = draft.pendingSave(state.bagId, state.activeAdjustment) ?: return false
        _uiState.update { it.copy(savePrompt = prompt) }
        return true
    }

    private fun storeTweak(state: BrewUiState) {
        val adjustment = draft.adjustmentToStore(state.bagId, state.adjustment) ?: return
        viewModelScope.launch { adjustments.save(adjustment, wallClock(), BagRecipeAdjustmentReason.MANUAL) }
    }

    fun stepRinseTarget(by: Int) {
        if (_uiState.value.step != BrewStep.PREPARE_PORTAFILTER) return
        _uiState.update { it.copy(rinseTargetGrams = (it.rinseTargetGrams + by * RINSE_STEP_GRAMS).coerceIn(RINSE_GRAMS)) }
    }

    private fun shownPrepSteps(): List<PrepStep> = prepSteps(mode, brewPrefs.hiddenPrepSteps(mode))

    private fun showPrep(index: Int) = _uiState.update {
        it.copy(prepIndex = index.coerceIn(0, it.prepSteps.lastIndex.coerceAtLeast(0))).withRinseBaseline()
    }

    private fun BrewUiState.withRinseBaseline(): BrewUiState {
        val onRinse = step == BrewStep.PREPARE_PORTAFILTER && trimTo == null && prepSteps.getOrNull(prepIndex) == PrepStep.RINSE
        return copy(rinseFromGrams = weightGrams.takeIf { onRinse && connected })
    }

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
        if (state.step == BrewStep.WEIGH || state.step == BrewStep.COFFEE) {
            draft.backBeforeCoffee()
            clearTweakState()
            usePlan(draft.plan)
        }
        if (previous == BrewStep.DOSE) {
            adjustmentsJob?.cancel()
            draft.forgetCoffee()
        }
        _uiState.update { it.copy(step = previous, waitingForScale = false, adjustedDose = if (previous == BrewStep.WEIGH) it.adjustedDose else false) }
    }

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

    fun ready() {
        val state = _uiState.value
        if (state.step != BrewStep.PREPARE_PORTAFILTER || state.trimTo != null) return
        val dose = state.dose ?: return
        if (askToSave(state)) return
        armDetector(dose, scale.reading.value)
    }

    private fun armDetector(grams: Double, espressoBaseline: ScaleReading? = null) {
        val state = _uiState.value
        val new = draft.createSession(grams)
        session = new
        scaleWatchJob?.cancel()
        scaleWatchJob = null
        _uiState.update { it.copy(step = BrewStep.LIVE, dose = grams, phase = new.phase) }
        diagnostics.event(DiagnosticEvent.BrewArmed)
        recordDiagnosticPhase(new.phase)
        if (mode == BrewMode.ESPRESSO) {
            new.beginWaitingFromBaseline(espressoBaseline?.let { TimedReading(clock(), it) })
        } else {
            scale.reading.value?.let(::onReading)
        }
    }

    fun armNow() {
        val current = session ?: return
        val before = current.phase
        current.armNow(clock())?.also(::send)
        current.phaseEvents(before, current.phase).forEach(::alert)
        _uiState.update { it.copy(phase = current.phase) }
    }

    fun retryTare() {
        val current = session ?: return
        if (current.phase != BrewPhase.TARING || !_uiState.value.connected) return
        send(current.retryTare(clock()))
        _uiState.update { it.copy(tareTimedOut = false) }
    }

    fun stop() = endBrew(DiagnosticEvent.BrewStopRequested)

    private fun endBrew(event: DiagnosticEvent) {
        val current = session ?: return
        if (current.phase == BrewPhase.DONE) return
        diagnostics.event(event)
        current.stop(clock()).forEach(::alert)
        recordDiagnosticPhase(current.phase)
        finish()
    }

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
        showPrep(_uiState.value.prepSteps.lastIndex)
    }

    private fun onRecipes(list: List<Recipe>) {
        val state = _uiState.value
        val savedRecipe = draft.plan.recipe?.let { chosen -> list.find { it.id == chosen.id } }
        if (savedRecipe != null) draft.use(draft.plan.withSavedRecipe(savedRecipe, beforeBrew = state.step == BrewStep.DOSE))
        _uiState.update { it.copy(recipes = list) }
        usePlan(draft.plan)
        if (recipeChosen || state.step != BrewStep.DOSE) return
        recipeChosen = true
        usePlan(BrewPlan.preselected(mode, list, brewPrefs.lastRecipeId(mode), brewPrefs.lastDose(mode), brewPrefs.targetRatio(mode), brewPrefs.lastSteepMs()))
    }

    private fun apply(recipe: Recipe?) {
        usePlan(draft.plan.withRecipe(recipe, brewPrefs.lastDose(mode), brewPrefs.targetRatio(mode), brewPrefs.lastSteepMs()))
    }

    private fun usePlan(plan: BrewPlan) {
        draft.use(plan)
        val shown = draft.shown
        _uiState.update {
            it.copy(
                recipe = shown.brewRecipe,
                dose = shown.doseGrams,
                targetRatio = shown.targetRatio,
                steepMs = shown.steepMs,
                tweak = draft.tweak,
            )
        }
    }

    private fun clearTweakState() {
        _uiState.update { it.copy(tweak = draft.tweak, trimTo = null, savePrompt = null) }
    }

    private fun onScaleState(state: ScaleState) {
        _uiState.update { it.copy(connected = state is ScaleState.Connected).let { s -> if (s.connected) s else s.copy(rinseFromGrams = null) } }
        if (state is ScaleState.Connected) {
            scaleWatchJob?.cancel()
            scaleWatchJob = null
            _uiState.update { it.copy(scaleTimedOut = false) }
            if (_uiState.value.waitingForScale) beginWeighing()
        } else if (scaleWatchJob == null) {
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
        val target = guide.guideVibrationOn
        val vibrate = phoneVibrates
        val sound = guide.guideSound
        if (guide.guideVibration && target.watch) _watchAlerts.tryEmit(event)
        if (vibrate || sound) _alerts.tryEmit(GuideAlert(event, vibrate, sound))
    }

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
        val bag = _uiState.value.let { state -> state.bags.find { it.id == state.bagId } }
        val brew = summary.toBrew(newId(), mode, startedAt, requireNotNull(_uiState.value.dose), detected.interrupted).copy(
            recipeId = recipe?.id,
            recipeName = recipe?.name,
            coffee = bag?.name,
            bagId = bag?.id,
            grind = recipe?.grind?.toString(),
            waterTempCelsius = recipe?.waterTempCelsius,
        )
        _uiState.update { it.copy(phase = BrewPhase.DONE, saved = brew, curve = summary.curve) }
        openSummary(brew.durationMs)
        viewModelScope.launch {
            repository.save(brew, summary.curve)
            onSaved(brew.id)
        }
    }

    private fun openSummary(savedMs: Long) {
        val from = _uiState.value.elapsedMs
        if (mode != BrewMode.ESPRESSO || from / 1000 == savedMs / 1000) {
            showSummary(savedMs)
            return
        }
        _uiState.update { it.copy(rollToMs = savedMs) }
    }

    fun rollDone() {
        val target = _uiState.value.rollToMs ?: return
        showSummary(target)
    }

    private fun showSummary(savedMs: Long) = _uiState.update { it.copy(step = BrewStep.SUMMARY, elapsedMs = savedMs, rollToMs = null) }

    private fun clearRun() {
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
        adjustmentsJob?.cancel()
        draft.reset(freshPlan())
        _uiState.value = BrewUiState(
            mode,
            prepSteps = shownPrepSteps(),
            dose = brewPrefs.lastDose(mode),
            targetRatio = brewPrefs.targetRatio(mode),
            steepMs = brewPrefs.lastSteepMs(),
            connected = scale.state.value is ScaleState.Connected,
            weightGrams = scale.reading.value?.weightGrams ?: 0.0,
        )
    }

    private fun freshPlan() = BrewPlan.create(mode, null, brewPrefs.lastDose(mode), brewPrefs.targetRatio(mode), brewPrefs.lastSteepMs())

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

    private fun lastUsedBag(bags: List<CoffeeBag>): CoffeeBag? =
        bags.mapNotNull { bag -> bag.lastBrewedAt?.let { bag to it } }.maxByOrNull { it.second }?.first

    private fun recordDiagnosticPhase(phase: BrewPhase) {
        if (phase == lastDiagnosticPhase) return
        lastDiagnosticPhase = phase
        diagnostics.event(DiagnosticEvent.BrewPhaseChanged(mode, phase))
    }

    companion object {
        private const val RINSE_STEP_GRAMS = 10.0

        internal const val FRENCH_PRESS_ALERT_INTERVAL_MS = BrewSession.FRENCH_PRESS_ALERT_INTERVAL_MS

        internal const val SCALE_WAIT_TIMEOUT_MS = 10_000L

        private const val STEEP_CLOCK_MS = 250L
    }
}
