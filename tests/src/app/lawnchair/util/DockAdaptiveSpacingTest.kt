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

    /**
     * Mirrors DeviceProfile's second pass: the vertical budget is capped so
     * the vertical gap equals the horizontal gap and the dock height
     * auto-fits rows x content + (rows + 1) x gap.
     */
    private fun calculateAutoFitHeight(
        availableWidthPx: Int,
        columns: Int,
        rows: Int,
        iconPx: Int,
        contentHeightPx: Int,
        minGapPx: Int,
        maxGapPx: Int,
    ): DockAdaptiveSpacing.Result {
        val first = calculate(
            availableWidthPx = availableWidthPx,
            availableHeightPx = 100_000,
            columns = columns,
            rows = rows,
            iconPx = iconPx,
            contentHeightPx = contentHeightPx,
            minGapPx = minGapPx,
            maxGapPx = maxGapPx,
        )
        val verticalBudgetPx = rows * first.displayContentHeightPx +
            (rows + 1) * first.horizontalGapPx
        return calculate(
            availableWidthPx = availableWidthPx,
            availableHeightPx = verticalBudgetPx,
            columns = columns,
            rows = rows,
            iconPx = iconPx,
            contentHeightPx = contentHeightPx,
            minGapPx = minGapPx,
            maxGapPx = maxGapPx,
        )
    }

    @Test
    fun twoRowDockNoLabelsVerticalGapEqualsHorizontalGap() {
        // Bug-report geometry (2026-12-26 screenshot): 5 columns x 2 rows,
        // big icons, no dock labels, so content height == icon size.
        // Horizontal gap: (1220 - 5*197) / 6 = 39. The visual gap between
        // rows must be the same 39, not ~a full icon diameter.
        val result = calculateAutoFitHeight(
            availableWidthPx = 1220,
            columns = 5,
            rows = 2,
            iconPx = 197,
            contentHeightPx = DockCellSize.calculate(197, 60, showLabels = false, 144),
            minGapPx = 27,
            maxGapPx = 197 / 2,
        )
        assertEquals(39, result.horizontalGapPx)
        assertEquals(result.horizontalGapPx, result.verticalGapPx)
        assertEquals(2 * 197 + 3 * 39, result.dockHeightPx)
        // Cell height is content + one gap; icon centered => visual row
        // gap == computed gap.
        val cellHeightPx = result.displayContentHeightPx + result.verticalGapPx
        assertEquals(result.verticalGapPx, cellHeightPx - result.displayIconSizePx)
    }

    @Test
    fun dockHeightAutoFitsLabelsOnAndOffOneToThreeRows() {
        for (rows in 1..3) {
            for (showLabels in listOf(false, true)) {
                val contentPx = DockCellSize.calculate(
                    iconSize = 150,
                    labelHeight = 55,
                    showLabels = showLabels,
                    minimumTouchSize = 144,
                )
                val result = calculateAutoFitHeight(
                    availableWidthPx = 1080,
                    columns = 5,
                    rows = rows,
                    iconPx = 150,
                    contentHeightPx = contentPx,
                    minGapPx = 27,
                    maxGapPx = 75,
                )
                assertEquals(
                    "rows=$rows labels=$showLabels",
                    rows * contentPx + (rows + 1) * result.verticalGapPx,
                    result.dockHeightPx,
                )
                assertEquals(result.horizontalGapPx, result.verticalGapPx)
            }
        }
    }

    @Test
    fun gapCapIsProportionalToIconSize() {
        // Caller caps maxGap at half the icon size: with big icons on a wide
        // screen the gap stops at icon/2 and the leftover centers the dock,
        // instead of stretching to a flat maximum.
        val bigIcon = calculate(
            availableWidthPx = 2400,
            availableHeightPx = 400,
            columns = 4,
            iconPx = 200,
            contentHeightPx = 200,
            minGapPx = 27,
            maxGapPx = 200 / 2,
        )
        assertEquals(100, bigIcon.horizontalGapPx)
        assertEquals(4 * 200 + 5 * 100, bigIcon.dockWidthPx)
        assertEquals((2400 - bigIcon.dockWidthPx) / 2, bigIcon.outerMarginXPx)

        val smallIcon = calculate(
            availableWidthPx = 2400,
            availableHeightPx = 400,
            columns = 4,
            iconPx = 96,
            contentHeightPx = 96,
            minGapPx = 27,
            maxGapPx = 96 / 2,
        )
        assertEquals(48, smallIcon.horizontalGapPx)
        assertEquals((2400 - smallIcon.dockWidthPx) / 2, smallIcon.outerMarginXPx)
    }
}
