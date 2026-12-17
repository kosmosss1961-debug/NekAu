package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.NekoAyuSettings
import com.example.data.telegram.TelegramAuthState
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.NekoAyuTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name matches NekoAyu`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("NekoAyu", appName)
    }

    @Test
    fun `auth screen shows phone input and qr login option`() {
        composeRule.setContent {
            NekoAyuTheme(settings = NekoAyuSettings()) {
                AuthScreen(
                    authState = TelegramAuthState.WaitPhoneNumber(),
                    onSubmitPhone = {},
                    onSubmitCode = {},
                    onSubmitPassword = {},
                    onRequestQrLogin = {},
                    onCancelQrLogin = {},
                    onOpenProxyManager = {},
                    onToggleTheme = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phone_input").assertIsDisplayed()
        composeRule.onNodeWithTag("submit_phone_button").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_login_button").assertIsDisplayed()
        composeRule.onNodeWithText("NekoAyu").assertIsDisplayed()
    }
}
