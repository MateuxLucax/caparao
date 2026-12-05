package dev.mateux.caparao.ui.screens
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.BrewWidgetProvider
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenWidgetTests(lang: String, theme: String, compactOnly: Boolean = false) : ScreenTestSupport(lang, theme, compactOnly) {
    @Test
    fun widget() {
        var latest by mutableStateOf<Brew?>(
            Brew("screen-test-widget", BrewMode.ESPRESSO, System.currentTimeMillis() - 300_000L, 28_000L, 18.0, 36.0, 4_000L, 1.3, 2.4, false, coffee = "Sítio Boa Vista"),
        )
        // A neutral home screen behind the widget, so its rounded shape reads in both themes.
        val wallpaper = if (theme == "dark") Color(0xFF2B3038) else Color(0xFFDDE4ED)
        var rendered: View? = null
        compose.setContent {
            Box(Modifier.background(wallpaper)) {
                key(latest) {
                    AndroidView(
                        // The RemoteViews the provider builds, applied to a real view as on a home screen.
                        factory = { BrewWidgetProvider().views(context, 1, latest).apply(context, null).also { rendered = it } },
                        modifier = Modifier.size(180.dp, 176.dp).testTag("widget"),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("widget").assertExists()

        // The saved state shows the last brew: title, method label, and the suggested action.
        val saved = rendered
        assertNotNull("the applied widget view was not created", saved)
        assertWidgetText(saved!!, R.id.widget_coffee, "Sítio Boa Vista")
        assertWidgetText(saved, R.id.widget_meta, "18 g → 36 g")
        assertEquals(View.GONE, saved.findViewById<View>(R.id.widget_action_label).visibility)

        latest = null
        compose.waitForIdle()
        compose.onNodeWithTag("widget").assertExists()

        // The empty state shows the empty title and the coffee action.
        val empty = rendered
        assertNotNull("the applied widget view was not created", empty)
        assertWidgetText(empty!!, R.id.widget_empty_title, text(R.string.widget_empty_title_yet))
        assertEquals(View.GONE, empty.findViewById<View>(R.id.widget_action_label).visibility)
    }

    /** The Coffees tab, with an open bag and a finished one (#110). */
}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class WidgetEnLightTest : ScreenWidgetTests("en", "light")

@Config(qualifiers = "en-w411dp-h891dp-night-xxhdpi")
class WidgetEnDarkTest : ScreenWidgetTests("en", "dark")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-notnight-xxhdpi")
class WidgetPtBrLightTest : ScreenWidgetTests("pt-BR", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class WidgetPtBrDarkTest : ScreenWidgetTests("pt-BR", "dark")

@Config(qualifiers = "en-w320dp-h640dp-notnight-xxhdpi")
class WidgetSmallEnLightTest : ScreenWidgetTests("en", "light", compactOnly = true)

@Config(qualifiers = "en-w320dp-h640dp-night-xxhdpi")
class WidgetSmallEnDarkTest : ScreenWidgetTests("en", "dark", compactOnly = true)

@Config(qualifiers = "pt-rBR-w320dp-h640dp-notnight-xxhdpi")
class WidgetSmallPtBrLightTest : ScreenWidgetTests("pt-BR", "light", compactOnly = true)

@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class WidgetSmallPtBrDarkTest : ScreenWidgetTests("pt-BR", "dark", compactOnly = true)
