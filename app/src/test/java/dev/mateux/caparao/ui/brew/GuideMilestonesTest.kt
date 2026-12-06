package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewPhase
import org.junit.Assert.assertEquals
import org.junit.Test

class GuideMilestonesTest {
    @Test
    fun eachStageMapsToOneNamedMilestone() {
        val expected = mapOf(
            BrewMode.ESPRESSO to listOf(
                R.string.milestone_recipe to listOf(GuideStage.DOSE),
                R.string.milestone_coffee to listOf(GuideStage.COFFEE),
                R.string.milestone_beans to listOf(GuideStage.BEANS),
                R.string.milestone_portafilter to listOf(GuideStage.PREPARE_PORTAFILTER),
                R.string.milestone_shot to listOf(GuideStage.CUP, GuideStage.TARE, GuideStage.FIRST_DROP, GuideStage.BREWING_ESPRESSO),
                R.string.milestone_done to listOf(GuideStage.DONE),
            ),
            BrewMode.FILTER to listOf(
                R.string.milestone_recipe to listOf(GuideStage.DOSE),
                R.string.milestone_coffee to listOf(GuideStage.COFFEE),
                R.string.milestone_beans to listOf(GuideStage.BEANS),
                R.string.milestone_prepare to listOf(GuideStage.PREPARE_FILTER),
                R.string.milestone_brew to listOf(GuideStage.TARE, GuideStage.POUR, GuideStage.BREWING_FILTER),
                R.string.milestone_done to listOf(GuideStage.DONE),
            ),
            BrewMode.FRENCH_PRESS to listOf(
                R.string.milestone_recipe to listOf(GuideStage.DOSE),
                R.string.milestone_coffee to listOf(GuideStage.COFFEE),
                R.string.milestone_beans to listOf(GuideStage.BEANS),
                R.string.milestone_prepare_press to listOf(GuideStage.PREPARE_FRENCH_PRESS),
                R.string.milestone_brew to listOf(GuideStage.TARE, GuideStage.POUR, GuideStage.BREWING_FRENCH_PRESS),
                R.string.milestone_serve to listOf(GuideStage.SERVE),
                R.string.milestone_done to listOf(GuideStage.DONE),
            ),
        )
        expected.forEach { (mode, milestones) ->
            val actual = guideMilestones(mode)
            assertEquals(milestones.map { it.first }, actual.map { it.name })
            milestones.forEachIndexed { index, (_, stages) ->
                stages.forEach { assertEquals("$mode $it", index, milestoneIndex(actual, it)) }
            }
            assertEquals(milestones.flatMap { it.second }, guideStages(mode))
            guideStages(mode).forEach { stage -> assertEquals("$mode $stage", 1, actual.count { stage in it.stages }) }
        }
    }

    @Test
    fun stepsMapToTheStageOfTheirMode() {
        assertEquals(GuideStage.PREPARE_PORTAFILTER, guideStage(BrewMode.ESPRESSO, BrewStep.PREPARE_PORTAFILTER, BrewPhase.WAITING_FOR_CUP))
        assertEquals(GuideStage.PREPARE_FILTER, guideStage(BrewMode.FILTER, BrewStep.PREPARE_PORTAFILTER, BrewPhase.WAITING_FOR_CUP))
        assertEquals(GuideStage.PREPARE_FRENCH_PRESS, guideStage(BrewMode.FRENCH_PRESS, BrewStep.PREPARE_PORTAFILTER, BrewPhase.WAITING_FOR_CUP))
        assertEquals(GuideStage.BREWING_FILTER, guideStage(BrewMode.FILTER, BrewStep.LIVE, BrewPhase.PAUSED))
        assertEquals(GuideStage.BREWING_FRENCH_PRESS, guideStage(BrewMode.FRENCH_PRESS, BrewStep.LIVE, BrewPhase.BREWING))
        assertEquals(GuideStage.SERVE, guideStage(BrewMode.FRENCH_PRESS, BrewStep.LIVE, BrewPhase.BREWING, serving = true))
        assertEquals(GuideStage.BREWING_FILTER, guideStage(BrewMode.FILTER, BrewStep.LIVE, BrewPhase.BREWING, serving = true))
    }
}
