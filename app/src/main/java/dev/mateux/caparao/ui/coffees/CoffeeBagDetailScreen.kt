package dev.mateux.caparao.ui.coffees
import dev.mateux.caparao.ui.components.TonalRow
import dev.mateux.caparao.ui.components.Subline
import dev.mateux.caparao.ui.components.ModeBadge
import dev.mateux.caparao.ui.components.LiquidLevel
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.ui.components.EnergyHeader
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.OutlinedTextField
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
import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.components.ConfirmDialog
import dev.mateux.caparao.ui.components.icon
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.components.wholeGrams
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.RowTitle
import dev.mateux.caparao.ui.theme.SectionHeading
import dev.mateux.caparao.ui.theme.Figure
import dev.mateux.caparao.ui.theme.Spacing
import java.util.Locale
import java.util.Date
import java.text.DateFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var menu by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val gramsFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val locale = LocalConfiguration.current.locales[0]
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AppTopBar(
                title = null,
                onBack = onClose,
                actions = {
                    val current = bag ?: return@AppTopBar
                    Box {
                        IconButton(onClick = { menu = true }, shapes = IconButtonDefaults.shapes()) {
                            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(if (current.finished) R.string.coffee_mark_open else R.string.coffee_mark_finished)) },
                                onClick = { menu = false; viewModel.setFinished(!current.finished) },
                            )
                            DropdownMenuItem(text = { Text(stringResource(R.string.edit)) }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete)) },
                                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val current = bag ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.extraLarge, vertical = Spacing.medium).testTag("coffee-detail"),
            verticalArrangement = Arrangement.spacedBy(Spacing.large),
        ) {
            Heading(current)
            BagLevel(current, brews, useEntries, locale, onLog = { gramsInput = ""; logDialog = true }, onOpenAnotherBag = onOpenAnotherBag)
            if (useEntries.isNotEmpty()) {
                SectionLabel(R.string.coffee_used_outside_app)
                GroupedRows {
                    useEntries.forEachIndexed { index, entry ->
                        TonalRow(index = index, count = useEntries.size) {
                            Text(
                                "${DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(entry.createdAt))} · ${entry.grams} ${stringResource(R.string.unit_grams)}",
                                Modifier.weight(1f).padding(vertical = Spacing.small),
                            )
                            TextButton(onClick = { confirmRemove = entry.id }) { Text(stringResource(R.string.coffee_remove_use)) }
                        }
                    }
                }
            }
            if (current.brewCount > 0) Summary(current, remember(current.tastingNotes, brews) { CoffeeSummary.of(current.tastingNotes, brews) }, locale)
            if (adjustments.isNotEmpty()) {
                SectionLabel(R.string.adjustments_title)
                GroupedRows {
                    adjustments.forEachIndexed { index, row ->
                        AdjustmentLine(row, locale, index, adjustments.size) { onOpenAdjustment(row.recipe.id) }
                    }
                }
            }
            SectionLabel(R.string.tab_brews)
            if (brews.isEmpty()) {
                Text(stringResource(R.string.coffee_no_brews), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GroupedRows {
                brews.forEachIndexed { index, brew -> BrewLine(brew, locale, index, brews.size) { onOpenBrew(brew.id) } }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = R.string.delete_coffee_title,
            text = R.string.delete_coffee_text,
            confirmLabel = R.string.delete,
            onConfirm = { confirmDelete = false; viewModel.delete(); onClose() },
            onDismiss = { confirmDelete = false },
            destructive = true,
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
    confirmRemove?.let { entryId ->
        ConfirmDialog(
            title = R.string.coffee_remove_use_title,
            confirmLabel = R.string.coffee_remove_use,
            onConfirm = { removedEntry = useEntries.firstOrNull { it.id == entryId }; removedEntry?.let(viewModel::removeUseEntry); confirmRemove = null },
            onDismiss = { confirmRemove = null },
        )
    }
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

@Composable
private fun SectionLabel(@StringRes title: Int) {
    Text(
        stringResource(title),
        Modifier.padding(top = Spacing.small).semantics { heading() },
        style = MaterialTheme.typography.titleMedium.merge(SectionHeading),
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Heading(bag: CoffeeBag) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { System.currentTimeMillis() }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    EnergyHeader(
        listOfNotNull(bag.region ?: bag.country, bag.variety, bag.process).joinToString(" · "),
        bag.name,
        Modifier.semantics { heading() },
        titleSize = 32.sp,
    )
    val byline = listOfNotNull(
        bag.roaster,
        bag.daysSinceRoast(now)?.let { pluralStringResource(R.plurals.coffee_roasted_days, it.toInt(), it.toInt()) },
    )
    if (byline.isNotEmpty()) Subline(byline.joinToString(" · "), Modifier.padding(top = 0.dp))
    val details = buildList {
        bag.country?.let { add("${stringResource(R.string.coffee_country)}: $it") }
        bag.region?.let { add("${stringResource(R.string.coffee_region)}: $it") }
        bag.farm?.let { add("${stringResource(R.string.coffee_farm)}: $it") }
        bag.variety?.let { add("${stringResource(R.string.coffee_variety)}: $it") }
        bag.process?.let { add("${stringResource(R.string.coffee_process)}: $it") }
        bag.altitudeMeters?.let { add(stringResource(R.string.coffee_altitude_value, java.text.NumberFormat.getIntegerInstance(locale).format(it))) }
        bag.roastedAt?.let { add(stringResource(R.string.coffee_roasted_on, roastDay(it))) }
    }
    if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = dim)
    if (bag.tastingNotes.isNotEmpty()) {
        Text("${stringResource(R.string.coffee_tasting_profile)}: ${bag.tastingNotes.joinToString(" · ")}", style = MaterialTheme.typography.bodyMedium, color = dim)
    }
}

@Composable
private fun BagLevel(
    bag: CoffeeBag,
    brews: List<Brew>,
    useEntries: List<dev.mateux.caparao.data.local.CoffeeUseEntry>,
    locale: Locale,
    onLog: () -> Unit,
    onOpenAnotherBag: () -> Unit,
) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Box {
            if (!bag.finished) {
                val level = stringResource(R.string.coffee_left, wholeGrams(bag.leftGrams, locale), wholeGrams(bag.weightGrams, locale))
                LiquidLevel(
                    (bag.leftGrams / bag.weightGrams).toFloat(),
                    Modifier.matchParentSize().testTag("coffee-bag-level").semantics {
                        contentDescription = level
                        progressBarRangeInfo = ProgressBarRangeInfo(bag.leftGrams.toFloat(), 0f..bag.weightGrams.toFloat().coerceAtLeast(1f))
                    },
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                )
            }
            Column(Modifier.fillMaxWidth().padding(Spacing.extraLarge), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                if (bag.finished) {
                    Text(stringResource(R.string.coffee_finished), style = MaterialTheme.typography.titleMedium, color = dim)
                } else {
                    Text(stringResource(R.string.coffee_left_label), style = MaterialTheme.typography.labelLarge, color = dim)
                    Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.Bottom) {
                        HugeNumber(wholeGrams(bag.leftGrams, locale), null, size = 64.sp)
                        Text(
                            stringResource(R.string.coffee_of_weight, wholeGrams(bag.weightGrams, locale)),
                            Modifier.padding(start = Spacing.small, bottom = Spacing.medium),
                            style = MaterialTheme.typography.bodyLarge,
                            color = dim,
                        )
                    }
                    estimatedDaysLeft(bag.leftGrams, brews, System.currentTimeMillis(), useEntries.map { it.grams to it.createdAt })?.let { days ->
                        Text(
                            if (days == 0) stringResource(R.string.coffee_ends_today) else pluralStringResource(R.plurals.coffee_days_left, days, days),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    if (!bag.finished) {
                        FilledTonalButton(onClick = onLog, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.coffee_log_used)) }
                    }
                    TextButton(onClick = onOpenAnotherBag, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.coffee_open_another_bag)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(bag: CoffeeBag, summary: CoffeeSummary, locale: Locale) {
    Column(Modifier.fillMaxWidth().testTag("coffee-summary"), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            bag.averageRating?.let { Tile(R.string.coffee_summary_rating, Format.oneDecimal(it, locale)) }
            Tile(R.string.tab_brews, bag.brewCount.toString())
            summary.tendency?.let {
                Tile(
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
            Text(stringResource(R.string.coffee_notes_found_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                summary.notesFound.forEach { note ->
                    val full = note.found == summary.tasted
                    Text(
                        stringResource(R.string.coffee_note_count, note.note, note.found, summary.tasted),
                        Modifier
                            .background(if (full) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (full) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.Tile(@StringRes label: Int, value: String) {
    Column(
        Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(18.dp))
            .padding(Spacing.large).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Spacing.tiny),
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge.merge(Figure), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun AdjustmentLine(row: RecipeAdjustment, locale: Locale, index: Int, count: Int, onClick: () -> Unit) {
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
    TonalRow(index = index, count = count, onClick = onClick) {
        ModeBadge(row.recipe.mode, size = 36.dp)
        Column(Modifier.weight(1f).padding(vertical = Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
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
        Text(stringResource(R.string.coffee_adjust), Modifier.padding(end = Spacing.small), style = MaterialTheme.typography.labelLarge, color = colors.primary)
    }
}

@Composable
private fun BrewLine(brew: Brew, locale: Locale, index: Int, count: Int, onClick: () -> Unit) {
    val g = stringResource(R.string.unit_grams)
    val taste = when (brew.taste) {
        BrewTaste.SOUR -> R.string.brew_taste_sour
        BrewTaste.BALANCED -> R.string.brew_taste_balanced
        BrewTaste.BITTER -> R.string.brew_taste_bitter
        null -> null
    }
    TonalRow(index = index, count = count, onClick = onClick) {
        ModeBadge(brew.mode, size = 36.dp)
        Column(Modifier.weight(1f).padding(vertical = Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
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
        brew.rating?.let {
            Text(stringResource(R.string.rating_stars, it), Modifier.padding(end = Spacing.small), style = MaterialTheme.typography.bodyMedium.merge(Figure), color = MaterialTheme.colorScheme.primary)
        }
    }
}
