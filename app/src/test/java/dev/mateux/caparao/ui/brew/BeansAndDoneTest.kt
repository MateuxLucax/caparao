package dev.mateux.caparao.ui.brew

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.theme.AppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BeansAndDoneTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val resolver = context.contentResolver
    private val haptics = mutableListOf<HapticFeedbackType>()
    private val haptic = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            haptics += hapticFeedbackType
        }
    }

    @Before
    fun animationsOn() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreScale() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    private fun beansStep(weight: MutableState<Double>, vibrate: Boolean) {
        compose.setContent {
            AppTheme {
                CompositionLocalProvider(LocalHapticFeedback provides haptic) {
                    WeighStep(
                        BrewUiState(mode = BrewMode.ESPRESSO, dose = 18.0, connected = true, weightGrams = weight.value),
                        onTare = {},
                        onNext = {},
                        vibrate = vibrate,
                    )
                }
            }
        }
    }

    private fun buzzes() = haptics.count { it == HapticFeedbackType.LongPress }

    @Test
    fun beansBuzzOnceWhenTheDoseIsReachedWithVibrationOn() {
        val weight = mutableStateOf(0.0)
        beansStep(weight, vibrate = true)
        compose.waitForIdle()
        compose.runOnIdle { weight.value = 18.0 }
        compose.waitForIdle()
        assertEquals(1, buzzes())
    }

    @Test
    fun beansStaySilentWithVibrationOff() {
        val weight = mutableStateOf(0.0)
        beansStep(weight, vibrate = false)
        compose.waitForIdle()
        compose.runOnIdle { weight.value = 18.0 }
        compose.waitForIdle()
        assertEquals(0, buzzes())
    }

    @Test
    fun beansBuzzOnlyOncePerVisitWhenTheWeightCrossesTheDoseAgain() {
        val weight = mutableStateOf(0.0)
        beansStep(weight, vibrate = true)
        compose.waitForIdle()
        compose.runOnIdle { weight.value = 18.0 }
        compose.waitForIdle()
        compose.runOnIdle { weight.value = 17.9 }
        compose.waitForIdle()
        compose.runOnIdle { weight.value = 18.0 }
        compose.waitForIdle()
        assertEquals(1, buzzes())
    }

    @Test
    fun aBeansStepOpenedAtTheDoseStaysQuiet() {
        val weight = mutableStateOf(18.0)
        beansStep(weight, vibrate = true)
        compose.waitForIdle()
        compose.runOnIdle { weight.value = 17.9 }
        compose.waitForIdle()
        compose.runOnIdle { weight.value = 18.0 }
        compose.waitForIdle()
        assertEquals(0, buzzes())
    }
}
