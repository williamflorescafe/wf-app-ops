package com.example.wfappops.orders.view

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.example.wfappops.R
import com.example.wfappops.designsystem.icons.WfIcons
import com.example.wfappops.orders.model.FulfillmentAction
import com.example.wfappops.ui.theme.ColorTokens
import com.example.wfappops.ui.theme.WfSpacing

internal enum class ActionTone { EDIT, REMOVE, CANCEL, SERVICE }
internal data class ProductAction(val label: Int, val icon: Int, val tone: ActionTone, val invoke: () -> Unit)

internal fun FulfillmentAction.menuIcon() = when (this) {
    FulfillmentAction.START -> R.drawable.ic_kitchen
    FulfillmentAction.READY, FulfillmentAction.DELIVER, FulfillmentAction.CONFIRM_LEGACY -> R.drawable.ic_check_circle
    FulfillmentAction.UNDO, FulfillmentAction.REOPEN, FulfillmentAction.REVOKE_LEGACY -> R.drawable.ic_refresh
}

@Composable
internal fun OrderBottomActions(
    busy: Boolean, hasDraft: Boolean, hasDispatches: Boolean,
    onAdd: () -> Unit, onSend: () -> Unit,
    selecting: Boolean = false, selectedCount: Int = 0, hasSentSelection: Boolean = false,
    actions: List<ProductAction> = emptyList(), onClear: () -> Unit = {},
    addingEnabled: Boolean = true, sendingEnabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().background(scheme.surfaceContainerHigh)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
        .padding(WfSpacing.md), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 400.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WfSpacing.sm)) {
                AnimatedContent(targetState = selecting, modifier = Modifier.weight(1f),
                    transitionSpec = { (fadeIn() + slideInHorizontally { it / 6 }) togetherWith
                        (fadeOut() + slideOutHorizontally { -it / 6 }) }, label = "Selección") { clearing ->
                    val label = if (clearing) R.string.order_clear_selection else if (!hasDraft && hasDispatches)
                        R.string.order_new_dispatch else R.string.order_add_products
                    DockButton(icon = if (clearing) R.drawable.ic_close else WfIcons.AddProduct,
                        text = stringResource(if (clearing) R.string.tables_cancel else R.string.order_products_cta),
                        description = stringResource(label), primary = false,
                        enabled = !busy && clearing == selecting && (clearing || addingEnabled),
                        attention = !clearing && !selecting && !hasDraft && !hasDispatches,
                        onClick = if (clearing) onClear else onAdd)
                }
                val sendWeight by animateFloatAsState(if (hasSentSelection) 0f else 1f, tween(240), label = "Ancho de envío")
                if (sendWeight > 0f) {
                    Box(Modifier.weight(sendWeight).clipToBounds()) {
                        if (!hasSentSelection) DockButton(WfIcons.SendToKitchen, stringResource(R.string.order_send_action),
                            stringResource(R.string.order_send), primary = true, enabled = hasDraft && !busy && sendingEnabled,
                            loading = busy && hasDraft, onClick = onSend)
                    }
                }
                AnimatedVisibility(selectedCount > 0,
                    enter = expandHorizontally(animationSpec = tween(240)) + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                    if (selectedCount == 1 && actions.isNotEmpty() && !busy) {
                        ProductActionsMenu(actions)
                    } else if (selectedCount > 0) {
                        Text(pluralStringResource(R.plurals.order_marked_count, selectedCount, selectedCount),
                            Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductActionsMenu(actions: List<ProductAction>) {
    var open by remember(actions.map { it.label }) { mutableStateOf(false) }
    BackHandler(open) { open = false }
    val rotation by animateFloatAsState(if (open) 90f else -90f, label = "Acciones")
    val scheme = MaterialTheme.colorScheme
    Box {
        FilledTonalButton(
            onClick = { open = !open },
            modifier = Modifier.heightIn(min = 48.dp),
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 10.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = scheme.surfaceContainerLowest,
                contentColor = scheme.primary
            ),
            elevation = ButtonDefaults.filledTonalButtonElevation(defaultElevation = 2.dp)
        ) {
            Text(stringResource(R.string.fulfillment_actions), maxLines = 1,
                style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(4.dp))
            Icon(painterResource(R.drawable.ic_chevron_right), null,
                Modifier.size(16.dp).rotate(rotation))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large,
            properties = PopupProperties(focusable = false), containerColor = scheme.surfaceContainerLowest) {
            actions.forEach { action ->
                val (background, ink) = when (action.tone) {
                    ActionTone.CANCEL -> scheme.errorContainer to scheme.onErrorContainer
                    ActionTone.REMOVE -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                    ActionTone.EDIT -> scheme.secondaryContainer to scheme.onSecondaryContainer
                    ActionTone.SERVICE -> scheme.primaryContainer to scheme.onPrimaryContainer
                }
                DropdownMenuItem(text = { Text(stringResource(action.label)) }, leadingIcon = {
                    Box(Modifier.size(30.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(painterResource(action.icon), null, Modifier.size(17.dp), tint = ink)
                    }
                }, onClick = { open = false; action.invoke() })
            }
        }
    }
}

@Composable
private fun DockButton(icon: Int, text: String, description: String, primary: Boolean,
                       enabled: Boolean, loading: Boolean = false, attention: Boolean = false,
                       onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (primary) Color.White else scheme.primary
    val background = if (primary) ColorTokens.PrimaryDeep else scheme.surfaceContainerLowest
    val attentionAlpha = if (attention && enabled && !loading) {
        val alpha by rememberInfiniteTransition(label = "Agregar productos").animateFloat(
            initialValue = 1f, targetValue = 0.55f,
            animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
            label = "Parpadeo de comanda vacía"
        )
        alpha
    } else 1f
    Button(onClick = onClick, enabled = enabled, shape = CircleShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).alpha(attentionAlpha)
            .semantics { contentDescription = description },
        contentPadding = PaddingValues(horizontal = 3.dp), colors = ButtonDefaults.buttonColors(
            containerColor = background, contentColor = ink, disabledContainerColor = background,
            disabledContentColor = ink.copy(alpha = .48f))) {
        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = ink)
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (primary) Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
            Icon(painterResource(icon), null, Modifier.size(20.dp))
            if (!primary) Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
        }
    }
}
