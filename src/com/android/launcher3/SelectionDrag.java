package com.android.launcher3;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.DragEvent;
import android.view.View;

/** Local-only Android drag. No app data is exported to other windows. */
public final class SelectionDrag extends View.DragShadowBuilder {
    private final Launcher launcher;
    private final MultiSelectController controller;
    private final int anchorId;
    private final int count;
    private final float density;
    private int edge;
    private final Runnable page = this::turnPage;

    SelectionDrag(Launcher launcher, MultiSelectController controller, View anchor,
            int anchorId, int count) {
        super(anchor);
        this.launcher = launcher;
        this.controller = controller;
        this.anchorId = anchorId;
        this.count = count;
        density = anchor.getResources().getDisplayMetrics().density;
    }

    @Override
    public void onDrawShadow(Canvas canvas) {
        super.onDrawShadow(canvas);
        if (count < 2) return;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xff6042c9);
        float radius = 15 * density;
        float x = canvas.getWidth() - radius;
        canvas.drawCircle(x, radius, radius, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(13 * density);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(String.valueOf(count), x, radius - (paint.ascent() + paint.descent()) / 2,
                paint);
    }

    private void setEdge(int next) {
        if (edge == next) return;
        edge = next;
        launcher.getDragLayer().removeCallbacks(page);
        if (edge != 0) launcher.getDragLayer().postDelayed(page, 480);
    }

    private void turnPage() {
        Workspace<?> workspace = launcher.getWorkspace();
        if (edge == 0 || !controller.canAct()) return;
        int direction = Utilities.isRtl(launcher.getResources()) ? -edge : edge;
        int next = workspace.getCurrentPage() + direction * workspace.getPanelCount();
        if (next >= 0 && next < workspace.getChildCount()) {
            workspace.snapToPage(next);
            launcher.getDragLayer().postDelayed(page, 900);
        }
    }

    public boolean dispatch(DragEvent event) {
        var layer = launcher.getDragLayer();
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_LOCATION:
                setEdge(event.getX() < 32 * density ? -1
                        : event.getX() > layer.getWidth() - 32 * density ? 1 : 0);
                break;
            case DragEvent.ACTION_DRAG_EXITED:
            case DragEvent.ACTION_DRAG_ENDED:
                setEdge(0);
                break;
            case DragEvent.ACTION_DROP:
                setEdge(0);
                Workspace<?> workspace = launcher.getWorkspace();
                if (!controller.canAct() || workspace.isPageInTransition()) return false;
                Rect bounds = new Rect();
                for (int i = 0; i < workspace.getChildCount(); i++) {
                    if (!(workspace.getChildAt(i) instanceof CellLayout target)) continue;
                    layer.getDescendantRectRelativeToSelf(target, bounds);
                    int[] xy = {(int) event.getX(), (int) event.getY()};
                    if (!bounds.contains(xy[0], xy[1])) continue;
                    layer.mapCoordInSelfToDescendant(target, xy);
                    int[] cell = new int[2];
                    target.pointToCellExact(xy[0], xy[1], cell);
                    return controller.dropSelection(target, anchorId, count, cell[0], cell[1]);
                }
                return false;
        }
        return true;
    }
}
