package dev.mateux.caparao.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.mateux.caparao.R
import dev.mateux.caparao.ui.components.GroupedRows
import dev.mateux.caparao.data.local.VibrationTarget
import dev.mateux.caparao.ui.components.ChoiceGroup
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff

@Composable
internal fun GuideAlertsSection(viewModel: SettingsViewModel) {
    var vibrate by rememberSaveable { mutableStateOf(viewModel.guideVibration) }
    var sound by rememberSaveable { mutableStateOf(viewModel.guideSound) }
    DetailTitle(stringResource(R.string.settings_sound_vibration))
    GroupedRows {
        SettingsRow(stringResource(R.string.guide_sound), icon = R.drawable.ic_volume_up, index = 0, count = 2, checked = sound, onCheckedChange = { sound = it; viewModel.guideSound = it })
        SettingsRow(stringResource(R.string.guide_vibration), icon = R.drawable.ic_notifications, index = 1, count = 2, checked = vibrate, onCheckedChange = { vibrate = it; viewModel.guideVibration = it })
    }
    val still = animationsOff()
    AnimatedVisibility(vibrate, enter = fadeIn(Motion.standardOrSnap(still)) + expandVertically(Motion.standardOrSnap(still)), exit = fadeOut(Motion.standardOrSnap(still)) + shrinkVertically(Motion.standardOrSnap(still))) {
        var on by rememberSaveable { mutableStateOf(viewModel.guideVibrationOn) }
        ChoiceGroup(
            VibrationTarget.entries,
            selected = on,
            onSelect = { on = it; viewModel.guideVibrationOn = it },
            label = {
                stringResource(
                    when (it) {
                        VibrationTarget.PHONE -> R.string.vibrate_on_phone
                        VibrationTarget.WATCH -> R.string.vibrate_on_watch
                        VibrationTarget.BOTH -> R.string.vibrate_on_both
                    },
                )
            },
        )
    }
}
