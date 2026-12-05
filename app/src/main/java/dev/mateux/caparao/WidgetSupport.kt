package dev.mateux.caparao

import android.app.LocaleManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Runs a widget refresh off the main thread inside the broadcast's `goAsync()` window. [work] is cut off after
 * [timeoutMs], and a watchdog releases the broadcast 250 ms later even if a blocking read ignores cancellation: a
 * window longer than about 10 s is a background ANR (#326). Failures are logged without personal data.
 */
internal fun AppWidgetProvider.refreshInBackground(context: Context, tag: String, timeoutMs: Long, work: suspend (AppContainer) -> Unit) {
    val pending = goAsync()
    val finished = AtomicBoolean(false)
    val finish = { if (finished.compareAndSet(false, true)) pending.finish() }
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        val watchdog = launch { delay(timeoutMs + 250); finish() }
        try {
            withTimeoutOrNull(timeoutMs) { work((context.applicationContext as CaparaoApplication).container) }
                ?: Log.w(tag, "Widget refresh timed out")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w(tag, "Widget refresh failed", failure)
        } finally {
            watchdog.cancel()
            finish()
        }
    }
}

/** [context] in the language chosen for the app, which a widget's process does not apply on its own. */
internal fun widgetContext(context: Context): Context {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return context
    val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
    return if (locales.isEmpty) context else context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocales(locales) })
}

/** Tints an image with [color] as the launcher's light or dark theme resolves it, so it follows theme changes. */
internal fun RemoteViews.setDayNightColorFilter(context: Context, viewId: Int, color: Int) {
    setColorInt(viewId, "setColorFilter", context.colorInNightMode(color, Configuration.UI_MODE_NIGHT_NO), context.colorInNightMode(color, Configuration.UI_MODE_NIGHT_YES))
}

private fun Context.colorInNightMode(color: Int, nightMode: Int): Int {
    val configuration = Configuration(resources.configuration).apply {
        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightMode
    }
    return createConfigurationContext(configuration).getColor(color)
}
