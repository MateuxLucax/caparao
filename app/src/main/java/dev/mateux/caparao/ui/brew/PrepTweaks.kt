package dev.mateux.caparao.ui.brew

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.SavePrompt
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.components.GrindInputDialog
import dev.mateux.caparao.ui.components.wholeGrams
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.TabularFlex
import dev.mateux.caparao.ui.theme.animationsOff
import dev.mateux.caparao.ui.theme.flex
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** What the preparation screens change for this brew (#568). */
class PrepTweakActions(
    val setGrind: (Int) -> Unit = {},
    val stepGrind: (Int) -> Unit = {},
    val stepTemp: (Int) -> Unit = {},
    val changeDose: (Double) -> Unit = {},
    val confirmDose: (Double) -> Unit = {},
    val tare: () -> Unit = {},
    val stepRinseTarget: (Int) -> Unit = {},
    /** Settings allows the phone to buzz, as on the beans step. */
    val vibrate: Boolean = false,
)

/**
 * The grind for this brew, large, with − and + and the number to tap and type; the water temperature under it when the
 * recipe has one. A changed number rolls up or down to its new value.
 */
@Composable
internal fun GrindTweak(state: BrewUiState, actions: PrepTweakActions) {
    val recipe = state.recipe ?: return
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val still = animationsOff()
    var typing by rememberSaveable { mutableStateOf(false) }
    val name = stringResource(R.string.recipe_grind)
    val typeLabel = stringResource(R.string.prep_grind_type)
    Surface(color = colors.primaryContainer, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.padding(top = Spacing.small)) {
        Column(Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.medium), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer)
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); actions.stepGrind(-1) },
                    shapes = IconButtonDefaults.shapes(),
                    enabled = (recipe.grind ?: 0) > BrewLimits.GRIND.first,
                    modifier = Modifier.size(48.dp).testTag("grind-less"),
                ) { Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.adjustment_less, name)) }
                val value = recipe.grind?.toString() ?: "–"
                AnimatedContent(
                    recipe.grind ?: 0,
                    Modifier.widthIn(min = 120.dp)
                        .clickable(onClickLabel = typeLabel, role = Role.Button) { typing = true }
                        .semantics(mergeDescendants = true) { contentDescription = "$name $value" }
                        .testTag("prep-grind"),
                    transitionSpec = {
                        if (still) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val up = targetState > initialState
                            (slideInVertically { if (up) it else -it } + fadeIn()) togetherWith (slideOutVertically { if (up) -it else it } + fadeOut())
                        }
                    },
                    contentAlignment = Alignment.Center,
                    label = "grind",
                ) { shown ->
                    Text(
                        if (shown == 0) "–" else shown.toString(),
                        style = MaterialTheme.typography.displayMedium.merge(TabularFlex).merge(flex(700, 85)),
                        color = colors.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                    )
                }
                FilledTonalIconButton(
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); actions.stepGrind(1) },
                    shapes = IconButtonDefaults.shapes(),
                    enabled = (recipe.grind ?: 0) < BrewLimits.GRIND.last,
                    modifier = Modifier.size(48.dp).testTag("grind-more"),
                ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.adjustment_more, name)) }
            }
        }
    }
    recipe.waterTempCelsius?.let { temp ->
        val tempName = stringResource(R.string.recipe_temp_short)
        val text = "$temp ${stringResource(R.string.unit_celsius)}"
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); actions.stepTemp(-1) },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(40.dp).testTag("temp-less"),
            ) { Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.adjustment_less, tempName)) }
            Text(
                text,
                Modifier.widthIn(min = 88.dp).semantics { contentDescription = "$tempName $text" }.testTag("prep-temp"),
                style = MaterialTheme.typography.titleMedium.merge(TabularFlex),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            FilledTonalIconButton(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); actions.stepTemp(1) },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(40.dp).testTag("temp-more"),
            ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.adjustment_more, tempName)) }
        }
    }
    if (typing) GrindInputDialog(recipe.grind, onDone = { actions.setGrind(it); typing = false }, onDismiss = { typing = false })
}

/** The dose for this brew, half a gram at a time, with what it yields at the brew's ratio. Use goes on to the beans. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DoseSheet(state: BrewUiState, onUse: (Double) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val start = state.dose ?: return
    var dose by rememberSaveable { mutableDoubleStateOf(start) }
    val name = stringResource(R.string.recipe_dose)
    val haptic = LocalHapticFeedback.current
    fun step(by: Double) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        dose = (((dose + by) * 2).roundToInt() / 2.0).coerceIn(BrewLimits.DOSE_GRAMS)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.extraLarge).padding(bottom = Spacing.large).navigationBarsPadding().testTag("dose-sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Text(stringResource(R.string.prep_dose_title), style = MaterialTheme.typography.titleLarge)
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
                Row(Modifier.padding(Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = { step(-0.5) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp).testTag("dose-less")) {
                        Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.adjustment_less, name))
                    }
                    Text(
                        "${Format.grams(dose, locale)} $g",
                        Modifier.widthIn(min = 140.dp).testTag("dose-value"),
                        style = MaterialTheme.typography.displaySmall.merge(TabularFlex).merge(flex(700, 85)),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                    )
                    FilledTonalIconButton(onClick = { step(0.5) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp).testTag("dose-more")) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.adjustment_more, name))
                    }
                }
            }
            val total = Format.grams(dose * state.targetRatio, locale)
            Text(
                stringResource(if (state.mode == BrewMode.ESPRESSO) R.string.adjustment_yield else R.string.adjustment_water, total).capitalized(locale),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                OutlinedButton(onClick = onDismiss, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) {
                    Text(stringResource(R.string.cancel))
                }
                Button(onClick = { onUse(dose) }, shapes = ButtonDefaults.shapes(), enabled = dose != start, modifier = Modifier.weight(1f).height(56.dp).testTag("dose-use")) {
                    Text(stringResource(R.string.prep_dose_use))
                }
            }
        }
    }
}

/**
 * Bringing the beans to a new dose (#568): how much to remove or add, the live weight against the new dose on a ring,
 * Tare for the container, and Done with what the scale reads. The first reach of the dose springs the ring and Done and
 * buzzes if Settings allows, as the beans step does (#198); a scale jittering around it stays quiet after that.
 */
@Composable
internal fun TrimDose(state: BrewUiState, target: Double, onTare: () -> Unit, onDone: (Double) -> Unit, vibrate: Boolean = false) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val weighed = state.dose ?: target
    val difference = Format.grams(abs(weighed - target), locale)
    val progress by animateFloatAsState((state.weightGrams / target).coerceIn(0.0, 1.0).toFloat(), Motion.standard(), label = "trim")
    // Within a tenth of a gram, as the scale reads it.
    val reached = state.connected && abs(state.weightGrams - target) < 0.05
    val still = animationsOff()
    val haptic = LocalHapticFeedback.current
    val openedAtDose = remember { reached }
    var latched by remember { mutableStateOf(false) }
    LaunchedEffect(reached) { if (reached) latched = true }
    val pulse = remember { Animatable(1f) }
    val doneScale = remember { Animatable(1f) }
    LaunchedEffect(latched) {
        if (!latched || openedAtDose) return@LaunchedEffect
        if (vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (still) return@LaunchedEffect
        val bounce = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
        launch {
            pulse.animateTo(1.06f, bounce)
            pulse.animateTo(1f, bounce)
        }
        doneScale.snapTo(1.06f)
        doneScale.animateTo(1f, bounce)
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(Spacing.extraLarge).testTag("trim-dose")) {
        val ringSize = minOf(240.dp, maxHeight * 0.4f)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(
                stringResource(if (target < weighed) R.string.prep_trim_remove else R.string.prep_trim_add, difference),
                Modifier.testTag("trim-title"),
                style = MaterialTheme.typography.headlineSmall.merge(flex(700, 85)),
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.prep_trim_text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(ringSize).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 16.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${Format.grams(state.weightGrams, locale)} $g",
                        Modifier.testTag("trim-weight"),
                        style = MaterialTheme.typography.displaySmall.merge(TabularFlex).merge(flex(800)),
                        color = if (state.connected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(stringResource(R.string.weigh_of, Format.grams(target, locale)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FilledTonalButton(onClick = onTare, Modifier.padding(top = Spacing.small).height(56.dp).testTag("trim-tare"), enabled = state.connected) {
                Icon(painterResource(R.drawable.ic_tare), null, Modifier.padding(end = Spacing.small))
                Text(stringResource(R.string.tare))
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onDone(weighedDose(state.connected, state.weightGrams, target)) },
                modifier = Modifier.testTag("trim-done").fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
                    .graphicsLayer { scaleX = doneScale.value; scaleY = doneScale.value },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.done), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/**
 * The filter rinse (#569): the water poured on the paper since the screen opened, on a ring against the target, with
 * − and + for this brew only. Nothing tares here (#202). The first reach springs the ring and buzzes if Settings
 * allows; Next never waits for it.
 */
@Composable
internal fun RinseWater(state: BrewUiState, actions: PrepTweakActions, compact: Boolean) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val target = state.rinseTargetGrams
    val poured = state.rinsePoured
    val progress by animateFloatAsState((poured / target).coerceIn(0.0, 1.0).toFloat(), Motion.standard(), label = "rinse")
    val reached = state.connected && poured >= target
    val still = animationsOff()
    val haptic = LocalHapticFeedback.current
    val openedAtTarget = remember { reached }
    var latched by remember { mutableStateOf(false) }
    LaunchedEffect(reached) { if (reached) latched = true }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(latched) {
        if (!latched || openedAtTarget) return@LaunchedEffect
        if (actions.vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (still) return@LaunchedEffect
        val bounce = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
        pulse.animateTo(1.08f, bounce)
        pulse.animateTo(1f, bounce)
    }
    // One TalkBack node for the ring: what was poured of the target, not two separate numbers.
    val ringDescription = stringResource(R.string.prep_rinse_poured, wholeGrams(poured, locale), wholeGrams(target, locale))
    Box(
        Modifier.padding(top = Spacing.extraSmall).size(if (compact) 120.dp else 168.dp).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
            .testTag("rinse-ring").clearAndSetSemantics { contentDescription = ringDescription },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxSize(),
            strokeWidth = 12.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${wholeGrams(poured, locale)} $g",
                Modifier.testTag("rinse-poured"),
                style = MaterialTheme.typography.headlineMedium.merge(TabularFlex).merge(flex(800)),
                color = if (state.connected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.prep_rinse_of, wholeGrams(target, locale)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val name = stringResource(R.string.prep_rinse_target)
    val text = "${wholeGrams(target, locale)} $g"
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); actions.stepRinseTarget(-1) },
            shapes = IconButtonDefaults.shapes(),
            enabled = target > RINSE_GRAMS.start,
            modifier = Modifier.size(40.dp).testTag("rinse-less"),
        ) { Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.adjustment_less, name)) }
        Text(
            "$name $text",
            Modifier.widthIn(min = 120.dp).padding(horizontal = Spacing.extraSmall).testTag("rinse-target"),
            style = MaterialTheme.typography.titleSmall.merge(TabularFlex),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FilledTonalIconButton(
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); actions.stepRinseTarget(1) },
            shapes = IconButtonDefaults.shapes(),
            enabled = target < RINSE_GRAMS.endInclusive,
            modifier = Modifier.size(40.dp).testTag("rinse-more"),
        ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.adjustment_more, name)) }
    }
}

/** "Save to the coffee's adjustment?" with what would change; dismissing it stays on the screen (#568). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveAdjustmentSheet(state: BrewUiState, prompt: SavePrompt, onAnswer: (Boolean) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val c = stringResource(R.string.unit_celsius)
    val changes = listOfNotNull(
        prompt.grind?.let { stringResource(R.string.adjustment_change_grind, it.from?.toString() ?: "–", it.to.toString()) },
        prompt.temp?.let { stringResource(R.string.adjustment_change_temp, it.from?.let { from -> "$from $c" } ?: "–", "${it.to} $c") },
        prompt.dose?.let { stringResource(R.string.adjustment_change_dose, it.from?.let { from -> "${Format.grams(from, locale)} $g" } ?: "–", "${Format.grams(it.to, locale)} $g") },
    ).joinToString(", ").capitalized(locale)
    val bag = state.bags.firstOrNull { it.id == state.bagId }?.name.orEmpty()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.extraLarge).padding(bottom = Spacing.large).navigationBarsPadding().testTag("save-adjustment-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Text(stringResource(R.string.prep_save_title), style = MaterialTheme.typography.titleLarge)
            Text(changes, Modifier.testTag("save-adjustment-changes"), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.prep_save_text, bag), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(top = Spacing.small), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                OutlinedButton(onClick = { onAnswer(false) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp).testTag("save-adjustment-once")) {
                    Text(stringResource(R.string.prep_save_once))
                }
                Button(onClick = { onAnswer(true) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp).testTag("save-adjustment-save")) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

private fun String.capitalized(locale: Locale) = replaceFirstChar { it.titlecase(locale) }
