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
 * Pure-math tests for the adaptive home-screen spacing. The calculator
 * is direction-agnostic (RTL/LTR only mirrors placement, gaps are
 * symmetric), so portrait/landscape are covered by swapping the
 * available size and the grid shape.
 */
class HomeAdaptiveSpacingTest {

    private fun calculate(
        availableWidthPx: Int = 400,
        availableHeightPx: Int = 700,
        columns: Int = 4,
        rows: Int = 5,
        iconPx: Int = 56,
        shapeVisualScale: Float = 1f,
        labelTextSizePx: Float = 12f,
        labelHeightPx: Int = 14,
        labelVerticalOffsetPx: Int = 0,
        iconDrawablePaddingPx: Int = 4,
        profileCellWidthPx: Int = 72,
        profileCellHeightPx: Int = 84,
        baseBorderSpaceXPx: Int = 16,
        baseBorderSpaceYPx: Int = 16,
        density: Float = 1f,
    ) = HomeAdaptiveSpacing.calculate(
        availableWidthPx = availableWidthPx,
        availableHeightPx = availableHeightPx,
        columns = columns,
        rows = rows,
        selectedIconSizePx = iconPx,
        shapeVisualScale = shapeVisualScale,
        labelTextSizePx = labelTextSizePx,
        labelHeightPx = labelHeightPx,
        labelVerticalOffsetPx = labelVerticalOffsetPx,
        iconDrawablePaddingPx = iconDrawablePaddingPx,
        profileCellWidthPx = profileCellWidthPx,
        profileCellHeightPx = profileCellHeightPx,
        baseBorderSpaceXPx = baseBorderSpaceXPx,
        baseBorderSpaceYPx = baseBorderSpaceYPx,
        density = density,
    )

    @Test
    fun symmetricDistributionMatchesVisualGaps() {
        val result = calculate()
        // Horizontal: gap 35 everywhere, profile cell kept, margin 27.
        assertEquals(35, result.horizontalGapPx)
        assertEquals(35, result.horizontalEdgeGapPx)
        assertEquals(19, result.borderSpaceXPx)
        assertEquals(27, result.sideMarginPx)
        assertEquals(72, result.cellWidthPx)
        assertEquals(
            400,
            2 * result.sideMarginPx + 4 * result.cellWidthPx +
                3 * result.borderSpaceXPx + 1,
        )
        // Vertical: gap capped at 50, remainder is symmetric outer
        // margin, so the visual edge gap is 65 top and bottom.
        assertEquals(50, result.verticalGapPx)
        assertEquals(15, result.outerMarginYPx)
        assertEquals(65, result.verticalEdgeGapPx)
        assertEquals(40, result.borderSpaceYPx)
        assertEquals(60, result.topGapPx)
        assertEquals(result.topGapPx, result.bottomGapPx)
        assertEquals(84, result.cellHeightPx)
        assertFalse(result.iconClamped)
    }

    @Test
    fun wideScreenCapsGapAndCentersWithOuterMargin() {
        val result = calculate(availableWidthPx = 1200, columns = 6)
        assertEquals(40, result.horizontalGapPx)
        assertTrue(result.outerMarginXPx > 0)
        assertEquals(
            result.horizontalGapPx + result.outerMarginXPx,
            result.horizontalEdgeGapPx,
        )
        val total = 2 * result.sideMarginPx + 6 * result.cellWidthPx +
            5 * result.borderSpaceXPx
        assertTrue(total <= 1200)
        assertTrue(total >= 1198)
    }

    @Test
    fun shortageShrinksGapsThenClampsDisplayContent() {
        val result = calculate(availableWidthPx = 260, columns = 5)
        assertTrue(result.iconClamped)
        assertEquals(43, result.visualIconSizePx)
        assertEquals(7, result.horizontalGapPx)
        assertEquals(0, result.borderSpaceXPx)
        // Grid still fits the available width exactly.
        val total = 2 * result.sideMarginPx + 5 * result.cellWidthPx +
            4 * result.borderSpaceXPx
        assertTrue(total <= 260)
    }

    @Test
    fun shortageVerticalKeepsEdgeAndRowGapsEqual() {
        val result = calculate(availableHeightPx = 420, rows = 5)
        // Content 74, min gap 7: allowed (420 - 42) / 5 = 75, so no
        // clamp; gap (420 - 370) / 6 = 8, plus 1px outer margin.
        assertEquals(8, result.verticalGapPx)
        assertEquals(9, result.verticalEdgeGapPx)
        val total = result.topGapPx + result.bottomGapPx +
            5 * result.cellHeightPx + 4 * result.borderSpaceYPx
        assertTrue(total <= 420)
        assertTrue(total >= 418)
    }

    @Test
    fun shapeScaleChangesVisualGap() {
        val round = calculate(shapeVisualScale = 1f)
        val cookie = calculate(shapeVisualScale = 0.85f)
        assertEquals(48, cookie.visualIconSizePx)
        // Smaller visual icon leaves more room, so the gap grows to
        // its cap and the remainder centers as outer margin.
        assertTrue(cookie.horizontalGapPx > round.horizontalGapPx)
        assertEquals(44, cookie.horizontalEdgeGapPx)
    }

    @Test
    fun fontSizeRaisesGapBounds() {
        val small = calculate(
            availableWidthPx = 800,
            columns = 6,
            iconPx = 40,
            labelTextSizePx = 12f,
            baseBorderSpaceXPx = 4,
            profileCellWidthPx = 52,
        )
        val large = calculate(
            availableWidthPx = 800,
            columns = 6,
            iconPx = 40,
            labelTextSizePx = 24f,
            baseBorderSpaceXPx = 4,
            profileCellWidthPx = 52,
        )
        assertTrue(large.horizontalGapPx > small.horizontalGapPx)
    }

    @Test
    fun landscapeShapeFitsAndStaysSymmetric() {
        val result = calculate(
            availableWidthPx = 800,
            availableHeightPx = 360,
            columns = 6,
            rows = 3,
        )
        val totalW = 2 * result.sideMarginPx + 6 * result.cellWidthPx +
            5 * result.borderSpaceXPx
        val totalH = result.topGapPx + result.bottomGapPx +
            3 * result.cellHeightPx + 2 * result.borderSpaceYPx
        assertTrue(totalW <= 800)
        assertTrue(totalH <= 360)
        assertEquals(result.topGapPx, result.bottomGapPx)
        assertTrue(result.horizontalEdgeGapPx >= result.horizontalGapPx)
        assertTrue(result.verticalEdgeGapPx >= result.verticalGapPx)
    }

    @Test
    fun noOverflowAcrossSizesAndGridShapes() {
        for (width in listOf(320, 360, 400, 480, 720, 1080, 1440)) {
            for (columns in 3..10) {
                val result = calculate(
                    availableWidthPx = width,
                    columns = columns,
                )
                val total = 2 * result.sideMarginPx +
                    columns * result.cellWidthPx +
                    (columns - 1) * result.borderSpaceXPx
                assertTrue(
                    "width=$width cols=$columns total=$total",
                    total <= width,
                )
                assertTrue(result.sideMarginPx >= 0)
                assertTrue(result.borderSpaceXPx >= 0)
            }
        }
        for (height in listOf(480, 640, 700, 900, 1280)) {
            for (rows in 3..8) {
                val result = calculate(
                    availableHeightPx = height,
                    rows = rows,
                )
                val total = result.topGapPx + result.bottomGapPx +
                    rows * result.cellHeightPx +
                    (rows - 1) * result.borderSpaceYPx
                assertTrue(
                    "height=$height rows=$rows total=$total",
                    total <= height,
                )
                assertTrue(result.topGapPx >= 0)
                assertTrue(result.borderSpaceYPx >= 0)
            }
        }
    }
}
