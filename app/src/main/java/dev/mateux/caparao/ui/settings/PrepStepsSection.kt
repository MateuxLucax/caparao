package dev.mateux.caparao.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.allPrepSteps
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.components.ChoiceGroup
import dev.mateux.caparao.ui.components.CookieBadge
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.theme.ModeTheme
import dev.mateux.caparao.ui.theme.Spacing

internal val PREP_MODES = listOf(BrewMode.ESPRESSO, BrewMode.FILTER, BrewMode.FRENCH_PRESS)

@Composable
internal fun PrepStepsSection(viewModel: SettingsViewModel) {
    var mode by rememberSaveable { mutableStateOf(BrewMode.ESPRESSO) }
    var hidden by remember(mode) { mutableStateOf(viewModel.hiddenPrepSteps(mode)) }
    val steps = allPrepSteps(mode)
    val shown = steps.count { it.name !in hidden }
    DetailTitle(stringResource(R.string.settings_prep_steps), text = stringResource(R.string.settings_prep_steps_text))
    ModeTheme(mode) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            ChoiceGroup(PREP_MODES, selected = mode, onSelect = { mode = it }, label = { stringResource(it.label) })
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(24.dp)).padding(Spacing.large)
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                Text(
                    stringResource(mode.label) + " · " + stringResource(R.string.prep_step_count, shown, steps.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    steps.forEachIndexed { i, step ->
                        val on = step.name !in hidden
                        CookieBadge(
                            "${i + 1}",
                            size = 36.dp,
                            textSize = 14.sp,
                            container = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            content = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            GroupedRows {
                steps.forEachIndexed { i, step ->
                    val number = @Composable { CookieBadge("${i + 1}", size = 36.dp, textSize = 14.sp) }
                    if (step.optional) {
                        SettingsRow(
                            stringResource(step.label),
                            index = i, count = steps.size,
                            checked = step.name !in hidden,
                            onCheckedChange = { on ->
                                viewModel.setPrepStepShown(mode, step, on)
                                hidden = viewModel.hiddenPrepSteps(mode)
                            },
                            testTag = "prep-${mode.name.lowercase()}-${step.name.lowercase().replace('_', '-')}",
                            leading = number,
                        )
                    } else {
                        SettingsRow(
                            stringResource(step.label),
                            value = stringResource(R.string.settings_prep_step_always),
                            index = i, count = steps.size,
                            leading = number,
                        )
                    }
                }
            }
        }
    }
}
