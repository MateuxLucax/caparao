package dev.mateux.caparao.ui.coffees

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.ui.components.tonalFieldColors
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.CookieShape
import dev.mateux.caparao.ui.components.EnergyHaze
import dev.mateux.caparao.ui.components.EnergyHeader
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.components.TonalRow
import dev.mateux.caparao.ui.theme.TabularFlex
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.wholeGrams
import dev.mateux.caparao.ui.components.RecipeForm
import dev.mateux.caparao.ui.theme.SectionHeading
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.flex
import java.util.Locale

@Composable
private fun StepHeading(step: CoffeeStep, title: Int, text: Int? = null) {
    val index = CoffeeStep.shown.indexOf(step) + 1
    val count = CoffeeStep.shown.size
    val eyebrow = listOfNotNull(
        stringResource(R.string.coffee_step_eyebrow, stringResource(step.label), index, count),
        stringResource(R.string.coffee_optional).takeIf { step.optional },
    ).joinToString(" · ")
    EnergyHeader(
        eyebrow,
        stringResource(title),
        Modifier.semantics { heading() },
        titleSize = 28.sp,
        trailing = { CookieBadge("$index/$count", size = 52.dp) },
    )
    text?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Spacer(Modifier.height(Spacing.extraSmall))
}

@Composable
internal fun StartStep(message: LabelMessage?, onRead: () -> Unit, onByHand: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = Spacing.section),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Box(Modifier.size(144.dp), contentAlignment = Alignment.Center) {
            CookieShape(Modifier.matchParentSize(), MaterialTheme.colorScheme.primaryContainer)
            Icon(painterResource(R.drawable.ic_coffee), contentDescription = null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(
            stringResource(R.string.coffee_start_title), style = MaterialTheme.typography.headlineSmall.merge(flex(700, 85)),
            textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.coffee_start_text), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        message?.let { Text(stringResource(it.text), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error) }
        Button(onClick = onRead, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().height(56.dp).testTag("coffee-label-camera")) {
            Text(stringResource(R.string.coffee_read_label), style = MaterialTheme.typography.titleMedium)
        }
        TextButton(onClick = onByHand, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("coffee-by-hand")) {
            Text(stringResource(R.string.coffee_fill_by_hand))
        }
    }
}

private val LabelMessage.text: Int get() = when (this) {
    LabelMessage.NOTHING_NEW -> R.string.coffee_label_nothing_new
    LabelMessage.MODEL_UNAVAILABLE -> R.string.coffee_label_model_unavailable
    LabelMessage.COULD_NOT_READ -> R.string.coffee_label_could_not_read
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LabelLines(step: CoffeeStep, form: BagForm, draft: LabelDraft, onLine: (String) -> Unit) {
    val lines = draft.candidates.filter { candidate -> labelDestinations(step).any { form.accepts(it, candidate) } }
    if (lines.isEmpty()) return
    Text(stringResource(R.string.coffee_label_review), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val dash = MaterialTheme.colorScheme.primary
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        lines.forEach { line ->
            Text(
                line,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .drawBehind {
                        drawRoundRect(
                            dash, cornerRadius = CornerRadius(8.dp.toPx()),
                            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                        )
                    }
                    .clickable(role = Role.Button) { onLine(line) }
                    .padding(horizontal = Spacing.medium, vertical = Spacing.small)
                    .testTag("coffee-label-$line"),
            )
        }
    }
}

@Composable
internal fun CoffeeFields(
    viewModel: CoffeeEditorViewModel,
    form: BagForm,
    others: List<CoffeeBag>,
    draft: LabelDraft,
    reading: Boolean,
    onLabelLine: (String) -> Unit,
    onRead: () -> Unit,
) {
    StepHeading(CoffeeStep.COFFEE, R.string.coffee_step_title, R.string.coffee_step_coffee_text)
    LabelCard(draft, reading, onRead)
    LabelLines(CoffeeStep.COFFEE, form, draft, onLabelLine)
    Field(form.name, R.string.coffee_name) { viewModel.change(form.copy(name = it.take(80))) }
    Field(
        form.roaster, R.string.coffee_roaster,
        suggestions = coffeeFieldSuggestions(others, form.roaster, form.id, CoffeeBag::roaster),
        onSuggestion = { viewModel.change(form.copy(roaster = it)) },
    ) { viewModel.change(form.copy(roaster = it.take(80))) }
}

@Composable
private fun LabelCard(draft: LabelDraft, reading: Boolean, onRead: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.surfaceContainer)
            .clickable(enabled = !reading, role = Role.Button, onClick = onRead).testTag("coffee-label-camera"),
    ) {
        if (reading || draft.hasRead) EnergyHaze(if (reading) HazeState.THINK else HazeState.DONE, Modifier.fillMaxWidth().height(40.dp), fromTop = true)
        Row(Modifier.padding(Spacing.large), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Box(Modifier.size(44.dp).background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_receipt_long), contentDescription = null, tint = colors.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (draft.hasRead) R.string.coffee_read_another_side else R.string.coffee_read_label), style = MaterialTheme.typography.titleMedium)
                draft.message?.let { Text(stringResource(it.text), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
            }
        }
    }
}

@Composable
internal fun OriginFields(viewModel: CoffeeEditorViewModel, form: BagForm, others: List<CoffeeBag>, draft: LabelDraft, onLabelLine: (String) -> Unit) {
    StepHeading(CoffeeStep.ORIGIN, R.string.coffee_step_origin_title)
    LabelLines(CoffeeStep.ORIGIN, form, draft, onLabelLine)
    Field(form.country, R.string.coffee_country,
        suggestions = coffeeFieldSuggestions(others, form.country, form.id, CoffeeBag::country) +
            listOf(stringResource(R.string.coffee_country_brazil)).filterNot { form.country.equals(it, true) },
        onSuggestion = { viewModel.change(form.copy(country = it)) },
    ) { viewModel.change(form.copy(country = it.take(80))) }
    Field(form.region, R.string.coffee_region,
        suggestions = coffeeFieldSuggestions(others, form.region, form.id, CoffeeBag::region),
        onSuggestion = { viewModel.change(form.copy(region = it)) },
    ) { viewModel.change(form.copy(region = it.take(120))) }
    var farm by rememberSaveable { mutableStateOf(form.farm.isNotBlank()) }
    if (farm || form.farm.isNotBlank()) {
        Field(form.farm, R.string.coffee_farm,
            suggestions = coffeeFieldSuggestions(others, form.farm, form.id, CoffeeBag::farm),
            onSuggestion = { viewModel.change(form.copy(farm = it)) },
        ) { viewModel.change(form.copy(farm = it.take(120))) }
    } else {
        AddLink(R.string.coffee_add_farm) { farm = true }
    }
    Field(form.variety, R.string.coffee_variety,
        suggestions = (coffeeFieldSuggestions(others, form.variety, form.id, CoffeeBag::variety) +
            listOf(R.string.coffee_variety_topazio, R.string.coffee_variety_catuai, R.string.coffee_variety_bourbon, R.string.coffee_variety_geisha).map { stringResource(it) }
                .filterNot { it.equals(form.variety, true) }).distinct().take(6),
        onSuggestion = { viewModel.change(form.copy(variety = it)) },
    ) { viewModel.change(form.copy(variety = it.take(80))) }
    Field(form.process, R.string.coffee_process,
        suggestions = (coffeeFieldSuggestions(others, form.process, form.id, CoffeeBag::process) +
            listOf(R.string.coffee_process_natural, R.string.coffee_process_pulped, R.string.coffee_process_washed, R.string.coffee_process_fermented, R.string.coffee_process_honey).map { stringResource(it) }
                .filterNot { it.equals(form.process, true) }).distinct().take(6),
        onSuggestion = { viewModel.change(form.copy(process = it)) },
    ) { viewModel.change(form.copy(process = it.take(80))) }
    Altitude(form.altitudeMeters) { viewModel.change(form.copy(altitudeMeters = it)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Altitude(value: String, onValue: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.coffee_altitude)
    val meters = value.toIntOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            val style = flex(500).merge(TextStyle(fontSize = 48.sp, letterSpacing = (-0.03).em, color = colors.onSurface))
            BasicTextField(
                value = value,
                onValueChange = { typed ->
                    val digits = typed.filter(Char::isDigit).take(4)
                    onValue(digits.takeIf { it.toIntOrNull() in 0..3000 }.orEmpty())
                },
                modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = 40.dp).semantics { contentDescription = label },
                textStyle = style,
                singleLine = true,
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                decorationBox = { inner -> Box { if (value.isEmpty()) Text("–", style = style.copy(color = colors.onSurfaceVariant)); inner() } },
            )
            Text(" m", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = Spacing.small))
        }
        val shown = (meters ?: 1000).coerceIn(0, 3000).toFloat()
        val sliderState = remember { SliderState(shown, steps = 59, trackRange = 0f..3000f) }
        SideEffect { sliderState.value = shown }
        val words = meters?.let { stringResource(R.string.coffee_altitude_value, it.toString()) } ?: stringResource(R.string.brew_taste_unset)
        Slider(
            state = sliderState,
            onValueChange = { v: Float -> onValue(((v / 50).roundToInt() * 50).toString()) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label; stateDescription = words },
            thumb = { _: SliderState -> CookieBadge("", size = 32.dp, container = if (meters != null) colors.primary else colors.surfaceContainerHighest) },
            track = { trackState: SliderState -> SliderDefaults.Track(sliderState = trackState) },
        )
        Text(stringResource(R.string.coffee_altitude_hint), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun AddLink(label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes()) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
        Text(stringResource(label), Modifier.padding(start = Spacing.small))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BagFields(viewModel: CoffeeEditorViewModel, form: BagForm, others: List<CoffeeBag>, now: () -> Long) {
    var picking by remember { mutableStateOf(false) }
    val usual = remember(others, form.roaster) { usualBagWeight(others, form.roaster) }
    var prefilledFrom by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (form.weight.isBlank() && form.id == null) {
            viewModel.change(form.copy(weight = RecipeForm.plain(usual.first, Locale.ROOT)))
            prefilledFrom = usual.second
        }
    }
    StepHeading(CoffeeStep.BAG, R.string.coffee_step_bag_title)
    val today = remember { now() / DAY * DAY }
    Text(stringResource(R.string.coffee_roast_date), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        val roasted = form.roastedAt?.let { it / DAY * DAY }
        listOf(R.string.coffee_roast_today to today, R.string.coffee_roast_yesterday to today - DAY).forEach { (label, day) ->
            FilterChip(selected = roasted == day, onClick = { viewModel.change(form.copy(roastedAt = day)) }, label = { Text(stringResource(label)) })
        }
        val other = roasted != null && roasted != today && roasted != today - DAY
        FilterChip(
            selected = other,
            onClick = { picking = true },
            label = { Text(if (other) roastDay(form.roastedAt!!) else stringResource(R.string.coffee_roast_pick)) },
            modifier = Modifier.testTag("coffee-roast-date"),
        )
    }
    form.roastedAt?.let { roasted ->
        val days = ((today - roasted / DAY * DAY) / DAY).toInt().coerceAtLeast(0)
        Text(pluralStringResource(R.plurals.coffee_roasted_days_ago, days, days), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
    WeightRow(form.weight, onValue = { prefilledFrom = null; viewModel.change(form.copy(weight = it.take(6))) })
    prefilledFrom?.let {
        Text(stringResource(R.string.coffee_weight_from_roaster, it), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("coffee-weight-from"))
    }
    Species(form.caffeineMgPerGram) { viewModel.change(form.copy(caffeineMgPerGram = it.filter(Char::isDigit).take(2))) }
    if (form.sourceBagId != null) {
        if (form.copiedAdjustmentCount > 0) Text(pluralStringResource(R.plurals.coffee_adjustments_copied, form.copiedAdjustmentCount, form.copiedAdjustmentCount))
        TonalRow(onClick = { viewModel.change(form.copy(finishSource = !form.finishSource)) }) {
            Text(stringResource(R.string.coffee_finish_old_bag), Modifier.weight(1f).padding(vertical = Spacing.medium), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = form.finishSource, onCheckedChange = { viewModel.change(form.copy(finishSource = it)) })
        }
    }
    if (picking) {
        val state = rememberDatePickerState(initialSelectedDateMillis = form.roastedAt ?: now())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.change(form.copy(roastedAt = state.selectedDateMillis))
                    picking = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
}

private const val DAY = 86_400_000L

@Composable
private fun WeightRow(value: String, onValue: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.coffee_weight)
    val step = { delta: Int ->
        val next = ((RecipeForm.number(value) ?: 250.0) + delta).coerceIn(50.0, 5000.0)
        onValue(RecipeForm.plain(next, Locale.ROOT))
    }
    TonalRow {
        Text(label, Modifier.weight(1f).padding(vertical = Spacing.medium), style = MaterialTheme.typography.titleSmall)
        FilledTonalIconButton(onClick = { step(-50) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(40.dp)) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.adjustment_less, label))
        }
        Row(Modifier.width(88.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            val style = MaterialTheme.typography.titleMedium.merge(TabularFlex).copy(color = colors.onSurface)
            BasicTextField(
                value = value,
                onValueChange = onValue,
                modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = 24.dp).semantics { contentDescription = label },
                textStyle = style,
                singleLine = true,
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            )
            Text(" g", style = style.copy(color = colors.onSurfaceVariant))
        }
        FilledTonalIconButton(onClick = { step(50) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(40.dp)) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.adjustment_more, label))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Species(caffeine: String, onCaffeine: (String) -> Unit) {
    val value = caffeine.ifBlank { "10" }
    var other by rememberSaveable { mutableStateOf(value != "10" && value != "20") }
    val options = listOf(R.string.coffee_arabica to "10", R.string.coffee_robusta to "20")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, (label, mg) ->
            ToggleButton(
                checked = !other && value == mg,
                onCheckedChange = { other = false; onCaffeine(mg) },
                modifier = Modifier.weight(1f),
                shapes = if (i == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedMiddleButtonShapes(),
            ) { Text(stringResource(label), maxLines = 1) }
        }
        ToggleButton(
            checked = other,
            onCheckedChange = { other = true },
            modifier = Modifier.weight(1f),
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
        ) { Text(stringResource(R.string.method_other), maxLines = 1) }
    }
    if (other) {
        Field(caffeine, R.string.coffee_caffeine, KeyboardType.Number) { onCaffeine(it) }
    }
    Text(stringResource(R.string.coffee_caffeine_per_gram, value), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TastingFields(
    viewModel: CoffeeEditorViewModel,
    form: BagForm,
    others: List<CoffeeBag>,
    draft: LabelDraft,
    onLabelLine: (String) -> Unit,
    tastingNote: String,
    onTastingNote: (String) -> Unit,
) {
    val add = {
        val added = form.withNote(tastingNote)
        if (added !== form) {
            viewModel.change(added)
            onTastingNote("")
        }
    }
    StepHeading(CoffeeStep.TASTING, R.string.coffee_step_tasting_title)
    LabelLines(CoffeeStep.TASTING, form, draft, onLabelLine)
    var typing by rememberSaveable { mutableStateOf(tastingNote.isNotBlank()) }
    if (form.tastingNotes.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
            form.tastingNotes.forEach { note ->
                InputChip(
                    selected = true,
                    onClick = { viewModel.change(form.copy(tastingNotes = form.tastingNotes.filterNot { it == note })) },
                    label = { Text(note) },
                    trailingIcon = { Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.coffee_remove_tasting_note, note)) },
                    colors = InputChipDefaults.inputChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }
    }
    val suggestions = coffeeNoteSuggestions(others, defaultTastingNotes.map { stringResource(it) }, form.tastingNotes, form.id)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        suggestions.forEach { value -> FilterChip(selected = false, onClick = { viewModel.change(form.withNote(value)) }, label = { Text(value) }) }
    }
    if (!typing) {
        AddLink(R.string.coffee_add_other_note) { typing = true }
    } else TextField(
        value = tastingNote,
        onValueChange = { onTastingNote(it.take(40)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.coffee_tasting_notes)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
        trailingIcon = {
            IconButton(onClick = add, enabled = tastingNote.isNotBlank() && form.tastingNotes.size < 6) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.coffee_add_tasting_note))
            }
        },
        shape = RoundedCornerShape(18.dp),
        colors = tonalFieldColors(),
    )
    var noting by rememberSaveable { mutableStateOf(form.notes.isNotBlank()) }
    if (!noting && form.notes.isBlank()) {
        AddLink(R.string.coffee_add_note) { noting = true }
    } else {
        Field(form.notes, R.string.brew_notes) { viewModel.change(form.copy(notes = it.take(500))) }
    }
}

@Composable
internal fun ReviewCards(form: BagForm, onEdit: (CoffeeStep) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = MaterialTheme.colorScheme
    StepHeading(CoffeeStep.REVIEW, R.string.coffee_step_review_title)
    val empty = stringResource(R.string.coffee_step_empty)
    val edit = stringResource(R.string.edit)
    val origin = listOf(form.country, form.region, form.farm, form.variety, form.process,
        form.altitudeMeters.takeIf(String::isNotBlank)?.let { stringResource(R.string.coffee_altitude_value, it) }.orEmpty())
    val weight = RecipeForm.number(form.weight)?.let { "${wholeGrams(it, locale)} g" }.orEmpty()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.primaryContainer)
            .clickable(onClickLabel = edit) { onEdit(CoffeeStep.COFFEE) }
            .padding(Spacing.larger)
            .testTag("coffee-review-coffee"),
        verticalArrangement = Arrangement.spacedBy(Spacing.tiny),
    ) {
        Text(form.name.ifBlank { "–" }, style = MaterialTheme.typography.headlineMedium.merge(flex(650)), color = colors.onPrimaryContainer)
        form.roaster.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = colors.onPrimaryContainer) }
        listOfNotNull(form.country.takeIf(String::isNotBlank), weight.takeIf(String::isNotBlank)).takeIf { it.isNotEmpty() }?.let {
            Text(it.joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer.copy(alpha = 0.75f), modifier = Modifier.padding(top = Spacing.small))
        }
    }
    val parts = listOf(
        CoffeeStep.ORIGIN to origin,
        CoffeeStep.BAG to listOf(
            form.roastedAt?.let(::roastDay).orEmpty(),
            weight,
            form.caffeineMgPerGram.takeIf { it.isNotBlank() && it != "10" }?.let { "$it mg/g" }.orEmpty(),
        ),
        CoffeeStep.TASTING to form.tastingNotes + form.notes,
    )
    GroupedRows {
        parts.forEachIndexed { i, (step, values) ->
            val summary = values.map(String::trim).filter(String::isNotEmpty).joinToString(" · ").ifEmpty { empty }
            TonalRow(Modifier.testTag("coffee-review-${step.name.lowercase()}"), index = i, count = parts.size, onClick = { onEdit(step) }, onClickLabel = edit) {
                Column(Modifier.weight(1f).padding(vertical = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    Text(stringResource(step.label), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                    Text(summary, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Field(
    value: String,
    label: Int,
    keyboard: KeyboardType = KeyboardType.Text,
    suggestions: List<String> = emptyList(),
    onSuggestion: (String) -> Unit = {},
    onChange: (String) -> Unit,
) {
    TextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Next),
        shape = RoundedCornerShape(18.dp),
        colors = tonalFieldColors(),
    )
    if (suggestions.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        suggestions.forEach { suggestion ->
            FilterChip(selected = false, onClick = { onSuggestion(suggestion) }, label = { Text(suggestion) })
        }
    }
}

