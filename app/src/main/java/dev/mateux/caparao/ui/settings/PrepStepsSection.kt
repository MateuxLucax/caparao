package dev.mateux.caparao.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.allPrepSteps
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.theme.Spacing

/** The modes in the order Settings lists their preparation steps. */
internal val PREP_MODES = listOf(BrewMode.ESPRESSO, BrewMode.FILTER, BrewMode.FRENCH_PRESS)

/**
 * One switch per preparation screen, grouped by mode (#571). Grind has none: it always stays, as the grind setting
 * lives there.
 */
@Composable
internal fun PrepStepsSection(viewModel: TargetRatioViewModel) {
    Text(
        stringResource(R.string.settings_prep_steps_text),
        Modifier.padding(horizontal = Spacing.large),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    PREP_MODES.forEach { mode ->
        var hidden by remember(mode) { mutableStateOf(viewModel.hiddenPrepSteps(mode)) }
        SettingsSection(mode.label)
        allPrepSteps(mode).forEach { step ->
            if (step.optional) {
                SettingsRow(
                    stringResource(step.label),
                    checked = step.name !in hidden,
                    onCheckedChange = { shown ->
                        viewModel.setPrepStepShown(mode, step, shown)
                        hidden = viewModel.hiddenPrepSteps(mode)
                    },
                    testTag = "prep-${mode.name.lowercase()}-${step.name.lowercase().replace('_', '-')}",
                )
            } else {
                SettingsRow(stringResource(step.label), value = stringResource(R.string.settings_prep_step_always))
            }
        }
    }
}
