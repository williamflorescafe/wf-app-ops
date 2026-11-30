package com.example.wfappops

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.auth.view.AccountAccessScreen
import com.example.wfappops.auth.viewmodel.AccountUiState
import com.example.wfappops.ui.launch.OpsLaunchHost
import com.example.wfappops.ui.theme.WfTheme
import org.junit.Rule
import org.junit.Test

class LoginEntranceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun signedOutLaunchShowsTheFormAndKeepsItsControlsReachableAtReducedHeight() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val shortWindow = mutableStateOf(false)
        val loginRequired = mutableStateOf<Boolean?>(null)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            var launching by remember { mutableStateOf(true) }
            WfTheme {
                Box(Modifier.width(375.dp).height(if (shortWindow.value) 350.dp else 700.dp)) {
                    OpsLaunchHost(launching, false, loginRequired.value, { launching = false }) {
                        AccountAccessScreen(AccountUiState(isStaging = false, appVersion = "1.0",
                            restoring = loginRequired.value == null), {}, {}, {}, {}, {}, {}, launching)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(3000)
        compose.onNodeWithText(app.getString(R.string.auth_welcome)).assertDoesNotExist()
        compose.runOnIdle { loginRequired.value = true }
        compose.mainClock.advanceTimeBy(1000)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithContentDescription(app.getString(R.string.launch_brand)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.auth_welcome)).assertIsDisplayed()
        compose.onNodeWithContentDescription(app.getString(R.string.auth_email)).assertIsDisplayed()
        compose.runOnIdle { shortWindow.value = true }
        compose.onNodeWithContentDescription(app.getString(R.string.auth_show_password)).performScrollTo().performClick()
        compose.onNodeWithContentDescription(app.getString(R.string.auth_hide_password)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.auth_login)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.auth_version, "1.0")).performScrollTo().assertIsDisplayed()
    }
}
