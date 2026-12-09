package dev.mateux.caparao.ui.brews

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.animationsOff
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import dev.mateux.caparao.ui.theme.flex
import dev.mateux.caparao.ui.components.StatTile
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrewSuggestionScreen(viewModel: BrewSuggestionViewModel, onEditAdjustment: (bagId: String, recipeId: String) -> Unit, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.closed) { if (state.closed) onClose() }
    val brew = state.brew
    val recipe = state.recipe
    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.suggestion_title),
                onBack = onClose,
                subtitle = recipe?.let { "${state.bagName} · ${it.name}" },
            )
        },
        bottomBar = {
            if (brew != null && recipe != null) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.extraLarge, vertical = Spacing.small),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
                ) {
                    val primary = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
                    if (state.field != null) {
                        Button(onClick = viewModel::save, modifier = primary, shapes = ButtonDefaults.shapes(), enabled = state.to != state.from) {
                            Text(stringResource(R.string.suggestion_save), style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        Button(onClick = { brew.bagId?.let { onEditAdjustment(it, recipe.id) } }, modifier = primary, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.suggestion_edit_adjustment), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = onClose) { Text(stringResource(R.string.suggestion_not_now)) }
                }
            }
        },
    ) { padding ->
        val ready = brew != null && recipe != null
        val still = animationsOff()
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.extraLarge, vertical = Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.large),
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(Spacing.larger).testTag("suggestion-card"),
                verticalArrangement = Arrangement.spacedBy(Spacing.large),
            ) {
                AnimatedVisibility(
                    visible = ready,
                    enter = if (still) EnterTransition.None else fadeIn(Motion.standard()) + slideInVertically(Motion.standard()) { it / 6 },
                ) {
                    if (brew == null || recipe == null) return@AnimatedVisibility
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
                        val c = stringResource(R.string.unit_celsius)
                        val unit = if (state.field == SuggestedField.TEMPERATURE) " $c" else ""
                        Text(
                            stringResource(headline(state)),
                            Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.headlineMedium.merge(flex(650)),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        state.field?.let { field ->
                            val name = stringResource(if (field == SuggestedField.GRIND) R.string.recipe_grind else R.string.recipe_temp_short)
                            Proposal(name, "${state.from}$unit", "${state.to}$unit", onLess = { viewModel.step(-1) }, onMore = { viewModel.step(1) })
                        }
                        Text(
                            stringResource(
                                when (state.field) {
                                    SuggestedField.GRIND -> R.string.suggestion_keeps_grind
                                    SuggestedField.TEMPERATURE -> R.string.suggestion_keeps_temp
                                    null -> R.string.suggestion_opposite_text
                                },
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            if (brew == null || recipe == null) return@Column
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                val time = timeFact(brew, recipe)
                StatTile(stringResource(R.string.label_time), time.first, Modifier.testTag("suggestion-time"), note = time.second)
                brew.taste?.let {
                    StatTile(
                        stringResource(R.string.brew_taste),
                        stringResource(
                            when (it) {
                                BrewTaste.SOUR -> R.string.brew_taste_sour
                                BrewTaste.BALANCED -> R.string.brew_taste_balanced
                                BrewTaste.BITTER -> R.string.brew_taste_bitter
                            },
                        ),
                        Modifier.testTag("suggestion-taste"),
                    )
                }
                if (state.bagNotes > 0) {
                    StatTile(
                        stringResource(R.string.suggestion_notes_label),
                        stringResource(R.string.suggestion_notes_value, brew.tastingNotesFound.size.coerceAtMost(state.bagNotes), state.bagNotes),
                        Modifier.testTag("suggestion-notes"),
                    )
                }
            }
        }
    }
}

private fun headline(state: BrewSuggestionState): Int = when (state.field) {
    SuggestedField.GRIND -> when {
        state.to > state.from -> R.string.suggestion_grind_coarser
        state.to < state.from -> R.string.suggestion_grind_finer
        else -> R.string.recipe_grind
    }
    SuggestedField.TEMPERATURE -> when {
        state.to > state.from -> R.string.suggestion_temp_hotter
        state.to < state.from -> R.string.suggestion_temp_cooler
        else -> R.string.recipe_temp_short
    }
    null -> R.string.suggestion_opposite
}

@Composable
private fun timeFact(brew: Brew, recipe: Recipe): Pair<String, String> {
    val time = Format.timer((brew.durationMs / 1000).toInt())
    val min = recipe.targetMinMs ?: 0
    val max = recipe.targetMaxMs ?: 0
    val low = Format.timer((min / 1000).toInt())
    val high = Format.timer((max / 1000).toInt())
    return time to when {
        brew.durationMs > max -> stringResource(R.string.suggestion_time_slow, ((brew.durationMs - max + 999) / 1000).toInt(), low, high)
        brew.durationMs < min -> stringResource(R.string.suggestion_time_fast, ((min - brew.durationMs + 999) / 1000).toInt(), low, high)
        else -> stringResource(R.string.suggestion_time_on_target, low, high)
    }
}

@Composable
private fun Proposal(name: String, from: String, to: String, onLess: () -> Unit, onMore: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(from, Modifier.testTag("suggestion-from"), style = MaterialTheme.typography.headlineSmall, color = colors.onSurfaceVariant)
        Icon(painterResource(R.drawable.ic_arrow_forward), contentDescription = null, Modifier.padding(horizontal = Spacing.small).size(20.dp), tint = colors.onSurfaceVariant)
        HugeNumber(to, null, Modifier.weight(1f).testTag("suggestion-to").semantics { contentDescription = "$name $to" }, size = 48.sp, color = colors.primary)
        FilledTonalIconButton(onClick = onLess, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.adjustment_less, name))
        }
        Spacer(Modifier.width(Spacing.small))
        FilledTonalIconButton(onClick = onMore, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.adjustment_more, name))
        }
    }
}

