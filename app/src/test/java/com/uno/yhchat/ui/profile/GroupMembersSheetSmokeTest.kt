package com.uno.yhchat.ui.profile

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Method

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class GroupMembersSheetSmokeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun renderGroupMembersSheet() {
        val clazz = Class.forName("com.uno.yhchat.ui.profile.GroupMembersSheetKt")
        val method: Method = clazz.declaredMethods.first { it.name == "GroupMembersSheet" }
        method.isAccessible = true
        composeRule.setContent {
            MaterialTheme {
                val composer = currentComposer
                method.invoke(
                    null, true, "123", "测试群", 2L,
                    { _: String, _: String, _: String -> Unit },
                    { }, { }, { },
                    composer, 0x2, 0
                )
            }
        }
        composeRule.waitForIdle()
    }
}
