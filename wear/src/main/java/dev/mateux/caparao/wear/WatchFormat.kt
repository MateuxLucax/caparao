package dev.mateux.caparao.wear

import dev.mateux.caparao.watch.WatchSnapshot
import dev.mateux.caparao.watch.WatchState
import java.util.Locale

object WatchFormat {
    fun weight(value: Float, locale: Locale = Locale.getDefault()): String = String.format(locale, "%.1f", value.normalized())

    fun grams(value: Float, locale: Locale = Locale.getDefault()): String = "${weight(value, locale)} g"

    fun flow(value: Float, locale: Locale = Locale.getDefault()): String = String.format(locale, "%.1f g/s", value.normalized())

    fun wholeGrams(value: Float): String = "%d g".format(Math.round(value))

    fun seconds(ms: Long): Int = ((ms + 999) / 1000).toInt()

    fun time(ms: Long): String {
        val seconds = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }

    fun nextStepDueMs(snapshot: WatchSnapshot): Long? {
        if (snapshot.state != WatchState.BREWING) return null
        val guide = snapshot.guide ?: return null
        val dueInMs = guide.dueInMs?.takeIf { it > 0 } ?: return null
        if (guide.index >= guide.count - 1) return null
        return dueInMs
    }

    private fun Float.normalized() = if (this > -0.05f && this < 0.05f) 0f else this
}
