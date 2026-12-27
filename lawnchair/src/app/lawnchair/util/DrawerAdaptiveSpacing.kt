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
 * Automatic, adaptive app-drawer spacing.
 *
 * Replaces the old manual Horizontal Padding / Top Padding factors. The
 * horizontal distribution reuses [DockAdaptiveSpacing]: leftover width is
 * split symmetrically between the two edges and the gaps between icons,
 * clamped to a minimum/maximum derived from the selected icon size, the
 * icon shape's visual scale, the label font size and the profile's base
 * border space. Any remainder on wide screens becomes a symmetric outer
 * margin, so the grid stays centered on tablets and desktops instead of
 * stretching without bound.
 *
 * Shortage handling mirrors the dock: gaps shrink to the derived minimum
 * first; only then is the *display* icon size clamped down (the user's
 * stored icon-size setting is never modified). The pre-clamp below reserves
 * a minimum gap on both edges as well, so edge and inter-icon gaps stay
 * equal and nothing overflows or clips.
 *
 * Row spacing and the top gap are derived from the same inputs: the row
 * gap grows with icon size and label font, the cell height always fits
 * icon + drawable padding + label height + row gap, and the top gap
 * adapts to whether the search bar and/or tab bar are present. The caller
 * supplies the base top padding (safe-area / sheet inset already applied),
 * so safe areas are respected without double-counting them.
 *
 * The function is pure and allocation-light: it runs when the device
 * profile is (re)built, which already happens on icon-size, icon-shape,
 * column-count, font-size, rotation and window-size changes, so spacing
 * updates immediately with no restart and no repeated relayout. It is
 * direction-agnostic: RTL/LTR only mirrors placement, gaps are symmetric.
 */
object DrawerAdaptiveSpacing {

    data class Result(
        /** Icon size actually drawn; equals the selection unless clamped. */
        val displayIconSizePx: Int,
        /** Visual (shape-masked) icon width actually drawn. */
        val visualIconSizePx: Int,
        /** Grid cell width: visual icon plus one horizontal gap. */
        val cellWidthPx: Int,
        /** Row height: always fits icon, label and the row gap. */
        val cellHeightPx: Int,
        /** Gap between neighbouring icons horizontally. */
        val horizontalGapPx: Int,
        /** Left/right edge gap; equals [horizontalGapPx] in grid layout. */
        val edgeGapPx: Int,
        /**
         * Total inset on each side (outer margin + recycler padding) that
         * realizes [edgeGapPx] with cells of [cellWidthPx].
         */
        val sideInsetPx: Int,
        /** Leftover width split evenly on both sides (wide screens). */
        val outerMarginPx: Int,
        /** Vertical gap between rows, derived from icon and font metrics. */
        val rowGapPx: Int,
        /** Breathing gap added above the base (safe-area) top padding. */
        val topGapPx: Int,
        /** Base top padding plus [topGapPx]. */
        val topPaddingPx: Int,
        /** Icon + drawable padding + label height actually drawn. */
        val contentHeightPx: Int,
        /** True when the display icon had to shrink to fit. */
        val iconClamped: Boolean,
    )

    @JvmStatic
    fun calculate(
        availableWidthPx: Int,
        availableHeightPx: Int,
        columns: Int,
        selectedIconSizePx: Int,
        shapeVisualScale: Float,
        labelTextSizePx: Float,
        labelHeightPx: Int,
        labelVerticalOffsetPx: Int,
        iconDrawablePaddingPx: Int,
        baseCellHeightPx: Int,
        baseBorderSpaceXPx: Int,
        baseBorderSpaceYPx: Int,
        density: Float,
        baseTopPaddingPx: Int,
        searchVisible: Boolean,
        tabBarVisible: Boolean,
        listLayout: Boolean,
    ): Result {
        val availW = max(0, availableWidthPx)
        val cols = if (listLayout) 1 else max(1, columns)
        val icon = max(1, selectedIconSizePx)
        val safeDensity = if (density > 0f) density else 1f
        fun dp(value: Float): Int = (value * safeDensity).roundToInt()

        val textSize = max(0f, labelTextSizePx)
        val shapeScale = shapeVisualScale.coerceIn(0.5f, 1.05f)
        val visualIcon = max(1, (icon * shapeScale).roundToInt())

        // Gap bounds derived from the profile border space, the icon size
        // and the label font: bigger icons/fonts breathe more, but the gap
        // never collapses below a touch-safe minimum nor stretches past a
        // sane maximum on wide screens.
        val minGap = max(
            dp(6f),
            max(
                min(baseBorderSpaceXPx / 2, (icon * 0.12f).roundToInt()),
                (textSize * 0.30f).roundToInt(),
            ),
        ).coerceIn(dp(4f), dp(16f))
        val maxGap = max(
            max(baseBorderSpaceXPx * 2, (icon * 0.72f).roundToInt()),
            (textSize * 1.4f).roundToInt(),
        ).coerceIn(minGap, dp(56f))
        val rowGap = max(
            max(baseBorderSpaceYPx / 2, (icon * 0.14f).roundToInt()),
            (textSize * 0.5f).roundToInt(),
        ).coerceIn(minGap, maxGap)

        val selectedContentHeight = icon + max(0, iconDrawablePaddingPx) +
            max(0, labelHeightPx) + max(0, labelVerticalOffsetPx)

        val horizontal: Horizontal
        if (listLayout) {
            // List rows span the full width; only the edge inset adapts.
            var edgeGap = max(
                max(minGap, (icon * 0.18f).roundToInt()),
                (textSize * 0.65f).roundToInt(),
            ).coerceIn(minGap, maxGap)
            var displayVisual = visualIcon
            if (availW < visualIcon + 2 * minGap) {
                edgeGap = minGap
                displayVisual = max(1, availW - 2 * minGap)
            }
            horizontal = Horizontal(
                displayVisualPx = displayVisual,
                gapPx = edgeGap,
                edgeGapPx = edgeGap,
                sideInsetPx = edgeGap,
                outerMarginPx = 0,
                cellWidthPx = max(1, availW - 2 * edgeGap),
            )
        } else {
            // Reserve a minimum gap on both edges too, so the dock
            // distribution below keeps edge and inter-icon gaps equal
            // even in shortage (gaps reach the minimum before the
            // display icon is clamped).
            val allowedVisual = floor(
                (availW - (cols + 1) * minGap).toDouble() / cols,
            ).toInt()
            val targetVisual = min(visualIcon, max(1, allowedVisual))
            val spacing = DockAdaptiveSpacing.calculate(
                availableWidthPx = availW,
                // The drawer scrolls vertically; never clamp the icon for
                // height. Give the calculator a budget that always fits.
                availableHeightPx = max(
                    availableHeightPx,
                    selectedContentHeight + 2 * maxGap,
                ),
                columns = cols,
                rows = 1,
                selectedIconSizePx = targetVisual,
                selectedContentHeightPx = selectedContentHeight,
                minGapPx = minGap,
                maxGapPx = maxGap,
                minDockWidthPx = 0,
                maxDockWidthPx = Int.MAX_VALUE,
                minDockHeightPx = 0,
                maxDockHeightPx = Int.MAX_VALUE,
            )
            val gap = spacing.horizontalGapPx
            val edgeGap = spacing.horizontalEdgeGapPx
            val outer = spacing.outerMarginXPx
            horizontal = Horizontal(
                displayVisualPx = spacing.displayIconSizePx,
                gapPx = gap,
                edgeGapPx = edgeGap,
                // Cells carry one gap (cell = visual icon + gap, content
                // centered), so the side inset is outer + edge - gap/2.
                sideInsetPx = max(0, outer + edgeGap - gap / 2),
                outerMarginPx = outer,
                cellWidthPx = spacing.displayIconSizePx + gap,
            )
        }

        val displayRatio = horizontal.displayVisualPx.toFloat() / visualIcon
        val displayIcon = max(1, floor(icon * displayRatio).toInt())
        val displayDrawablePadding =
            floor(max(0, iconDrawablePaddingPx) * displayRatio).toInt()
        val contentHeight = displayIcon + displayDrawablePadding +
            max(0, labelHeightPx) + max(0, labelVerticalOffsetPx)
        val cellHeight = max(baseCellHeightPx, contentHeight + rowGap)
        val effectiveRowGap = max(0, cellHeight - contentHeight)

        // Top breathing gap above the search/tab header. Kept small: the
        // safe-area inset (and, on a sheet, the drag-handle area) already
        // separates the header from the status bar, so this is only the
        // extra air on top of that. Capped tight so the drawer never
        // opens with a big empty band, and short landscape screens keep
        // their rows.
        var topGap = when {
            searchVisible && tabBarVisible ->
                (max(horizontal.gapPx, rowGap) * 0.5f).roundToInt()

            searchVisible || tabBarVisible ->
                (max(horizontal.gapPx, rowGap) * 0.375f).roundToInt()

            else -> (rowGap * 0.5f).roundToInt()
        }.coerceIn(dp(4f), dp(12f))
        if (availableHeightPx > 0) {
            topGap = min(topGap, max(dp(4f), availableHeightPx / 36))
        }

        return Result(
            displayIconSizePx = displayIcon,
            visualIconSizePx = horizontal.displayVisualPx,
            cellWidthPx = horizontal.cellWidthPx,
            cellHeightPx = cellHeight,
            horizontalGapPx = horizontal.gapPx,
            edgeGapPx = horizontal.edgeGapPx,
            sideInsetPx = horizontal.sideInsetPx,
            outerMarginPx = horizontal.outerMarginPx,
            rowGapPx = effectiveRowGap,
            topGapPx = topGap,
            topPaddingPx = max(0, baseTopPaddingPx) + topGap,
            contentHeightPx = contentHeight,
            iconClamped = displayIcon < icon,
        )
    }

    private data class Horizontal(
        val displayVisualPx: Int,
        val gapPx: Int,
        val edgeGapPx: Int,
        val sideInsetPx: Int,
        val outerMarginPx: Int,
        val cellWidthPx: Int,
    )
}
