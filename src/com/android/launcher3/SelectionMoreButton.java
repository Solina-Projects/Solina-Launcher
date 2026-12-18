package com.android.launcher3;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewTreeObserver;

import com.android.launcher3.dragndrop.DragLayer;

/** A horizontal ellipsis that follows the selection through workspace zoom and paging. */
final class SelectionMoreButton extends View implements ViewTreeObserver.OnPreDrawListener {
    private final DragLayer layer;
    private final Paint dots = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect bounds = new Rect();
    private final float density;
    private final View anchor;

    SelectionMoreButton(Launcher launcher, View target, Runnable action) {
        super(launcher);
        layer = launcher.getDragLayer();
        density = getResources().getDisplayMetrics().density;
        anchor = target;
        boolean dark = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        dots.setColor(dark ? Color.WHITE : 0xff241c36);
        GradientDrawable surface = new GradientDrawable();
        surface.setCornerRadius(24 * density);
        surface.setColor(dark ? 0xf0322f40 : 0xf0ffffff);
        surface.setStroke(Math.max(1, Math.round(density)), 0x557c4dff);
        setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x447c4dff),
                surface, null));
        setElevation(8 * density);
        setContentDescription(launcher.getString(R.string.selection_more));
        setOnClickListener(v -> action.run());
        int side = Math.round(48 * density);
        DragLayer.LayoutParams params = new DragLayer.LayoutParams(side, side);
        params.customPosition = true;
        layer.addView(this, params);
        layer.getViewTreeObserver().addOnPreDrawListener(this);
        setScaleX(.75f);
        setScaleY(.75f);
        animate().scaleX(1).scaleY(1).setDuration(150).start();
    }

    void dismiss() {
        layer.getViewTreeObserver().removeOnPreDrawListener(this);
        layer.removeView(this);
    }

    @Override
    public boolean onPreDraw() {
        Rect safe = layer.getInsets();
        int gap = Math.round(8 * density);
        int right = layer.getWidth() - safe.right - getWidth() - gap;
        int top = safe.top + gap;
        int x = layer.getLayoutDirection() == LAYOUT_DIRECTION_RTL ? safe.left + gap : right;
        int y = top;
        if (anchor != null && anchor.isAttachedToWindow()) {
            layer.getDescendantRectRelativeToSelf(anchor, bounds);
            if (bounds.centerX() >= 0 && bounds.centerX() < layer.getWidth()) {
                x = bounds.centerX() - getWidth() / 2;
                y = bounds.top - getHeight() - gap;
                if (y < top) y = bounds.bottom + gap;
            }
        }
        setX(Math.max(safe.left + gap, Math.min(x, right)));
        setY(Math.max(top, Math.min(y, layer.getHeight() - safe.bottom - getHeight() - gap)));
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (int i = -1; i <= 1; i++) {
            canvas.drawCircle(getWidth() / 2f + i * 8 * density, getHeight() / 2f,
                    2.4f * density, dots);
        }
    }
}
