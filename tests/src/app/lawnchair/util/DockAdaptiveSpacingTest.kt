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
 * Pure-math tests for the adaptive dock spacing. The calculator is
 * direction-agnostic (RTL/LTR only mirrors placement, gaps are symmetric),
 * so portrait/landscape are covered by swapping the available size.
 */
class DockAdaptiveSpacingTest {

    private fun calculate(
        availableWidthPx: Int,
        availableHeightPx: Int,
        columns: Int = 5,
        rows: Int = 1,
        iconPx: Int = 100,
        contentHeightPx: Int = 120,
        minGapPx: Int = 20,
        maxGapPx: Int = 60,
    ) = DockAdaptiveSpacing.calculate(
        availableWidthPx = availableWidthPx,
        availableHeightPx = availableHeightPx,
        columns = columns,
        rows = rows,
        selectedIconSizePx = iconPx,
        selectedContentHeightPx = contentHeightPx,
        minGapPx = minGapPx,
        maxGapPx = maxGapPx,
        minDockWidthPx = 0,
        maxDockWidthPx = Int.MAX_VALUE,
        minDockHeightPx = 0,
        maxDockHeightPx = Int.MAX_VALUE,
    )

    @Test
    fun sufficientSpaceDistributesLeftoverSymmetrically() {
        // 5 icons of 100 in 800px: leftover 300 over 6 gaps = 50 each.
        val result = calculate(availableWidthPx = 800, availableHeightPx = 400)
        assertEquals(100, result.displayIconSizePx)
        assertFalse(result.iconClamped)
        assertEquals(50, result.horizontalGapPx)
        assertEquals(800, result.dockWidthPx)
        assertEquals(0, result.outerMarginXPx)
    }

    @Test
    fun gapClampsAtMaximumAndRemainderCenters() {
        // Tablet width: raw gap would be huge, clamp to maxGap and center.
        val result = calculate(availableWidthPx = 2000, availableHeightPx = 400)
        assertEquals(60, result.horizontalGapPx)
        assertEquals(5 * 100 + 6 * 60, result.dockWidthPx)
        assertEquals((2000 - result.dockWidthPx) / 2, result.outerMarginXPx)
    }

    @Test
    fun shortageShrinksGapsToMinimumBeforeClampingIcon() {
        // Required at min gap: 5*100 + 4*20 = 580. Exactly enough.
        val result = calculate(availableWidthPx = 580, availableHeightPx = 400)
        assertEquals(100, result.displayIconSizePx)
        assertFalse(result.iconClamped)
        assertEquals(20, result.horizontalGapPx)
    }

    @Test
    fun shortageClampsDisplayIconOnly() {
        // 500px for 5 icons with 20px min gaps: floor((500-80)/5) = 84.
        val result = calculate(availableWidthPx = 500, availableHeightPx = 400)
        assertEquals(84, result.displayIconSizePx)
        assertTrue(result.iconClamped)
        assertEquals(20, result.horizontalGapPx)
        // Edge gaps shrink symmetrically so the dock never overflows.
        assertEquals(0, result.horizontalEdgeGapPx)
        assertEquals(500, result.dockWidthPx)
    }

    @Test
    fun verticalShortageClampsIconAndContentTogether() {
        // 3 rows of 120 content in 300px: allowed content floor((300-40)/3)=86,
        // scale 86/120, icon floor(100*scale)=71, content floor(120*scale)=86.
        val result = calculate(availableWidthPx = 800, availableHeightPx = 300, rows = 3)
        assertTrue(result.iconClamped)
        assertEquals(86, result.displayContentHeightPx)
        assertEquals(71, result.displayIconSizePx)
        assertTrue(result.dockHeightPx <= 300)
    }

    @Test
    fun landscapeAndPortraitSwapAxes() {
        val portrait = calculate(availableWidthPx = 800, availableHeightPx = 400, rows = 2)
        val landscape = calculate(availableWidthPx = 400, availableHeightPx = 800, rows = 2)
        // Narrow landscape width clamps the icon; portrait does not.
        assertFalse(portrait.iconClamped)
        assertTrue(landscape.iconClamped)
        assertTrue(landscape.dockWidthPx <= 400)
        assertTrue(portrait.dockHeightPx <= 400)
    }

    @Test
    fun dockHeightAutoFitsRows() {
        val oneRow = calculate(availableWidthPx = 800, availableHeightPx = 1000, rows = 1)
        val threeRows = calculate(availableWidthPx = 800, availableHeightPx = 1000, rows = 3)
        assertEquals(
            1 * oneRow.displayContentHeightPx + 2 * oneRow.verticalGapPx,
            oneRow.dockHeightPx,
        )
        assertEquals(
            3 * threeRows.displayContentHeightPx + 4 * threeRows.verticalGapPx,
            threeRows.dockHeightPx,
        )
        assertTrue(threeRows.dockHeightPx > oneRow.dockHeightPx)
    }

    @Test
    fun neverOverflowsAvailableSpace() {
        for (width in listOf(240, 320, 480, 720, 1080, 1600)) {
            for (cols in 3..10) {
                val result = calculate(availableWidthPx = width, availableHeightPx = 360, columns = cols)
                assertTrue("width=$width cols=$cols", result.dockWidthPx <= width)
                assertTrue(result.horizontalGapPx >= 20)
                assertTrue(result.displayIconSizePx >= 1)
            }
        }
    }
}
