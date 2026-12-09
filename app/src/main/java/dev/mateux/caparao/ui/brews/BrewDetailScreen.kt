package dev.mateux.caparao.ui.brews

import dev.mateux.caparao.ui.components.AppTopBar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.ui.components.BrewHero
import dev.mateux.caparao.ui.components.BrewTarget
import dev.mateux.caparao.ui.components.BrewTiles
import dev.mateux.caparao.ui.components.OverlapChart
import dev.mateux.caparao.ui.components.TonalRow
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
import dev.mateux.caparao.ui.components.ConfirmDialog
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrewDetailScreen(
    viewModel: BrewDetailViewModel,
    onRate: (String) -> Unit = {},
    onClose: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    Scaffold(
        topBar = {
            AppTopBar(
                title = null,
                onBack = onClose,
                actions = {
                    if (state.brew != null) {
                        Box {
                            IconButton(onClick = { menu = true }, shapes = IconButtonDefaults.shapes()) {
                                Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options))
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.delete)) },
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                                    onClick = { menu = false; confirmDelete = true },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        val brew = state.brew ?: return@Scaffold
        val target = remember(state.recipe) { BrewTarget.of(state.recipe) }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.extraLarge, vertical = Spacing.medium).testTag("brew-detail"),
            verticalArrangement = Arrangement.spacedBy(Spacing.large),
        ) {
            BrewHero(brew, target)
            if (state.samples.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                    OverlapChart(state.samples, brew, target)
                    Text(stringResource(R.string.brew_chart_origin), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            BrewTiles(brew, target)
            RatingRow(brew) { onRate(brew.id) }
            NotesCard(state, viewModel)
            Text(
                brew.syncedAt?.let { stringResource(R.string.synced_at, Format.time(it, locale)) } ?: stringResource(R.string.local_only),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

@Composable
private fun RatingRow(brew: Brew, onRate: () -> Unit) {
    val taste = when (brew.taste) {
        BrewTaste.SOUR -> R.string.brew_taste_sour
        BrewTaste.BALANCED -> R.string.brew_taste_balanced
        BrewTaste.BITTER -> R.string.brew_taste_bitter
        null -> null
    }
    TonalRow {
        Column(Modifier.weight(1f).padding(vertical = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            val rating = brew.rating
            if (rating == null) {
                Text(stringResource(R.string.brew_rating_none), style = MaterialTheme.typography.titleMedium)
            } else {
                val stars = stringResource(R.string.rating_stars, rating)
                Text(
                    "★".repeat(rating) + "☆".repeat((5 - rating).coerceAtLeast(0)),
                    Modifier.semantics { contentDescription = stars },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            val details = listOfNotNull(taste?.let { stringResource(it) }) + brew.tastingNotesFound
            if (details.isNotEmpty()) {
                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = onRate, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.brew_rate)) }
    }
}

@Composable
private fun NotesCard(state: BrewDetailUiState, viewModel: BrewDetailViewModel) {
    val brew = state.brew ?: return
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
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

