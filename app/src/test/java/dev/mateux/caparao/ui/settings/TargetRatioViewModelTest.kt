package dev.mateux.caparao.ui.settings

import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.data.local.VibrationTarget
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.FakePreferences
import dev.mateux.caparao.ui.brew.PrepStep
import dev.mateux.caparao.ui.brew.prepSteps
import org.junit.Assert.assertEquals
import org.junit.Test

class TargetRatioViewModelTest {
    private val settingsPrefs = FakePreferences()
    private val settings = SettingsStore(settingsPrefs)
    private val vm = TargetRatioViewModel(settings)

    @Test
    fun guideVibratesOnBothByDefaultAndRemembersTheChoice() {
        assertEquals(VibrationTarget.BOTH, vm.guideVibrationOn)
        vm.guideVibrationOn = VibrationTarget.WATCH
        assertEquals(VibrationTarget.WATCH, SettingsStore(settingsPrefs).guideVibrationOn)
    }

    @Test
    fun frenchPressFreeBrewDefaultsToItsRecipeRatioAndDose() {
        assertEquals(15.0, SettingsStore.defaultTargetRatio(BrewMode.FRENCH_PRESS), 0.0)
        assertEquals(20.0, SettingsStore.defaultDose(BrewMode.FRENCH_PRESS), 0.0)
    }

    /** Preparation steps per mode (#571): off and back on, kept apart per mode; Grind can't be turned off. */
    @Test
    fun preparationStepsTurnOffPerModeButGrindStays() {
        assertEquals(emptySet<String>(), vm.hiddenPrepSteps(BrewMode.ESPRESSO))
        vm.setPrepStepShown(BrewMode.ESPRESSO, PrepStep.WDT, shown = false)
        vm.setPrepStepShown(BrewMode.ESPRESSO, PrepStep.GRIND, shown = false)
        assertEquals(setOf("WDT"), SettingsStore(settingsPrefs).hiddenPrepSteps(BrewMode.ESPRESSO))
        assertEquals(emptySet<String>(), vm.hiddenPrepSteps(BrewMode.FILTER))
        assertEquals(
            listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.TAMP, PrepStep.PUCK_SCREEN),
            prepSteps(BrewMode.ESPRESSO, vm.hiddenPrepSteps(BrewMode.ESPRESSO)),
        )
        vm.setPrepStepShown(BrewMode.ESPRESSO, PrepStep.WDT, shown = true)
        assertEquals(emptySet<String>(), vm.hiddenPrepSteps(BrewMode.ESPRESSO))
    }
}
