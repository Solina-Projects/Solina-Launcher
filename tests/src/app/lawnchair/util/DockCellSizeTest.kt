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
import org.junit.Test

/**
 * Dock row content height: icon only when labels are off, icon + label area
 * when on, never a phantom reserve. Regression coverage for the 2026-12-26
 * device bug where content was 1.75x the icon size and the vertical gap
 * between dock rows grew to about a full icon diameter.
 */
class DockCellSizeTest {

    @Test
    fun labelsOffContentIsExactlyIconSize() {
        // Big icon like the bug-report screenshot, and a small one.
        assertEquals(
            197,
            DockCellSize.calculate(197, labelHeight = 60, showLabels = false, minimumTouchSize = 144),
        )
        assertEquals(
            96,
            DockCellSize.calculate(96, labelHeight = 40, showLabels = false, minimumTouchSize = 48),
        )
    }

    @Test
    fun labelsOnContentIsIconPlusLabelArea() {
        assertEquals(
            197 + 60,
            DockCellSize.calculate(197, labelHeight = 60, showLabels = true, minimumTouchSize = 144),
        )
        assertEquals(
            96 + 40,
            DockCellSize.calculate(96, labelHeight = 40, showLabels = true, minimumTouchSize = 48),
        )
    }

    @Test
    fun minimumTouchSizeStillApplies() {
        assertEquals(
            144,
            DockCellSize.calculate(100, labelHeight = 0, showLabels = false, minimumTouchSize = 144),
        )
        assertEquals(
            144,
            DockCellSize.calculate(100, labelHeight = 30, showLabels = true, minimumTouchSize = 144),
        )
    }

    @Test
    fun negativeLabelHeightIsIgnored() {
        assertEquals(
            120,
            DockCellSize.calculate(120, labelHeight = -10, showLabels = true, minimumTouchSize = 48),
        )
    }
}
