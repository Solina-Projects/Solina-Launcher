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
 * Pure-math tests for the adaptive drawer spacing. The calculator is
 * direction-agnostic (RTL/LTR only mirrors placement, gaps are symmetric),
 * so portrait/landscape are covered by swapping the available size.
 */
class DrawerAdaptiveSpacingTest {

    private fun calculate(
        availableWidthPx: Int = 1080,
        availableHeightPx: Int = 2400,
        columns: Int = 5,
        iconPx: Int = 168,
        shapeVisualScale: Float = 1f,
        labelTextSizePx: Float = 36f,
        labelHeightPx: Int = 42,
        labelVerticalOffsetPx: Int = 0,
        iconDrawablePaddingPx: Int = 12,
        baseCellHeightPx: Int = 240,
        baseBorderSpaceXPx: Int = 48,
        baseBorderSpaceYPx: Int = 48,
        density: Float = 3f,
        baseTopPaddingPx: Int = 80,
        searchVisible: Boolean = true,
        tabBarVisible: Boolean = false,
        listLayout: Boolean = false,
    ) = DrawerAdaptiveSpacing.calculate(
        availableWidthPx = availableWidthPx,
        availableHeightPx = availableHeightPx,
        columns = columns,
        selectedIconSizePx = iconPx,
        shapeVisualScale = shapeVisualScale,
        labelTextSizePx = labelTextSizePx,
        labelHeightPx = labelHeightPx,
        labelVerticalOffsetPx = labelVerticalOffsetPx,
        iconDrawablePaddingPx = iconDrawablePaddingPx,
        baseCellHeightPx = baseCellHeightPx,
        baseBorderSpaceXPx = baseBorderSpaceXPx,
        baseBorderSpaceYPx = baseBorderSpaceYPx,
        density = density,
        baseTopPaddingPx = baseTopPaddingPx,
        searchVisible = searchVisible,
        tabBarVisible = tabBarVisible,
        listLayout = listLayout,
    )

    @Test
    fun sufficientSpaceDistributesLeftoverSymmetrically() {
        // 5 icons of 168 in 1080px: leftover 240 over 6 gaps = 40 each.
        val result = calculate()
        assertEquals(168, result.displayIconSizePx)
        assertFalse(result.iconClamped)
        assertEquals(40, result.horizontalGapPx)
        assertEquals(result.horizontalGapPx, result.edgeGapPx)
        assertEquals(0, result.outerMarginPx)
        // Side inset realizes the edge gap with cells of icon + gap.
        assertEquals(20, result.sideInsetPx)
        assertEquals(208, result.cellWidthPx)
        assertEquals(1080, 2 * result.sideInsetPx + 5 * result.cellWidthPx)
    }

    @Test
    fun wideScreenClampsGapAndCenters() {
        val result = calculate(availableWidthPx = 2560, columns = 6)
        assertTrue(result.horizontalGapPx <= 168)
        assertTrue(result.outerMarginPx > 0)
        val used = 2 * result.sideInsetPx + 6 * result.cellWidthPx
        assertTrue(used <= 2560)
        // Centered: leftover beyond the side insets is symmetric.
        assertTrue(2560 - used <= 6)
    }

    @Test
    fun shortageShrinksGapsToMinimumBeforeClampingIcon() {
        // minGap derives to 20px here; 5*168 + 6*20 = 960 fits exactly.
        val result = calculate(availableWidthPx = 960)
        assertEquals(168, result.displayIconSizePx)
        assertFalse(result.iconClamped)
        assertEquals(20, result.horizontalGapPx)
        assertEquals(20, result.edgeGapPx)
    }

    @Test
    fun shortageClampsDisplayIconOnly() {
        // 6 columns in 1080px cannot fit 168px icons with minimum gaps.
        val result = calculate(columns = 6)
        assertTrue(result.iconClamped)
        assertTrue(result.displayIconSizePx < 168)
        assertEquals(result.horizontalGapPx, result.edgeGapPx)
        assertTrue(result.horizontalGapPx >= 20)
        val used = 2 * result.sideInsetPx + 6 * result.cellWidthPx
        assertTrue(used <= 1080)
    }

    @Test
    fun shapeVisualScaleWidensGaps() {
        val full = calculate()
        val cookie = calculate(shapeVisualScale = 0.72f)
        assertEquals(121, cookie.visualIconSizePx)
        assertEquals(168, cookie.displayIconSizePx)
        assertFalse(cookie.iconClamped)
        assertTrue(cookie.horizontalGapPx > full.horizontalGapPx)
    }

    @Test
    fun largerFontRaisesRowAndTopGaps() {
        val small = calculate(
            labelTextSizePx = 24f,
            labelHeightPx = 28,
            baseCellHeightPx = 220,
        )
        val large = calculate(
            labelTextSizePx = 60f,
            labelHeightPx = 70,
            baseCellHeightPx = 200,
        )
        assertTrue(large.rowGapPx > small.rowGapPx)
        assertTrue(large.topGapPx >= small.topGapPx)
        // Cell height always fits icon + padding + label + row gap.
        assertTrue(
            large.cellHeightPx >=
                large.contentHeightPx + large.rowGapPx,
        )
        assertEquals(168 + 12 + 70, large.contentHeightPx)
    }

    @Test
    fun hiddenLabelsShrinkContentHeight() {
        val withLabels = calculate()
        val without = calculate(labelTextSizePx = 0f, labelHeightPx = 0)
        assertTrue(without.contentHeightPx < withLabels.contentHeightPx)
        assertTrue(without.cellHeightPx <= withLabels.cellHeightPx)
    }

    @Test
    fun topGapAdaptsToSearchAndTabs() {
        val neither = calculate(searchVisible = false, tabBarVisible = false)
        val search = calculate(searchVisible = true, tabBarVisible = false)
        val both = calculate(searchVisible = true, tabBarVisible = true)
        // More header rows breathe slightly more, but the gap stays a
        // small extra on top of the safe-area base (capped at 12dp).
        assertTrue(search.topGapPx > neither.topGapPx)
        assertTrue(both.topGapPx > search.topGapPx)
        assertTrue(both.topGapPx <= 36)
        // Base (safe-area) padding is preserved, gap added on top.
        assertEquals(80 + search.topGapPx, search.topPaddingPx)
        assertEquals(80 + neither.topGapPx, neither.topPaddingPx)
    }

    @Test
    fun shortLandscapeCapsTopGap() {
        val portrait = calculate(availableHeightPx = 2400)
        val landscape = calculate(
            availableWidthPx = 2400,
            availableHeightPx = 600,
        )
        assertTrue(landscape.topGapPx <= portrait.topGapPx)
        assertTrue(landscape.topGapPx <= 600 / 36 + 1)
        assertFalse(landscape.iconClamped)
    }

    @Test
    fun listLayoutKeepsFullWidthRows() {
        val result = calculate(columns = 5, listLayout = true)
        assertEquals(168, result.displayIconSizePx)
        assertFalse(result.iconClamped)
        assertEquals(0, result.outerMarginPx)
        assertEquals(1080 - 2 * result.sideInsetPx, result.cellWidthPx)
        assertTrue(result.sideInsetPx in 20..121)
    }

    @Test
    fun neverOverflowsAvailableSpace() {
        for (width in listOf(240, 320, 480, 720, 1080, 1600, 2560)) {
            for (cols in 3..10) {
                val result = calculate(
                    availableWidthPx = width,
                    columns = cols,
                )
                val used = 2 * result.sideInsetPx + cols * result.cellWidthPx
                assertTrue("width=$width cols=$cols used=$used", used <= width + cols)
                assertTrue(result.displayIconSizePx >= 1)
                assertTrue(result.sideInsetPx >= 0)
                assertTrue(result.cellHeightPx >= result.contentHeightPx)
            }
        }
    }
}
