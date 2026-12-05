package dev.mateux.caparao.ui.brews

import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.components.BrewChart
import dev.mateux.caparao.ui.components.BrewNotesFields
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.ui.components.BrewNumbers
import dev.mateux.caparao.ui.components.ConfirmDialog
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Spacing

/** A saved brew: its numbers, the weight and flow curves, and delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrewDetailScreen(
    viewModel: BrewDetailViewModel,
    onRate: (String) -> Unit = {},
    onClose: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    Scaffold(
        topBar = {
            AppTopBar(
                title = state.brew?.let { stringResource(it.mode.label) },
                onBack = onClose,
                actions = {
                    if (state.brew != null) {
                        TextButton(shapes = ButtonDefaults.shapes(), onClick = { onRate(state.brew!!.id) }) { Text(stringResource(R.string.brew_rate)) }
                        TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmDelete = true }) { Text(stringResource(R.string.delete)) }
                    }
                },
            )
        },
    ) { padding ->
        val brew = state.brew ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.larger),
            verticalArrangement = Arrangement.spacedBy(Spacing.large),
        ) {
            Text(
                Format.dateTime(brew.startedAt, locale) + " · " +
                    (brew.syncedAt?.let { stringResource(R.string.synced_at, Format.time(it, locale)) } ?: stringResource(R.string.local_only)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BrewNumbers(brew)
            NotesCard(state, viewModel)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                BrewChart(
                    state.samples,
                    brew.durationMs,
                    "${stringResource(R.string.brew_detail_weight)} (${stringResource(R.string.unit_grams)})",
                    "${stringResource(R.string.brew_detail_flow)} (${stringResource(R.string.unit_grams_per_second)})",
                )
                if (state.samples.isNotEmpty()) {
                    // The curve starts at the first drop, not at the tare; the wait is the first-drop metric above.
                    Text(
                        stringResource(R.string.brew_chart_origin),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = R.string.delete_brew_title,
            confirmLabel = R.string.delete,
            onConfirm = { viewModel.delete(onClose) },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}

/** The brew's recipe and notes, or the form to edit them. */
@Composable
private fun NotesCard(state: BrewDetailUiState, viewModel: BrewDetailViewModel) {
    val brew = state.brew ?: return
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(Spacing.larger), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.brew_notes), style = MaterialTheme.typography.titleMedium)
            val form = state.notes
            if (form != null) {
                BrewNotesFields(form, state.bags, viewModel::changeNotes)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = viewModel::cancelNotes) { Text(stringResource(R.string.cancel)) }
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = viewModel::saveNotes, enabled = form.valid) { Text(stringResource(R.string.save)) }
                }
                return@Column
            }
            val lines = listOfNotNull(
                brew.recipeName?.let { "${stringResource(R.string.recipe_label)}: $it" },
                brew.coffee?.let { "${stringResource(R.string.brew_coffee)}: $it" },
                brew.grind?.let { "${stringResource(R.string.recipe_grind)}: $it" },
                brew.waterTempCelsius?.let { "${stringResource(R.string.recipe_temp)}: $it ${stringResource(R.string.unit_celsius)}" },
                brew.rating?.let { "${stringResource(R.string.brew_rating)}: ${stringResource(R.string.rating_stars, it)}" },
                brew.notes,
            )
            if (lines.isEmpty()) {
                Text(stringResource(R.string.no_notes), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            }
            TextButton(shapes = ButtonDefaults.shapes(), onClick = viewModel::editNotes) { Text(stringResource(R.string.edit_notes)) }
        }
    }
}

