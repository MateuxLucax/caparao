package dev.mateux.caparao.ui.brew

import org.junit.experimental.categories.Category
import dev.mateux.caparao.RobolectricTest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@Category(RobolectricTest::class)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "pt-rBR-w280dp-h640dp-notnight-xxhdpi")
class MilestoneLabelsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsOnlyTheCurrentNameWhenTheOthersCannotFit() {
        compose.setContent {
            AppTheme {
                Box(Modifier.width(280.dp)) {
                    GuideIndicator(BrewMode.ESPRESSO, GuideStage.FIRST_DROP, Modifier.padding(horizontal = 24.dp))
                }
            }
        }

        compose.onNodeWithText("Extração", useUnmergedTree = true).assertIsDisplayed()
        listOf("Receita", "Grãos", "Porta-filtro", "Concluído").forEach { name ->
            compose.onAllNodesWithText(name, useUnmergedTree = true).assertCountEquals(0)
        }
    }
}
