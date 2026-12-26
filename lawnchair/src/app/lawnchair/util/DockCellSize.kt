/*
 * Copyright (C) 2026 Solina-Projects
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.util

/**
 * Height of one dock row's content: the icon itself, plus the label area
 * (icon-to-label padding + text height) only when dock labels are shown.
 *
 * There is deliberately no extra reserve. An earlier formula sized the
 * content at 1.75x the icon size regardless of labels; the icon is centered
 * in its cell, so that phantom reserve turned into a vertical gap of about
 * a full icon diameter between dock rows on device (2026-12-26 bug report),
 * even though the adaptive spacing math itself was proportional. The
 * spacing gap is added by the caller (see DockAdaptiveSpacing), so the
 * visual gap between rows equals the computed gap on both axes.
 */
object DockCellSize {
    @JvmStatic
    fun calculate(
        iconSize: Int,
        labelHeight: Int,
        showLabels: Boolean,
        minimumTouchSize: Int,
    ): Int {
        val height = if (showLabels) iconSize + maxOf(0, labelHeight) else iconSize
        return maxOf(height, minimumTouchSize)
    }
}
