package dev.mateux.caparao.ui.settings

import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.data.local.BrewPrefs
import dev.mateux.caparao.data.local.VibrationTarget
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.FakePreferences
import dev.mateux.caparao.brew.PrepStep
import dev.mateux.caparao.brew.prepSteps
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsViewModelTest {
    private val settingsPrefs = FakePreferences()
    private val settings = SettingsStore(settingsPrefs)
    private val vm = SettingsViewModel(settings.guide, settings.ratingReminder, settings.analytics, settings.brew)

    @Test
    fun guideVibratesOnBothByDefaultAndRemembersTheChoice() {
        assertEquals(VibrationTarget.BOTH, vm.guideVibrationOn)
        vm.guideVibrationOn = VibrationTarget.WATCH
        assertEquals(VibrationTarget.WATCH, SettingsStore(settingsPrefs).guide.guideVibrationOn)
    }

    @Test
    fun frenchPressFreeBrewDefaultsToItsRecipeRatioAndDose() {
        assertEquals(15.0, BrewPrefs.defaultTargetRatio(BrewMode.FRENCH_PRESS), 0.0)
        assertEquals(20.0, BrewPrefs.defaultDose(BrewMode.FRENCH_PRESS), 0.0)
    }

    /** Preparation steps per mode (#571): off and back on, kept apart per mode; Grind can't be turned off. */
    @Test
    fun preparationStepsTurnOffPerModeButGrindStays() {
        assertEquals(emptySet<String>(), vm.hiddenPrepSteps(BrewMode.ESPRESSO))
        vm.setPrepStepShown(BrewMode.ESPRESSO, PrepStep.WDT, shown = false)
        vm.setPrepStepShown(BrewMode.ESPRESSO, PrepStep.GRIND, shown = false)
        assertEquals(setOf("WDT"), SettingsStore(settingsPrefs).brew.hiddenPrepSteps(BrewMode.ESPRESSO))
        assertEquals(emptySet<String>(), vm.hiddenPrepSteps(BrewMode.FILTER))
        assertEquals(
            listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.TAMP, PrepStep.PUCK_SCREEN),
            prepSteps(BrewMode.ESPRESSO, vm.hiddenPrepSteps(BrewMode.ESPRESSO)),
        )
        vm.setPrepStepShown(BrewMode.ESPRESSO, PrepStep.WDT, shown = true)
        assertEquals(emptySet<String>(), vm.hiddenPrepSteps(BrewMode.ESPRESSO))
    }
}
