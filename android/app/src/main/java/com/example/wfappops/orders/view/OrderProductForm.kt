package com.example.wfappops.orders.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.wfappops.R
import com.example.wfappops.carta.OrderNoteField
import com.example.wfappops.ui.components.WfButton
import com.example.wfappops.ui.theme.WfSpacing

/** Shared product content for adding and editing a local draft note. */
@Composable
internal fun OrderProductForm(
    name: String, description: String?, price: String,
    note: String, onNote: (String) -> Unit,
    busy: Boolean, actionLabel: String, onAction: () -> Unit,
    quantity: Int? = null, onQuantity: (Int) -> Unit = {},
    enabled: Boolean = true, error: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = WfSpacing.lg)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(WfSpacing.sm)) {
            Text(name, style = MaterialTheme.typography.titleLarge, color = scheme.onSurface)
            if (price.isNotBlank()) Text(price, style = MaterialTheme.typography.titleMedium)
            if (!description.isNullOrBlank() && !description.equals("null", true)) {
                HorizontalDivider(Modifier.padding(vertical = WfSpacing.xs))
                Text(stringResource(R.string.carta_description), style = MaterialTheme.typography.labelLarge)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = scheme.error)
            OrderNoteField(note, onNote, modifier = Modifier.fillMaxWidth().padding(vertical = WfSpacing.sm),
                label = stringResource(R.string.order_optional_note), minLines = 2, enabled = !busy)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = WfSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(WfSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            if (quantity != null) Surface(shape = CircleShape, border = BorderStroke(1.dp, scheme.primary),
                color = scheme.surface, contentColor = scheme.primary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onQuantity(quantity - 1) }, enabled = !busy && quantity > 1) {
                        Icon(painterResource(R.drawable.ic_order_minus), stringResource(R.string.carta_quantity_less), Modifier.size(18.dp))
                    }
                    Text(quantity.toString(), style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { onQuantity(quantity + 1) }, enabled = !busy && quantity < 999) {
                        Icon(painterResource(R.drawable.ic_carta_add), stringResource(R.string.carta_quantity_more), Modifier.size(18.dp))
                    }
                }
            }
            WfButton(actionLabel, onClick = onAction, enabled = enabled && !busy,
                fullWidth = true, modifier = Modifier.weight(1f))
        }
    }
}
