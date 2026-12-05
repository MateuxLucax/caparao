package dev.mateux.caparao.ui.brew

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.VibratorManager
import dev.mateux.caparao.brew.StepEvent
import dev.mateux.caparao.watch.WatchMirror

data class GuideAlert(val event: StepEvent, val vibrate: Boolean, val sound: Boolean)

class GuideFeedback(context: Context) {
    private val vibrator = (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    private val tones = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }.getOrNull()

    fun play(alert: GuideAlert) {
        val pattern = WatchMirror.alert(alert.event).pattern
        val tone = when (alert.event) {
            is StepEvent.Started -> ToneGenerator.TONE_PROP_BEEP to 120
            is StepEvent.NearTarget -> null
            is StepEvent.Reached -> ToneGenerator.TONE_PROP_BEEP2 to 200
            is StepEvent.Countdown -> ToneGenerator.TONE_PROP_PROMPT to 60
            StepEvent.AllDone -> ToneGenerator.TONE_PROP_ACK to 400
            StepEvent.CupDetected -> ToneGenerator.TONE_PROP_BEEP to 120
            StepEvent.TareConfirmed -> ToneGenerator.TONE_PROP_PROMPT to 60
            StepEvent.FirstDrop -> ToneGenerator.TONE_PROP_BEEP2 to 200
            StepEvent.InTargetBand -> ToneGenerator.TONE_PROP_ACK to 200
            StepEvent.FirstWater -> ToneGenerator.TONE_PROP_BEEP2 to 200
            StepEvent.PastTargetBand -> ToneGenerator.TONE_PROP_ACK to 300
            StepEvent.Paused -> ToneGenerator.TONE_PROP_PROMPT to 100
            StepEvent.Resumed -> ToneGenerator.TONE_PROP_BEEP to 100
            StepEvent.DrainTimeEntered -> ToneGenerator.TONE_PROP_ACK to 200
            StepEvent.DrainTimePassed -> ToneGenerator.TONE_PROP_BEEP2 to 400
            StepEvent.FrenchPressDeadline -> ToneGenerator.TONE_PROP_ACK to 400
            StepEvent.FrenchPressReminder -> ToneGenerator.TONE_PROP_ACK to 400
        }
        if (alert.vibrate) vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        if (alert.sound && tone != null) tones?.startTone(tone.first, tone.second)
    }

    fun release() {
        tones?.release()
    }
}
