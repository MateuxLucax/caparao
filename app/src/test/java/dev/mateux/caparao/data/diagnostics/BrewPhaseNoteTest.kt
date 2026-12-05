package dev.mateux.caparao.data.diagnostics

import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewPhase
import org.junit.Assert.assertEquals
import org.junit.Test

class BrewPhaseNoteTest {
    @Test
    fun everyModeAndPhaseRecordsTheSameNoteAsBefore() {
        val modes = mapOf(
            BrewMode.ESPRESSO to "espresso",
            BrewMode.FILTER to "filter",
            BrewMode.FRENCH_PRESS to "french_press",
        )
        val phases = mapOf(
            BrewPhase.WAITING_FOR_CUP to "waiting_for_cup",
            BrewPhase.TARING to "taring",
            BrewPhase.READY to "ready",
            BrewPhase.BREWING to "brewing",
            BrewPhase.PAUSED to "brewing",
            BrewPhase.DONE to "done",
        )
        assertEquals(BrewMode.entries.toSet(), modes.keys)
        assertEquals(BrewPhase.entries.toSet(), phases.keys)
        for ((mode, modeNote) in modes) {
            for ((phase, phaseNote) in phases) {
                assertEquals("brew_${modeNote}_$phaseNote", DiagnosticEvent.BrewPhaseChanged(mode, phase).note())
            }
        }
    }
}
