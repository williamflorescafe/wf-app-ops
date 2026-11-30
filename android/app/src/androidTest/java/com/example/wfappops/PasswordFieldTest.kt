package com.example.wfappops

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.ui.components.WfTextField
import com.example.wfappops.ui.theme.WfTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PasswordFieldTest {
    @get:Rule val compose = createComposeRule()

    @Test fun inputUpdatesTheFormAndExternalResetClearsTheSecureField() {
        val value = mutableStateOf("")
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            WfTheme { WfTextField(value.value, { value.value = it }, "Contraseña", isPassword = true, labelInside = true) }
        }
        compose.onNodeWithContentDescription("Contraseña").performTextInput("prueba123")
        compose.runOnIdle { assertEquals("prueba123", value.value) }
        compose.onNodeWithContentDescription(app.getString(R.string.auth_show_password)).performClick()
        compose.onNodeWithContentDescription("Contraseña").assertTextEquals("prueba123")
        compose.runOnIdle { value.value = "" }
        compose.onNodeWithContentDescription("Contraseña").assertTextEquals("")
    }
}
