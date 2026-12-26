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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Automatic, adaptive home-screen (workspace) spacing.
 *
 * Replaces the old manual Horizontal Padding / Vertical Padding factors,
 * mirroring the dock ([DockAdaptiveSpacing]) and drawer
 * ([DrawerAdaptiveSpacing]) systems. The per-axis distribution reuses
 * [DockAdaptiveSpacing]: leftover space is split symmetrically between
 * the two edges and the gaps between icons, clamped to a minimum/maximum
 * derived from the selected icon size, the icon shape's visual scale, the
 * label font size and the profile's base border space. Any remainder on
 * wide/tall screens becomes a symmetric outer margin, so the grid stays
 * centered on tablets and desktops instead of stretching without bound.
 *
 * Workspace geometry note: cells stretch to fill the cell-layout area
 * (cell size is derived from the area and the border space at measure
 * time), and icon content is centered inside its cell. This calculator
 * therefore solves for the pair (edge inset, border space) that realizes
 * the distributed visual gaps with the profile cell size: the visual gap
 * between icons is `borderSpace + cellSize - content`, the visual edge
 * gap is `edgeInset + (cellSize - content) / 2`, and both equal the
 * distributed gap (plus the symmetric outer margin at the edges). When
 * the profile cell is wider than content plus gap, the border space
 * reaches zero and the cells absorb the difference, exactly as they do
 * today; the edge inset still centers the grid symmetrically.
 *
 * Shortage handling mirrors the dock/drawer: gaps shrink to the derived
 * minimum first; only then is the *display* content size clamped down
 * for the spacing math (the user's stored icon-size, column and row
 * settings are never modified, and the profile's existing scale-to-fit
 * already shrinks the drawn icon in genuine shortage). A minimum gap is
 * reserved on both edges as well, so edge and inter-icon gaps stay equal
 * and nothing overflows or clips. The realized cell size is floored at
 * the full icon size horizontally and at the full content height
 * vertically, so icons and labels always fit their cells.
 *
 * The caller supplies the available width (window minus safe-area
 * insets) and the available height budget above the dock reservation, so
 * safe areas, the dock and the navigation bar are respected without
 * double-counting them. The function is pure and allocation-light: it
 * runs when the device profile is (re)built, which already happens on
 * icon-size, icon-shape, column/row, font-size, rotation and
 * window-size changes, so spacing updates immediately with no restart
 * and no repeated relayout. It is direction-agnostic: RTL/LTR only
 * mirrors placement, gaps are symmetric.
 */
object HomeAdaptiveSpacing {

    data class Result(
        /** Visual (shape-masked) icon width used for the spacing math. */
        val visualIconSizePx: Int,
        /** Icon + drawable padding + label height used for the math. */
        val contentHeightPx: Int,
        /** Visual gap between neighbouring icons horizontally. */
        val horizontalGapPx: Int,
        /** Visual left/right edge gap, outer margin included. */
        val horizontalEdgeGapPx: Int,
        /** Leftover width split evenly on both sides (wide screens). */
        val outerMarginXPx: Int,
        /** Cell-layout border space realizing [horizontalGapPx]. */
        val borderSpaceXPx: Int,
        /** Workspace side margin (padding) on each side. */
        val sideMarginPx: Int,
        /** Realized cell width at measure time. */
        val cellWidthPx: Int,
        /** Visual gap between neighbouring rows vertically. */
        val verticalGapPx: Int,
        /** Visual top/bottom edge gap, outer margin included. */
        val verticalEdgeGapPx: Int,
        /** Leftover height split evenly top/bottom (tall screens). */
        val outerMarginYPx: Int,
        /** Cell-layout border space realizing [verticalGapPx]. */
        val borderSpaceYPx: Int,
        /** Workspace top padding above the first row. */
        val topGapPx: Int,
        /** Workspace bottom gap below the last row, above the dock. */
        val bottomGapPx: Int,
        /** Realized cell height at measure time. */
        val cellHeightPx: Int,
        /** True when the display content had to shrink to fit. */
        val iconClamped: Boolean,
    )

    private data class Axis(
        val displayContentPx: Int,
        val gapPx: Int,
        val edgeGapPx: Int,
        val outerMarginPx: Int,
        val borderSpacePx: Int,
        val edgeInsetPx: Int,
        val cellSizePx: Int,
    )

    @JvmStatic
    fun calculate(
        availableWidthPx: Int,
        availableHeightPx: Int,
        columns: Int,
        rows: Int,
        selectedIconSizePx: Int,
        shapeVisualScale: Float,
        labelTextSizePx: Float,
        labelHeightPx: Int,
        labelVerticalOffsetPx: Int,
        iconDrawablePaddingPx: Int,
        profileCellWidthPx: Int,
        profileCellHeightPx: Int,
        baseBorderSpaceXPx: Int,
        baseBorderSpaceYPx: Int,
        density: Float,
    ): Result {
        val availW = max(0, availableWidthPx)
        val availH = max(0, availableHeightPx)
        val cols = max(1, columns)
        val rowCount = max(1, rows)
        val icon = max(1, selectedIconSizePx)
        val safeDensity = if (density > 0f) density else 1f
        fun dp(value: Float): Int = (value * safeDensity).roundToInt()

        val textSize = max(0f, labelTextSizePx)
        val shapeScale = shapeVisualScale.coerceIn(0.5f, 1.05f)
        val visualIcon = max(1, (icon * shapeScale).roundToInt())
        val contentHeight = icon + max(0, iconDrawablePaddingPx) +
            max(0, labelHeightPx) + max(0, labelVerticalOffsetPx)

        // Gap bounds derived from the profile border space, the icon size
        // and the label font, mirroring the drawer: bigger icons/fonts
        // breathe more, but gaps never collapse below a touch-safe
        // minimum nor stretch past a sane maximum on wide screens. The
        // vertical maximum is larger because home rows have far more
        // leftover height than width; the rest becomes symmetric outer
        // margin above/below instead of unbounded row gaps.
        fun minGap(baseBorderPx: Int): Int = max(
            dp(6f),
            max(
                min(baseBorderPx / 2, (icon * 0.12f).roundToInt()),
                (textSize * 0.30f).roundToInt(),
            ),
        ).coerceIn(dp(4f), dp(16f))

        val minGapX = minGap(baseBorderSpaceXPx)
        val minGapY = minGap(baseBorderSpaceYPx)
        val maxGapX = max(
            max(baseBorderSpaceXPx * 2, (icon * 0.72f).roundToInt()),
            (textSize * 1.4f).roundToInt(),
        ).coerceIn(minGapX, dp(56f))
        val maxGapY = max(
            max(baseBorderSpaceYPx * 2, (icon * 0.9f).roundToInt()),
            (textSize * 1.6f).roundToInt(),
        ).coerceIn(minGapY, dp(72f))

        val horizontal = axis(
            availablePx = availW,
            count = cols,
            contentPx = visualIcon,
            profileCellPx = profileCellWidthPx,
            minCellPx = icon,
            minGapPx = minGapX,
            maxGapPx = maxGapX,
        )
        val vertical = axis(
            availablePx = availH,
            count = rowCount,
            contentPx = contentHeight,
            profileCellPx = profileCellHeightPx,
            minCellPx = contentHeight,
            minGapPx = minGapY,
            maxGapPx = maxGapY,
        )

        return Result(
            visualIconSizePx = horizontal.displayContentPx,
            contentHeightPx = vertical.displayContentPx,
            horizontalGapPx = horizontal.gapPx,
            horizontalEdgeGapPx = horizontal.edgeGapPx,
            outerMarginXPx = horizontal.outerMarginPx,
            borderSpaceXPx = horizontal.borderSpacePx,
            sideMarginPx = horizontal.edgeInsetPx,
            cellWidthPx = horizontal.cellSizePx,
            verticalGapPx = vertical.gapPx,
            verticalEdgeGapPx = vertical.edgeGapPx,
            outerMarginYPx = vertical.outerMarginPx,
            borderSpaceYPx = vertical.borderSpacePx,
            topGapPx = vertical.edgeInsetPx,
            bottomGapPx = vertical.edgeInsetPx,
            cellHeightPx = vertical.cellSizePx,
            iconClamped = horizontal.displayContentPx < visualIcon ||
                vertical.displayContentPx < contentHeight,
        )
    }

    /**
     * One axis of the distribution, delegated to [DockAdaptiveSpacing]
     * with a minimum gap reserved on both edges too, so edge and
     * inter-item gaps stay equal even in shortage (gaps reach the
     * minimum before the display content is clamped). The realized
     * (edge inset, border space) pair then makes the visual gaps equal
     * the distributed gap with cells of the profile size; see the class
     * doc for the geometry.
     */
    private fun axis(
        availablePx: Int,
        count: Int,
        contentPx: Int,
        profileCellPx: Int,
        minCellPx: Int,
        minGapPx: Int,
        maxGapPx: Int,
    ): Axis {
        val content = max(1, contentPx)
        val allowed = floor(
            (availablePx - (count + 1) * minGapPx).toDouble() / count,
        ).toInt()
        val target = min(content, max(1, allowed))
        val spacing = DockAdaptiveSpacing.calculate(
            availableWidthPx = availablePx,
            // Single-axis distribution; give the other axis a budget
            // that always fits so it never clamps the content.
            availableHeightPx = target + 2 * maxGapPx,
            columns = count,
            rows = 1,
            selectedIconSizePx = target,
            selectedContentHeightPx = target,
            minGapPx = minGapPx,
            maxGapPx = maxGapPx,
            minDockWidthPx = 0,
            maxDockWidthPx = Int.MAX_VALUE,
            minDockHeightPx = 0,
            maxDockHeightPx = Int.MAX_VALUE,
        )
        val displayContent = spacing.displayIconSizePx
        val gap = spacing.horizontalGapPx
        val borderSpace = max(0, displayContent + gap - max(1, profileCellPx))
        // Floor the cell at the full content size so icons/labels fit,
        // but never past an equal share of the available space: in
        // extreme shortage the grid must still fit the screen (the
        // profile's scale-to-fit normally prevents this case entirely).
        val cellFloor = min(minCellPx, max(1, availablePx / count))
        val cellSize = max(cellFloor, displayContent + gap - borderSpace)
        // Whatever is left after cells and border spaces becomes the
        // symmetric edge inset; this also absorbs the minimum-cell
        // floor above, so the grid never overflows the available space
        // by more than the floor itself in extreme shortage.
        val edgeInset = max(
            0,
            (availablePx - count * cellSize - (count - 1) * borderSpace) / 2,
        )
        val edgeGap = edgeInset + max(0, cellSize - displayContent) / 2
        return Axis(
            displayContentPx = displayContent,
            gapPx = gap,
            edgeGapPx = edgeGap,
            outerMarginPx = spacing.outerMarginXPx,
            borderSpacePx = borderSpace,
            edgeInsetPx = edgeInset,
            cellSizePx = cellSize,
        )
    }
}
