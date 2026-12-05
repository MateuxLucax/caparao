package dev.mateux.caparao.ui.coffees
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.icon
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.components.segmentedShape
import dev.mateux.caparao.ui.components.wholeGrams
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.RowTitle
import dev.mateux.caparao.ui.theme.SectionHeading
import dev.mateux.caparao.ui.theme.Figure
import dev.mateux.caparao.ui.theme.Spacing
import java.util.Locale
import java.util.Date
import java.text.DateFormat

/**
 * One coffee bag (#290, C4): what is left, the brews that used it, finishing it, and editing or deleting it. Editing
 * opens the same editor as Add; deleting asks first (C5), and the brews keep the coffee's name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoffeeBagDetailScreen(
    onEdit: () -> Unit,
    onOpenAnotherBag: () -> Unit,
    viewModel: CoffeeBagDetailViewModel,
    onOpenBrew: (String) -> Unit,
    onOpenAdjustment: (recipeId: String) -> Unit,
    onClose: () -> Unit,
) {
    val bag by viewModel.bag.collectAsStateWithLifecycle()
    val brews by viewModel.brews.collectAsStateWithLifecycle()
    val adjustments by viewModel.recipeAdjustments.collectAsStateWithLifecycle()
    val useEntries by viewModel.useEntries.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var logDialog by rememberSaveable { mutableStateOf(false) }
    var gramsInput by rememberSaveable { mutableStateOf("") }
    var removedEntry by remember { mutableStateOf<dev.mateux.caparao.data.local.CoffeeUseEntry?>(null) }
    var confirmRemove by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val gramsFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val locale = LocalConfiguration.current.locales[0]
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { bag?.let { Text(listOfNotNull(it.name, it.roaster).joinToString(" · "), style = MaterialTheme.typography.titleLargeEmphasized) } },
                navigationIcon = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onClose) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.close)) }
                },
            )
        },
    ) { padding ->
        val current = bag ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Spacing.larger),
            verticalArrangement = Arrangement.spacedBy(Spacing.large),
        ) {
            Roast(current)
            if (current.tastingNotes.isNotEmpty()) {
                Text(
                    "${stringResource(R.string.coffee_tasting_profile)}: ${current.tastingNotes.joinToString(" · ")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (current.finished) {
                Text(stringResource(R.string.coffee_finished), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(
                    stringResource(R.string.coffee_left, wholeGrams(current.leftGrams, locale), wholeGrams(current.weightGrams, locale)),
                    style = MaterialTheme.typography.bodyLarge,
                )
                estimatedDaysLeft(current.leftGrams, brews, System.currentTimeMillis(), useEntries.map { it.grams to it.createdAt })?.let { days ->
                    Text(
                        if (days == 0) stringResource(R.string.coffee_ends_today)
                        else pluralStringResource(R.plurals.coffee_days_left, days, days),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CoffeeBagLevelBar(current.leftGrams, current.weightGrams)
                OutlinedButton(onClick = { gramsInput = ""; logDialog = true }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.coffee_log_used)) }
            }
            if (useEntries.isNotEmpty()) {
                Text(stringResource(R.string.coffee_used_outside_app), style = MaterialTheme.typography.titleMedium.merge(SectionHeading))
                useEntries.forEach { entry ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(entry.createdAt))} · ${entry.grams} ${stringResource(R.string.unit_grams)}", Modifier.weight(1f))
                        TextButton(onClick = { confirmRemove = entry.id }) { Text(stringResource(R.string.coffee_remove_use)) }
                    }
                }
            }
            if (current.brewCount > 0) Summary(current, remember(current.tastingNotes, brews) { CoffeeSummary.of(current.tastingNotes, brews) }, locale)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                OutlinedButton(onClick = { viewModel.setFinished(!current.finished) }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(if (current.finished) R.string.coffee_mark_open else R.string.coffee_mark_finished))
                }
                OutlinedButton(onClick = onEdit, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.edit)) }
            }
            OutlinedButton(onClick = onOpenAnotherBag, modifier = Modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.coffee_open_another_bag))
            }
            if (adjustments.isNotEmpty()) {
                Text(stringResource(R.string.adjustments_title), style = MaterialTheme.typography.titleMedium.merge(SectionHeading))
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    adjustments.forEachIndexed { index, row ->
                        AdjustmentLine(row, locale, segmentedShape(index, adjustments.size)) { onOpenAdjustment(row.recipe.id) }
                    }
                }
            }
            Text(stringResource(R.string.tab_brews), style = MaterialTheme.typography.titleMedium.merge(SectionHeading))
            if (brews.isEmpty()) {
                Text(stringResource(R.string.coffee_no_brews), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            brews.forEach { brew -> BrewLine(brew, locale) { onOpenBrew(brew.id) } }
            TextButton(onClick = { confirmDelete = true }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
            title = { Text(stringResource(R.string.delete_coffee_title)) },
            text = { Text(stringResource(R.string.delete_coffee_text)) },
            confirmButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmDelete = false; viewModel.delete(); onClose() }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (logDialog) AlertDialog(
        onDismissRequest = { logDialog = false },
        title = { Text(stringResource(R.string.coffee_log_used)) },
        text = { Column {
            Text(stringResource(R.string.coffee_log_used_hint, wholeGrams(bag?.leftGrams ?: 0.0, locale)))
            OutlinedTextField(
                gramsInput,
                { gramsInput = it.filter(Char::isDigit) },
                modifier = Modifier.focusRequester(gramsFocus),
                label = { Text(stringResource(R.string.coffee_log_used_field)) },
                trailingIcon = { Text(stringResource(R.string.unit_grams)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
        } },
        confirmButton = { TextButton(enabled = gramsInput.toIntOrNull() in 1..(bag?.leftGrams?.toInt() ?: 0), onClick = { viewModel.logUsed(gramsInput.toInt()); logDialog = false }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = { logDialog = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (logDialog) androidx.compose.runtime.LaunchedEffect(Unit) {
        gramsFocus.requestFocus()
        keyboard?.show()
    }
    confirmRemove?.let { entryId -> AlertDialog(
        onDismissRequest = { confirmRemove = null }, title = { Text(stringResource(R.string.coffee_remove_use_title)) },
        confirmButton = { TextButton(onClick = { removedEntry = useEntries.firstOrNull { it.id == entryId }; removedEntry?.let(viewModel::removeUseEntry); confirmRemove = null }) { Text(stringResource(R.string.coffee_remove_use)) } },
        dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text(stringResource(R.string.cancel)) } },
    ) }
    removedEntry?.let { entry ->
        val removedMessage = stringResource(R.string.coffee_use_removed)
        val undoLabel = stringResource(R.string.coffee_use_undo)
        androidx.compose.runtime.LaunchedEffect(entry) {
            if (snackbar.showSnackbar(message = removedMessage, actionLabel = undoLabel) == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                viewModel.restoreUseEntry(entry)
            }
            removedEntry = null
        }
    }
}

/** Where and when it was roasted, and how long ago. */
@Composable
private fun Roast(bag: CoffeeBag) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { System.currentTimeMillis() }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val details = buildList {
        bag.country?.let { add("${stringResource(R.string.coffee_country)}: $it") }
        bag.region?.let { add("${stringResource(R.string.coffee_region)}: $it") }
        bag.farm?.let { add("${stringResource(R.string.coffee_farm)}: $it") }
        bag.variety?.let { add("${stringResource(R.string.coffee_variety)}: $it") }
        bag.process?.let { add("${stringResource(R.string.coffee_process)}: $it") }
        bag.altitudeMeters?.let { add(stringResource(R.string.coffee_altitude_value, java.text.NumberFormat.getIntegerInstance(locale).format(it))) }
        bag.roastedAt?.let { add(stringResource(R.string.coffee_roasted_on, roastDay(it))) }
        bag.daysSinceRoast(now)?.let { add(pluralStringResource(R.plurals.coffee_roasted_days, it.toInt(), it.toInt())) }
    }
    if (details.isNotEmpty()) {
        Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = dim)
    }
}

/** How the coffee has been turning out (#469): average rating, brews, the taste it tends to, and the notes found. */
@Composable
private fun Summary(bag: CoffeeBag, summary: CoffeeSummary, locale: Locale) {
    Card(Modifier.fillMaxWidth().testTag("coffee-summary"), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.extraLarge), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                bag.averageRating?.let { Stat(R.string.coffee_summary_rating, Format.oneDecimal(it, locale)) }
                Stat(R.string.tab_brews, bag.brewCount.toString())
                summary.tendency?.let {
                    Stat(
                        R.string.brew_taste,
                        stringResource(
                            when (it) {
                                BrewTaste.SOUR -> R.string.coffee_tends_sour
                                BrewTaste.BALANCED -> R.string.coffee_tends_balanced
                                BrewTaste.BITTER -> R.string.coffee_tends_bitter
                            },
                        ),
                    )
                }
            }
            if (summary.notesFound.isNotEmpty()) {
                val notes = summary.notesFound.map { stringResource(R.string.coffee_note_count, it.note, it.found, summary.tasted) }
                Text(
                    stringResource(R.string.coffee_notes_found, notes.joinToString(" · ")),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Stat(@StringRes label: Int, value: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge.merge(Figure))
    }
}

/** A recipe the bag was brewed with: what this coffee changes in it, or that it follows the recipe. Tapping it opens the adjustment. */
@Composable
private fun AdjustmentLine(row: RecipeAdjustment, locale: Locale, shape: Shape, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val adjustment = row.adjustment
    val summary = buildList {
        adjustment?.grind?.let { grind ->
            val recipeGrind = row.recipe.grind
            add(if (recipeGrind == null) stringResource(R.string.adjustment_grind, grind.toString()) else stringResource(R.string.adjustment_grind_recipe, grind.toString(), recipeGrind.toString()))
        }
        adjustment?.waterTempCelsius?.let { add("$it ${stringResource(R.string.unit_celsius)}") }
        adjustment?.doseGrams?.let { add("${Format.grams(it, locale)} ${stringResource(R.string.unit_grams)}") }
    }.joinToString(" · ").ifEmpty { stringResource(R.string.adjustment_none) }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.surfaceContainer).clickable(onClick = onClick).padding(horizontal = Spacing.large, vertical = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            Text(row.recipe.name, style = MaterialTheme.typography.titleMedium.merge(RowTitle))
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        if (adjustment?.tuned == true) {
            Text(
                stringResource(R.string.adjustment_tuned),
                Modifier.background(colors.tertiaryContainer, CircleShape).padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onTertiaryContainer,
            )
        }
    }
}

/** A brew that used the bag: its recipe, when, the dose and yield, the time, the taste and its rating. Tapping it opens the brew. */
@Composable
private fun BrewLine(brew: Brew, locale: Locale, onClick: () -> Unit) {
    val g = stringResource(R.string.unit_grams)
    val taste = when (brew.taste) {
        BrewTaste.SOUR -> R.string.brew_taste_sour
        BrewTaste.BALANCED -> R.string.brew_taste_balanced
        BrewTaste.BITTER -> R.string.brew_taste_bitter
        null -> null
    }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Row(Modifier.padding(Spacing.large), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(brew.mode.icon), contentDescription = null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Spacing.large))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                Text(
                    (brew.recipeName ?: stringResource(brew.mode.label)) + " · " + Format.dateTime(brew.startedAt, locale),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    listOfNotNull(
                        "${Format.grams(brew.doseGrams, locale)} $g → ${Format.grams(brew.yieldGrams, locale)} $g",
                        Format.timer((brew.durationMs / 1000).toInt()),
                        taste?.let { stringResource(it) },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            brew.rating?.let { Text(stringResource(R.string.rating_stars, it), style = MaterialTheme.typography.bodyMedium.merge(Figure)) }
        }
    }
}
