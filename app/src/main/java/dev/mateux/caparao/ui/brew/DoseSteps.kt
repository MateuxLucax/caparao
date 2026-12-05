package dev.mateux.caparao.ui.brew

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.ui.components.formatClockText
import dev.mateux.caparao.ui.components.parseClockText
import dev.mateux.caparao.ui.components.label

import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.TabularFlex
import dev.mateux.caparao.ui.theme.flex
import java.util.Locale


/**
 * The ratio first for a free brew: the recipe chips set it, - and + nudge it, and the dose and water under it are a reference that a
 * tap edits. Next goes to the coffee when there are open bags (#291), otherwise to weighing the beans. Espresso with a recipe is a target (#189): its dose and ratio are shown
 * as a summary. A filter or French press recipe makes water the control and scales its steps for this brew (#204, #215).
 */
@Composable
fun DoseStep(
    state: BrewUiState,
    onRecipe: (Recipe?) -> Unit,
    onRatio: (Double) -> Unit,
    onDose: (Double) -> Unit,
    onFilterWater: (Double) -> Unit,
    onFilterDose: (Double) -> Unit,
    onNext: () -> Unit,
    onSteep: (Long) -> Unit = {},
    onRetryScale: () -> Unit = {},
) {
    val locale = LocalConfiguration.current.locales[0]
    val step = when (state.mode) {
        BrewMode.ESPRESSO -> 0.1
        BrewMode.FILTER, BrewMode.FRENCH_PRESS -> 0.5
    }
    val espressoRecipe = state.recipe?.takeIf { state.mode == BrewMode.ESPRESSO }
    val filterRecipe = state.recipe?.takeIf { state.mode == BrewMode.FILTER || state.mode == BrewMode.FRENCH_PRESS }
    val still = animationsOff()
    val haptic = LocalHapticFeedback.current
    val espresso = state.mode == BrewMode.ESPRESSO
    val filter = state.mode == BrewMode.FILTER
    // A tick on the ratio buttons, for espresso's free brew (#198); the other modes' ratio stays as it was.
    fun tick() { if (espresso) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    fun filterTick() { if (filter) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    // The summary keeps the last recipe while it folds away, so switching to Free brew doesn't blank it first.
    var summaryRecipe by remember { mutableStateOf(espressoRecipe) }
    LaunchedEffect(espressoRecipe) { espressoRecipe?.let { summaryRecipe = it } }
    var editing by rememberSaveable { mutableStateOf<Editing?>(null) }
    var editingSteep by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(Spacing.extraLarge), horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.recipes.isNotEmpty()) RecipeChips(state, onRecipe)
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(visible = espressoRecipe != null, enter = reveal(still), exit = conceal(still)) {
            summaryRecipe?.let { EspressoRecipeSummary(it, locale, still) }
        }
        AnimatedVisibility(visible = filterRecipe != null, enter = reveal(still), exit = conceal(still)) {
            filterRecipe?.let {
                FilterRecipePlan(state, it, locale, still, onWater = onFilterWater, onNudge = ::filterTick) { editing = Editing.DOSE }
            }
        }
        AnimatedVisibility(visible = espressoRecipe == null && filterRecipe == null, enter = reveal(still), exit = conceal(still)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(state.targetRatio, label = "ratio") { ratio ->
                    Text(
                        stringResource(R.string.ratio_value, ratioText(ratio, locale)),
                        style = MaterialTheme.typography.displayLarge.merge(TabularFlex).merge(flex(800, 100)),
                    )
                }
                Text(stringResource(R.string.ratio_caption), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.padding(top = Spacing.extraLarge), horizontalArrangement = Arrangement.spacedBy(Spacing.extraLarge)) {
                    FilledTonalIconButton(onClick = { tick(); onRatio(state.targetRatio - step) }, Modifier.size(72.dp)) {
                        Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.ratio_less), Modifier.size(32.dp))
                    }
                    FilledTonalIconButton(onClick = { tick(); onRatio(state.targetRatio + step) }, Modifier.size(72.dp)) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.ratio_more), Modifier.size(32.dp))
                    }
                }
                Row(Modifier.padding(top = Spacing.extraHuge), horizontalArrangement = Arrangement.spacedBy(Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
                    Amount(state.dose, R.string.unit_grams, locale) { editing = Editing.DOSE }
                    Icon(painterResource(R.drawable.ic_arrow_forward), null, tint = MaterialTheme.colorScheme.outline)
                    if (state.mode == BrewMode.ESPRESSO) {
                        Text(
                            "${state.plannedWater?.let { Format.grams(it, locale) } ?: "–"} ${stringResource(R.string.unit_ml)}",
                            Modifier.padding(horizontal = Spacing.larger, vertical = Spacing.large),
                            style = MaterialTheme.typography.titleLarge.merge(TabularFlex).merge(flex(700)),
                        )
                    } else {
                        Amount(state.plannedWater, R.string.unit_ml, locale) { editing = Editing.WATER }
                    }
                }
                if (state.mode == BrewMode.FRENCH_PRESS) SteepField(state.steepMs) { editingSteep = true }
            }
        }
        Spacer(Modifier.weight(1f))
        // The dose needs no scale: it stays editable while the scale connects (#182).
        ScaleConnection(state, onRetryScale, Modifier.padding(bottom = Spacing.small))
        Button(
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
            shapes = ButtonDefaults.shapes(),
            enabled = state.dose != null && !state.waitingForScale,
        ) {
            Text(stringResource(R.string.next), style = MaterialTheme.typography.titleMedium)
        }
    }
    if (editingSteep) {
        SteepDialog(
            initial = formatClockText(state.steepMs),
            onDone = { ms -> onSteep(ms); editingSteep = false },
            onDismiss = { editingSteep = false },
        )
    }
    editing?.let { field ->
        val initial = if (field == Editing.DOSE) state.dose else state.plannedWater
        GramsDialog(
            label = if (field == Editing.DOSE) R.string.dose_field else R.string.water_field,
            initial = initial?.let { Format.grams(it, locale) } ?: "",
            onDone = { grams ->
                if (filterRecipe != null) {
                    if (field == Editing.DOSE) onFilterDose(grams) else onFilterWater(grams)
                } else {
                    onDose(if (field == Editing.DOSE) grams else grams / state.targetRatio)
                }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

private const val FILTER_WATER_STEP_ML = 10.0

@Composable
private fun FilterRecipePlan(
    state: BrewUiState,
    recipe: Recipe,
    locale: Locale,
    still: Boolean,
    onWater: (Double) -> Unit,
    onNudge: () -> Unit,
    onDose: () -> Unit,
) {
    val water = recipe.steps.lastOrNull { it.kind.pours }?.targetWeightGrams ?: state.plannedWater ?: recipe.targetYieldGrams
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(
            targetState = Format.grams(water, locale) + " ${stringResource(R.string.unit_ml)}",
            transitionSpec = { filterNumberRoll(still) },
            label = "filter water",
        ) { shown ->
            Text(shown, style = MaterialTheme.typography.displayMedium.merge(TabularFlex).merge(flex(800, 100)))
        }
        Text(stringResource(R.string.label_water), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.padding(top = Spacing.medium), horizontalArrangement = Arrangement.spacedBy(Spacing.extraLarge)) {
            FilledTonalIconButton(
                onClick = { onNudge(); onWater((water - FILTER_WATER_STEP_ML).coerceAtLeast(1.0)) },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.ratio_less), Modifier.size(28.dp))
            }
            FilledTonalIconButton(
                onClick = { onNudge(); onWater((water + FILTER_WATER_STEP_ML).coerceAtMost(2000.0)) },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.ratio_more), Modifier.size(28.dp))
            }
        }
        Row(
            Modifier.padding(top = Spacing.larger),
            horizontalArrangement = Arrangement.spacedBy(Spacing.large),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Amount(state.dose, R.string.unit_grams, locale, rollChanges = true, still = still, onClick = onDose)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.label_ratio), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.ratio_value, ratioText(recipe.targetRatio, locale)), style = MaterialTheme.typography.titleMedium)
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.large),
        ) {
            Column(Modifier.padding(horizontal = Spacing.large, vertical = Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                recipe.steps.forEach { step ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(step.kind.label), style = MaterialTheme.typography.bodyMedium)
                        Text(Format.timer((step.targetAtMs / 1000).toInt()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        step.targetWeightGrams?.let { target ->
                            AnimatedContent(
                                targetState = "${Format.grams(target, locale)} ${stringResource(R.string.unit_grams)}",
                                transitionSpec = { filterNumberRoll(still) },
                                label = "filter step weight",
                            ) { shown ->
                                Text(shown, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                idealTime(recipe.notes)?.let { time ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.label_time), style = MaterialTheme.typography.bodyMedium)
                        Text(time, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Roll changed recipe amounts in together; reduced motion swaps directly to the complete new plan. */
private fun filterNumberRoll(still: Boolean) = if (still) {
    EnterTransition.None togetherWith ExitTransition.None
} else {
    (slideInVertically(Motion.standard()) { it / 2 } + fadeIn(Motion.standard())) togetherWith
        (slideOutVertically(Motion.standard()) { -it / 2 } + fadeOut(Motion.standard()))
}

/** Built-in filter recipes keep their ideal time in the existing note; show its final time range when present. */
private fun idealTime(notes: String?): String? = notes
    ?.let { Regex("\\d+:\\d{2}(?:\\s*[–-]\\s*\\d+:\\d{2})?").findAll(it).lastOrNull()?.value?.replace('-', '–') }

private enum class Editing { DOSE, WATER }

/** The free brew controls fade and grow in; a plain swap with animations off (#183). */
private fun reveal(still: Boolean): EnterTransition =
    fadeIn(Motion.standardOrSnap(still)) + expandVertically(Motion.standardOrSnap(still))

private fun conceal(still: Boolean): ExitTransition =
    fadeOut(Motion.standardOrSnap(still)) + shrinkVertically(Motion.standardOrSnap(still))

/** 1:16 rather than 1:16,0; a half or a tenth shows its decimal. */
private fun ratioText(ratio: Double, locale: Locale) =
    if (Math.round(ratio * 10) % 10 == 0L) Math.round(ratio).toString() else Format.ratio(ratio, locale)

/**
 * Espresso with a recipe: a target to follow, not settings to change (#189). Fields the recipe doesn't have are left
 * out, so a bare recipe still reads as a short summary.
 */
@Composable
private fun EspressoRecipeSummary(recipe: Recipe, locale: Locale, still: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        // Another recipe with more or fewer rows resizes the card.
        modifier = Modifier.fillMaxWidth().animateContentSize(Motion.standardOrSnap(still)),
    ) {
        Column(Modifier.padding(Spacing.larger), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            SummaryRow(stringResource(R.string.label_dose), amount(recipe.doseGrams, R.string.unit_grams, locale), still)
            SummaryRow(stringResource(R.string.label_yield), amount(recipe.targetYieldGrams, R.string.unit_grams, locale), still)
            SummaryRow(stringResource(R.string.label_ratio), stringResource(R.string.ratio_value, ratioText(recipe.targetRatio, locale)), still)
            val min = recipe.targetMinMs
            val max = recipe.targetMaxMs
            if (min != null && max != null) {
                SummaryRow(
                    stringResource(R.string.recipe_window),
                    stringResource(R.string.espresso_window, (min / 1000).toString(), (max / 1000).toString()),
                    still,
                )
            }
            recipe.grind?.let { SummaryRow(stringResource(R.string.recipe_grind), it.toString(), still) }
            recipe.waterTempCelsius?.let {
                SummaryRow(stringResource(R.string.recipe_temp), "$it ${stringResource(R.string.unit_celsius)}", still)
            }
            recipe.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    Text(stringResource(R.string.recipe_notes), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(notes, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, still: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(
            label,
            Modifier.weight(1f).padding(end = Spacing.large),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // A new recipe's value rolls in from below as the old one rolls out.
        AnimatedContent(
            value,
            label = "summary value",
            transitionSpec = {
                if (still) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (slideInVertically(Motion.standard()) { it / 2 } + fadeIn(Motion.standard())) togetherWith
                        (slideOutVertically(Motion.standard()) { -it / 2 } + fadeOut(Motion.standard()))
                }
            },
        ) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.titleMedium.merge(TabularFlex),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun amount(grams: Double, @StringRes unit: Int, locale: Locale) = "${Format.grams(grams, locale)} ${stringResource(unit)}"

/** The recipes of this mode and a free brew, as a connected group; the chosen one sets the dose and the ratio. */
@Composable
private fun RecipeChips(state: BrewUiState, onRecipe: (Recipe?) -> Unit) {
    val options = state.recipes + null
    Row(
        Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, recipe ->
            val checked = state.recipe?.id == recipe?.id
            ToggleButton(
                checked = checked,
                onCheckedChange = { onRecipe(recipe) },
                modifier = Modifier.semantics { role = Role.RadioButton; selected = checked },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) { Text(recipe?.name ?: stringResource(R.string.free_brew)) }
        }
    }
}

/** An amount on a filled pill, in g for the beans and ml for the water; a tap edits it. */
@Composable
private fun Amount(
    grams: Double?,
    @StringRes unit: Int,
    locale: Locale,
    rollChanges: Boolean = false,
    still: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = Spacing.larger, vertical = Spacing.large), horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
            val shown = "${grams?.let { Format.grams(it, locale) } ?: "–"} ${stringResource(unit)}"
            if (rollChanges) {
                AnimatedContent(shown, transitionSpec = { filterNumberRoll(still) }, label = "filter dose") { value ->
                    Text(value, style = MaterialTheme.typography.titleLarge.merge(TabularFlex).merge(flex(700)))
                }
            } else {
                Text(shown, style = MaterialTheme.typography.titleLarge.merge(TabularFlex).merge(flex(700)))
            }
        }
    }
}

/** A free French press steeps for this long, from the first water (#218). */
@Composable
private fun SteepField(steepMs: Long, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(top = Spacing.large).fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick).testTag("press-steep-field"),
    ) {
        Row(Modifier.padding(horizontal = Spacing.larger, vertical = Spacing.large), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.guide_steep), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatClockText(steepMs), style = MaterialTheme.typography.titleLarge.merge(TabularFlex).merge(flex(700)))
        }
    }
}

@Composable
private fun SteepDialog(initial: String, onDone: (Long) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val typed = parseClockText(text)?.takeIf { it in BrewLimits.STEEP_MS }
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                label = { Text(stringResource(R.string.steep_time_field)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("press-steep-input"),
            )
        },
        confirmButton = { TextButton(onClick = { typed?.let(onDone) }, enabled = typed != null) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun GramsDialog(label: Int, initial: String, onDone: (Double) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val typed = text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it < 2000 }
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(6) },
                label = { Text(stringResource(label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = { TextButton(onClick = { typed?.let(onDone) }, enabled = typed != null) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
