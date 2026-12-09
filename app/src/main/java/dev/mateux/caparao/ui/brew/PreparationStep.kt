package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.brew.PrepStep
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.EnergyBrewSurface
import dev.mateux.caparao.ui.components.SurfaceState
import dev.mateux.caparao.ui.components.EnergyHeader
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.components.label

import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.flex
import java.util.Locale
import dev.mateux.caparao.ui.format.title

@Composable
fun PreparationStep(
    state: BrewUiState,
    onNext: () -> Unit,
    onReady: () -> Unit,
    onEditAdjustment: () -> Unit = {},
    actions: PrepTweakActions = PrepTweakActions(),
) {
    val still = animationsOff()
    AnimatedContent(
        state.trimTo,
        transitionSpec = { if (still) EnterTransition.None togetherWith ExitTransition.None else fadeIn() togetherWith fadeOut() },
        contentKey = { it != null },
        label = "trim",
    ) { trimTo ->
        if (trimTo != null) {
            TrimDose(state, trimTo, actions.tare, actions.confirmDose, actions.vibrate)
        } else {
            PreparationScreens(state, onNext, onReady, onEditAdjustment, actions)
        }
    }
}

@Composable
private fun PreparationScreens(state: BrewUiState, onNext: () -> Unit, onReady: () -> Unit, onEditAdjustment: () -> Unit, actions: PrepTweakActions) {
    val locale = LocalConfiguration.current.locales[0]
    val steps = state.prepSteps
    val index = state.prepIndex.coerceIn(0, steps.lastIndex)
    val last = index == steps.lastIndex
    var choosingDose by rememberSaveable { mutableStateOf(false) }
    val still = animationsOff()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val milestone = stringResource(guideStage(state.mode, BrewStep.PREPARE_PORTAFILTER, state.phase).label)
    Box(Modifier.fillMaxSize()) {
    EnergyBrewSurface(SurfaceState.WAITING, 0.0, 0.0, emptyList(), emptyList(), Modifier.matchParentSize())
    Column(Modifier.fillMaxSize().padding(horizontal = Spacing.extraLarge, vertical = Spacing.large)) {
        AnimatedContent(
            index,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { if (still) EnterTransition.None togetherWith ExitTransition.None else Motion.springAxisX(targetState > initialState, density) },
            label = "prep step",
        ) { shown ->
            val step = steps[shown]
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("prep-step-${step.tag}")) {
                EnergyHeader(
                    "$milestone · ${stringResource(R.string.prep_step_count, shown + 1, steps.size)}",
                    stringResource(step.title),
                    titleSize = 28.sp,
                ) {
                    CookieBadge("${shown + 1}/${steps.size}", Modifier.testTag("prep-step-count"), size = 56.dp)
                }
                step.text(state.mode)?.let { StageNote(stringResource(it)) }
                if (step == PrepStep.GRIND) GrindTweak(state, actions)
                if (step == PrepStep.GRIND && state.mode == BrewMode.FRENCH_PRESS && state.recipe != null) {
                    StageNote(stringResource(R.string.prep_this_brew_only))
                }
                if (step == PrepStep.RINSE) RinseWater(state, actions)
            }
        }
        val changeDose = stringResource(R.string.prep_dose_change)
        Row(
            Modifier.fillMaxWidth().padding(bottom = Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f, fill = false).clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = changeDose, role = Role.Button) { choosingDose = true }.testTag("prep-dose"),
            ) {
                Text(
                    prepareStrip(state, locale),
                    Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.bagId != null && state.mode != BrewMode.FRENCH_PRESS) {
                TextButton(onClick = onEditAdjustment, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.adjustment_edit)) }
            }
        }
        BigButton(
            stringResource(if (last) R.string.prepare_ready else R.string.next),
            {
                if (last) {
                    onReady()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                }
            },
            Modifier.testTag(if (last) "prep-ready" else "prep-next"),
        )
    }
    }
    if (choosingDose) {
        DoseSheet(state, onUse = { choosingDose = false; actions.changeDose(it) }, onDismiss = { choosingDose = false })
    }
}

@Composable
private fun prepareStrip(state: BrewUiState, locale: Locale): String {
    val dose = stringResource(R.string.prepare_dose, Format.grams(state.dose ?: 0.0, locale))
    val recipe = state.recipe
    if (state.activeAdjustment == null || recipe == null) return dose
    return listOfNotNull(
        recipe.grind?.toString()?.let { stringResource(R.string.brew_strip_grind, it) },
        recipe.waterTempCelsius?.let { "$it ${stringResource(R.string.unit_celsius)}" },
        dose,
    ).joinToString(" · ")
}
