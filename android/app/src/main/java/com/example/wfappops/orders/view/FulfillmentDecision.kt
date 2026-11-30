package com.example.wfappops.orders.view

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import com.example.wfappops.ui.theme.WfSpacing
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.example.wfappops.R
import com.example.wfappops.carta.OrderNoteField
import com.example.wfappops.orders.model.FulfillmentAction
import com.example.wfappops.ui.components.WfDialog

internal fun FulfillmentAction.labelResource(): Int = when (this) {
    FulfillmentAction.START -> R.string.fulfillment_start
    FulfillmentAction.READY -> R.string.fulfillment_ready
    FulfillmentAction.REOPEN -> R.string.fulfillment_reopen
    FulfillmentAction.DELIVER -> R.string.fulfillment_deliver
    FulfillmentAction.UNDO -> R.string.fulfillment_undo
    FulfillmentAction.CONFIRM_LEGACY -> R.string.fulfillment_confirm_legacy
    FulfillmentAction.REVOKE_LEGACY -> R.string.fulfillment_revoke_legacy
}

@Composable
internal fun FulfillmentDecision(action: FulfillmentAction, product: String, onDismiss: () -> Unit,
                                onConfirm: (String, Boolean) -> Unit) {
    var reason by remember(action, product) { mutableStateOf("") }
    var confirmed by remember(action, product) { mutableStateOf(false) }
    WfDialog(title = stringResource(action.labelResource()), message = product,
        confirmLabel = stringResource(when (action) {
            FulfillmentAction.CONFIRM_LEGACY -> R.string.fulfillment_save_delivery
            FulfillmentAction.REVOKE_LEGACY, FulfillmentAction.UNDO, FulfillmentAction.REOPEN -> R.string.fulfillment_save_correction
            else -> R.string.fulfillment_confirm
        }), onDismiss = onDismiss,
        confirmEnabled = !action.needsReason || reason.trim().length in 3..1000 && confirmed,
        onConfirm = { onConfirm(reason, confirmed) }) {
        if (action.needsReason) {
            val reasonLabel = if (action == FulfillmentAction.CONFIRM_LEGACY)
                R.string.fulfillment_confirmation_reason else R.string.fulfillment_correction_reason
            OrderNoteField(reason, { reason = it.take(1000) }, label = stringResource(reasonLabel), enabled = true)
            Row(
                Modifier.fillMaxWidth().toggleable(value = confirmed, role = Role.Checkbox, onValueChange = { confirmed = it }),
                horizontalArrangement = Arrangement.spacedBy(WfSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = confirmed, onCheckedChange = null)
                Text(stringResource(when (action) {
                    FulfillmentAction.CONFIRM_LEGACY -> R.string.fulfillment_observed_delivery
                    FulfillmentAction.REOPEN -> R.string.fulfillment_preparation_error
                    else -> R.string.fulfillment_recording_error
                }), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
