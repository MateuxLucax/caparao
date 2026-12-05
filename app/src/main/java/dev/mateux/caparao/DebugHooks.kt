package dev.mateux.caparao

import android.content.Context
import android.content.Intent
import android.os.Bundle
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.data.label.LabelRecognizer
import kotlinx.coroutines.CoroutineScope

/** Build-variant seam for launch-time tooling; shipping builds use the no-op implementation. */
class ScaleSetup(val source: ScaleSource, val clock: () -> Long)

interface DebugHooks {
    fun prepare(intent: Intent, savedInstanceState: Bundle?) = Unit
    fun createScale(context: Context, scope: CoroutineScope): ScaleSetup? = null
    fun createLabelRecognizer(context: Context): LabelRecognizer? = null
    fun onActivityCreate(container: AppContainer) = Unit
}
