package com.example.wfappops.ui.launch

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.core.graphics.withSave

/** The splash and the login header share the same artwork and coordinate system. */
internal fun DrawScope.drawOpsBrand(
    signature: LaunchSignature, label: Painter, anchor: Offset, unit: Float,
    time: Float = Float.MAX_VALUE, alpha: Float = 1f, labelOffset: Float = 0f
) {
    val width = 535 * unit
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.withSave {
            translate(anchor.x - width / 2, anchor.y - 145 * unit)
            scale(width / 920, width / 920)
            translate(-80f, -823f)
            signature.draw(this, time, alpha)
        }
    }
    val labelWidth = 308 * unit
    translate(anchor.x - labelWidth / 2, anchor.y + 63 * unit + labelOffset) {
        with(label) { draw(Size(labelWidth, 75 * unit), alpha = alpha) }
    }
}
