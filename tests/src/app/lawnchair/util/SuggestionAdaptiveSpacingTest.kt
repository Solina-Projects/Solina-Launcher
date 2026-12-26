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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-math tests for the adaptive suggestion-strip spacing. Values are in
 * dp-sized pixels (density 1): the default icon is 70, so the old manual
 * defaults were 8 inner / 4 outer. The calculator is direction-agnostic
 * (RTL/LTR only mirrors placement, padding is symmetric), so portrait and
 * landscape are covered by varying the available width.
 */
class SuggestionAdaptiveSpacingTest {

    private fun calculate(
        availableWidthPx: Int = 400,
        rows: Int = 1,
        columns: Int = 5,
        iconPx: Int = 70,
    ) = SuggestionAdaptiveSpacing.calculate(
        availableWidthPx = availableWidthPx,
        rows = rows,
        columns = columns,
        selectedIconSizePx = iconPx,
        minInnerPaddingPx = 2,
        minOuterMarginPx = 1,
    )

    @Test
    fun defaultsReproduceOldManualSpacing() {
        val result = calculate()
        assertEquals(8, result.innerPaddingPx)
        assertEquals(4, result.outerMarginPx)
        assertEquals(70, result.displayIconSizePx)
        assertFalse(result.iconClamped)
    }

    @Test
    fun spacingGrowsSlightlyWithRows() {
        assertEquals(9, calculate(rows = 2).innerPaddingPx)
        assertEquals(10, calculate(rows = 3).innerPaddingPx)
        assertEquals(5, calculate(rows = 3).outerMarginPx)
    }

    @Test
    fun spacingIsProportionalToIconSize() {
        val small = calculate(iconPx = 35)
        assertEquals(4, small.innerPaddingPx)
        assertEquals(2, small.outerMarginPx)
        val big = calculate(availableWidthPx = 700, iconPx = 105)
        assertEquals(12, big.innerPaddingPx)
        assertEquals(6, big.outerMarginPx)
        assertFalse(big.iconClamped)
    }

    @Test
    fun shortageShrinksInnerPaddingBeforeClampingIcon() {
        // 5 icons of 70 in 360px: inner padding gives up 3px per side.
        val result = calculate(availableWidthPx = 360)
        assertEquals(5, result.innerPaddingPx)
        assertEquals(70, result.displayIconSizePx)
        assertFalse(result.iconClamped)
    }

    @Test
    fun severeShortageClampsDisplayIconOnly() {
        // 8 columns of 105 in 400px: inner padding at its floor, then the
        // display icon clamps to (400 - 2*2) / 8 = 49.
        val result = calculate(columns = 8, iconPx = 105)
        assertEquals(2, result.innerPaddingPx)
        assertEquals(49, result.displayIconSizePx)
        assertTrue(result.iconClamped)
        assertTrue(8 * result.displayIconSizePx + 2 * result.innerPaddingPx <= 400)
    }

    @Test
    fun unknownWidthKeepsIdealSpacing() {
        val result = calculate(availableWidthPx = 0)
        assertEquals(8, result.innerPaddingPx)
        assertEquals(4, result.outerMarginPx)
        assertFalse(result.iconClamped)
    }

    @Test
    fun neverOverflowsAcrossConfigurations() {
        for (rows in 1..3) {
            for (columns in 2..8) {
                for (icon in 35..105 step 5) {
                    for (width in 280..1280 step 40) {
                        val result = calculate(
                            availableWidthPx = width,
                            rows = rows,
                            columns = columns,
                            iconPx = icon,
                        )
                        assertTrue(
                            "overflow rows=$rows cols=$columns icon=$icon width=$width",
                            columns * result.displayIconSizePx +
                                2 * result.innerPaddingPx <= width,
                        )
                        assertTrue(result.innerPaddingPx >= 2)
                        assertTrue(result.outerMarginPx >= 1)
                        assertTrue(result.displayIconSizePx >= 1)
                    }
                }
            }
        }
    }
}
