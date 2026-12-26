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

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Automatic, adaptive spacing for the app-drawer suggestion strip.
 *
 * Replaces the old manual inner/outer spacing sliders. Both spacings are
 * proportional to the selected icon size and grow slightly with the row
 * count, so the strip keeps the same visual rhythm at any configuration:
 *
 * - Inner padding (card edge to icons) is `4/35` of the icon size and
 *   outer margin (strip to the rest of the drawer) is `2/35`, each scaled
 *   by `1 + 0.125 * (rows - 1)`. At the defaults (70dp icon, one row) this
 *   reproduces the old manual defaults exactly: 8dp inner, 4dp outer.
 * - Columns act through the available width: when
 *   `columns * icon + 2 * inner` exceeds it, the inner padding shrinks
 *   first (symmetrically, down to [minInnerPaddingPx]); only if the icons
 *   still do not fit is the *display* icon size clamped. The user's stored
 *   icon-size setting is never modified, and the strip never overflows or
 *   clips an icon.
 *
 * The function is pure: callers recompute it whenever rows, columns, icon
 * size or the strip width change, so spacing updates immediately with no
 * restart. Gaps are symmetric, so RTL/LTR only mirrors placement.
 */
object SuggestionAdaptiveSpacing {

    data class Result(
        /** Card padding on all four sides. */
        val innerPaddingPx: Int,
        /** Margin between the strip and the rest of the drawer. */
        val outerMarginPx: Int,
        /** Icon size actually drawn; equals the selection unless clamped. */
        val displayIconSizePx: Int,
        /** True when the display icon had to shrink to fit. */
        val iconClamped: Boolean,
    )

    @JvmStatic
    fun calculate(
        availableWidthPx: Int,
        rows: Int,
        columns: Int,
        selectedIconSizePx: Int,
        minInnerPaddingPx: Int,
        minOuterMarginPx: Int,
    ): Result {
        val rowCount = rows.coerceIn(1, 3)
        val cols = max(1, columns)
        val icon = max(1, selectedIconSizePx)
        val minInner = max(0, minInnerPaddingPx)
        val minOuter = max(0, minOuterMarginPx)
        val rowFactor = 1.0 + 0.125 * (rowCount - 1)

        var inner = max(minInner, (icon * 4.0 / 35.0 * rowFactor).roundToInt())
        var outer = max(minOuter, (icon * 2.0 / 35.0 * rowFactor).roundToInt())
        var displayIcon = icon
        var iconClamped = false

        if (availableWidthPx > 0 && cols * icon + 2 * inner > availableWidthPx) {
            // Shortage: shrink the inner padding first, symmetrically.
            inner = min(inner, max(minInner, (availableWidthPx - cols * icon) / 2))
            if (cols * icon + 2 * inner > availableWidthPx) {
                // Still too wide: clamp only the display icon size.
                displayIcon = max(1, (availableWidthPx - 2 * inner) / cols)
                iconClamped = displayIcon < icon
                outer = max(minOuter, (displayIcon * 2.0 / 35.0 * rowFactor).roundToInt())
            }
        }

        return Result(
            innerPaddingPx = inner,
            outerMarginPx = outer,
            displayIconSizePx = displayIcon,
            iconClamped = iconClamped,
        )
    }
}
