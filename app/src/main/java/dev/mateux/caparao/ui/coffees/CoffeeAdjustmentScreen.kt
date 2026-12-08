package dev.mateux.caparao.ui.coffees

import dev.mateux.caparao.ui.theme.SectionHeading
import dev.mateux.caparao.ui.theme.ModeTheme
import dev.mateux.caparao.ui.components.groupedShape
import dev.mateux.caparao.ui.components.EnergyHeader
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BagRecipeAdjustmentHistory
import dev.mateux.caparao.model.BagRecipeAdjustmentReason
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.components.ConfirmDialog
import dev.mateux.caparao.ui.components.GrindInputDialog
import dev.mateux.caparao.ui.components.Stepper
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Spacing
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoffeeAdjustmentScreen(viewModel: CoffeeAdjustmentViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    LaunchedEffect(state.closed) { if (state.closed) onClose() }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var typingGrind by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    ModeTheme(state.recipe?.mode) {
    Scaffold(
        topBar = { AppTopBar(title = null, onBack = onClose) },
        bottomBar = {
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = viewModel::save,
                enabled = state.dirty,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.extraLarge, vertical = Spacing.medium).height(56.dp),
            ) { Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium) }
        },
    ) { padding ->
        val recipe = state.recipe ?: return@Scaffold
        val g = stringResource(R.string.unit_grams)
        val c = stringResource(R.string.unit_celsius)
        val rows = if (recipe.waterTempCelsius != null) 3 else 2
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.extraLarge, vertical = Spacing.small),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            EnergyHeader(
                stringResource(R.string.adjustment_eyebrow, state.bagName),
                recipe.name,
                Modifier.padding(bottom = Spacing.large).semantics { heading() },
                titleSize = 30.sp,
            )
            AdjustmentStepper(
                R.string.recipe_grind,
                recipe.grind?.let { stringResource(R.string.adjustment_recipe_value, it.toString()) },
                state.grind?.toString() ?: "–",
                changed = state.grind != recipe.grind,
                shape = groupedShape(0, rows),
                onLess = { viewModel.stepGrind(-1) },
                onMore = { viewModel.stepGrind(1) },
                onValueClick = { typingGrind = true },
                valueClickLabel = stringResource(R.string.prep_grind_type),
                valueTag = "adjustment-grind",
            )
            recipe.waterTempCelsius?.let { recipeTemp ->
                AdjustmentStepper(
                    R.string.recipe_temp_short,
                    stringResource(R.string.adjustment_recipe_value, "$recipeTemp $c"),
                    "${state.temp} $c",
                    changed = state.temp != recipeTemp,
                    shape = groupedShape(1, rows),
                    onLess = { viewModel.stepTemp(-1) },
                    onMore = { viewModel.stepTemp(1) },
                )
            }
            val total = Format.grams(state.dose * recipe.targetRatio, locale)
            AdjustmentStepper(
                R.string.recipe_dose,
                stringResource(R.string.adjustment_recipe_value, "${Format.grams(recipe.doseGrams, locale)} $g") + " · " +
                    stringResource(if (recipe.mode == BrewMode.ESPRESSO) R.string.adjustment_yield else R.string.adjustment_water, total),
                "${Format.grams(state.dose, locale)} $g",
                changed = state.dose != recipe.doseGrams,
                shape = groupedShape(rows - 1, rows),
                onLess = { viewModel.stepDose(-0.5) },
                onMore = { viewModel.stepDose(0.5) },
            )
            TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmReset = true }, enabled = state.adjusted, modifier = Modifier.padding(top = Spacing.small)) {
                Text(stringResource(R.string.adjustment_reset))
            }
            if (history.isNotEmpty()) {
                Text(
                    stringResource(R.string.adjustment_history),
                    Modifier.padding(top = Spacing.large, bottom = Spacing.medium).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium.merge(SectionHeading),
                    color = MaterialTheme.colorScheme.primary,
                )
                history.forEachIndexed { index, entry -> HistoryLine(entry, locale, last = index == history.lastIndex) }
            }
            Spacer(Modifier.height(Spacing.large))
        }
    }
    }
    if (typingGrind) {
        GrindInputDialog(state.grind, onDone = { viewModel.setGrind(it); typingGrind = false }, onDismiss = { typingGrind = false })
    }
    if (confirmReset) {
        ConfirmDialog(
            title = R.string.adjustment_reset_title,
            text = R.string.adjustment_reset_text,
            confirmLabel = R.string.adjustment_reset,
            onConfirm = { confirmReset = false; viewModel.reset() },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun AdjustmentStepper(
    label: Int,
    recipeValue: String?,
    value: String,
    changed: Boolean,
    shape: Shape,
    onLess: () -> Unit,
    onMore: () -> Unit,
    onValueClick: (() -> Unit)? = null,
    valueClickLabel: String? = null,
    valueTag: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val name = stringResource(label)
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainer, shape).padding(start = Spacing.large, end = Spacing.medium, top = Spacing.large, bottom = Spacing.large),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            recipeValue?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
        }
        Stepper(name, onLess, onMore, buttonSize = 44.dp) {
            Text(
                value,
                Modifier.widthIn(min = 84.dp)
                    .then(if (onValueClick != null) Modifier.clip(MaterialTheme.shapes.medium).clickable(onClickLabel = valueClickLabel, role = Role.Button, onClick = onValueClick) else Modifier)
                    .then(if (valueTag != null) Modifier.testTag(valueTag) else Modifier)
                    .padding(horizontal = Spacing.extraSmall)
                    .semantics { contentDescription = "$name $value" },
                style = MaterialTheme.typography.titleLarge,
                color = if (changed) colors.primary else colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HistoryLine(entry: BagRecipeAdjustmentHistory, locale: Locale, last: Boolean) {
    val g = stringResource(R.string.unit_grams)
    val c = stringResource(R.string.unit_celsius)
    val asRecipe = stringResource(R.string.adjustment_as_recipe)
    val changes = buildList {
        if (entry.oldGrind != entry.newGrind) {
            add(stringResource(R.string.adjustment_change_grind, entry.oldGrind?.toString() ?: asRecipe, entry.newGrind?.toString() ?: asRecipe))
        }
        if (entry.oldWaterTempCelsius != entry.newWaterTempCelsius) {
            add(stringResource(R.string.adjustment_change_temp, entry.oldWaterTempCelsius?.let { "$it $c" } ?: asRecipe, entry.newWaterTempCelsius?.let { "$it $c" } ?: asRecipe))
        }
        if (entry.oldDoseGrams != entry.newDoseGrams) {
            add(stringResource(R.string.adjustment_change_dose, entry.oldDoseGrams?.let { "${Format.grams(it, locale)} $g" } ?: asRecipe, entry.newDoseGrams?.let { "${Format.grams(it, locale)} $g" } ?: asRecipe))
        }
        if (!entry.oldTuned && entry.newTuned) add(stringResource(R.string.adjustment_tuned))
    }
    val suggested = entry.reason == BagRecipeAdjustmentReason.SUGGESTION
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(24.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 4.dp).size(12.dp).background(if (suggested) colors.primary else colors.primaryContainer, CircleShape))
            if (!last) {
                Canvas(Modifier.weight(1f).width(2.dp)) {
                    drawLine(
                        colors.outlineVariant,
                        Offset(size.width / 2, 4.dp.toPx()),
                        Offset(size.width / 2, size.height),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 6.dp.toPx())),
                    )
                }
            }
        }
        Column(Modifier.padding(start = Spacing.medium, bottom = Spacing.large)) {
            Text(Format.dateTime(entry.changedAt, locale) + " · " + changes.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(when (entry.reason) {
                    BagRecipeAdjustmentReason.SUGGESTION -> R.string.adjustment_from_suggestion
                    BagRecipeAdjustmentReason.COPIED_FROM_ANOTHER_BAG -> R.string.adjustment_copied_from_another_bag
                    BagRecipeAdjustmentReason.MANUAL -> R.string.adjustment_manual
                }),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
