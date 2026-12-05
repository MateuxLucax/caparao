package dev.mateux.caparao.ui.settings

import androidx.lifecycle.ViewModel
import dev.mateux.caparao.data.local.AnalyticsPrefs
import dev.mateux.caparao.data.local.BrewPrefs
import dev.mateux.caparao.data.local.GuidePrefs
import dev.mateux.caparao.data.local.RatingReminderPrefs
import dev.mateux.caparao.data.local.VibrationTarget
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.brew.PrepStep

class SettingsViewModel(
    private val guide: GuidePrefs,
    private val ratingReminder: RatingReminderPrefs,
    private val analytics: AnalyticsPrefs,
    private val brew: BrewPrefs,
) : ViewModel() {
    var guideVibration: Boolean
        get() = guide.guideVibration
        set(value) {
            guide.guideVibration = value
        }

    var guideVibrationOn: VibrationTarget
        get() = guide.guideVibrationOn
        set(value) {
            guide.guideVibrationOn = value
        }

    var guideSound: Boolean
        get() = guide.guideSound
        set(value) {
            guide.guideSound = value
        }

    var ratingReminderDelayMinutes: Int
        get() = ratingReminder.ratingReminderDelayMinutes
        set(value) { ratingReminder.ratingReminderDelayMinutes = value }

    var bedtimeMinutes: Int
        get() = analytics.bedtimeMinutes
        set(value) { analytics.bedtimeMinutes = value }

    /** The preparation screens turned off in [mode], by step name (#571). */
    fun hiddenPrepSteps(mode: BrewMode): Set<String> = brew.hiddenPrepSteps(mode)

    /** Shows or hides one preparation screen in [mode]; Grind always stays (#571). */
    fun setPrepStepShown(mode: BrewMode, step: PrepStep, shown: Boolean) {
        if (!step.optional) return
        val hidden = brew.hiddenPrepSteps(mode)
        brew.setHiddenPrepSteps(mode, if (shown) hidden - step.name else hidden + step.name)
    }
}
