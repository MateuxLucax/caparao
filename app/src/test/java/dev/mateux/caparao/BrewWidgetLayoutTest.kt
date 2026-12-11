package dev.mateux.caparao

import org.junit.experimental.categories.Category
import android.content.Context
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@Category(RobolectricTest::class)

@RunWith(RobolectricTestRunner::class)
class BrewWidgetLayoutTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val brew get() = Brew("filter", BrewMode.FILTER, System.currentTimeMillis() - 59 * 60_000L, 28_000L, 15.0, 250.0, null, 1.3, 2.4, false, coffee = "Fazenda Ambiental")
    private fun at(width: Float, brew: Brew? = this.brew) = BrewWidgetProvider().viewsForWidth(context, 1, brew, width).apply(context, null)

    @Test fun widgetSizeBucketsUseActualWidth() {
        val small = at(100f)
        val twoCell = at(190f)
        val threeCell = at(293f)
        val fourCell = at(400f)
        assertNotNull(small.findViewById<View>(R.id.widget_small_icon))
        assertEquals(View.GONE, twoCell.findViewById<View>(R.id.widget_action_label).visibility)
        assertEquals("15 g → 250 g", twoCell.findViewById<TextView>(R.id.widget_meta).text)
        assertEquals(View.GONE, threeCell.findViewById<View>(R.id.widget_action_label).visibility)
        assertEquals("Filter · 15 g → 250 g · 59 min ago", threeCell.findViewById<TextView>(R.id.widget_meta).text)
        assertEquals(View.VISIBLE, fourCell.findViewById<View>(R.id.widget_action_label).visibility)
    }

    @Test fun aOneRowWidgetGetsTheLayoutForItsWidth() {
        val pick = RemoteViews::class.java.getDeclaredMethod("getRemoteViewsToApply", Context::class.java, SizeF::class.java).apply { isAccessible = true }
        val views = BrewWidgetProvider().sizedViews(context, 1, brew)
        fun layoutAt(width: Float, height: Float) = (pick.invoke(views, context, SizeF(width, height)) as RemoteViews).layoutId
        listOf(50f, 80f, 110f).forEach { height ->
            assertEquals("2 x 1 at $height dp", R.layout.widget_brew, layoutAt(190f, height))
            assertEquals("4 x 1 at $height dp", R.layout.widget_brew, layoutAt(400f, height))
            assertEquals("1 x 1 at $height dp", R.layout.widget_brew_small, layoutAt(100f, height))
        }
    }

    @Test fun emptyShowsTheEmptyTitleAndAStartAction() {
        val root = at(190f, brew = null)
        assertEquals("No brews yet", root.findViewById<TextView>(R.id.widget_empty_title).text)
        assertEquals(context.getString(R.string.widget_empty_start), root.contentDescription)
        assertEquals(View.VISIBLE, root.findViewById<View>(R.id.widget_action_button).visibility)
    }
}
