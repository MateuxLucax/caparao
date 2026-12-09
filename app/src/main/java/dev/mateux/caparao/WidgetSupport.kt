package dev.mateux.caparao

import android.app.LocaleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

abstract class RefreshingWidgetProvider(private val refreshAction: String) : AppWidgetProvider() {
    protected abstract fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray)

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) = refreshAny(context, manager, appWidgetIds)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) =
        refreshAny(context, manager, intArrayOf(appWidgetId))

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == refreshAction || intent.action in CONFIGURATION_ACTIONS) {
            val manager = AppWidgetManager.getInstance(context)
            refreshAny(context, manager, manager.getAppWidgetIds(ComponentName(context, javaClass)))
        }
    }

    private fun refreshAny(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isNotEmpty()) refresh(context, manager, ids)
    }

    companion object {
        internal val CONFIGURATION_ACTIONS = setOf(Intent.ACTION_LOCALE_CHANGED, Intent.ACTION_CONFIGURATION_CHANGED)

        internal fun requestRefresh(context: Context, provider: Class<out AppWidgetProvider>, action: String) {
            if (AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, provider)).isEmpty()) return
            context.sendBroadcast(Intent(context, provider).setAction(action))
        }
    }
}

internal fun AppWidgetProvider.refreshInBackground(context: Context, tag: String, timeoutMs: Long, work: suspend (AppContainer) -> Unit) {
    val pending = goAsync()
    val finished = AtomicBoolean(false)
    val finish = { if (finished.compareAndSet(false, true)) pending.finish() }
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        boundedRefresh(tag, timeoutMs, finish) { work((context.applicationContext as CaparaoApplication).container) }
    }
}

internal suspend fun boundedRefresh(tag: String, timeoutMs: Long, finish: () -> Unit, work: suspend () -> Unit): Unit = coroutineScope {
    val watchdog = launch { delay(timeoutMs + 250); finish() }
    try {
        withTimeoutOrNull(timeoutMs) { work() } ?: Log.w(tag, "Widget refresh timed out")
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        Log.w(tag, "Widget refresh failed", failure)
    } finally {
        watchdog.cancel()
        finish()
    }
}

internal fun widgetContext(context: Context): Context {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return context
    val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
    return if (locales.isEmpty) context else context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocales(locales) })
}

internal fun RemoteViews.setDayNightColorFilter(context: Context, viewId: Int, color: Int) {
    setColorInt(viewId, "setColorFilter", context.colorInNightMode(color, Configuration.UI_MODE_NIGHT_NO), context.colorInNightMode(color, Configuration.UI_MODE_NIGHT_YES))
}

private fun Context.colorInNightMode(color: Int, nightMode: Int): Int {
    val configuration = Configuration(resources.configuration).apply {
        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightMode
    }
    return createConfigurationContext(configuration).getColor(color)
}
