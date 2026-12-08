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
import androidx.compose.foundation.verticalScroll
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
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.StepperRow
import dev.mateux.caparao.ui.components.ValueRow

import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.TabularFlex
import dev.mateux.caparao.ui.theme.flex
import java.util.Locale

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
    fun tick() { if (espresso) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    fun filterTick() { if (filter) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    var summaryRecipe by remember { mutableStateOf(espressoRecipe) }
    LaunchedEffect(espressoRecipe) { espressoRecipe?.let { summaryRecipe = it } }
    var editing by rememberSaveable { mutableStateOf<Editing?>(null) }
    var editingSteep by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(Spacing.extraLarge), horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.recipes.isNotEmpty()) RecipeChips(state, onRecipe)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = Spacing.large),
            verticalArrangement = Arrangement.Center,
        ) {
        AnimatedVisibility(visible = espressoRecipe != null, enter = reveal(still), exit = conceal(still)) {
            summaryRecipe?.let { EspressoRecipeSummary(it, locale, still) }
        }
        AnimatedVisibility(visible = filterRecipe != null, enter = reveal(still), exit = conceal(still)) {
            filterRecipe?.let {
                FilterRecipePlan(state, it, locale, still, onWater = onFilterWater, onNudge = ::filterTick) { editing = Editing.DOSE }
            }
        }
        AnimatedVisibility(visible = espressoRecipe == null && filterRecipe == null, enter = reveal(still), exit = conceal(still)) {
            Column(Modifier.fillMaxWidth()) {
                HugeNumber(
                    state.plannedWater?.let { Format.grams(it, locale) } ?: "–",
                    stringResource(R.string.unit_ml),
                    if (espresso) Modifier else Modifier.clickable { editing = Editing.WATER },
                )
                Text(
                    stringResource(R.string.ratio_caption),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GroupedRows(Modifier.padding(top = Spacing.extraLarge)) {
                    StepperRow(
                        stringResource(R.string.label_dose),
                        "${state.dose?.let { Format.grams(it, locale) } ?: "–"} ${stringResource(R.string.unit_grams)}",
                        onLess = { onDose(((state.dose ?: 0.0) - step).coerceIn(BrewLimits.DOSE_GRAMS)) },
                        onMore = { onDose(((state.dose ?: 0.0) + step).coerceIn(BrewLimits.DOSE_GRAMS)) },
                        onValueClick = { editing = Editing.DOSE },
                        count = 2,
                    )
                    StepperRow(
                        stringResource(R.string.label_ratio),
                        stringResource(R.string.ratio_value, ratioText(state.targetRatio, locale)),
                        onLess = { tick(); onRatio(state.targetRatio - step) },
                        onMore = { tick(); onRatio(state.targetRatio + step) },
                        lessDescription = stringResource(R.string.ratio_less),
                        moreDescription = stringResource(R.string.ratio_more),
                        index = 1,
                        count = 2,
                    )
                }
                if (state.mode == BrewMode.FRENCH_PRESS) SteepField(state.steepMs) { editingSteep = true }
            }
        }
        }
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
    val g = stringResource(R.string.unit_grams)
    Column(Modifier.fillMaxWidth()) {
        AnimatedContent(Format.grams(water, locale), transitionSpec = { filterNumberRoll(still) }, label = "filter water") { shown ->
            HugeNumber(shown, stringResource(R.string.unit_ml))
        }
        Text(stringResource(R.string.label_water), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GroupedRows(Modifier.padding(top = Spacing.large)) {
            StepperRow(
                stringResource(R.string.label_water),
                "",
                onLess = { onNudge(); onWater((water - FILTER_WATER_STEP_ML).coerceAtLeast(1.0)) },
                onMore = { onNudge(); onWater((water + FILTER_WATER_STEP_ML).coerceAtMost(2000.0)) },
                lessDescription = stringResource(R.string.ratio_less),
                moreDescription = stringResource(R.string.ratio_more),
                count = 3,
            )
            ValueRow(stringResource(R.string.label_dose), "${state.dose?.let { Format.grams(it, locale) } ?: "–"} $g", index = 1, count = 3, onClick = onDose)
            ValueRow(stringResource(R.string.label_ratio), stringResource(R.string.ratio_value, ratioText(recipe.targetRatio, locale)), index = 2, count = 3)
        }
        val plan = recipe.steps.map { step ->
            stringResource(step.kind.label) to listOfNotNull(
                Format.timer((step.targetAtMs / 1000).toInt()),
                step.targetWeightGrams?.let { "${Format.grams(it, locale)} $g" },
            ).joinToString(" · ")
        } + listOfNotNull(idealTime(recipe.notes)?.let { stringResource(R.string.label_time) to it })
        GroupedRows(Modifier.padding(top = Spacing.medium)) {
            plan.forEachIndexed { i, (label, value) -> ValueRow(label, value, index = i, count = plan.size) }
        }
    }
}

private fun filterNumberRoll(still: Boolean) = if (still) {
    EnterTransition.None togetherWith ExitTransition.None
} else {
    (slideInVertically(Motion.standard()) { it / 2 } + fadeIn(Motion.standard())) togetherWith
        (slideOutVertically(Motion.standard()) { -it / 2 } + fadeOut(Motion.standard()))
}

private fun idealTime(notes: String?): String? = notes
    ?.let { Regex("\\d+:\\d{2}(?:\\s*[–-]\\s*\\d+:\\d{2})?").findAll(it).lastOrNull()?.value?.replace('-', '–') }

private enum class Editing { DOSE, WATER }

private fun reveal(still: Boolean): EnterTransition =
    fadeIn(Motion.standardOrSnap(still)) + expandVertically(Motion.standardOrSnap(still))

private fun conceal(still: Boolean): ExitTransition =
    fadeOut(Motion.standardOrSnap(still)) + shrinkVertically(Motion.standardOrSnap(still))

private fun ratioText(ratio: Double, locale: Locale) =
    if (Math.round(ratio * 10) % 10 == 0L) Math.round(ratio).toString() else Format.ratio(ratio, locale)

@Composable
private fun EspressoRecipeSummary(recipe: Recipe, locale: Locale, still: Boolean) {
    val rows = buildList {
        add(stringResource(R.string.label_dose) to amount(recipe.doseGrams, R.string.unit_grams, locale))
        add(stringResource(R.string.label_ratio) to stringResource(R.string.ratio_value, ratioText(recipe.targetRatio, locale)))
        val min = recipe.targetMinMs
        val max = recipe.targetMaxMs
        if (min != null && max != null) {
            add(stringResource(R.string.recipe_window) to stringResource(R.string.espresso_window, (min / 1000).toString(), (max / 1000).toString()))
        }
        recipe.grind?.let { add(stringResource(R.string.recipe_grind) to it.toString()) }
        recipe.waterTempCelsius?.let { add(stringResource(R.string.recipe_temp) to "$it ${stringResource(R.string.unit_celsius)}") }
    }
    Column(Modifier.fillMaxWidth().animateContentSize(Motion.standardOrSnap(still))) {
        HugeNumber(Format.grams(recipe.targetYieldGrams, locale), stringResource(R.string.unit_grams))
        Text(stringResource(R.string.label_yield), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GroupedRows(Modifier.padding(top = Spacing.large)) {
            rows.forEachIndexed { i, (label, value) -> ValueRow(label, value, index = i, count = rows.size) }
        }
        recipe.notes?.takeIf { it.isNotBlank() }?.let { notes ->
            Text(notes, Modifier.padding(top = Spacing.medium), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun amount(grams: Double, @StringRes unit: Int, locale: Locale) = "${Format.grams(grams, locale)} ${stringResource(unit)}"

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
