package dev.mateux.caparao.ui.coffees

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.MorphingShape
import dev.mateux.caparao.ui.components.RecipeForm
import dev.mateux.caparao.ui.components.SystemBack
import dev.mateux.caparao.ui.components.wholeGrams
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.SectionHeading
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import dev.mateux.caparao.ui.theme.flex
import java.io.File
import java.util.Locale
import kotlinx.coroutines.launch

/** The tasting notes offered before any bag has its own (#289). */
private val defaultTastingNotes = listOf(
    R.string.tasting_caramel, R.string.tasting_chocolate, R.string.tasting_citrus,
    R.string.tasting_red_fruit, R.string.tasting_floral, R.string.tasting_nuts,
)

/**
 * Adds or edits a bag as a short stepped flow (#528): Start (adding only), Coffee, Origin, Bag, Tasting and Review,
 * with the brew flow's segmented progress and a shared-axis slide between steps. Editing opens on Coffee, another bag
 * of a coffee on Bag. Leaving with edits asks first, like the recipe editor (#181).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoffeeEditorScreen(viewModel: CoffeeEditorViewModel, bagsViewModel: CoffeeBagsViewModel, onClose: () -> Unit) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val step by viewModel.step.collectAsStateWithLifecycle()
    val fromReview by viewModel.fromReview.collectAsStateWithLifecycle()
    val labelDraft by viewModel.labelDraft.collectAsStateWithLifecycle()
    val bags by bagsViewModel.bags.collectAsStateWithLifecycle()
    val others = bags.orEmpty().filter { it.id != form.id }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var assigning by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    val photo = remember(photoPath) { photoPath?.let(::File) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val captured = photo
        if (success && captured != null) scope.launch {
            try {
                viewModel.readLabel(captured, others.mapNotNull(CoffeeBag::roaster), defaultTastingNotes.map(context::getString))
            } finally {
                captured.delete()
                photoPath = null
            }
        } else { captured?.delete(); photoPath = null }
    }
    fun takeLabelPhoto() {
        val file = File(context.cacheDir, "label-photos/${System.nanoTime()}.jpg").apply { parentFile?.mkdirs() }
        photoPath = file.absolutePath
        camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.label-photo", file))
    }
    // A tasting note typed but not added yet goes with the form, as it did before the steps.
    var tastingNote by rememberSaveable { mutableStateOf("") }
    val withTyped = form.withNote(tastingNote)
    val keepTyped = { if (withTyped !== form) viewModel.change(withTyped); tastingNote = "" }
    val close = { if (viewModel.dirty || tastingNote.isNotBlank()) confirmDiscard = true else onClose() }
    val back = { if (!viewModel.back()) close() }
    val toSave = viewModel.toSave(others, withTyped)
    val save = { toSave?.let { viewModel.change(it); bagsViewModel.save(it); onClose() } }
    SystemBack(back)

    val filledMessage = if (labelDraft.filled > 0) pluralStringResource(R.plurals.coffee_label_filled, labelDraft.filled, labelDraft.filled) else null
    LaunchedEffect(filledMessage) {
        if (filledMessage != null) {
            viewModel.clearFilled()
            // Clearing the count changes this effect's key; the screen's scope keeps the snackbar from being cancelled.
            scope.launch { snackbar.showSnackbar(filledMessage) }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            icon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
            title = { Text(stringResource(R.string.discard_changes_title)) },
            confirmButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmDiscard = false; onClose() }) { Text(stringResource(R.string.discard)) } },
            dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmDiscard = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    assigning?.let { candidate ->
        val destinations = labelDestinations(step).filter { form.accepts(it, candidate) }
        AlertDialog(
            onDismissRequest = { assigning = null },
            title = { Text(candidate) },
            text = { Column { destinations.forEach { destination ->
                TextButton(
                    onClick = { viewModel.assignLabelCandidate(candidate, destination); assigning = null },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(destination.label), Modifier.fillMaxWidth()) }
            } } },
            confirmButton = { TextButton(onClick = { assigning = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    val onLabelLine = { candidate: String ->
        val destinations = labelDestinations(step).filter { form.accepts(it, candidate) }
        if (destinations.size == 1) viewModel.assignLabelCandidate(candidate, destinations.single()) else assigning = candidate
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().testTag("coffee-bag-editor"),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (form.sourceBagId != null) R.string.coffee_new_bag else if (form.id == null) R.string.coffee_add else R.string.coffee_edit),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                },
                navigationIcon = {
                    // On the first step the button leaves the form, so it closes; later it goes one step back.
                    val leaves = !fromReview && (step == CoffeeStep.START || (!viewModel.adding && step == CoffeeStep.COFFEE))
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = back) {
                        Icon(
                            painterResource(if (leaves) R.drawable.ic_close else R.drawable.ic_arrow_back),
                            contentDescription = stringResource(if (leaves) R.string.close else R.string.back),
                        )
                    }
                },
                actions = {
                    if (step != CoffeeStep.START && step != CoffeeStep.REVIEW) {
                        TextButton(onClick = { save() }, enabled = toSave != null, modifier = Modifier.testTag("coffee-save-now")) {
                            Text(stringResource(if (viewModel.adding) R.string.coffee_save_now else R.string.save))
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (step != CoffeeStep.START) {
                StepButtons(
                    step = step,
                    fromReview = fromReview,
                    nextEnabled = step != CoffeeStep.COFFEE || viewModel.coffeeDone(form),
                    saveEnabled = toSave != null,
                    onSkip = { tastingNote = ""; viewModel.next() },
                    onNext = { keepTyped(); viewModel.next() },
                    onSave = { save() },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            if (step != CoffeeStep.START) {
                StepProgress(step, enabled = viewModel.coffeeDone(form), onStep = { keepTyped(); viewModel.goTo(it) })
            }
            val still = animationsOff()
            val density = LocalDensity.current
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (still) ContentTransform(EnterTransition.None, ExitTransition.None) else Motion.sharedAxisX(viewModel.forward, density)
                },
                label = "coffee-step",
                modifier = Modifier.fillMaxSize(),
            ) { shown ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.larger, vertical = Spacing.medium)
                        .testTag("coffee-step-${shown.name.lowercase()}"),
                    verticalArrangement = Arrangement.spacedBy(Spacing.small),
                ) {
                    when (shown) {
                        CoffeeStep.START -> StartStep(labelDraft.message, onRead = ::takeLabelPhoto, onByHand = viewModel::startCoffee)
                        CoffeeStep.COFFEE -> CoffeeFields(viewModel, form, others, labelDraft, onLabelLine, onRead = ::takeLabelPhoto)
                        CoffeeStep.ORIGIN -> OriginFields(viewModel, form, others, labelDraft, onLabelLine)
                        CoffeeStep.BAG -> BagFields(viewModel, form, others, now = bagsViewModel::now)
                        CoffeeStep.TASTING -> TastingFields(viewModel, form, others, labelDraft, onLabelLine, tastingNote) { tastingNote = it }
                        CoffeeStep.REVIEW -> ReviewCards(form.withUsualWeight(others), onEdit = viewModel::editFromReview)
                    }
                }
            }
        }
    }
}

/** What a label line fills on its step, as the destination dialog names it. */
private val LabelDestination.label: Int get() = when (this) {
    LabelDestination.COFFEE -> R.string.coffee_name
    LabelDestination.ROASTER -> R.string.coffee_roaster
    LabelDestination.COUNTRY -> R.string.coffee_country
    LabelDestination.REGION -> R.string.coffee_region
    LabelDestination.FARM -> R.string.coffee_farm
    LabelDestination.VARIETY -> R.string.coffee_variety
    LabelDestination.PROCESS -> R.string.coffee_process
    LabelDestination.TASTING_NOTE -> R.string.coffee_tasting_notes
}

/** A step's name on the progress bar. */
private val CoffeeStep.label: Int get() = when (this) {
    CoffeeStep.START, CoffeeStep.COFFEE -> R.string.coffee_section
    CoffeeStep.ORIGIN -> R.string.coffee_origin_section
    CoffeeStep.BAG -> R.string.coffee_package_section
    CoffeeStep.TASTING -> R.string.coffee_step_tasting
    CoffeeStep.REVIEW -> R.string.coffee_step_review
}

/**
 * The five steps as segments, like the brew flow's progress: done ones tinted, the current one full. Once Coffee is
 * filled, a segment opens its step. TalkBack reads the step and the progress, and announces each change.
 */
@Composable
private fun StepProgress(step: CoffeeStep, enabled: Boolean, onStep: (CoffeeStep) -> Unit) {
    val still = animationsOff()
    val index = CoffeeStep.shown.indexOf(step)
    val description = stringResource(R.string.coffee_step_progress, index + 1, CoffeeStep.shown.size, stringResource(step.label))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.larger).semantics { contentDescription = description; liveRegion = LiveRegionMode.Polite }
            .testTag("coffee-step-progress"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
    ) {
        CoffeeStep.shown.forEachIndexed { i, segment ->
            val color by animateColorAsState(
                when {
                    i == index -> MaterialTheme.colorScheme.primary
                    i < index -> MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                Motion.standardOrSnap(still),
                label = "coffee-step-segment",
            )
            val name = stringResource(segment.label)
            Column(
                Modifier.weight(1f).clickable(enabled = enabled && i != index, role = Role.Tab, onClickLabel = name) { onStep(segment) }
                    .padding(vertical = Spacing.small).testTag("coffee-segment-${segment.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(color, CircleShape))
                Text(
                    name,
                    style = MaterialTheme.typography.labelSmall.merge(if (i == index) flex(700) else flex(400)),
                    color = if (i == index) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Skip on the optional steps, then Next (Done when the step was opened from Review); Save on Review. */
@Composable
private fun StepButtons(
    step: CoffeeStep,
    fromReview: Boolean,
    nextEnabled: Boolean,
    saveEnabled: Boolean,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Spacing.larger, vertical = Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (step == CoffeeStep.REVIEW) {
            Button(onClick = onSave, enabled = saveEnabled, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().height(56.dp).testTag("coffee-save")) {
                Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
            }
            return@Row
        }
        if (step.optional && !fromReview) {
            TextButton(onClick = onSkip, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("coffee-skip")) { Text(stringResource(R.string.skip)) }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = onNext, enabled = nextEnabled, shapes = ButtonDefaults.shapes(), modifier = Modifier.widthIn(min = 112.dp).height(56.dp).testTag("coffee-next")) {
            Text(stringResource(if (fromReview) R.string.done else R.string.next), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** A step's question and the line under it. */
@Composable
private fun StepHeading(title: Int, text: Int? = null) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineSmall.merge(flex(700, 85)), modifier = Modifier.semantics { heading() })
    text?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Spacer(Modifier.height(Spacing.extraSmall))
}

/** Read the label first, or fill in by hand: the label fills what it can across the steps. */
@Composable
private fun StartStep(message: LabelMessage?, onRead: () -> Unit, onByHand: () -> Unit) {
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
private fun CoffeeFields(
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
private fun OriginFields(viewModel: CoffeeEditorViewModel, form: BagForm, others: List<CoffeeBag>, draft: LabelDraft, onLabelLine: (String) -> Unit) {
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
private fun BagFields(viewModel: CoffeeEditorViewModel, form: BagForm, others: List<CoffeeBag>, now: () -> Long) {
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
private fun TastingFields(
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
private fun ReviewCards(form: BagForm, onEdit: (CoffeeStep) -> Unit) {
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
