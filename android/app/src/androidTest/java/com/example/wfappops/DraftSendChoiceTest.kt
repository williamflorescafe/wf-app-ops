package com.example.wfappops

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.orders.model.*
import com.example.wfappops.orders.view.CreateOrderScreen
import com.example.wfappops.orders.viewmodel.OrderUiState
import com.example.wfappops.ui.theme.WfTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class DraftSendChoiceTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun show(singleProduct: Boolean = false, withSent: Boolean = false, onSend: (Map<Int, Int>) -> Unit) {
        val visit = TableVisit("draft-selection", 1, apiBacked = true, remoteTableId = "1", locationId = "1",
            dispatches = if (withSent) listOf(OrderDispatch(Instant.EPOCH, "Ana", listOf(OrderLine("Latte enviado", 1, 1200)))) else emptyList(),
            openedAt = Instant.EPOCH, localDraftNumber = 1, draft = listOf(
                OrderLine("Café", 2, 1400, options = listOf("null", " null "), note = "Sin hielo"),
                OrderLine("Postre", 1, 900)).let { if (singleProduct) it.take(1) else it })
        compose.setContent { WfTheme { CreateOrderScreen(
            state = OrderUiState(table = 1, visit = visit, openTables = setOf(1), canSend = true),
            catalog = Result.success(emptyList()), onLoadCatalog = {}, onReload = {},
            onAddProduct = {}, onChangeQuantity = { _, _ -> }, onSaveNote = { _, _ -> }, onSaveComment = {},
            onSendToCashier = {}, onSendOrder = {}, onAdvanceLine = { _, _, _ -> }, onCancelLines = { _, _ -> },
            onDismissKitchenUnavailable = {}, onCancel = {}, onSendSelection = onSend)
        } }
    }
    @Test fun sendAllPreservesFullQuantitiesWithoutProductSelectionModal() {
        var sent: Map<Int, Int>? = null
        show { sent = it }
        compose.onNodeWithText("null").assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.order_note_text, "Sin hielo")).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.order_send_action)).performClick()
        compose.onNodeWithText(app.getString(R.string.order_send_draft_question)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.order_send_all)).performClick()
        compose.runOnIdle { assertEquals(mapOf(0 to 2, 1 to 1), sent) }
    }
    @Test fun selectChecksRowsAndSendsOnlyWholeSelectedProducts() {
        var sent: Map<Int, Int>? = null
        show { sent = it }
        compose.onNodeWithText(app.getString(R.string.order_send_action)).performClick()
        compose.onNodeWithText(app.getString(R.string.order_select_products)).performClick()
        compose.onNodeWithText(app.getString(R.string.order_send_action)).assertIsNotEnabled()
        compose.onNodeWithContentDescription(app.getString(R.string.carta_quantity_less)).assertDoesNotExist()
        compose.onNode(hasText("Café") and isToggleable()).assertIsOff().performClick().assertIsOn()
        compose.onNode(hasText("Postre") and isToggleable()).assertIsOff()
        compose.onNodeWithText(app.getString(R.string.order_send_action)).performClick()
        compose.runOnIdle { assertEquals(mapOf(0 to 2), sent) }
    }
    @Test fun mixedSelectionHidesBothMainActionsUntilTheSentProductIsDeselected() {
        var sent: Map<Int, Int>? = null
        show(withSent = true) { sent = it }
        val products = app.getString(R.string.order_products_cta)
        val send = app.getString(R.string.order_send_action)
        val actions = app.getString(R.string.fulfillment_actions)
        compose.onNodeWithText("Café").performTouchInput { longClick() }
        compose.onNodeWithText(products).assertDoesNotExist()
        compose.onNodeWithText(send).assertIsEnabled()
        compose.onNodeWithText(actions).performClick()
        compose.onNodeWithText(app.getString(R.string.order_edit_product_note)).assertIsDisplayed()
        compose.onNode(hasText("Latte enviado") and isToggleable()).performClick()
        compose.onNodeWithText(app.getString(R.string.order_edit_product_note)).assertDoesNotExist()
        compose.onNodeWithText(send).assertDoesNotExist()
        compose.onNodeWithText(products).assertDoesNotExist()
        compose.onNode(hasText("Café") and isToggleable()).performClick()
        compose.onNodeWithText(send).assertDoesNotExist()
        compose.onNode(hasText("Café") and isToggleable()).performClick()
        compose.onNode(hasText("Latte enviado") and isToggleable()).performClick()
        compose.onNodeWithText(send).performClick()
        compose.runOnIdle { assertEquals(mapOf(0 to 2), sent) }
        compose.onNode(hasText("Café") and isToggleable()).performClick()
        compose.onNodeWithText(products).assertIsDisplayed()
    }

    @Test fun singleProductSendsItsFullQuantityWithoutChoiceDialog() {
        var sent: Map<Int, Int>? = null
        show(singleProduct = true) { sent = it }
        compose.onNodeWithText(app.getString(R.string.order_send_action)).performClick()
        compose.onNodeWithText(app.getString(R.string.order_send_draft_question)).assertDoesNotExist()
        compose.runOnIdle { assertEquals(mapOf(0 to 2), sent) }
    }

}
