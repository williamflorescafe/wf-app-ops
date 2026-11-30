package com.example.wfappops.ui.launch

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import com.example.wfappops.R
import org.json.JSONArray

/** Each original letter is the stencil for one or more pen strokes, in Illustrator coordinates. */
internal class LaunchSignature(resources: Resources) {
    private class Letter(val outline: Path, val strokes: List<PathMeasure>, val start: Int, val end: Int) {
        val length = strokes.sumOf { it.length.toDouble() }.toFloat()
    }

    private val letters = resources.openRawResource(R.raw.launch_signature).bufferedReader().use { input ->
        val data = JSONArray(input.readText())
        List(data.length()) { index ->
            val letter = data.getJSONObject(index)
            val strokes = letter.getJSONArray("strokes")
            Letter(PathParser.createPathFromPathData(letter.getString("outline")), List(strokes.length()) {
                PathMeasure(PathParser.createPathFromPathData(strokes.getString(it)), false)
            }, letter.getInt("start"), letter.getInt("end"))
        }
    }
    private val segment = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(254, 238, 218)
        strokeWidth = 34f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun draw(canvas: Canvas, time: Float, opacity: Float) {
        paint.alpha = (255 * opacity).toInt()
        for (letter in letters) {
            if (time <= letter.start) continue
            if (time >= letter.end) {
                paint.style = Paint.Style.FILL
                canvas.drawPath(letter.outline, paint)
                continue
            }
            var remaining = letter.length * (time - letter.start) / (letter.end - letter.start)
            canvas.withSave {
                clipPath(letter.outline)
                paint.style = Paint.Style.STROKE
                for (stroke in letter.strokes) {
                    if (remaining <= 0f) break
                    segment.rewind()
                    stroke.getSegment(0f, minOf(remaining, stroke.length), segment, true)
                    drawPath(segment, paint)
                    remaining -= stroke.length
                }
            }
        }
    }
}
