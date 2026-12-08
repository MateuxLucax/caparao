package dev.mateux.caparao.ui.recipes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.PlanPoint
import dev.mateux.caparao.ui.components.Subline
import dev.mateux.caparao.ui.components.TonalRow
import dev.mateux.caparao.ui.components.groupedShape
import dev.mateux.caparao.ui.components.planOf
import dev.mateux.caparao.ui.theme.ModeTheme
import dev.mateux.caparao.ui.theme.TabularFlex
import dev.mateux.caparao.ui.theme.animationsOff
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.components.BrewModeGroup
import dev.mateux.caparao.ui.components.ConfirmDialog
import dev.mateux.caparao.ui.components.RecipeForm
import dev.mateux.caparao.ui.components.RecipeForm.Field
import dev.mateux.caparao.ui.components.RecipeForm.StepError
import dev.mateux.caparao.ui.components.StepForm
import dev.mateux.caparao.ui.components.SystemBack
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeEditorScreen(viewModel: RecipeEditorViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.closed) { if (state.closed) onClose() }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val close = { if (state.dirty) confirmDiscard = true else onClose() }
    SystemBack(close)
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var methodSheet by rememberSaveable { mutableStateOf(false) }
    if (confirmDiscard) {
        ConfirmDialog(
            title = R.string.discard_changes_title,
            confirmLabel = R.string.discard,
            onConfirm = { confirmDiscard = false; onClose() },
            onDismiss = { confirmDiscard = false },
            destructive = true,
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = R.string.delete_recipe_title,
            text = R.string.delete_recipe_text,
            confirmLabel = R.string.delete,
            onConfirm = { confirmDelete = false; viewModel.delete() },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
    val form = state.form
    ModeTheme(form?.mode) {
        Scaffold(
            topBar = {
                AppTopBar(
                    title = null,
                    onBack = close,
                    actions = {
                        if (form != null) {
                            val method = form.method.ifBlank { stringResource(R.string.recipe_method) }
                            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { methodSheet = true }, modifier = Modifier.testTag("recipe-method")) {
                                Text("${stringResource(form.mode.label)} · $method", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null, Modifier.padding(start = Spacing.tiny).size(18.dp))
                            }
                        }
                        if (!state.isNew) {
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { confirmDelete = true }) {
                                Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.delete))
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (form != null) {
                    Button(
                        onClick = viewModel::save,
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
                            .padding(horizontal = Spacing.extraLarge, vertical = Spacing.small).height(ButtonDefaults.MediumContainerHeight),
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(R.string.recipe_save), style = MaterialTheme.typography.titleMedium) }
                }
            },
        ) { padding ->
            if (form == null) return@Scaffold
            Column(
                Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.extraLarge, vertical = Spacing.small).testTag("recipe-editor"),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                Form(form, state.errors, viewModel)
            }
            if (methodSheet) {
                ModalBottomSheet(onDismissRequest = { methodSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                    Column(
                        Modifier.padding(start = Spacing.extraLarge, end = Spacing.extraLarge, bottom = Spacing.extraLarge).imePadding(),
                        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
                    ) {
                        Text(stringResource(R.string.recipe_method), style = MaterialTheme.typography.titleLarge)
                        if (state.isNew) {
                            BrewModeGroup(form.mode, { mode ->
                                viewModel.edit { RecipeForm.new(mode).copy(name = it.name, dose = it.dose, grind = it.grind, temp = it.temp, notes = it.notes) }
                            })
                        }
                        Method(form, Field.METHOD in state.errors, viewModel)
                        Button(shapes = ButtonDefaults.shapes(), onClick = { methodSheet = false }, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.done)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Form(form: RecipeForm, errors: Set<Field>, viewModel: RecipeEditorViewModel) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Text(stringResource(R.string.recipe_eyebrow), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        val nameLabel = stringResource(R.string.recipe_name)
        BasicTextField(
            value = form.name,
            onValueChange = { v -> viewModel.edit { it.copy(name = v.take(80)) } },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = nameLabel },
            textStyle = MaterialTheme.typography.headlineMedium.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            decorationBox = { inner ->
                Box {
                    if (form.name.isEmpty()) Text(nameLabel, style = MaterialTheme.typography.headlineMedium, color = colors.onSurfaceVariant)
                    inner()
                }
            },
        )
        if (Field.NAME in errors) ErrorText(R.string.required)
        if (Field.METHOD in errors) ErrorText(R.string.recipe_error_method)
    }
    Result(form, locale)
    val step = if (form.mode == BrewMode.ESPRESSO) 0.1 else 0.5
    GroupedRows {
        val count = 4
        FieldRow(R.string.recipe_dose, form.dose, Field.DOSE in errors, 0, count, Input.DECIMAL, stringResource(R.string.unit_grams), { v -> viewModel.edit { it.copy(dose = v) } }) { d ->
            viewModel.edit { it.copy(dose = nudge(it.dose, d * 0.5, locale)) }
        }
        FieldRow(R.string.recipe_ratio, form.ratio, Field.RATIO in errors, 1, count, Input.DECIMAL, null, { v -> viewModel.edit { it.copy(ratio = v) } }, prefix = "1:") { d ->
            viewModel.edit { it.copy(ratio = nudge(it.ratio, d * step, locale)) }
        }
        FieldRow(
            R.string.recipe_grind, form.grind, Field.GRIND in errors, 2, count, Input.INTEGER, null, { v -> viewModel.edit { it.copy(grind = v) } },
            less = stringResource(R.string.recipe_grind_decrease), more = stringResource(R.string.recipe_grind_increase),
        ) { d -> viewModel.edit { it.copy(grind = ((it.grind.toIntOrNull() ?: 0) + d).toString()) } }
        FieldRow(R.string.recipe_temp_short, form.temp, Field.TEMP in errors, 3, count, Input.INTEGER, stringResource(R.string.unit_celsius), { v -> viewModel.edit { it.copy(temp = v) } }) { d ->
            viewModel.edit { it.copy(temp = ((it.temp.toIntOrNull() ?: 93) + d).toString()) }
        }
    }
    if (Field.DOSE in errors) ErrorText(R.string.recipe_error_dose)
    if (Field.RATIO in errors) ErrorText(R.string.recipe_error_ratio)
    if (Field.GRIND in errors) ErrorText(R.string.recipe_error_grind)
    if (Field.TEMP in errors) ErrorText(R.string.recipe_error_temp)
    if (form.mode == BrewMode.ESPRESSO) {
        Window(form, Field.WINDOW in errors, viewModel)
    } else {
        Steps(form, Field.STEPS in errors, Field.WINDOW in errors, viewModel)
    }
    Notes(form, viewModel)
}

@Composable
private fun Result(form: RecipeForm, locale: java.util.Locale) {
    val grams = form.targetGrams
    val still = animationsOff()
    val flash = remember { Animatable(0f) }
    var seen by remember { mutableStateOf(grams) }
    LaunchedEffect(grams) {
        if (grams != seen && !still) { flash.snapTo(1f); flash.animateTo(0f, tween(900)) }
        seen = grams
    }
    val colors = MaterialTheme.colorScheme
    val espresso = form.mode == BrewMode.ESPRESSO
    Column {
        HugeNumber(
            grams?.let { Format.grams(it, locale) } ?: "–",
            stringResource(if (espresso) R.string.unit_grams else R.string.unit_ml),
            Modifier.testTag("recipe-water"),
            color = lerp(colors.onSurface, colors.primary, flash.value),
        )
        Subline(stringResource(if (espresso) R.string.recipe_yield_caption else R.string.recipe_water_caption))
    }
}

internal fun nudge(text: String, delta: Double, locale: java.util.Locale): String {
    val next = ((RecipeForm.number(text) ?: 0.0) + delta).coerceAtLeast(0.0)
    return RecipeForm.plain(Math.round(next * 10) / 10.0, locale)
}

@Composable
private fun FieldRow(
    label: Int,
    value: String,
    error: Boolean,
    index: Int,
    count: Int,
    input: Input,
    suffix: String?,
    onValue: (String) -> Unit,
    prefix: String? = null,
    less: String? = null,
    more: String? = null,
    onStep: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val name = stringResource(label)
    val haptic = LocalHapticFeedback.current
    TonalRow(index = index, count = count, color = if (error) colors.errorContainer else colors.surfaceContainer) {
        Text(name, Modifier.weight(1f).padding(vertical = Spacing.medium), style = MaterialTheme.typography.titleSmall, color = if (error) colors.onErrorContainer else colors.onSurface)
        FilledTonalIconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onStep(-1) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(40.dp)) {
            Icon(painterResource(R.drawable.ic_remove), less ?: stringResource(R.string.adjustment_less, name))
        }
        Row(Modifier.width(88.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            val style = MaterialTheme.typography.titleMedium.merge(TabularFlex)
            prefix?.let { Text(it, style = style, color = colors.onSurfaceVariant) }
            CellInput(value, onValue, input, Modifier.width(IntrinsicSize.Max).widthIn(min = 20.dp), description = name, textStyle = style)
            suffix?.let { Text(" $it", style = style, color = colors.onSurfaceVariant, maxLines = 1) }
        }
        FilledTonalIconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onStep(1) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(40.dp)) {
            Icon(painterResource(R.drawable.ic_add), more ?: stringResource(R.string.adjustment_more, name))
        }
    }
}

@Composable
private fun Window(form: RecipeForm, error: Boolean, viewModel: RecipeEditorViewModel) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleMedium.merge(TabularFlex)
    TonalRow(color = if (error) colors.errorContainer else colors.surfaceContainer) {
        Text(
            stringResource(if (form.mode == BrewMode.ESPRESSO) R.string.recipe_shot_time else R.string.recipe_ideal_time),
            Modifier.weight(1f).padding(vertical = Spacing.medium),
            style = MaterialTheme.typography.titleSmall,
        )
        CellInput(form.minTime, { v -> viewModel.edit { it.copy(minTime = v) } }, Input.CLOCK, Modifier.width(IntrinsicSize.Max).widthIn(min = 24.dp), stringResource(R.string.recipe_window_min), textStyle = style)
        Text("–", color = colors.onSurfaceVariant, style = style)
        CellInput(form.maxTime, { v -> viewModel.edit { it.copy(maxTime = v) } }, Input.CLOCK, Modifier.width(IntrinsicSize.Max).widthIn(min = 24.dp).padding(end = Spacing.small), stringResource(R.string.recipe_window_max), textStyle = style)
    }
    if (error) ErrorText(if (form.mode == BrewMode.ESPRESSO) R.string.recipe_error_window else R.string.recipe_error_total_time)
}

@Composable
private fun Notes(form: RecipeForm, viewModel: RecipeEditorViewModel) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (form.notes.isBlank() && !open) {
        TextButton(shapes = ButtonDefaults.shapes(), onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
            Text(stringResource(R.string.recipe_add_note), Modifier.padding(start = Spacing.small))
        }
    } else {
        Cell(form.notes, { v -> viewModel.edit { it.copy(notes = v) } }, R.string.recipe_notes, false, CellShape, Modifier.fillMaxWidth().heightIn(min = CellHeight), input = Input.TEXT, singleLine = false)
    }
}

@Composable
private fun Method(form: RecipeForm, error: Boolean, viewModel: RecipeEditorViewModel) {
    val methods = RecipeForm.METHODS.getValue(form.mode)
    var custom by rememberSaveable(form.mode) { mutableStateOf(form.method.isNotBlank() && form.method !in methods) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        methods.forEach { method ->
            FilterChip(
                selected = !custom && form.method == method,
                onClick = { custom = false; viewModel.edit { it.copy(method = method) } },
                label = { Text(method) },
            )
        }
        FilterChip(
            selected = custom,
            onClick = { if (!custom) { custom = true; viewModel.edit { it.copy(method = "") } } },
            label = { Text(stringResource(R.string.method_other)) },
        )
    }
    if (custom) {
        Cell(form.method, { v -> viewModel.edit { it.copy(method = v) } }, R.string.recipe_method, error, CellShape, Modifier.fillMaxWidth().height(CellHeight), input = Input.TEXT)
    }
    if (error) ErrorText(R.string.required)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Steps(form: RecipeForm, error: Boolean, windowError: Boolean, viewModel: RecipeEditorViewModel) {
    val steps = form.steps
    val stepErrors = if (error) form.stepErrors() else steps.map { emptyList() }
    var open by rememberSaveable { mutableStateOf(-1) }
    Text(stringResource(R.string.recipe_steps), Modifier.padding(top = Spacing.small).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    Window(form, windowError, viewModel)
    PlanDrawing(form)
    var dragging by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableStateOf(0f) }
    var rowHeight by remember { mutableStateOf(0) }
    val gap = with(LocalDensity.current) { 2.dp.toPx() }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        steps.forEachIndexed { index, step ->
            val current by rememberUpdatedState(index)
            val count by rememberUpdatedState(steps.size)
            StepSummary(
                index,
                step,
                stepErrors[index],
                groupedShape(index, steps.size),
                Modifier
                    .onSizeChanged { rowHeight = it.height }
                    .zIndex(if (dragging == index) 1f else 0f)
                    .graphicsLayer { translationY = if (dragging == index) dragOffset else 0f },
                handle = Modifier.pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragging = current; dragOffset = 0f },
                        onDragEnd = { dragging = -1; dragOffset = 0f },
                        onDragCancel = { dragging = -1; dragOffset = 0f },
                    ) { change, amount ->
                        change.consume()
                        dragOffset += amount.y
                        val slot = rowHeight + gap
                        if (dragOffset > slot / 2 && dragging < count - 1) {
                            viewModel.moveStep(dragging, dragging + 1); dragging += 1; dragOffset -= slot
                        } else if (dragOffset < -slot / 2 && dragging > 0) {
                            viewModel.moveStep(dragging, dragging - 1); dragging -= 1; dragOffset += slot
                        }
                    }
                },
                onMoveUp = if (index > 0) ({ viewModel.moveStep(index, index - 1) }) else null,
                onMoveDown = if (index < steps.lastIndex) ({ viewModel.moveStep(index, index + 1) }) else null,
                onRemove = { viewModel.removeStep(index) },
            ) { open = index }
        }
    }
    if (error && stepErrors.all { it.isEmpty() }) {
        ErrorText(if (steps.isEmpty()) R.string.recipe_error_no_steps else R.string.recipe_error_no_steep)
    }
    TextButton(shapes = ButtonDefaults.shapes(), onClick = { viewModel.addStep(); open = steps.size }) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
        Text(stringResource(R.string.add_step), Modifier.padding(start = Spacing.small))
    }
    steps.getOrNull(open)?.let { step ->
        ModalBottomSheet(onDismissRequest = { open = -1 }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            StepSheet(
                open,
                step,
                stepErrors[open],
                stepKindsFor(form.mode),
                onChange = { viewModel.updateStep(open, it) },
                onRemove = { val index = open; open = -1; viewModel.removeStep(index) },
                onMoveUp = if (open > 0) ({ viewModel.moveStep(open, open - 1); open -= 1 }) else null,
                onMoveDown = if (open < steps.lastIndex) ({ viewModel.moveStep(open, open + 1); open += 1 }) else null,
                onDone = { open = -1 },
            )
        }
    }
}

@Composable
private fun StepSheet(
    index: Int,
    step: StepForm,
    errors: List<StepError>,
    allowedKinds: List<StepKind>,
    onChange: (StepForm) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDone: () -> Unit,
) {
    val cell = Modifier.height(CellHeight)
    Column(Modifier.padding(start = Spacing.extraLarge, end = Spacing.extraLarge, bottom = Spacing.extraLarge).imePadding(), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.step_sheet_title, index + 1), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onMoveUp?.invoke() }, enabled = onMoveUp != null) {
                Icon(painterResource(R.drawable.ic_arrow_upward), contentDescription = stringResource(R.string.step_move_up))
            }
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onMoveDown?.invoke() }, enabled = onMoveDown != null) {
                Icon(painterResource(R.drawable.ic_arrow_downward), contentDescription = stringResource(R.string.step_move_down))
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            allowedKinds.forEach { kind ->
                FilterChip(selected = step.kind == kind, onClick = { onChange(step.copy(kind = kind)) }, label = { Text(stringResource(kind.label)) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            if (step.kind.pours) {
                Cell(step.weight, { onChange(step.copy(weight = it)) }, R.string.step_weight, errors.any { it.isWeight }, CellShape, cell.weight(1f), suffix = stringResource(R.string.unit_grams))
            }
            Cell(step.start, { onChange(step.copy(start = it)) }, R.string.step_start, errors.any { it.isStart }, CellShape, cell.weight(1f), input = Input.CLOCK)
            if (step.kind.pours) {
                Cell(step.flowTarget, { onChange(step.copy(flowTarget = it)) }, R.string.step_flow_target, errors.any { it == StepError.FlowNotPositive }, CellShape, cell.weight(1f), suffix = stringResource(R.string.unit_grams_per_second))
            }
        }
        errors.forEach { StepErrorText(it) }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.extraSmall), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onRemove, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(R.string.remove_step))
            }
            Button(shapes = ButtonDefaults.shapes(), onClick = onDone) { Text(stringResource(R.string.done)) }
        }
    }
}

internal fun formPlan(form: RecipeForm): List<PlanPoint> {
    var last = 0L
    val steps = form.steps.mapNotNull { step ->
        val start = (RecipeForm.clock(step.start) ?: last).coerceAtLeast(last).also { last = it }
        RecipeStep(step.kind, RecipeForm.number(step.weight), start, RecipeForm.number(step.flowTarget))
    }
    return planOf(steps)
}

@Composable
private fun PlanDrawing(form: RecipeForm) {
    val plan = formPlan(form)
    if (plan.size < 2) return
    val colors = MaterialTheme.colorScheme
    val min = RecipeForm.clock(form.minTime)
    val max = RecipeForm.clock(form.maxTime)
    val end = maxOf(plan.last().atMs, max ?: 0L).coerceAtLeast(1L) * 1.08f
    val top = plan.maxOf { it.grams }.coerceAtLeast(1.0).toFloat() * 1.1f
    Canvas(Modifier.fillMaxWidth().height(96.dp).clearAndSetSemantics {}) {
        fun x(ms: Long) = ms / end * size.width
        fun y(g: Double) = size.height - (g.toFloat() / top) * size.height
        if (min != null && max != null && max > min) {
            drawRoundRect(colors.secondaryContainer, Offset(x(min), 0f), Size(x(max) - x(min), size.height), CornerRadius(6.dp.toPx()))
        }
        val path = Path().apply {
            moveTo(x(plan.first().atMs), y(plan.first().grams))
            plan.drop(1).forEach { lineTo(x(it.atMs), y(it.grams)) }
        }
        drawPath(path, colors.onSurfaceVariant, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx()))))
        plan.filterIndexed { i, _ -> i % 2 == 1 }.forEach { drawCircle(colors.primary, 4.dp.toPx(), Offset(x(it.atMs), y(it.grams))) }
        drawLine(colors.outlineVariant, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }
}

@Composable
private fun StepSummary(
    index: Int,
    step: StepForm,
    errors: List<StepError>,
    shape: Shape,
    modifier: Modifier,
    handle: Modifier,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onRemove: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val error = errors.isNotEmpty()
    val summary = buildList {
        if (step.kind.pours && step.weight.isNotBlank()) add(stringResource(R.string.step_summary_weight, step.weight))
        RecipeForm.clock(step.start)?.let { add(RecipeForm.clockText(it)) }
        if (step.kind.pours && step.flowTarget.isNotBlank()) add(step.flowTarget + " " + stringResource(R.string.unit_grams_per_second))
    }.joinToString(" · ")
    val moveUp = stringResource(R.string.step_move_up)
    val moveDown = stringResource(R.string.step_move_down)
    val remove = stringResource(R.string.remove_step)
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).clip(shape).background(if (error) colors.errorContainer.copy(alpha = 0.4f) else colors.surfaceContainer).clickable(onClick = onClick)
            .semantics {
                customActions = listOfNotNull(
                    onMoveUp?.let { CustomAccessibilityAction(moveUp) { it(); true } },
                    onMoveDown?.let { CustomAccessibilityAction(moveDown) { it(); true } },
                    CustomAccessibilityAction(remove) { onRemove(); true },
                )
            }
            .padding(start = Spacing.large, top = Spacing.small, bottom = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.large),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CookieBadge(
            (index + 1).toString(),
            size = 36.dp,
            container = if (error) colors.errorContainer else colors.primaryContainer,
            content = if (error) colors.onErrorContainer else colors.onPrimaryContainer,
        )
        Column(Modifier.weight(1f)) {
            Text(stringResource(step.kind.label), style = MaterialTheme.typography.titleMedium)
            if (summary.isNotEmpty()) Text(summary, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
            errors.forEach { StepErrorText(it) }
        }
        Box(handle.size(48.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_drag_handle), contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}

private val CellHeight = 56.dp
private val CellShape: Shape @Composable get() = MaterialTheme.shapes.medium

private enum class Input { TEXT, DECIMAL, INTEGER, CLOCK }

@Composable
private fun GrindCell(value: String, isError: Boolean, onValue: (String) -> Unit, modifier: Modifier) {
    val valueNumber = value.toIntOrNull()
    val label = stringResource(R.string.recipe_grind)
    val decrease = stringResource(R.string.recipe_grind_decrease)
    val increase = stringResource(R.string.recipe_grind_increase)
    CellInput(value, onValue, Input.INTEGER, modifier, description = label) { inner ->
        CellBox(R.string.recipe_grind, isError, CellShape, Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { inner() }
                IconButton(
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { valueNumber?.let { onValue((it - 1).toString()) } },
                    modifier = Modifier.size(32.dp).semantics { contentDescription = decrease },
                    enabled = valueNumber != null,
                ) { Text("−", style = MaterialTheme.typography.titleMedium) }
                IconButton(
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { onValue(((valueNumber ?: 0) + 1).toString()) },
                    modifier = Modifier.size(32.dp).semantics { contentDescription = increase },
                ) { Text("+", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

@Composable
private fun Cell(
    value: String,
    onValue: (String) -> Unit,
    label: Int,
    isError: Boolean,
    shape: Shape,
    modifier: Modifier,
    prefix: String? = null,
    suffix: String? = null,
    input: Input = Input.DECIMAL,
    singleLine: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val colors = MaterialTheme.colorScheme
    CellInput(value, onValue, input, modifier, singleLine = singleLine, textStyle = textStyle) { inner ->
        CellBox(label, isError, shape, if (singleLine) Modifier.fillMaxSize() else Modifier.fillMaxWidth().heightIn(min = CellHeight)) {
            Row(verticalAlignment = Alignment.Bottom) {
                prefix?.let { Text(it, style = textStyle, color = colors.onSurfaceVariant) }
                Box(Modifier.weight(1f)) { inner() }
                suffix?.let { Text(it, style = textStyle, color = colors.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun CellBox(
    label: Int,
    isError: Boolean,
    shape: Shape,
    modifier: Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.background(if (isError) colors.errorContainer else container, shape).padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = if (isError) colors.onErrorContainer else colors.onSurfaceVariant, maxLines = 1)
        content()
    }
}

@Composable
private fun CellInput(
    value: String,
    onValue: (String) -> Unit,
    input: Input,
    modifier: Modifier,
    description: String? = null,
    singleLine: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    decoration: @Composable (@Composable () -> Unit) -> Unit = { it() },
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        decorationBox = decoration,
        value = value,
        onValueChange = { v ->
            onValue(
                when (input) {
                    Input.TEXT -> v.take(80)
                    Input.CLOCK -> v.filter { it.isDigit() || it == ':' }.take(5)
                    Input.INTEGER -> v.filterIndexed { index, char -> char.isDigit() || (index == 0 && char == '-') }.take(11)
                    Input.DECIMAL -> v.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                },
            )
        },
        modifier = if (description != null) modifier.semantics { contentDescription = description } else modifier,
        singleLine = singleLine,
        textStyle = textStyle.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = when (input) {
            Input.TEXT -> KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            Input.CLOCK -> KeyboardOptions(keyboardType = KeyboardType.Number)
            Input.INTEGER -> KeyboardOptions(keyboardType = KeyboardType.Number)
            Input.DECIMAL -> KeyboardOptions(keyboardType = KeyboardType.Decimal)
        },
    )
}

@Composable
private fun ErrorText(id: Int) = Text(stringResource(id), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun StepErrorText(error: StepError) {
    val locale = LocalConfiguration.current.locales[0]
    val text = when (error) {
        StepError.StartFormat -> stringResource(R.string.recipe_error_step_clock)
        StepError.StartsBeforePrevious -> stringResource(R.string.recipe_error_step_starts_before)
        is StepError.PourNotAbove -> stringResource(R.string.recipe_error_step_pour_above, RecipeForm.plain(error.previousGrams, locale))
        StepError.PourAboveLimit -> stringResource(R.string.recipe_error_step_pour_limit, RecipeForm.plain(BrewLimits.WATER_GRAMS.endInclusive, locale))
        StepError.FlowNotPositive -> stringResource(R.string.recipe_error_step_flow)
        StepError.SteepNotLast -> stringResource(R.string.recipe_error_step_steep_last)
    }
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

private val StepError.isStart get() = this == StepError.StartFormat || this == StepError.StartsBeforePrevious
private val StepError.isWeight get() = this is StepError.PourNotAbove || this == StepError.PourAboveLimit

internal fun stepKindsFor(mode: BrewMode): List<StepKind> =
    StepKind.entries.filter { (it != StepKind.STIR && it != StepKind.PRESS) || mode == BrewMode.FRENCH_PRESS }

