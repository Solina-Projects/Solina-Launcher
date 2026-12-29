/*
 * Copyright 2026, Solina-Projects
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.cards

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.sin

/** Progress bar whose played part can ripple while the media plays. Drag or tap to seek. */
@SuppressLint("ViewConstructor")
class WavySeekBar(
    context: Context,
    private val wavy: Boolean,
    private val onSeek: (Float) -> Unit,
) : View(context) {

    var progress = 0f
        set(value) {
            if (!dragging) {
                field = value.coerceIn(0f, 1f)
                invalidate()
            }
        }
    var waving = false
    private var phase = 0f
    private var dragging = false
    private val density = resources.displayMetrics.density
    private val played = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4f * density
    }
    private val rest = Paint(played)
    private val thumb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    fun setColors(active: Int, inactive: Int) {
        played.color = active
        thumb.color = active
        rest.color = inactive
        invalidate()
    }

    fun advance() {
        phase += 0.08f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val radius = 7f * density
        val start = radius
        val end = width - radius
        val middle = height / 2f
        val x = start + (end - start) * progress
        val gap = radius + 4f * density
        path.reset()
        val amplitude = if (wavy && waving) 4f * density else 0f
        var point = start
        path.moveTo(start, middle + amplitude * sin(phase))
        while (point < x - gap) {
            val angle = (point - start) / (32f * density) * 2 * PI.toFloat() + phase
            path.lineTo(point, middle + amplitude * sin(angle))
            point += density * 2
        }
        if (x - gap > start) canvas.drawPath(path, played)
        if (x + gap < end) canvas.drawLine(x + gap, middle, end, middle, rest)
        canvas.drawCircle(x, middle, radius, thumb)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val radius = 7f * density
        val value = ((event.x - radius) / (width - 2 * radius)).coerceIn(0f, 1f)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                dragging = false
                progress = value
                dragging = true
            }

            MotionEvent.ACTION_MOVE -> {
                dragging = false
                progress = value
                dragging = true
            }

            MotionEvent.ACTION_UP -> {
                dragging = false
                progress = value
                onSeek(value)
            }

            MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }
}
