package dev.mateux.caparao.ui.brews

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.EnergyHeader
import kotlin.math.roundToInt
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import dev.mateux.caparao.brew.RatingNext
import dev.mateux.caparao.model.BrewMode
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.widget.Toast
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.ui.components.AppTopBar
import dev.mateux.caparao.ui.components.BrewRating
import dev.mateux.caparao.ui.components.LabeledValue
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Spacing

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BrewRatingScreen(viewModel: BrewRatingViewModel, onSuggest: () -> Unit = {}, onClose: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    LaunchedEffect(state.loading, state.brew) {
        if (!state.loading && state.brew == null) onClose()
    }
    Scaffold(
        topBar = {
            AppTopBar(title = null, onBack = onClose)
        },
        bottomBar = {
            if (!state.loading && state.brew != null) {
                Button(
                    onClick = {
                        viewModel.save { next ->
                            when (next) {
                                RatingNext.SUGGEST -> onSuggest()
                                RatingNext.TUNED -> {
                                    Toast.makeText(context, R.string.suggestion_tuned, Toast.LENGTH_SHORT).show()
                                    onClose()
                                }
                                RatingNext.CLOSE -> onClose()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Spacing.extraLarge, vertical = Spacing.medium).height(ButtonDefaults.MediumContainerHeight),
                    shapes = ButtonDefaults.shapes(),
                    enabled = !state.saving,
                ) { Text(stringResource(R.string.brew_save_rating), style = MaterialTheme.typography.titleMedium) }
            }
        },
    ) { padding ->
        if (state.loading) {
            Column(Modifier.padding(padding).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator()
            }
        } else {
            val brew = state.brew ?: return@Scaffold
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.extraLarge, vertical = Spacing.small),
                verticalArrangement = Arrangement.spacedBy(Spacing.extraLarge),
            ) {
                EnergyHeader(
                    listOfNotNull(brew.coffee, brew.recipeName ?: stringResource(R.string.free_brew), Format.time(brew.startedAt, locale)).joinToString(" · "),
                    stringResource(R.string.brew_how_was_it),
                    Modifier.semantics { heading() },
                    titleSize = 32.sp,
                )
                BrewFacts(brew, locale)
                Section(R.string.brew_taste) { TasteSlider(state.taste, viewModel::setTaste) }
                if (state.bagTastingNotes.isNotEmpty()) {
                    Section(R.string.brew_tasting_notes_found) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                            state.bagTastingNotes.forEach { note ->
                                FilterChip(
                                    selected = note in state.tastingNotesFound,
                                    onClick = { viewModel.toggleTastingNote(note) },
                                    label = { Text(note) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }
                BrewRating(state.rating, viewModel::setRating)
                var writing by rememberSaveable { mutableStateOf(false) }
                if (state.notes.isBlank() && !writing) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = { writing = true }) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
                        Text(stringResource(R.string.brew_add_notes), Modifier.padding(start = Spacing.small))
                    }
                } else {
                    OutlinedTextField(
                        value = state.notes,
                        onValueChange = viewModel::setNotes,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.brew_notes)) },
                        minLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(18.dp),
                    )
                }
            }
        }
    }
}

private val Tastes = listOf(
    BrewTaste.SOUR to R.string.brew_taste_sour,
    BrewTaste.BALANCED to R.string.brew_taste_balanced,
    BrewTaste.BITTER to R.string.brew_taste_bitter,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TasteSlider(taste: BrewTaste?, onTaste: (BrewTaste) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val index = Tastes.indexOfFirst { it.first == taste }
    val words = if (index >= 0) stringResource(Tastes[index].second) else stringResource(R.string.brew_taste_unset)
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        val shown = if (index >= 0) index.toFloat() else 1f
        val sliderState = remember { SliderState(shown, steps = 1, trackRange = 0f..2f) }
        SideEffect { sliderState.value = shown }
        Slider(
            state = sliderState,
            onValueChange = { v: Float ->
                val next = Tastes[v.roundToInt().coerceIn(0, 2)].first
                if (next != taste) { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onTaste(next) }
            },
            modifier = Modifier.fillMaxWidth().testTag("taste-slider").semantics { stateDescription = words },
            thumb = { _: SliderState ->
                CookieBadge(
                    "",
                    size = 36.dp,
                    container = if (index >= 0) colors.primary else colors.outline,
                )
            },
            track = { _: SliderState ->
                Box(Modifier.fillMaxWidth().height(16.dp).background(colors.surfaceContainerHighest, CircleShape))
            },
        )
        Row(Modifier.fillMaxWidth()) {
            Tastes.forEachIndexed { i, (value, label) ->
                Text(
                    stringResource(label),
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onTaste(value) }.padding(vertical = Spacing.small),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (i == index) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (i == index) colors.primary else colors.onSurfaceVariant,
                    textAlign = when (i) { 0 -> TextAlign.Start; 1 -> TextAlign.Center; else -> TextAlign.End },
                )
            }
        }
    }
}

@Composable
private fun Section(title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun BrewFacts(brew: Brew, locale: java.util.Locale) {
    val g = stringResource(R.string.unit_grams)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Fact(R.string.label_time, Format.timer((brew.durationMs / 1000).toInt()), Modifier.weight(1f))
        Fact(if (brew.mode == BrewMode.ESPRESSO) R.string.label_yield else R.string.label_water, "${Format.grams(brew.yieldGrams, locale)} $g", Modifier.weight(1f))
        brew.grind?.takeIf { it.isNotBlank() }?.let { Fact(R.string.recipe_grind, it, Modifier.weight(1f)) }
    }
}

@Composable
private fun Fact(label: Int, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    LabeledValue(
        stringResource(label),
        value,
        modifier.fillMaxHeight().background(colors.surfaceContainer, RoundedCornerShape(18.dp)).padding(horizontal = Spacing.large, vertical = Spacing.medium),
        labelStyle = MaterialTheme.typography.labelSmall,
        valueStyle = MaterialTheme.typography.titleMedium,
        maxLines = 1,
    )
}
