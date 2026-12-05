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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.components.ConfirmDialog
import dev.mateux.caparao.ui.components.SystemBack
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import dev.mateux.caparao.ui.theme.flex
import java.io.File
import kotlinx.coroutines.launch

/** The tasting notes offered before any bag has its own (#289). */
internal val defaultTastingNotes = listOf(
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
        ConfirmDialog(
            title = R.string.discard_changes_title,
            confirmLabel = R.string.discard,
            onConfirm = { confirmDiscard = false; onClose() },
            onDismiss = { confirmDiscard = false },
            destructive = true,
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
            val leaves = !fromReview && (step == CoffeeStep.START || (!viewModel.adding && step == CoffeeStep.COFFEE))
            AppTopBar(
                title = stringResource(if (form.sourceBagId != null) R.string.coffee_new_bag else if (form.id == null) R.string.coffee_add else R.string.coffee_edit),
                onBack = back,
                backIcon = if (leaves) R.drawable.ic_close else R.drawable.ic_arrow_back,
                backLabel = if (leaves) R.string.close else R.string.back,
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
internal val CoffeeStep.label: Int get() = when (this) {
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
