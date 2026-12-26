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

import kotlin.math.floor
import kotlin.math.min

/**
 * Automatic, adaptive dock spacing.
 *
 * Replaces the old manual horizontal/vertical padding factors. Given the
 * space available to the dock (container minus safe-area insets and any
 * reservations the caller already subtracted, e.g. an inline search bar),
 * the grid shape and the user-selected icon size, this computes symmetric
 * gaps on all four sides plus the resulting dock size:
 *
 * - Required content size per axis is `count * content + (count - 1) * minGap`.
 * - When space is sufficient, the leftover is distributed symmetrically:
 *   `gap = (available - count * content) / (count + 1)`, so the edge gaps
 *   equal the gaps between icons. The gap is clamped to `[minGap, maxGap]`;
 *   any remainder becomes a symmetric outer margin (the dock stays centered
 *   instead of stretching without bound on wide screens).
 * - When space is insufficient, gaps shrink to [minGap] first. If content
 *   still does not fit, only the *display* icon size is clamped down
 *   (`floor((available - (count - 1) * minGap) / count)` per axis, keeping
 *   the icon square and the content height in proportion). The user's stored
 *   icon-size setting is never modified. In this shortage case the two edge
 *   gaps shrink below [minGap] (symmetrically, down to zero) so the dock
 *   never overflows the available space; gaps between icons keep [minGap].
 * - Dock width/height are `count * content + (count - 1) * gap + 2 * edgeGap`,
 *   clamped to the caller's min/max, so the dock is never smaller than its
 *   content and never clips it.
 *
 * The function is pure and allocation-light: it runs when the device profile
 * is (re)built, which already happens on icon-size, column/row, rotation and
 * window-size changes, so spacing updates immediately with no restart and no
 * repeated relayout.
 */
object DockAdaptiveSpacing {

    data class Result(
        /** Icon size actually drawn; equals the selection unless clamped. */
        val displayIconSizePx: Int,
        /** Per-row content height actually drawn (icon + label area). */
        val displayContentHeightPx: Int,
        /** Gap between neighbouring icons horizontally. */
        val horizontalGapPx: Int,
        /** Gap between neighbouring rows vertically. */
        val verticalGapPx: Int,
        /** Left/right edge gap; equals [horizontalGapPx] unless shortage. */
        val horizontalEdgeGapPx: Int,
        /** Top/bottom edge gap; equals [verticalGapPx] unless shortage. */
        val verticalEdgeGapPx: Int,
        /** Total dock content width including both edge gaps. */
        val dockWidthPx: Int,
        /** Total dock content height including both edge gaps. */
        val dockHeightPx: Int,
        /** Leftover horizontal space split evenly on both sides. */
        val outerMarginXPx: Int,
        /** Leftover vertical space split evenly on both sides. */
        val outerMarginYPx: Int,
        /** True when the display icon had to shrink to fit. */
        val iconClamped: Boolean,
    )

    private data class Axis(
        val gapPx: Int,
        val edgeGapPx: Int,
        val dockSizePx: Int,
        val outerMarginPx: Int,
    )

    @JvmStatic
    fun calculate(
        availableWidthPx: Int,
        availableHeightPx: Int,
        columns: Int,
        rows: Int,
        selectedIconSizePx: Int,
        selectedContentHeightPx: Int,
        minGapPx: Int,
        maxGapPx: Int,
        minDockWidthPx: Int,
        maxDockWidthPx: Int,
        minDockHeightPx: Int,
        maxDockHeightPx: Int,
    ): Result {
        val cols = maxOf(1, columns)
        val rowCount = maxOf(1, rows)
        val availW = maxOf(0, availableWidthPx)
        val availH = maxOf(0, availableHeightPx)
        val icon = maxOf(1, selectedIconSizePx)
        val contentH = maxOf(1, selectedContentHeightPx)
        val minGap = maxOf(0, minGapPx)
        val maxGap = maxOf(minGap, maxGapPx)

        // Shortage handling: gaps already at minGap in the required-size
        // formula, so if content still does not fit, clamp the display size.
        // The same scale is applied to icon and content height so the icon
        // stays square and the label area shrinks in proportion.
        val allowedIconW = floorDiv(availW - (cols - 1) * minGap, cols)
        val allowedContentH = floorDiv(availH - (rowCount - 1) * minGap, rowCount)
        var scale = 1.0
        if (allowedIconW < icon) {
            scale = min(scale, allowedIconW.toDouble() / icon)
        }
        if (allowedContentH < contentH) {
            scale = min(scale, allowedContentH.toDouble() / contentH)
        }
        scale = maxOf(0.0, scale)
        val displayIcon = maxOf(1, floor(icon * scale).toInt())
        val displayContentH = maxOf(1, floor(contentH * scale).toInt())
        val iconClamped = displayIcon < icon

        val horizontal = axis(
            availW,
            cols,
            displayIcon,
            minGap,
            maxGap,
            minDockWidthPx,
            maxDockWidthPx,
        )
        val vertical = axis(
            availH,
            rowCount,
            displayContentH,
            minGap,
            maxGap,
            minDockHeightPx,
            maxDockHeightPx,
        )

        return Result(
            displayIconSizePx = displayIcon,
            displayContentHeightPx = displayContentH,
            horizontalGapPx = horizontal.gapPx,
            verticalGapPx = vertical.gapPx,
            horizontalEdgeGapPx = horizontal.edgeGapPx,
            verticalEdgeGapPx = vertical.edgeGapPx,
            dockWidthPx = horizontal.dockSizePx,
            dockHeightPx = vertical.dockSizePx,
            outerMarginXPx = horizontal.outerMarginPx,
            outerMarginYPx = vertical.outerMarginPx,
            iconClamped = iconClamped,
        )
    }

    /**
     * One axis of the distribution. Sufficient space distributes the
     * leftover over `count + 1` equal gaps (both edges plus between items),
     * clamped to `[minGap, maxGap]` with any remainder as outer margin.
     * Insufficient space keeps [minGap] between items and shrinks the two
     * edge gaps symmetrically so the dock fits the available space.
     */
    private fun axis(
        availablePx: Int,
        count: Int,
        contentPx: Int,
        minGap: Int,
        maxGap: Int,
        minDockPx: Int,
        maxDockPx: Int,
    ): Axis {
        val requiredPx = count * contentPx + (count - 1) * minGap
        val gap = if (availablePx < requiredPx) {
            minGap
        } else {
            ((availablePx - count * contentPx) / (count + 1)).coerceIn(minGap, maxGap)
        }
        var dockSize = count * contentPx + (count + 1) * gap
        var edgeGap = gap
        if (dockSize > availablePx) {
            // Shortage: shrink only the edge gaps, symmetrically.
            edgeGap = maxOf(0, (availablePx - count * contentPx - (count - 1) * gap) / 2)
            dockSize = count * contentPx + (count - 1) * gap + 2 * edgeGap
        }
        // Caller min/max clamp; never below the content itself.
        val contentFloor = count * contentPx + (count - 1) * gap
        val clamped = dockSize.coerceIn(
            minOf(minDockPx, contentFloor),
            maxOf(maxDockPx, contentFloor),
        )
        if (clamped != dockSize) {
            dockSize = clamped
            edgeGap = maxOf(0, (dockSize - contentFloor) / 2)
        }
        return Axis(
            gapPx = gap,
            edgeGapPx = edgeGap,
            dockSizePx = dockSize,
            outerMarginPx = maxOf(0, (availablePx - dockSize) / 2),
        )
    }

    private fun floorDiv(a: Int, b: Int): Int = floor(a.toDouble() / b).toInt()
}
