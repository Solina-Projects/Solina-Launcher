package com.android.launcher3;

/** Plans on a scratch grid. A missing destination leaves the real workspace unchanged. */
final class SelectionPlacement {
    private SelectionPlacement() {}

    static int[] reserve(boolean[][] occupied, int spanX, int spanY, int preferredX,
            int preferredY, boolean exact) {
        if (spanX <= 0 || spanY <= 0 || occupied.length == 0) return null;
        int best = Integer.MAX_VALUE;
        int[] cell = null;
        for (int y = 0; y + spanY <= occupied.length; y++) {
            for (int x = 0; x + spanX <= occupied[0].length; x++) {
                int distance = Math.abs(x - preferredX) + Math.abs(y - preferredY);
                if (distance >= best || (exact && distance > 0)) continue;
                boolean free = true;
                for (int row = y; row < y + spanY && free; row++) {
                    for (int col = x; col < x + spanX; col++) {
                        if (occupied[row][col]) {
                            free = false;
                            break;
                        }
                    }
                }
                if (free) {
                    best = distance;
                    cell = new int[]{x, y};
                }
            }
        }
        if (cell != null) {
            for (int y = cell[1]; y < cell[1] + spanY; y++) {
                java.util.Arrays.fill(occupied[y], cell[0], cell[0] + spanX, true);
            }
        }
        return cell;
    }
}
