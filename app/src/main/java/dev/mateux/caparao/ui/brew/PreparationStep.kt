package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.brew.PrepStep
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
import dev.mateux.caparao.ui.components.DripperArt
import dev.mateux.caparao.ui.components.MorphingShape
import dev.mateux.caparao.ui.components.PortafilterArt.drawPortafilter
import dev.mateux.caparao.ui.components.label

import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.flex
import java.util.Locale

/**
 * The preparation, one screen per step (#567, #569): Next walks the mode's [prepSteps], and Ready on the last one tares
 * and arms as before. Back walks the screens back through the view model.
 */
@Composable
fun PreparationStep(
    state: BrewUiState,
    onNext: () -> Unit,
    onReady: () -> Unit,
    onEditAdjustment: () -> Unit = {},
    actions: PrepTweakActions = PrepTweakActions(),
) {
    val still = animationsOff()
    // A new dose takes the screen until the beans weigh it; Back leaves it through the view model (#568).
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
    // Each new screen springs the picture once; Ready springs as it arrives on the last screen, as it did when the checklist filled (#198).
    val readyScale = remember { Animatable(1f) }
    val pictureScale = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(index) }
    LaunchedEffect(index) {
        val forward = index > seen
        seen = index
        if (forward && !still) {
            launch {
                pictureScale.animateTo(1.06f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                pictureScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
            }
            if (last) {
                readyScale.snapTo(1.06f)
                readyScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
            }
        } else {
            pictureScale.snapTo(1f)
            readyScale.snapTo(1f)
        }
    }
    Box(Modifier.fillMaxSize().padding(Spacing.extraLarge)) {
      val compact = LocalConfiguration.current.screenHeightDp < 700
      Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!compact) PrepPicture(state.mode, index, Modifier.padding(top = Spacing.extraSmall).size(128.dp).graphicsLayer { scaleX = pictureScale.value; scaleY = pictureScale.value })
        // The dose chip: tapping it changes this brew's dose (#568).
        val changeDose = stringResource(R.string.prep_dose_change)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.small,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.padding(top = Spacing.small).clip(MaterialTheme.shapes.small)
                .clickable(onClickLabel = changeDose, role = Role.Button) { choosingDose = true }.testTag("prep-dose"),
        ) {
            Text(
                prepareStrip(state, locale),
                Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // French press brews leave the coffee's adjustment out, so there is nothing to edit here.
        if (state.bagId != null && state.mode != BrewMode.FRENCH_PRESS) TextButton(onClick = onEditAdjustment, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.adjustment_edit)) }
        AnimatedContent(
            index,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { if (still) EnterTransition.None togetherWith ExitTransition.None else Motion.springAxisX(targetState > initialState, density) },
            label = "prep step",
        ) { shown ->
            val step = steps[shown]
            Column(
                Modifier.fillMaxSize().testTag("prep-step-${step.tag}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.small, Alignment.CenterVertically),
            ) {
                Text(
                    stringResource(R.string.prep_step_count, shown + 1, steps.size),
                    Modifier.testTag("prep-step-count"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(step.title), style = MaterialTheme.typography.headlineSmall.merge(flex(700, 85)), textAlign = TextAlign.Center)
                step.text(state.mode)?.let {
                    Text(stringResource(it), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                if (step == PrepStep.GRIND) GrindTweak(state, actions)
                if (step == PrepStep.GRIND && state.mode == BrewMode.FRENCH_PRESS && state.recipe != null) {
                    Text(stringResource(R.string.prep_this_brew_only), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (step == PrepStep.RINSE) RinseWater(state, actions, compact)
            }
        }
        Button(
            onClick = {
                if (last) {
                    onReady()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                }
            },
            modifier = Modifier.testTag(if (last) "prep-ready" else "prep-next").fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
                .graphicsLayer { scaleX = readyScale.value; scaleY = readyScale.value },
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(stringResource(if (last) R.string.prepare_ready else R.string.next), style = MaterialTheme.typography.titleMedium)
        }
      }
    }
    if (choosingDose) {
        DoseSheet(state, onUse = { choosingDose = false; actions.changeDose(it) }, onDismiss = { choosingDose = false })
    }
}

/** The preparation's picture: the portafilter, the dripper assembling screen by screen, or the press. */
@Composable
private fun PrepPicture(mode: BrewMode, index: Int, modifier: Modifier) = when (mode) {
    BrewMode.ESPRESSO -> PortafilterPicture(index, modifier)
    BrewMode.FILTER -> FilterPicture(index + 1, modifier)
    BrewMode.FRENCH_PRESS -> MorphingShape(index, modifier.testTag("press-picture"), MaterialTheme.colorScheme.primaryContainer) {
        Icon(painterResource(R.drawable.ic_french_press), null, Modifier.fillMaxSize().padding(28.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/** The portafilter picture; its shape morphs with each preparation screen. */
@Composable
private fun PortafilterPicture(checkedCount: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    MorphingShape(checkedCount, modifier.testTag("portafilter-picture"), colors.primaryContainer) {
        Canvas(Modifier.fillMaxSize()) {
            drawPortafilter(metal = colors.primary, handle = colors.onPrimaryContainer)
        }
    }
}

/** The filter dripper and server assemble as its preparation checklist advances. */
@Composable
private fun FilterPicture(checkedCount: Int, modifier: Modifier = Modifier) {
    val still = animationsOff()
    val visible = DripperArt.visibleParts(checkedCount)
    val reveal = DripperArt.parts.map { part ->
        animateFloatAsState(
            targetValue = if (part in visible) 1f else 0f,
            animationSpec = if (still) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
            label = "filter ${part.name.lowercase(Locale.ROOT)}",
        ).value
    }
    val colors = MaterialTheme.colorScheme
    MorphingShape(checkedCount, modifier.testTag("filter-picture"), colors.primaryContainer) {
        Canvas(Modifier.fillMaxSize()) {
            with(DripperArt) { drawDripper(reveal, colors.primary, colors.onPrimaryContainer) }
        }
    }
}

/**
 * The line above the checklist: the dose, and with a coffee's adjustment its grind and water temperature too (#463).
 */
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
