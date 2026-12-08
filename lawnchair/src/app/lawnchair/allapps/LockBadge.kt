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

package app.lawnchair.allapps

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.security.AppLockStore
import com.android.launcher3.BubbleTextView

/** A small padlock on the corner of locked apps in the drawer. */
object LockBadge {

    @JvmStatic
    fun apply(icon: View, packageName: String?) {
        icon.overlay.clear()
        if (icon !is BubbleTextView || packageName == null) return
        if (!PreferenceManager.getInstance(icon.context).drawerLockBadge.get()) return
        if (!AppLockStore.isLocked(icon.context, packageName)) return
        icon.overlay.add(LockDrawable(icon))
    }

    private class LockDrawable(private val icon: BubbleTextView) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC1B1B1F.toInt() }
        private val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.STROKE
        }
        private val iconRect = Rect()
        private val tmp = RectF()

        override fun draw(canvas: Canvas) {
            icon.getIconBounds(iconRect)
            if (iconRect.isEmpty) return
            val size = iconRect.width() * 0.36f
            val cx = iconRect.right - size * 0.35f
            val cy = iconRect.top + size * 0.5f
            canvas.drawCircle(cx, cy, size / 2f, bg)
            // body
            val bodyW = size * 0.46f
            val bodyH = size * 0.34f
            tmp.set(cx - bodyW / 2f, cy - bodyH * 0.1f, cx + bodyW / 2f, cy - bodyH * 0.1f + bodyH)
            canvas.drawRoundRect(tmp, size * 0.06f, size * 0.06f, fg)
            // shackle
            stroke.strokeWidth = size * 0.08f
            val sw = bodyW * 0.62f
            tmp.set(cx - sw / 2f, cy - bodyH * 0.1f - sw * 0.85f, cx + sw / 2f, cy - bodyH * 0.1f + sw * 0.1f)
            canvas.drawArc(tmp, 180f, 180f, false, stroke)
        }

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
