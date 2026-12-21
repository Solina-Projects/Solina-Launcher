package com.android.launcher3;

import static org.junit.Assert.*;

import com.android.launcher3.FolderReflow.Block;

import org.junit.Test;

public class FolderReflowTest {
    @Test
    public void growthMovesNeighbourAndShrinkingRefillsHole() {
        Block[] original = {new Block(0, 0, 1, 1, true), new Block(1, 0, 1, 1, true)};
        Block[] wide = FolderReflow.plan(3, 1, original, 0, 2, 1, false);
        assertEquals(2, wide[1].x);
        assertEquals(1, original[1].x);
        assertEquals(1, FolderReflow.plan(3, 1, wide, 0, 1, 1, false)[1].x);
    }

    @Test
    public void lockedCellsAndFullPagesRejectGrowth() {
        Block[] cells = {new Block(0, 0, 1, 1, true), new Block(1, 0, 1, 1, false)};
        assertNull(FolderReflow.plan(3, 1, cells, 0, 2, 1, false));
        cells[1] = new Block(1, 0, 1, 1, true);
        assertNull(FolderReflow.plan(2, 1, cells, 0, 2, 1, false));
    }

    @Test
    public void rtlKeepsPhysicalLeftEdgeAndBottomRowStaysOnScreen() {
        Block[] cells = {new Block(2, 3, 1, 1, true)};
        Block folder = FolderReflow.plan(5, 4, cells, 0, 2, 2, true)[0];
        assertEquals(1, folder.x);
        assertEquals(2, folder.y);
    }
}
