package dev.mateux.caparao.ui.coffees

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
import dev.mateux.caparao.ui.components.MorphingShape
import dev.mateux.caparao.ui.components.RecipeForm
import dev.mateux.caparao.ui.theme.SectionHeading
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.flex
import java.util.Locale

/** A step's question and the line under it. */
@Composable
private fun StepHeading(title: Int, text: Int? = null) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineSmall.merge(flex(700, 85)), modifier = Modifier.semantics { heading() })
    text?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Spacer(Modifier.height(Spacing.extraSmall))
}

/** Read the label first, or fill in by hand: the label fills what it can across the steps. */
@Composable
internal fun StartStep(message: LabelMessage?, onRead: () -> Unit, onByHand: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = Spacing.section),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        MorphingShape(0, Modifier.size(144.dp), MaterialTheme.colorScheme.primaryContainer) {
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

/**
 * The label lines not used yet that fit this step, as dashed chips; tapping one fills its field, or asks which when
 * more than one field is blank.
 */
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
    onLabelLine: (String) -> Unit,
    onRead: () -> Unit,
) {
    StepHeading(R.string.coffee_step_title, R.string.coffee_step_coffee_text)
    LabelLines(CoffeeStep.COFFEE, form, draft, onLabelLine)
    Field(form.name, R.string.coffee_name) { viewModel.change(form.copy(name = it.take(80))) }
    Field(
        form.roaster, R.string.coffee_roaster,
        suggestions = coffeeFieldSuggestions(others, form.roaster, form.id, CoffeeBag::roaster),
        onSuggestion = { viewModel.change(form.copy(roaster = it)) },
    ) { viewModel.change(form.copy(roaster = it.take(80))) }
    draft.message?.let { Text(stringResource(it.text)) }
    OutlinedButton(onClick = onRead, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("coffee-label-camera")) {
        Text(stringResource(if (draft.hasRead) R.string.coffee_read_another_side else R.string.coffee_read_label))
    }
}

@Composable
internal fun OriginFields(viewModel: CoffeeEditorViewModel, form: BagForm, others: List<CoffeeBag>, draft: LabelDraft, onLabelLine: (String) -> Unit) {
    StepHeading(R.string.coffee_step_origin_title, R.string.coffee_step_optional)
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
    Field(form.farm, R.string.coffee_farm,
        suggestions = coffeeFieldSuggestions(others, form.farm, form.id, CoffeeBag::farm),
        onSuggestion = { viewModel.change(form.copy(farm = it)) },
    ) { viewModel.change(form.copy(farm = it.take(120))) }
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
    Field(form.altitudeMeters, R.string.coffee_altitude, KeyboardType.Number) {
        val digits = it.filter(Char::isDigit).take(4)
        viewModel.change(form.copy(altitudeMeters = digits.takeIf { value -> value.toIntOrNull() in 0..3000 }.orEmpty()))
    }
    Text(stringResource(R.string.coffee_altitude_hint), style = MaterialTheme.typography.bodySmall)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BagFields(viewModel: CoffeeEditorViewModel, form: BagForm, others: List<CoffeeBag>, now: () -> Long) {
    var picking by remember { mutableStateOf(false) }
    // A new bag starts from the usual weight: the same roaster's last bag, and the line says so.
    val usual = remember(others, form.roaster) { usualBagWeight(others, form.roaster) }
    var prefilledFrom by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (form.weight.isBlank() && form.id == null) {
            viewModel.change(form.copy(weight = RecipeForm.plain(usual.first, Locale.ROOT)))
            prefilledFrom = usual.second
        }
    }
    StepHeading(R.string.coffee_step_bag_title, R.string.coffee_step_optional)
    OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth().testTag("coffee-roast-date"), shapes = ButtonDefaults.shapes()) {
        Text(form.roastedAt?.let { stringResource(R.string.coffee_roasted_on, roastDay(it)) } ?: stringResource(R.string.coffee_roast_date))
    }
    Field(form.weight, R.string.coffee_weight, KeyboardType.Decimal) {
        prefilledFrom = null
        viewModel.change(form.copy(weight = it.take(6)))
    }
    prefilledFrom?.let {
        Text(stringResource(R.string.coffee_weight_from_roaster, it), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("coffee-weight-from"))
    }
    Field(form.caffeineMgPerGram, R.string.coffee_caffeine, KeyboardType.Number) {
        viewModel.change(form.copy(caffeineMgPerGram = it.filter(Char::isDigit).take(2)))
    }
    Text(stringResource(R.string.coffee_caffeine_hint), style = MaterialTheme.typography.bodySmall)
    if (form.sourceBagId != null) {
        if (form.copiedAdjustmentCount > 0) Text(pluralStringResource(R.plurals.coffee_adjustments_copied, form.copiedAdjustmentCount, form.copiedAdjustmentCount))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = form.finishSource, onCheckedChange = { viewModel.change(form.copy(finishSource = it)) })
            Text(stringResource(R.string.coffee_finish_old_bag), Modifier.padding(start = Spacing.medium))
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
    StepHeading(R.string.coffee_step_tasting_title, R.string.coffee_step_optional)
    LabelLines(CoffeeStep.TASTING, form, draft, onLabelLine)
    OutlinedTextField(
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
    )
    if (form.tastingNotes.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
            form.tastingNotes.forEach { note ->
                InputChip(
                    selected = true,
                    onClick = { viewModel.change(form.copy(tastingNotes = form.tastingNotes.filterNot { it == note })) },
                    label = { Text(note) },
                    trailingIcon = { Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.coffee_remove_tasting_note, note)) },
                )
            }
        }
    }
    val suggestions = coffeeNoteSuggestions(others, defaultTastingNotes.map { stringResource(it) }, form.tastingNotes, form.id)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        suggestions.forEach { value -> FilterChip(selected = false, onClick = { viewModel.change(form.withNote(value)) }, label = { Text(value) }) }
    }
    Spacer(Modifier.height(Spacing.small))
    Text(stringResource(R.string.coffee_notes_section), style = MaterialTheme.typography.titleMedium.merge(SectionHeading))
    Field(form.notes, R.string.brew_notes) { viewModel.change(form.copy(notes = it.take(500))) }
}

/** One card per part; tapping one opens its step, and Done there comes back here. */
@Composable
internal fun ReviewCards(form: BagForm, onEdit: (CoffeeStep) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    StepHeading(R.string.coffee_step_review_title)
    val empty = stringResource(R.string.coffee_step_empty)
    val parts = listOf(
        CoffeeStep.COFFEE to listOf(form.name, form.roaster),
        CoffeeStep.ORIGIN to listOf(form.country, form.region, form.farm, form.variety, form.process,
            form.altitudeMeters.takeIf(String::isNotBlank)?.let { stringResource(R.string.coffee_altitude_value, it) }.orEmpty()),
        CoffeeStep.BAG to listOf(
            form.roastedAt?.let(::roastDay).orEmpty(),
            RecipeForm.number(form.weight)?.let { "${wholeGrams(it, locale)} g" }.orEmpty(),
            form.caffeineMgPerGram.takeIf { it.isNotBlank() && it != "10" }?.let { "$it mg/g" }.orEmpty(),
        ),
        CoffeeStep.TASTING to form.tastingNotes + form.notes,
    )
    parts.forEach { (step, values) ->
        val summary = values.map(String::trim).filter(String::isNotEmpty).joinToString(" · ").ifEmpty { empty }
        Card(
            onClick = { onEdit(step) },
            modifier = Modifier.fillMaxWidth().testTag("coffee-review-${step.name.lowercase()}"),
            shape = MaterialTheme.shapes.large,
        ) {
            Column(Modifier.fillMaxWidth().padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                Text(stringResource(step.label), style = MaterialTheme.typography.labelLarge.merge(flex(700)))
                Text(summary, style = MaterialTheme.typography.bodyMedium)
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
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Next),
    )
    if (suggestions.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        suggestions.forEach { suggestion ->
            FilterChip(selected = false, onClick = { onSuggestion(suggestion) }, label = { Text(suggestion) })
        }
    }
}
