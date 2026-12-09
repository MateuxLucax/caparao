package dev.mateux.caparao.ui.brew

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.ui.theme.accentScheme
import dev.mateux.caparao.brew.Pace
import dev.mateux.caparao.brew.StepState
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.EnergyBrewSurface
import dev.mateux.caparao.ui.components.EnergyHeader
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.Subline
import dev.mateux.caparao.ui.components.SurfaceState
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.components.rememberSurfaceClock
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import kotlin.math.abs
import kotlin.math.ceil

private const val POURING_FLOW = 0.3

internal data class Cookie(
    val text: String,
    val tag: String = "live-timer",
    val turning: Boolean = false,
    val container: Color? = null,
)

@Composable
internal fun EnergyStage(
    state: BrewUiState,
    surface: SurfaceState,
    eyebrow: String,
    title: String,
    cookie: Cookie,
    modifier: Modifier = Modifier,
    status: String? = null,
    mark: Double? = null,
    target: Double = state.surfaceTarget,
    showPlan: Boolean = true,
    showFlow: Boolean = true,
    subline: String? = null,
    huge: @Composable (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    val clock = rememberSurfaceClock()
    Box(modifier.fillMaxSize()) {
        EnergyBrewSurface(
            surface,
            state.weightGrams,
            target,
            if (showPlan) state.plan else emptyList(),
            if (showPlan) state.curve else emptyList(),
            Modifier.matchParentSize(),
            elapsedMs = state.elapsedMs,
            mark = mark ?: target,
        )
        Column(Modifier.fillMaxSize().padding(horizontal = Spacing.extraLarge, vertical = Spacing.large)) {
          Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            EnergyHeader(
                eyebrow,
                title,
                Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                status = status,
            ) {
                if (trailing != null) return@EnergyHeader trailing()
                CookieBadge(
                    cookie.text,
                    Modifier.testTag(cookie.tag),
                    size = 56.dp,
                    container = cookie.container ?: accentScheme().primaryContainer,
                    turns = { if (cookie.turning) clock.floatValue * 34f / 360f else 0f },
                )
            }
            Spacer(Modifier.height(Spacing.large))
            if (huge != null) {
                huge()
            } else {
                HugeNumber(
                    Format.grams(state.weightGrams, LocalConfiguration.current.locales[0]),
                    stringResource(R.string.unit_grams),
                    Modifier.testTag("live-weight"),
                )
            }
            (subline ?: liveSubline(state, mark ?: target, showFlow)).takeIf { it.isNotEmpty() }?.let { Subline(it) }
            body()
          }
            actions()
        }
    }
}

@Composable
private fun liveSubline(state: BrewUiState, target: Double, showFlow: Boolean): String {
    val locale = LocalConfiguration.current.locales[0]
    return buildList {
        if (target > 0) add(stringResource(R.string.weigh_of, Format.grams(target, locale)))
        if (showFlow) add(stringResource(R.string.flow_value, Format.flow(state.flowGramsPerSecond.coerceAtLeast(0.0), locale)))
        state.ratio?.let { add(stringResource(R.string.ratio_value, Format.ratio(it, locale))) }
    }.joinToString(" · ")
}

@Composable
internal fun StageNote(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, modifier.padding(top = Spacing.medium), style = MaterialTheme.typography.bodyLarge, color = color)
}

@Composable
internal fun BigButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tonal: Boolean = false, enabled: Boolean = true) {
    val m = modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
    val text: @Composable () -> Unit = { Text(label, style = MaterialTheme.typography.titleMedium) }
    if (tonal) {
        FilledTonalButton(onClick = onClick, modifier = m, shapes = ButtonDefaults.shapes(), enabled = enabled) { text() }
    } else {
        Button(onClick = onClick, modifier = m, shapes = ButtonDefaults.shapes(), enabled = enabled) { text() }
    }
}

internal fun timerText(ms: Long) = Format.timer((ms / 1000).toInt())

@Composable
fun GuidedStep(state: BrewUiState, onDone: () -> Unit) {
    val guide = state.guide ?: return
    val step = state.steps.getOrNull(guide.index)
    val doneLabel = stringResource(R.string.done)
    val tonal = state.mode == BrewMode.FRENCH_PRESS && !state.frenchPressDeadlineReached
    val actions: @Composable ColumnScope.() -> Unit = { BigButton(doneLabel, onDone, tonal = tonal) }
    when {
        step == null && state.mode == BrewMode.FRENCH_PRESS -> FrenchPressReady(state, actions)
        step == null -> Drawdown(state, actions)
        else -> GuidedRecipeStep(step, guide, state, actions)
    }
}

@Composable
private fun GuidedRecipeStep(step: RecipeStep, guide: StepState, state: BrewUiState, actions: @Composable ColumnScope.() -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val eyebrow = stringResource(R.string.guide_step_count, stringResource(step.kind.label), guide.index + 1, state.steps.size)
    val dropped: @Composable ColumnScope.() -> Unit = {
        if (state.mode == BrewMode.FRENCH_PRESS && !state.connected) {
            StageNote(stringResource(R.string.guide_scale_dropped), color = MaterialTheme.colorScheme.error)
        }
        guide.overshootGrams?.let { StageNote(stringResource(R.string.guide_over, Format.grams(it, locale))) }
    }
    val target = step.targetWeightGrams
    when {
        step.kind == StepKind.PRESS && state.mode == BrewMode.FRENCH_PRESS -> EnergyStage(
            state,
            SurfaceState.SETTLING,
            eyebrow,
            stringResource(R.string.guide_steep_text),
            Cookie("${guide.index + 1}/${state.steps.size}", tag = "step-count"),
            subline = "",
            huge = { HugeNumber(Format.timer(seconds(guide.dueInMs ?: 0L)), null, Modifier.testTag("steep-clock")) },
            body = {
                dropped()
                TimeBar(state.elapsedMs.toFloat() / step.targetAtMs.coerceAtLeast(1L), "steep-progress")
                Text(
                    timerText(step.targetAtMs),
                    Modifier.fillMaxWidth().padding(top = Spacing.extraSmall),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            },
            actions = actions,
        )
        step.kind.pours && target != null -> EnergyStage(
            state,
            if (state.flowGramsPerSecond > POURING_FLOW) SurfaceState.POURING else SurfaceState.SETTLING,
            eyebrow,
            stringResource(if (step.kind == StepKind.BLOOM) R.string.guide_bloom else R.string.guide_pour, Format.grams(target, locale)),
            Cookie(timerText(state.elapsedMs), turning = state.flowGramsPerSecond > POURING_FLOW),
            status = guide.dueInMs?.let { stringResource(R.string.guide_starts_in, Format.timer(seconds(it))) }
                ?: guide.paceMs?.let { paceText(guide.pace, it) },
            mark = target,
            body = dropped,
            actions = actions,
        )
        else -> EnergyStage(
            state,
            SurfaceState.SETTLING,
            eyebrow,
            stringResource(
                when (step.kind) {
                    StepKind.SWIRL -> R.string.guide_swirl
                    StepKind.STIR -> R.string.guide_stir
                    StepKind.PRESS -> R.string.guide_steep_text
                    else -> R.string.guide_wait
                },
            ),
            Cookie(Format.timer(seconds(guide.dueInMs ?: 0L)), tag = "countdown-ring"),
            showFlow = false,
            body = {
                if (step.kind == StepKind.STIR) StageNote(stringResource(R.string.guide_stir_text))
                state.steps.getOrNull(guide.index + 1)?.targetWeightGrams?.let {
                    StageNote(stringResource(R.string.guide_next_pour, Format.grams(it, locale)))
                }
                dropped()
            },
            actions = actions,
        )
    }
}

@Composable
private fun Drawdown(state: BrewUiState, actions: @Composable ColumnScope.() -> Unit) {
    val window = state.drainWindow
    val max = state.recipe?.targetMaxMs
    EnergyStage(
        state,
        SurfaceState.SETTLING,
        stringResource(R.string.milestone_brew),
        stringResource(R.string.guide_drawdown),
        Cookie(timerText(state.elapsedMs)),
        showFlow = false,
        body = {
            StageNote(stringResource(R.string.guide_drawdown_text))
            if (window != null && max != null) {
                drainStatus(state)?.let { StageNote(it, Modifier.testTag("drain-time-${window.name.lowercase()}"), MaterialTheme.colorScheme.primary) }
                TimeBar(state.elapsedMs.toFloat() / max, "drain-time-progress")
            }
        },
        actions = actions,
    )
}

@Composable
private fun drainStatus(state: BrewUiState): String? {
    val window = state.drainWindow ?: return null
    val min = state.recipe?.targetMinMs ?: return null
    val max = state.recipe.targetMaxMs ?: return null
    return when (window) {
        BrewUiState.Window.BEFORE -> stringResource(R.string.drain_time_ideal_range, timerText(min), timerText(max))
        BrewUiState.Window.INSIDE -> stringResource(R.string.drain_time_in_range)
        BrewUiState.Window.PAST -> stringResource(R.string.drain_time_past_range, ((state.elapsedMs - max) / 1000).toInt(), stringResource(R.string.unit_seconds))
    }
}

@Composable
private fun FrenchPressReady(state: BrewUiState, actions: @Composable ColumnScope.() -> Unit) {
    if (state.frenchPressRemoved || state.frenchPressRemovalPending) {
        EnergyStage(
            state,
            SurfaceState.DONE,
            stringResource(R.string.milestone_serve),
            stringResource(R.string.guide_press_serve),
            Cookie(timerText(state.elapsedMs), tag = "press-serve"),
            showFlow = false,
            body = { StageNote(stringResource(R.string.guide_press_serve_text)) },
            actions = actions,
        )
    } else {
        val deadlineMs = state.recipe?.steps?.lastOrNull()?.targetAtMs ?: state.elapsedMs
        val delayMs = (state.elapsedMs - deadlineMs).coerceAtLeast(0L)
        EnergyStage(
            state,
            SurfaceState.SETTLING,
            stringResource(R.string.milestone_brew),
            stringResource(R.string.guide_remove_press),
            Cookie(
                if (delayMs == 0L) timerText(deadlineMs) else "+${timerText(delayMs)}",
                tag = "press-delay",
                container = MaterialTheme.colorScheme.errorContainer,
            ),
            showFlow = false,
            body = { StageNote(stringResource(R.string.guide_time_up), color = MaterialTheme.colorScheme.error) },
            actions = actions,
        )
    }
}

@Composable
private fun TimeBar(fraction: Float, tag: String) {
    val colors = MaterialTheme.colorScheme
    val fill by animateFloatAsState(fraction.coerceIn(0f, 1f), Motion.standardOrSnap(animationsOff(), 200), label = tag)
    Canvas(Modifier.padding(top = Spacing.large).fillMaxWidth().height(8.dp).testTag(tag)) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(colors.surfaceContainerHighest, cornerRadius = radius)
        if (fill > 0f) drawRoundRect(colors.primary, size = Size(maxOf(size.height, size.width * fill), size.height), cornerRadius = radius)
    }
}

@Composable
private fun paceText(pace: Pace?, paceMs: Long): String {
    val s = (abs(paceMs) / 1000).toInt()
    return when (pace) {
        Pace.AHEAD -> stringResource(R.string.guide_ahead, s)
        Pace.BEHIND -> stringResource(R.string.guide_behind, s)
        else -> stringResource(R.string.guide_on_time)
    }
}

private fun seconds(ms: Long) = ceil(ms / 1000.0).toInt()

@Composable
internal fun UnguidedStep(
    state: BrewUiState,
    onStop: () -> Unit,
    onTareNow: () -> Unit,
    onRetryTare: () -> Unit,
    offerTare: Boolean,
) {
    val stage = guideStage(state.mode, state.step, state.phase)
    val espresso = state.mode == BrewMode.ESPRESSO
    val brewing = state.phase == BrewPhase.BREWING
    val surface = when {
        state.phase == BrewPhase.DONE -> SurfaceState.DONE
        brewing && state.flowGramsPerSecond > POURING_FLOW -> SurfaceState.POURING
        brewing -> SurfaceState.SETTLING
        else -> SurfaceState.WAITING
    }
    val window = state.recipe?.let { r ->
        val min = r.targetMinMs
        val max = r.targetMaxMs
        if (espresso && min != null && max != null) stringResource(R.string.guide_window, (min / 1000).toString(), (max / 1000).toString()) else null
    }
    val shown = if (espresso && stage == GuideStage.TARE) GuideStage.CUP else stage
    EnergyStage(
        state,
        surface,
        stringResource(stage.label),
        stringResource(shown.title),
        Cookie(
            timerText(state.elapsedMs),
            turning = surface == SurfaceState.POURING,
            container = when (state.window) {
                BrewUiState.Window.PAST -> MaterialTheme.colorScheme.errorContainer
                BrewUiState.Window.INSIDE -> accentScheme().tertiaryContainer
                else -> null
            },
        ),
        status = if (brewing || state.phase == BrewPhase.DONE) window else null,
        body = {
            shown.text?.takeIf { !brewing }?.let { StageNote(stringResource(it)) }
            if (espresso && state.phase == BrewPhase.TARING) StageNote(stringResource(R.string.taring))
            if (!state.connected) {
                val dropped = state.mode == BrewMode.FRENCH_PRESS && brewing
                StageNote(stringResource(if (dropped) R.string.guide_scale_dropped else R.string.scale_needed), color = MaterialTheme.colorScheme.error)
            }
        },
        actions = {
            when (state.phase) {
                BrewPhase.WAITING_FOR_CUP -> if (offerTare && espresso) {
                    BigButton(stringResource(R.string.tare_now), onTareNow, tonal = true, enabled = state.connected)
                }
                BrewPhase.BREWING -> BigButton(stringResource(if (espresso) R.string.stop else R.string.done), onStop)
                BrewPhase.TARING -> if (state.tareTimedOut) {
                    StageNote(stringResource(R.string.tare_failed_title), color = MaterialTheme.colorScheme.error)
                    StageNote(stringResource(R.string.tare_failed_hint))
                    Spacer(Modifier.height(Spacing.medium))
                    BigButton(stringResource(R.string.retry), onRetryTare, enabled = state.connected)
                }
                else -> Unit
            }
        },
    )
}

@Composable
internal fun PausedStep(state: BrewUiState, onDone: () -> Unit) {
    EnergyStage(
        state,
        SurfaceState.SETTLING,
        stringResource(R.string.milestone_brew),
        stringResource(R.string.filter_paused),
        Cookie(timerText(state.elapsedMs)),
        body = {
            StageNote(stringResource(R.string.filter_paused_hint))
            state.pauseRemainingMs?.takeIf { it in 1L..10_000L }?.let { remaining ->
                StageNote(stringResource(R.string.filter_finishing_in, Format.timer(((remaining + 999) / 1_000).toInt())))
            }
        },
        actions = { BigButton(stringResource(R.string.done), onDone) },
    )
}
