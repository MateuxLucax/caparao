package dev.mateux.caparao

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.ui.MainActivity
import dev.mateux.caparao.ui.widget.BrewWidgetRefresh
import dev.mateux.caparao.ui.widget.brewWidgetViews

class BrewWidgetProvider : RefreshingWidgetProvider(ACTION_REFRESH) {
    override fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refreshInBackground(context, TAG, BrewWidgetRefresh.TIMEOUT_MS) { container ->
            val outcome = BrewWidgetRefresh.run(
                read = { container.brews.latest() },
                publish = { latest ->
                    ids.forEach { id ->
                        manager.updateAppWidget(id, sizedViews(context, id, latest))
                    }
                },
            )
            if (outcome == BrewWidgetRefresh.Outcome.TIMED_OUT) Log.w(TAG, "Brew widget refresh timed out")
        }
    }

    internal fun views(
        context: Context,
        appWidgetId: Int,
        latest: Brew?,
        wide: Boolean = false,
        small: Boolean = false,
        widthDp: Float = 380f,
        fullMeta: Boolean = wide,
    ): RemoteViews = brewWidgetViews(context, latest, small, wide, widthDp, fullMeta) { action ->
            PendingIntent.getActivity(
                context,
                appWidgetId,
                Intent(context, MainActivity::class.java)
                    .setAction(action)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

    internal fun sizedViews(context: Context, appWidgetId: Int, latest: Brew?): RemoteViews =
        RemoteViews(WIDTHS_DP.associate { SizeF(it, MIN_HEIGHT_DP) to viewsForWidth(context, appWidgetId, latest, it) })

    internal fun viewsForWidth(context: Context, appWidgetId: Int, latest: Brew?, widthDp: Float): RemoteViews =
        views(context, appWidgetId, latest, wide = widthDp >= 380f, small = widthDp < 150f, widthDp = widthDp, fullMeta = widthDp >= 250f)

    companion object {
        private const val TAG = "BrewWidget"
        private val WIDTHS_DP = listOf(100f, 150f, 293f, 380f)
        private const val MIN_HEIGHT_DP = 40f

        private const val ACTION_REFRESH = "dev.mateux.caparao.widget.REFRESH"

        fun requestRefresh(context: Context) = requestRefresh(context, BrewWidgetProvider::class.java, ACTION_REFRESH)
    }
}
