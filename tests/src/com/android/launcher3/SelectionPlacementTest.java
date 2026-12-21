package com.android.launcher3;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SelectionPlacementTest {
    @Test
    public void anchorCannotOverlapAnotherItem() {
        boolean[][] grid = {{false, true}, {false, false}};
        assertNull(SelectionPlacement.reserve(grid, 2, 1, 0, 0, true));
        assertArrayEquals(new int[]{0, 0}, SelectionPlacement.reserve(grid, 1, 1, 0, 0, true));
    }

    @Test
    public void preserveOffsetsAndUseNearestRemainingCell() {
        boolean[][] grid = new boolean[2][3];
        assertArrayEquals(new int[]{1, 0}, SelectionPlacement.reserve(grid, 2, 2, 1, 0, true));
        assertArrayEquals(new int[]{0, 1}, SelectionPlacement.reserve(grid, 1, 1, 0, 1, false));
        assertArrayEquals(new int[]{0, 0}, SelectionPlacement.reserve(grid, 1, 1, 2, 1, false));
        assertNull(SelectionPlacement.reserve(grid, 1, 1, 0, 0, false));
    }

    @Test
    public void oversizedOrOutOfBoundsAnchorCannotBePlaced() {
        boolean[][] grid = new boolean[2][2];
        assertNull(SelectionPlacement.reserve(grid, 3, 1, 0, 0, false));
        assertNull(SelectionPlacement.reserve(grid, 2, 1, 1, 0, true));
        assertArrayEquals(new int[]{0, 0}, SelectionPlacement.reserve(grid, 2, 2, 0, 0, true));
    }

    @Test
    public void compactGroupReservesNearestFreeCellsInStableOrder() {
        boolean[][] grid = {{false, true, false}, {false, false, false}, {false, false, false}};
        assertArrayEquals(new int[]{1, 1}, SelectionPlacement.reserve(grid, 1, 1, 1, 1, true));
        assertArrayEquals(new int[]{0, 1}, SelectionPlacement.reserve(grid, 1, 1, 1, 1, false));
        assertArrayEquals(new int[]{2, 1}, SelectionPlacement.reserve(grid, 1, 1, 1, 1, false));
        assertArrayEquals(new int[]{1, 2}, SelectionPlacement.reserve(grid, 1, 1, 1, 1, false));
    }
}
