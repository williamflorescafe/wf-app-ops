package com.example.wfappops

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.home.model.HomeOrderFilter
import com.example.wfappops.home.view.HomeScreen
import com.example.wfappops.home.view.OrderHistoryScreen
import com.example.wfappops.ui.theme.WfTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test

class OrderFailurePresentationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun failedRefreshWithEmptyHomeCacheShowsErrorAndRetry() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { WfTheme {
            HomeScreen("Prueba", true, {}, Result.success(emptyList()), HomeOrderFilter.ALL,
                {}, {}, {}, remoteRefreshFailed = true)
        } }
        compose.onNodeWithText(app.getString(R.string.home_orders_error)).assertExists()
        compose.onNodeWithText(app.getString(R.string.home_open_orders_empty)).assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.auth_retry)).assertExists()
    }

    @Test fun pendingRefreshWithEmptyHomeCacheDoesNotClaimNoOrders() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { WfTheme {
            HomeScreen("Prueba", true, {}, Result.success(emptyList()), HomeOrderFilter.ALL,
                {}, {}, {}, refreshing = true)
        } }
        compose.onNodeWithText("Hola, Prueba").assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.home_open_orders_empty)).assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.home_orders_error)).assertDoesNotExist()
    }

    @Test fun failedRefreshWithEmptyHistoryCacheShowsError() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { WfTheme {
            OrderHistoryScreen(Result.success(emptyList()), LocalDate.now(), {}, true, {},
                remoteRefreshFailed = true)
        } }
        compose.onNodeWithText(app.getString(R.string.home_orders_error)).assertExists()
        compose.onNodeWithText(app.getString(R.string.orders_recent_empty)).assertDoesNotExist()
    }

    @Test fun confirmedEmptyHistoryShowsEmptyState() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { WfTheme {
            OrderHistoryScreen(Result.success(emptyList()), LocalDate.now(), {}, true, {})
        } }
        compose.onNodeWithText(app.getString(R.string.orders_recent_empty)).assertExists()
        compose.onNodeWithText(app.getString(R.string.home_orders_error)).assertDoesNotExist()
    }
}
