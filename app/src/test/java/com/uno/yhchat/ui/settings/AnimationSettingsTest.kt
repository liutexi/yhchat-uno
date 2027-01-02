package com.uno.yhchat.ui.settings

import androidx.compose.runtime.currentComposer
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import com.uno.yhchat.data.local.SettingsDataStore
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.MotionConfig
import com.uno.yhchat.ui.common.MotionEasing
import com.uno.yhchat.ui.common.MotionPreset
import com.uno.yhchat.ui.common.MotionTransition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment
import android.content.Context
import java.lang.reflect.Method

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AnimationSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun motionConfigJsonRoundTrip() {
        val config = MotionConfig(
            intensity = 1.2f,
            preset = MotionPreset.CUSTOM,
            transition = MotionTransition.SLIDE_V,
            easing = MotionEasing.SNAPPY,
            enterMs = 240,
            exitMs = 160,
            tabMs = 130,
            distanceDp = 40,
            dampingRatio = 0.86f,
            stiffnessScale = 1.35f,
            pressScale = 0.91f,
            haptics = false
        )
        val decoded = json.decodeFromString<MotionConfig>(json.encodeToString(config))
        assertEquals(config, decoded)
    }

    @Test
    fun presetControlsEnabledAndDurations() {
        val off = MotionConfig.fromPreset(MotionPreset.OFF)
        assertFalse(off.enabled)
        assertEquals(0, Motion.duration(180, off))
        assertEquals(0, Motion.enterMs(off))
        assertEquals(Motion.enter(false, 24, off), androidx.compose.animation.EnterTransition.None)

        val lively = MotionConfig.fromPreset(MotionPreset.LIVELY)
        assertTrue(lively.enabled)
        assertTrue(Motion.enterMs(lively) > Motion.enterMs(MotionConfig.fromPreset(MotionPreset.GENTLE)))
        assertTrue(lively.pressScale < MotionConfig.fromPreset(MotionPreset.GENTLE).pressScale)
    }

    @Test
    fun renderAnimationSettingsContent() {
        val clazz = Class.forName("com.uno.yhchat.ui.settings.AnimationSettingsContentKt")
        val method: Method = clazz.declaredMethods.first { it.name == "AnimationSettingsContent" }
        method.isAccessible = true
        val context = RuntimeEnvironment.getApplication() as Context
        val settings = SettingsDataStore(context)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        composeRule.setContent {
            MaterialTheme {
                val composer = currentComposer
                method.invoke(null, MotionConfig.Default, settings, scope, composer, 0x2)
            }
        }
        composeRule.waitForIdle()
    }
}
