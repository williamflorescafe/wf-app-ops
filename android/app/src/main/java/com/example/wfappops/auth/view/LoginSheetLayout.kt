package com.example.wfappops.auth.view

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.wfappops.R
import com.example.wfappops.ui.launch.LaunchSignature
import com.example.wfappops.ui.launch.drawOpsBrand
import com.example.wfappops.ui.theme.WfRadius
import com.example.wfappops.ui.theme.WfSpacing

@Composable
internal fun LoginSheetLayout(launching: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val entrance = remember { Animatable(if (launching) 0f else 1f) }
    LaunchedEffect(launching) {
        if (!launching && entrance.value < 1f) entrance.animateTo(1f, tween(720, easing = FastOutSlowInEasing))
    }
    val resources = LocalResources.current
    val signature = remember(resources) { LaunchSignature(resources) }
    val label = painterResource(R.drawable.launch_operations)
    val safeTop = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxSize().background(colorResource(R.color.launch_olive)).imePadding()) {
        // Keep a separate brand region even with the IME open. Only the form scrolls.
        val available = (maxHeight - safeTop).coerceAtLeast(0.dp)
        val header = safeTop + minOf(available * .42f, (available - 390.dp).coerceAtLeast(available * .23f))
        Canvas(Modifier.fillMaxSize(), contentDescription = stringResource(R.string.launch_brand)) {
            val startUnit = minOf(size.width / 720f, size.height / 1000f)
            val headerSpace = (header - safeTop).toPx()
            val endUnit = minOf(startUnit * .79f, headerSpace / 340f, 0.48.dp.toPx())
            val p = entrance.value
            val anchor = Offset(center.x, lerp(center.y, safeTop.toPx() + headerSpace / 2, p))
            drawOpsBrand(signature, label, anchor, lerp(startUnit, endUnit, p))
        }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height((maxHeight - header).coerceAtLeast(0.dp))
                .graphicsLayer { translationY = size.height * (1 - entrance.value) }
                .clip(RoundedCornerShape(topStart = WfRadius.xl, topEnd = WfRadius.xl))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = WfSpacing.xl, vertical = WfSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(WfSpacing.lg),
                content = content
            )
        }
    }
}
