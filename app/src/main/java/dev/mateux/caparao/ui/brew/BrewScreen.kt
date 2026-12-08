package dev.mateux.caparao.ui.brew

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.components.ConfirmDialog
import kotlinx.coroutines.delay
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.components.BrewChart
import dev.mateux.caparao.ui.components.BrewNumbers
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.components.RatioTarget
import dev.mateux.caparao.ui.components.SystemBack
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrewScreen(
    viewModel: BrewViewModel,
    onClose: () -> Unit,
    onRate: (String) -> Unit = {},
    onEditAdjustment: (bagId: String, recipeId: String) -> Unit = { _, _ -> },
    actions: AppActions? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val context = LocalContext.current
    val feedback = remember { GuideFeedback(context) }
    DisposableEffect(feedback) { onDispose { feedback.release() } }
    LaunchedEffect(viewModel) { viewModel.alerts.collect(feedback::play) }
    var confirmStop by rememberSaveable { mutableStateOf(false) }
    val finish = onClose
    var remindToRate by rememberSaveable { mutableStateOf(viewModel.remindToRate) }
    var showReminderPermissionRationale by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val declineReminderPermission = {
        viewModel.markRatingNotificationsPermissionAsked()
        remindToRate = false
        viewModel.setRemindToRate(false)
    }
    LaunchedEffect(state.saved?.id) {
        if (
            state.saved != null && viewModel.remindToRate && actions != null &&
            !actions.notificationsPermissionGranted() && !viewModel.ratingNotificationsPermissionAsked
        ) {
            showReminderPermissionRationale = true
        }
    }
    if (showReminderPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showReminderPermissionRationale = false; declineReminderPermission() },
            title = { Text(stringResource(R.string.rating_reminder_permission_title)) },
            text = { Text(stringResource(R.string.rating_reminder_permission_text)) },
            confirmButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = {
                    showReminderPermissionRationale = false
                    scope.launch {
                        viewModel.markRatingNotificationsPermissionAsked()
                        if (actions != null && !actions.requestNotificationsPermission()) {
                            remindToRate = false
                            viewModel.setRemindToRate(false)
                        } else if (!remindToRate) {
                            remindToRate = true
                            viewModel.setRemindToRate(true)
                        }
                    }
                }) { Text(stringResource(R.string.rating_reminder_allow_notifications)) }
            },
            dismissButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { showReminderPermissionRationale = false; declineReminderPermission() }) {
                    Text(stringResource(R.string.rating_reminder_not_now))
                }
            },
        )
    }
    val changeReminder: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            remindToRate = false
            viewModel.setRemindToRate(false)
        } else if (actions == null || actions.notificationsPermissionGranted()) {
            remindToRate = true
            viewModel.setRemindToRate(true)
        } else if (viewModel.ratingNotificationsPermissionAsked) {
            remindToRate = false
        } else {
            showReminderPermissionRationale = true
        }
    }
    val closeBrew = {
        if (state.step == BrewStep.LIVE && (state.phase == BrewPhase.BREWING || state.phase == BrewPhase.PAUSED)) confirmStop = true else onClose()
    }
    var confirmRestart by rememberSaveable { mutableStateOf(false) }
    val back = {
        when (state.step) {
            BrewStep.SUMMARY -> finish()
            BrewStep.COFFEE, BrewStep.WEIGH, BrewStep.PREPARE_PORTAFILTER -> viewModel.backOneStep()
            BrewStep.LIVE -> confirmRestart = true
            else -> closeBrew()
        }
    }
    SystemBack(back)
    val prepActions = remember(viewModel) {
        PrepTweakActions(
            setGrind = viewModel::setGrind,
            stepGrind = viewModel::stepGrind,
            stepTemp = viewModel::stepTemp,
            changeDose = viewModel::changeDose,
            confirmDose = viewModel::confirmDose,
            tare = viewModel::tare,
            stepRinseTarget = viewModel::stepRinseTarget,
            vibrate = viewModel.phoneVibrates,
        )
    }
    state.savePrompt?.let { prompt -> SaveAdjustmentSheet(state, prompt, viewModel::answerSave, viewModel::dismissSave) }
    if (confirmRestart) {
        ConfirmDialog(
            title = R.string.restart_brew_title,
            text = R.string.restart_brew_text,
            confirmLabel = R.string.restart,
            onConfirm = { confirmRestart = false; viewModel.restart() },
            onDismiss = { confirmRestart = false },
        )
    }
    if (confirmStop) {
        val espresso = state.mode == BrewMode.ESPRESSO
        ConfirmDialog(
            title = if (espresso) R.string.stop_brew_title else R.string.finish_brew_title,
            confirmLabel = if (espresso) R.string.stop else R.string.done,
            onConfirm = { confirmStop = false; viewModel.stop() },
            onDismiss = { confirmStop = false },
            dismissLabel = R.string.keep_brewing,
        )
    }
    val screenColor = MaterialTheme.colorScheme.surface
    val contentColor = MaterialTheme.colorScheme.onSurface
    Scaffold(
        modifier = Modifier.testTag("brew-screen"),
        containerColor = screenColor,
        topBar = {
            AppTopBar(
                title = stringResource(state.mode.label),
                onBack = back,
                subtitle = state.recipe?.name,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = screenColor,
                    titleContentColor = contentColor,
                    subtitleContentColor = contentColor,
                    navigationIconContentColor = contentColor,
                    actionIconContentColor = contentColor,
                ),
                actions = {
                    if (state.step != BrewStep.SUMMARY) {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = closeBrew) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.close_brew))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val serving = state.guide?.let { it.index >= state.steps.size } == true
            GuideIndicator(
                state.mode,
                guideStage(state.mode, state.step, state.phase, serving),
                Modifier.padding(horizontal = Spacing.extraLarge, vertical = Spacing.small),
                steps = if (state.recipe != null) state.steps else emptyList(),
                stepIndex = state.guide?.index,
                coffee = state.bags.isNotEmpty(),
                prep = state.prepSteps,
                prepIndex = state.prepIndex,
            )
            val still = animationsOff()
            val density = LocalDensity.current
            AnimatedContent(
                state.step to (state.guide != null),
                Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val forward = if (initialState.first == targetState.first) targetState.second else targetState.first.ordinal > initialState.first.ordinal
                    if (still) EnterTransition.None togetherWith ExitTransition.None else Motion.springAxisX(forward, density)
                },
                label = "step",
            ) { (step, guided) ->
                when (step) {
                    BrewStep.DOSE -> DoseStep(
                        state,
                        viewModel::selectRecipe,
                        viewModel::setRatio,
                        viewModel::planDose,
                        viewModel::setFilterRecipeWater,
                        viewModel::setFilterRecipeDose,
                        viewModel::weigh,
                        viewModel::setSteep,
                    )
                    BrewStep.COFFEE -> CoffeeStep(state, viewModel::selectBag, viewModel::continueToBeans, viewModel::retryScale, viewModel::setFollowRecipe, onEditAdjustment)
                    BrewStep.WEIGH -> WeighStep(state, viewModel::tare, viewModel::setDose, vibrate = viewModel.phoneVibrates)
                    BrewStep.PREPARE_PORTAFILTER -> PreparationStep(
                        state,
                        viewModel::nextPrep,
                        viewModel::ready,
                        onEditAdjustment = {
                            state.bagId?.let { bagId -> state.recipe?.let { recipe -> onEditAdjustment(bagId, recipe.id) } }
                        },
                        actions = prepActions,
                    )
                    BrewStep.LIVE -> LiveStep(rolledBack(state, viewModel::rollDone), viewModel, guided) { confirmStop = true }
                    BrewStep.SUMMARY -> SummaryStep(
                        state,
                        remindToRate = remindToRate,
                        onRemindToRate = changeReminder,
                        onRateNow = { brew -> onRate(brew.id) },
                        onDone = finish,
                        onDiscard = { viewModel.discard(); onClose() },
                    )
                }
            }
        }
    }
}

private const val TARE_LINK_DELAY_MS = 5_000L

@Composable
private fun rolledBack(state: BrewUiState, onDone: () -> Unit): BrewUiState {
    val target = state.rollToMs
    val still = animationsOff()
    val shown = remember { Animatable(0f) }
    var rolling by remember { mutableStateOf(false) }
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        if (!still) {
            shown.snapTo(state.elapsedMs.toFloat())
            rolling = true
            shown.animateTo(target.toFloat(), tween(ROLL_MS, easing = Motion.EmphasizedDecelerate))
        }
        rolling = false
        onDone()
    }
    return if (rolling) state.copy(elapsedMs = shown.value.toLong()) else state
}

private const val ROLL_MS = 600

@Composable
private fun LiveStep(state: BrewUiState, viewModel: BrewViewModel, guided: Boolean, onConfirmStop: () -> Unit) {
    if (state.phase == BrewPhase.PAUSED) {
        PausedStep(state, viewModel::stop)
        return
    }
    if (guided) {
        GuidedStep(state, onDone = { if (state.mode == BrewMode.FRENCH_PRESS && !state.frenchPressDeadlineReached) onConfirmStop() else viewModel.stop() })
        return
    }
    var offerTare by remember { mutableStateOf(false) }
    LaunchedEffect(state.phase == BrewPhase.WAITING_FOR_CUP) {
        offerTare = false
        if (state.phase == BrewPhase.WAITING_FOR_CUP) {
            delay(TARE_LINK_DELAY_MS)
            offerTare = true
        }
    }
    UnguidedStep(state, viewModel::stop, viewModel::armNow, viewModel::retryTare, offerTare)
}

@Composable
private fun SummaryStep(
    state: BrewUiState,
    remindToRate: Boolean,
    onRemindToRate: (Boolean) -> Unit,
    onRateNow: (Brew) -> Unit,
    onDone: () -> Unit,
    onDiscard: () -> Unit,
) {
    val brew = state.saved ?: return
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    if (confirmDiscard) {
        ConfirmDialog(
            title = R.string.discard_brew_title,
            confirmLabel = R.string.discard,
            onConfirm = { confirmDiscard = false; onDiscard() },
            onDismiss = { confirmDiscard = false },
            destructive = true,
        )
    }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Spacing.extraLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.large, Alignment.CenterVertically),
    ) {
        val still = animationsOff()
        val open = remember { Animatable(if (still) 1f else 0.85f) }
        LaunchedEffect(Unit) { open.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        Column(
            Modifier.graphicsLayer { scaleX = open.value; scaleY = open.value; alpha = ((open.value - 0.85f) / 0.15f).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.large),
        ) {
            Text(stringResource(R.string.brew_saved), style = MaterialTheme.typography.headlineMedium)
            if (brew.interrupted) {
                Text(stringResource(R.string.brew_interrupted), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
            val espressoResult = brew.mode == BrewMode.ESPRESSO
            BrewNumbers(brew, countUp = espressoResult)
            if (espressoResult && state.curve.isNotEmpty()) {
                BrewChart(
                    state.curve,
                    brew.durationMs,
                    "${stringResource(R.string.brew_detail_weight)} (${stringResource(R.string.unit_grams)})",
                    "${stringResource(R.string.brew_detail_flow)} (${stringResource(R.string.unit_grams_per_second)})",
                    Modifier.fillMaxWidth().testTag("brew-curve"),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(start = Spacing.large, end = Spacing.medium, top = Spacing.medium, bottom = Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                Text(stringResource(R.string.brew_remind_to_rate), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.brew_rate_reminder_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = remindToRate, onCheckedChange = onRemindToRate, modifier = Modifier.testTag("remind-to-rate"))
        }
        Spacer(Modifier.height(Spacing.small))
        FilledTonalButton(
            onClick = { onRateNow(brew) },
            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
            shapes = ButtonDefaults.shapes(),
        ) { Text(stringResource(R.string.brew_rate_now), style = MaterialTheme.typography.titleMedium) }
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight), shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.done), style = MaterialTheme.typography.titleMedium) }
        TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmDiscard = true }, modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)) { Text(stringResource(R.string.discard)) }
    }
}

