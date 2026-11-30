package com.example.wfappops.ui.launch

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.wfappops.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

private const val DurationMs = 4350
private const val CollapseMs = 2840
private const val ReopenMs = 3840
private const val SettleMs = 4120

private fun phase(time: Float, start: Int, duration: Int): Float {
    val u = ((time - start) / duration).coerceIn(0f, 1f)
    return u * u * (3 - 2 * u)
}

@Composable
internal fun OpsLaunchHost(
    showing: Boolean,
    hasCreateButton: Boolean,
    loginRequired: Boolean?,
    onFinished: () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    val time = remember { Animatable(0f) }
    val currentLoginRequired by rememberUpdatedState(loginRequired)
    var buttonBounds by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.fillMaxSize()) {
        val target = if (showing) Modifier.onGloballyPositioned { buttonBounds = it.boundsInRoot() }
            .graphicsLayer { alpha = phase(time.value, SettleMs, DurationMs - SettleMs) } else Modifier
        Box(if (showing) Modifier.clearAndSetSemantics {} else Modifier) { content(target) }
        if (showing) {
            LaunchOverlay({ time.value }, buttonBounds.takeIf { hasCreateButton })
            if (loginRequired == null && time.value >= CollapseMs) {
                CircularProgressIndicator(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = 32.dp).size(24.dp), color = colorResource(R.color.launch_cream), strokeWidth = 2.dp)
            }
            LaunchedEffect(Unit) {
                time.animateTo(CollapseMs.toFloat(), tween(CollapseMs, easing = LinearEasing))
                if (!snapshotFlow { currentLoginRequired }.filterNotNull().first()) {
                    time.animateTo(DurationMs.toFloat(), tween(DurationMs - CollapseMs, easing = LinearEasing))
                }
                onFinished()
            }
        }
    }
}

@Composable
private fun LaunchOverlay(timeMs: () -> Float, target: Rect?) {
    val resources = LocalResources.current
    val signature = remember(resources) { LaunchSignature(resources) }
    val label = painterResource(R.drawable.launch_operations)
    val olive = colorResource(R.color.launch_olive)
    val buttonColor = MaterialTheme.colorScheme.primary
    val plusColor = MaterialTheme.colorScheme.onPrimary
    val bubble = remember { Path() }
    val rim = remember {
        List(96) { i ->
            val angle = 2 * PI * i / 96
            Offset(cos(angle).toFloat(), sin(angle).toFloat())
        }
    }
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
    }, contentDescription = stringResource(R.string.launch_brand)) {
        val t = timeMs()
        val w = size.width
        val h = size.height
        val unit = minOf(w / 720f, h / 1000f)
        val collapse = phase(t, CollapseMs, 1000)
        val reopen = phase(t, ReopenMs, 280)
        val settle = phase(t, SettleMs, DurationMs - SettleMs)
        val travel = collapse * collapse * (2 - collapse)
        val end = target?.center ?: Offset(w / 2, h * .90f)
        val x = center.x + (end.x - center.x) * travel
        val y = center.y + (end.y - center.y) * travel
        val radius = target?.let { minOf(it.width, it.height) / 2 } ?: 28.dp.toPx()
        val small = radius * .38f
        val rebound = if (target == null) -small * reopen else radius * (.66f * reopen - .04f * settle)
        val initialX = maxOf(w * 1.05f, hypot(w, h) * .43f)
        val initialY = maxOf(h * .61f, hypot(w, h) * .45f)
        val rx = small + (initialX - small) * (1 - collapse).pow(1.2f) + rebound
        val ry = small + (initialY - small) * (1 - collapse).pow(1.03f) + rebound
        val stretch = sin(PI * collapse).toFloat() * .85f
        bubble.rewind()
        rim.forEachIndexed { index, point ->
            val px = x + rx * point.x * (1 - stretch * .38f * point.y)
            val py = y + ry * point.y * (1 + stretch * .10f * (1 - point.y * point.y))
            if (index == 0) bubble.moveTo(px, py) else bubble.lineTo(px, py)
        }
        bubble.close()
        val fill = lerp(olive, buttonColor, phase(t, 3520, 520))
        drawPath(bubble, fill, alpha = 1 - settle)
        val ink = 1 - phase(t, CollapseMs, 370)
        if (ink > 0) clipPath(bubble) {
            val rise = phase(t, 1400, 750)
            drawOpsBrand(signature, label, center, unit, time = t, alpha = ink,
                labelOffset = (h + 10 * unit - center.y - 63 * unit) * (1 - rise))
        }
        if (target != null && t > ReopenMs) {
            val alpha = phase(t, 3910, 190) * (1 - settle)
            val half = radius * (.24f + .06f * reopen)
            val thickness = radius / 12
            drawLine(plusColor, Offset(x - half, y), Offset(x + half, y), thickness,
                cap = androidx.compose.ui.graphics.StrokeCap.Round, alpha = alpha)
            drawLine(plusColor, Offset(x, y - half), Offset(x, y + half), thickness,
                cap = androidx.compose.ui.graphics.StrokeCap.Round, alpha = alpha)
        }
    }
}
