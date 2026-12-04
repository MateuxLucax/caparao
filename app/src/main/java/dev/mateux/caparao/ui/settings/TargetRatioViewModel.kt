package dev.mateux.caparao.ui.settings

import androidx.lifecycle.ViewModel
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.data.local.VibrationTarget
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.brew.PrepStep

/**
 * The Settings tab's brew preferences: the guide's alerts and the preparation steps shown. Ratios live in the recipes and, for a
 * free brew, on the dose step.
 */
class TargetRatioViewModel(private val settings: SettingsStore) : ViewModel() {
    var guideVibration: Boolean
        get() = settings.guideVibration
        set(value) {
            settings.guideVibration = value
        }

    var guideVibrationOn: VibrationTarget
        get() = settings.guideVibrationOn
        set(value) {
            settings.guideVibrationOn = value
        }

    var guideSound: Boolean
        get() = settings.guideSound
        set(value) {
            settings.guideSound = value
        }

    var ratingReminderDelayMinutes: Int
        get() = settings.ratingReminderDelayMinutes
        set(value) { settings.ratingReminderDelayMinutes = value }

    var bedtimeMinutes: Int
        get() = settings.bedtimeMinutes
        set(value) { settings.bedtimeMinutes = value }

    /** The preparation screens turned off in [mode], by step name (#571). */
    fun hiddenPrepSteps(mode: BrewMode): Set<String> = settings.hiddenPrepSteps(mode)

    /** Shows or hides one preparation screen in [mode]; Grind always stays (#571). */
    fun setPrepStepShown(mode: BrewMode, step: PrepStep, shown: Boolean) {
        if (!step.optional) return
        val hidden = settings.hiddenPrepSteps(mode)
        settings.setHiddenPrepSteps(mode, if (shown) hidden - step.name else hidden + step.name)
    }
}
