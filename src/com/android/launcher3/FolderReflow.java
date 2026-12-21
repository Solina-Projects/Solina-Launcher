package com.android.launcher3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Plans a resize on a scratch grid. Input order is the child order in CellLayout. */
final class FolderReflow {
    static final class Block {
        final int x, y, w, h;
        final boolean movable;

        Block(int x, int y, int w, int h, boolean movable) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.movable = movable;
        }

        boolean contains(int col, int row) {
            return col >= x && col < x + w && row >= y && row < y + h;
        }
    }

    static Block[] plan(int cols, int rows, Block[] source, int index, int w, int h, boolean rtl) {
        if (index < 0 || index >= source.length || w < 1 || h < 1 || w > cols || h > rows) return null;
        Block old = source[index];
        // Hold the physical top left still until growth reaches a page edge.
        int left = rtl ? old.x + old.w - w : old.x;
        Block folder = new Block(Math.max(0, Math.min(left, cols - w)),
                Math.min(old.y, rows - h), w, h, true);
        Block[] result = source.clone();
        result[index] = folder;
        boolean[][] grid = new boolean[rows][cols];
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < result.length; i++) {
            Block b = result[i];
            if (i == index || !b.movable) {
                if (SelectionPlacement.reserve(grid, b.w, b.h, b.x, b.y, true) == null) return null;
            } else order.add(i);
        }
        // Place larger neighbours before single icons. Preserve existing positions where possible.
        order.sort(Comparator.comparingInt((Integer i) -> -source[i].w * source[i].h)
                .thenComparingInt(i -> source[i].y * cols + source[i].x));
        List<Integer> pending = new ArrayList<>();
        for (int i : order) {
            Block b = source[i];
            if (b.w * b.h == 1) continue;
            int[] cell = SelectionPlacement.reserve(grid, b.w, b.h, b.x, b.y, false);
            if (cell == null) return null;
            result[i] = new Block(cell[0], cell[1], b.w, b.h, true);
        }
        for (int i : order) {
            Block b = source[i];
            if (b.w * b.h == 1 && SelectionPlacement.reserve(grid, 1, 1, b.x, b.y, true) == null) {
                pending.add(i);
            }
        }
        for (int i : pending) {
            Block b = source[i];
            int[] cell = SelectionPlacement.reserve(grid, 1, 1, b.x, b.y, false);
            if (cell == null) return null;
            result[i] = new Block(cell[0], cell[1], 1, 1, true);
        }
        // Fill only the cells released by this resize. Do not compact unrelated gaps.
        if (w * h < old.w * old.h) {
            for (int y = old.y; y < old.y + old.h; y++) {
                for (int x = old.x; x < old.x + old.w; x++) {
                    if (grid[y][x]) continue;
                    int best = -1, distance = Integer.MAX_VALUE;
                    for (int i : order) {
                        Block b = result[i];
                        if (b.w * b.h != 1 || old.contains(b.x, b.y)) continue;
                        int d = Math.abs(b.x - x) + Math.abs(b.y - y);
                        if (d < distance) {
                            best = i;
                            distance = d;
                        }
                    }
                    if (best >= 0) {
                        result[best] = new Block(x, y, 1, 1, true);
                        grid[y][x] = true;
                    }
                }
            }
        }
        return result;
    }
}
