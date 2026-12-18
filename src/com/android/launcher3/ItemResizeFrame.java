/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.launcher3;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.launcher3.celllayout.CellLayoutLayoutParams;
import com.android.launcher3.dragndrop.DragLayer;
import com.android.launcher3.model.data.ItemInfo;

/**
 * Corner-drag resize frame for workspace items that occupy whole cells but are not
 * widgets (large folders now, super icons later). Modelled on {@link
 * AppWidgetResizeFrame}: an {@link AbstractFloatingView} in the {@link DragLayer} with
 * touch targets on the four corners; dragging a corner previews integer span changes
 * through {@link CellLayout#createAreaForResize} (neighbours reorder in preview), and
 * closing the frame commits the last valid preview or reverts to the original span.
 *
 * <p>The workspace grid is not inverted in RTL (only folder pages are), so physical
 * corners map to the same cell edges in LTR and RTL: dragging a corner outwards grows
 * the item towards that corner in both layout directions.
 */
public class ItemResizeFrame extends AbstractFloatingView {

    /** Notified once, when the frame closes and the resize is committed or reverted. */
    public interface OnResizeFinishedListener {
        void onResizeFinished(int spanX, int spanY, boolean changed);
    }

    private static final int SOLINA_PURPLE = 0xFF7C4DFF;
    private static final int INVALID_RED = 0xFFE53935;

    private final Launcher mLauncher;
    private final DragLayer mDragLayer;
    private final float mDensity;
    private final int mFramePaddingPx;
    private final int mCornerTouchPx;
    private final Paint mFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDotFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDotStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLabelTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect mTmpRect = new Rect();
    private final RectF mTmpRectF = new RectF();

    private View mItemView;
    private CellLayout mCellLayout;
    private ItemInfo mInfo;
    private OnResizeFinishedListener mListener;

    private int mMinSpanX = 1;
    private int mMinSpanY = 1;
    private int mMaxSpanX = 1;
    private int mMaxSpanY = 1;
    // Optional cap on spanX * spanY (super icons: 2 when 2x2 is disallowed).
    private int mMaxArea = Integer.MAX_VALUE;

    // Placement when the frame opened; a failed/cancelled resize returns to this.
    private int mOrigCellX;
    private int mOrigCellY;
    private int mOrigSpanX;
    private int mOrigSpanY;
    // Last placement createAreaForResize accepted as a preview.
    private int mPreviewCellX;
    private int mPreviewCellY;
    private int mPreviewSpanX;
    private int mPreviewSpanY;
    private final int[] mDirection = new int[2];
    private boolean mAttemptInvalid;
    private boolean mFinished;
    private SelectionMoreButton mMore;

    // Active corner drag state, captured on touch down.
    private boolean mDragging;
    private boolean mLeftActive;
    private boolean mRightActive;
    private boolean mTopActive;
    private boolean mBottomActive;
    private int mDownX;
    private int mDownY;
    private int mBaseCellX;
    private int mBaseCellY;
    private int mBaseSpanX;
    private int mBaseSpanY;
    private final Rect mBaseFrameRect = new Rect();

    public ItemResizeFrame(Context context) {
        this(context, null);
    }

    public ItemResizeFrame(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ItemResizeFrame(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mLauncher = Launcher.getLauncher(context);
        mDragLayer = mLauncher.getDragLayer();
        mDensity = getResources().getDisplayMetrics().density;
        mFramePaddingPx = Math.round(10 * mDensity);
        mCornerTouchPx = Math.round(48 * mDensity);
        setWillNotDraw(false);

        mFillPaint.setStyle(Paint.Style.FILL);
        mStrokePaint.setStyle(Paint.Style.STROKE);
        mStrokePaint.setStrokeWidth(2.5f * mDensity);
        mDotFillPaint.setStyle(Paint.Style.FILL);
        mDotFillPaint.setColor(0xFFFFFFFF);
        mDotStrokePaint.setStyle(Paint.Style.STROKE);
        mDotStrokePaint.setStrokeWidth(2.5f * mDensity);
        mLabelPaint.setStyle(Paint.Style.FILL);
        mLabelTextPaint.setColor(0xFFFFFFFF);
        mLabelTextPaint.setTextSize(13 * mDensity);
        mLabelTextPaint.setTextAlign(Paint.Align.CENTER);
        mLabelTextPaint.setFakeBoldText(true);
    }

    /**
     * Shows the resize frame around {@code itemView}. The caller owns the guards that
     * are item-specific (hotseat, locked home screen, feature prefs); this checks the
     * generic ones (attached view, desktop container, no drag in progress) and clamps
     * the span limits to the grid.
     *
     * @return true if the frame was shown
     */
    public static boolean show(@NonNull Launcher launcher, @NonNull View itemView,
            @NonNull CellLayout cellLayout, @NonNull ItemInfo info,
            int minSpanX, int minSpanY, int maxSpanX, int maxSpanY,
            @Nullable OnResizeFinishedListener listener) {
        return show(launcher, itemView, cellLayout, info, minSpanX, minSpanY, maxSpanX,
                maxSpanY, Integer.MAX_VALUE, listener);
    }

    public static boolean show(@NonNull Launcher launcher, @NonNull View itemView,
            @NonNull CellLayout cellLayout, @NonNull ItemInfo info,
            int minSpanX, int minSpanY, int maxSpanX, int maxSpanY, int maxArea,
            @Nullable OnResizeFinishedListener listener) {
        if (itemView.getParent() == null
                || info.container != LauncherSettings.Favorites.CONTAINER_DESKTOP
                || launcher.getDragController().isDragging()) {
            return false;
        }
        if (!(itemView.getLayoutParams() instanceof CellLayoutLayoutParams)) {
            return false;
        }
        AbstractFloatingView.closeAllOpenViews(launcher);

        DragLayer dragLayer = launcher.getDragLayer();
        ItemResizeFrame frame = new ItemResizeFrame(launcher);
        frame.setup(itemView, cellLayout, info, minSpanX, minSpanY, maxSpanX, maxSpanY,
                listener);
        frame.mMaxArea = Math.max(1, maxArea);
        frame.setTag(info);
        frame.setContentDescription(
                launcher.getString(R.string.item_resize_frame_name, info.title));
        DragLayer.LayoutParams lp = new DragLayer.LayoutParams(0, 0);
        lp.customPosition = true;
        frame.setLayoutParams(lp);
        dragLayer.addView(frame);
        frame.mIsOpen = true;
        frame.post(frame::snapToItem);
        if (itemView instanceof com.android.launcher3.folder.FolderIcon folder) {
            frame.mMore = new SelectionMoreButton(launcher, frame, () -> {
                frame.close(false);
                folder.post(folder::showFolderOptions);
            });
        }
        return true;
    }

    private void setup(View itemView, CellLayout cellLayout, ItemInfo info,
            int minSpanX, int minSpanY, int maxSpanX, int maxSpanY,
            OnResizeFinishedListener listener) {
        mItemView = itemView;
        mCellLayout = cellLayout;
        mInfo = info;
        mListener = listener;
        mMaxSpanX = Math.max(1, Math.min(maxSpanX, cellLayout.getCountX()));
        mMaxSpanY = Math.max(1, Math.min(maxSpanY, cellLayout.getCountY()));
        mMinSpanX = Math.max(1, Math.min(minSpanX, mMaxSpanX));
        mMinSpanY = Math.max(1, Math.min(minSpanY, mMaxSpanY));

        CellLayoutLayoutParams lp = (CellLayoutLayoutParams) itemView.getLayoutParams();
        mOrigCellX = mPreviewCellX = lp.getCellX();
        mOrigCellY = mPreviewCellY = lp.getCellY();
        mOrigSpanX = mPreviewSpanX = lp.cellHSpan;
        mOrigSpanY = mPreviewSpanY = lp.cellVSpan;

        // Sync temp coords for every child first: createAreaForResize switches the
        // layout to temp coords even when it finds no solution, and stale temp coords
        // (default 0,0) would make neighbours jump.
        ShortcutAndWidgetContainer container = cellLayout.getShortcutsAndWidgets();
        for (int i = 0; i < container.getChildCount(); i++) {
            CellLayoutLayoutParams childLp =
                    (CellLayoutLayoutParams) container.getChildAt(i).getLayoutParams();
            childLp.setTmpCellX(childLp.getCellX());
            childLp.setTmpCellY(childLp.getCellY());
        }

        // Like the widget frame: free the item's cells while resizing; the final
        // cells are marked occupied again on commit or revert.
        cellLayout.markCellsAsUnoccupiedForView(itemView);
        setFocusableInTouchMode(true);
        requestFocus();
    }

    /** Positions the frame around the item's current (preview) bounds. */
    private void snapToItem() {
        if (mItemView == null || getParent() == null) {
            return;
        }
        mDragLayer.getDescendantRectRelativeToSelf(mItemView, mTmpRect);
        mTmpRect.inset(-mFramePaddingPx, -mFramePaddingPx);
        // Keep the whole frame (and its corner touch targets) inside the drag layer;
        // at a screen edge the frame shifts inwards instead of clipping a corner.
        if (mTmpRect.left < 0) {
            mTmpRect.offset(-mTmpRect.left, 0);
        }
        if (mTmpRect.top < 0) {
            mTmpRect.offset(0, -mTmpRect.top);
        }
        if (mTmpRect.right > mDragLayer.getWidth()) {
            mTmpRect.offset(mDragLayer.getWidth() - mTmpRect.right, 0);
        }
        if (mTmpRect.bottom > mDragLayer.getHeight()) {
            mTmpRect.offset(0, mDragLayer.getHeight() - mTmpRect.bottom);
        }
        setFrameRect(mTmpRect.left, mTmpRect.top, mTmpRect.right, mTmpRect.bottom);
    }

    private void setFrameRect(int left, int top, int right, int bottom) {
        DragLayer.LayoutParams lp = (DragLayer.LayoutParams) getLayoutParams();
        lp.x = left;
        lp.y = top;
        lp.width = Math.max(1, right - left);
        lp.height = Math.max(1, bottom - top);
        requestLayout();
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        int accent = mAttemptInvalid ? INVALID_RED : SOLINA_PURPLE;
        float dotRadius = 9 * mDensity;
        float inset = dotRadius + 2 * mDensity;
        mTmpRectF.set(inset, inset, getWidth() - inset, getHeight() - inset);
        float cornerRadius = 24 * mDensity;

        // Solina purple glass: translucent fill, solid border, white corner dots.
        mFillPaint.setColor((accent & 0x00FFFFFF) | 0x2E000000);
        canvas.drawRoundRect(mTmpRectF, cornerRadius, cornerRadius, mFillPaint);
        mStrokePaint.setColor(accent);
        canvas.drawRoundRect(mTmpRectF, cornerRadius, cornerRadius, mStrokePaint);

        mDotStrokePaint.setColor(accent);
        float[] cornerXs = {inset, getWidth() - inset};
        float[] cornerYs = {inset, getHeight() - inset};
        for (float cx : cornerXs) {
            for (float cy : cornerYs) {
                boolean active = mDragging
                        && ((cx < getWidth() / 2f) == mLeftActive)
                        && ((cy < getHeight() / 2f) == mTopActive);
                mDotFillPaint.setColor(active ? accent : 0xFFFFFFFF);
                canvas.drawCircle(cx, cy, active ? dotRadius * 1.25f : dotRadius,
                        mDotFillPaint);
                canvas.drawCircle(cx, cy, active ? dotRadius * 1.25f : dotRadius,
                        mDotStrokePaint);
            }
        }

        // Current span pill at the top centre, e.g. "2×2".
        String label = mPreviewSpanX + "×" + mPreviewSpanY;
        float labelWidth = mLabelTextPaint.measureText(label) + 20 * mDensity;
        float labelHeight = 24 * mDensity;
        float labelLeft = (getWidth() - labelWidth) / 2f;
        float labelTop = Math.max(0, inset - labelHeight / 2f);
        mLabelPaint.setColor(accent);
        mTmpRectF.set(labelLeft, labelTop, labelLeft + labelWidth, labelTop + labelHeight);
        canvas.drawRoundRect(mTmpRectF, labelHeight / 2f, labelHeight / 2f, mLabelPaint);
        Paint.FontMetrics fm = mLabelTextPaint.getFontMetrics();
        float textY = labelTop + labelHeight / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, getWidth() / 2f, textY, mLabelTextPaint);
    }

    @Override
    public boolean onControllerInterceptTouchEvent(MotionEvent ev) {
        if (ev.getAction() != MotionEvent.ACTION_DOWN) {
            return false;
        }
        int x = (int) ev.getX();
        int y = (int) ev.getY();
        if (mMore != null && mDragLayer.isEventOverView(mMore, ev)) return false;
        if (beginCornerDrag(x, y)) {
            return true;
        }
        // Tap anywhere else (inside the frame or outside it) closes and commits,
        // matching the widget resize frame.
        close(false);
        return false;
    }

    @Override
    public boolean onControllerTouchEvent(MotionEvent ev) {
        int x = (int) ev.getX();
        int y = (int) ev.getY();
        switch (ev.getAction()) {
            case MotionEvent.ACTION_DOWN:
                return beginCornerDrag(x, y);
            case MotionEvent.ACTION_MOVE:
                if (mDragging) {
                    visualizeResizeForDelta(x - mDownX, y - mDownY);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mDragging) {
                    visualizeResizeForDelta(x - mDownX, y - mDownY);
                    mDragging = false;
                    mLeftActive = mRightActive = mTopActive = mBottomActive = false;
                    // Snap back to the last valid preview size; the frame stays open
                    // for another corner drag, tapping outside commits.
                    post(this::snapToItem);
                    invalidate();
                }
                return true;
            default:
                return true;
        }
    }

    /** Starts a drag if the point (drag-layer coords) is on one of the four corners. */
    private boolean beginCornerDrag(int x, int y) {
        int frameX = x - getLeft();
        int frameY = y - getTop();
        boolean nearLeft = frameX >= -mCornerTouchPx / 2 && frameX < mCornerTouchPx;
        boolean nearRight = frameX > getWidth() - mCornerTouchPx
                && frameX <= getWidth() + mCornerTouchPx / 2;
        boolean nearTop = frameY >= -mCornerTouchPx / 2 && frameY < mCornerTouchPx;
        boolean nearBottom = frameY > getHeight() - mCornerTouchPx
                && frameY <= getHeight() + mCornerTouchPx / 2;
        if (!(nearLeft || nearRight) || !(nearTop || nearBottom)) {
            return false;
        }
        if (nearLeft && nearRight) nearLeft = frameX < getWidth() / 2;
        if (nearTop && nearBottom) nearTop = frameY < getHeight() / 2;
        mLeftActive = nearLeft;
        mRightActive = nearRight && !nearLeft;
        mTopActive = nearTop;
        mBottomActive = nearBottom && !nearTop;
        mDownX = x;
        mDownY = y;
        mBaseCellX = mPreviewCellX;
        mBaseCellY = mPreviewCellY;
        mBaseSpanX = mPreviewSpanX;
        mBaseSpanY = mPreviewSpanY;
        mBaseFrameRect.set(getLeft(), getTop(), getRight(), getBottom());
        mDragging = true;
        invalidate();
        return true;
    }

    /**
     * Moves the frame with the finger and, when the integer span target changes,
     * previews it through {@link CellLayout#createAreaForResize}. An invalid target
     * (no reorder solution) keeps the last valid preview and tints the frame red.
     */
    private void visualizeResizeForDelta(int deltaX, int deltaY) {
        // Frame follows the finger on the active edges, clamped to the drag layer.
        int left = mBaseFrameRect.left + (mLeftActive ? deltaX : 0);
        int right = mBaseFrameRect.right + (mRightActive ? deltaX : 0);
        int top = mBaseFrameRect.top + (mTopActive ? deltaY : 0);
        int bottom = mBaseFrameRect.bottom + (mBottomActive ? deltaY : 0);
        int minSize = mCornerTouchPx;
        if (right - left < minSize) {
            if (mLeftActive) {
                left = right - minSize;
            } else {
                right = left + minSize;
            }
        }
        if (bottom - top < minSize) {
            if (mTopActive) {
                top = bottom - minSize;
            } else {
                bottom = top + minSize;
            }
        }
        left = Math.max(0, left);
        top = Math.max(0, top);
        right = Math.min(mDragLayer.getWidth(), right);
        bottom = Math.min(mDragLayer.getHeight(), bottom);
        setFrameRect(left, top, right, bottom);

        DeviceProfile dp = mLauncher.getDeviceProfile();
        int pitchX = mCellLayout.getCellWidth() + dp.cellLayoutBorderSpacePx.x;
        int pitchY = mCellLayout.getCellHeight() + dp.cellLayoutBorderSpacePx.y;
        if (pitchX <= 0 || pitchY <= 0) {
            return;
        }
        int stepsX = Math.round((float) deltaX / pitchX);
        int stepsY = Math.round((float) deltaY / pitchY);

        int spanX;
        int cellX;
        if (mRightActive) {
            spanX = clamp(mBaseSpanX + stepsX, mMinSpanX, mMaxSpanX);
            cellX = mBaseCellX;
            if (cellX + spanX > mCellLayout.getCountX()) {
                // Growing past the right edge shifts the anchor left instead of
                // refusing the size.
                cellX = mCellLayout.getCountX() - spanX;
            }
        } else {
            spanX = clamp(mBaseSpanX - stepsX, mMinSpanX, mMaxSpanX);
            cellX = mBaseCellX + mBaseSpanX - spanX;
            if (cellX < 0) {
                cellX = 0;
            }
        }
        int spanY;
        int cellY;
        if (mBottomActive) {
            spanY = clamp(mBaseSpanY + stepsY, mMinSpanY, mMaxSpanY);
            cellY = mBaseCellY;
            if (cellY + spanY > mCellLayout.getCountY()) {
                cellY = mCellLayout.getCountY() - spanY;
            }
        } else {
            spanY = clamp(mBaseSpanY - stepsY, mMinSpanY, mMaxSpanY);
            cellY = mBaseCellY + mBaseSpanY - spanY;
            if (cellY < 0) {
                cellY = 0;
            }
        }
        // Area cap: shrink the taller axis first so e.g. a 2x2 target with a
        // 2-cell cap previews as 2x1 instead of being refused outright.
        while (spanX * spanY > mMaxArea && (spanX > mMinSpanX || spanY > mMinSpanY)) {
            if (spanY > mMinSpanY && spanY >= spanX) {
                spanY--;
            } else if (spanX > mMinSpanX) {
                spanX--;
            } else {
                spanY--;
            }
        }
        if (!mRightActive) {
            cellX = mBaseCellX + mBaseSpanX - spanX;
        }
        if (!mBottomActive) {
            cellY = mBaseCellY + mBaseSpanY - spanY;
        }
        cellX = clamp(cellX, 0, mCellLayout.getCountX() - spanX);
        cellY = clamp(cellY, 0, mCellLayout.getCountY() - spanY);

        if (cellX == mPreviewCellX && cellY == mPreviewCellY
                && spanX == mPreviewSpanX && spanY == mPreviewSpanY) {
            mAttemptInvalid = false;
            invalidate();
            return;
        }

        mDirection[0] = mRightActive ? 1 : -1;
        mDirection[1] = mBottomActive ? 1 : -1;
        boolean accepted = mCellLayout.createAreaForResize(cellX, cellY, spanX, spanY,
                mItemView, mDirection, false /* commit */);
        if (accepted) {
            mAttemptInvalid = false;
            mPreviewCellX = cellX;
            mPreviewCellY = cellY;
            mPreviewSpanX = spanX;
            mPreviewSpanY = spanY;
            CellLayoutLayoutParams lp =
                    (CellLayoutLayoutParams) mItemView.getLayoutParams();
            lp.setTmpCellX(cellX);
            lp.setTmpCellY(cellY);
            lp.cellHSpan = spanX;
            lp.cellVSpan = spanY;
            mItemView.requestLayout();
        } else {
            mAttemptInvalid = true;
        }
        invalidate();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    @Override
    protected void handleClose(boolean animate) {
        mDragLayer.removeView(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mMore != null) {
            mMore.dismiss();
            mMore = null;
        }
        commitOrRevert();
    }

    /**
     * Commits the last valid preview (persisting the item span and displaced
     * neighbours) or, when nothing valid changed, reverts neighbours and the item to
     * the original placement. Runs once, on detach, like the widget frame.
     */
    private void commitOrRevert() {
        if (mFinished || mItemView == null || mCellLayout == null) {
            return;
        }
        mFinished = true;
        if (mItemView.getParent() != mCellLayout.getShortcutsAndWidgets()) {
            // Item was rebound/removed while the frame was open; the rebuilt layout
            // owns occupancy again, so there is nothing safe to commit or revert.
            if (mListener != null) {
                mListener.onResizeFinished(mOrigSpanX, mOrigSpanY, false);
            }
            return;
        }
        boolean changed = mPreviewCellX != mOrigCellX || mPreviewCellY != mOrigCellY
                || mPreviewSpanX != mOrigSpanX || mPreviewSpanY != mOrigSpanY;
        boolean committed = false;
        if (changed) {
            // The item layout params already carry the preview cell/span, so the
            // commit inside createAreaForResize persists them with the neighbours.
            committed = mCellLayout.createAreaForResize(mPreviewCellX, mPreviewCellY,
                    mPreviewSpanX, mPreviewSpanY, mItemView, mDirection, true /* commit */);
        }
        if (committed) {
            CellLayoutLayoutParams lp =
                    (CellLayoutLayoutParams) mItemView.getLayoutParams();
            lp.setCellX(mPreviewCellX);
            lp.setCellY(mPreviewCellY);
            lp.setTmpCellX(mPreviewCellX);
            lp.setTmpCellY(mPreviewCellY);
            lp.cellHSpan = mPreviewSpanX;
            lp.cellVSpan = mPreviewSpanY;
            if (mInfo != null) {
                mInfo.cellX = mPreviewCellX;
                mInfo.cellY = mPreviewCellY;
                mInfo.spanX = mPreviewSpanX;
                mInfo.spanY = mPreviewSpanY;
            }
        } else {
            if (changed) {
                Toast.makeText(getContext(), R.string.item_resize_no_space,
                        Toast.LENGTH_SHORT).show();
            }
            revertToOriginal();
        }
        clearTempCoords();
        mItemView.requestLayout();
        if (mListener != null) {
            int spanX = committed ? mPreviewSpanX : mOrigSpanX;
            int spanY = committed ? mPreviewSpanY : mOrigSpanY;
            OnResizeFinishedListener listener = mListener;
            boolean result = committed;
            mItemView.post(() -> listener.onResizeFinished(spanX, spanY, result));
        }
    }

    private void revertToOriginal() {
        mCellLayout.revertTempState();
        CellLayoutLayoutParams lp = (CellLayoutLayoutParams) mItemView.getLayoutParams();
        lp.setCellX(mOrigCellX);
        lp.setCellY(mOrigCellY);
        lp.setTmpCellX(mOrigCellX);
        lp.setTmpCellY(mOrigCellY);
        lp.cellHSpan = mOrigSpanX;
        lp.cellVSpan = mOrigSpanY;
        mPreviewCellX = mOrigCellX;
        mPreviewCellY = mOrigCellY;
        mPreviewSpanX = mOrigSpanX;
        mPreviewSpanY = mOrigSpanY;
        // Setup freed the item's cells; occupy the original ones again.
        mCellLayout.markCellsAsOccupiedForView(mItemView);
    }

    private void clearTempCoords() {
        ShortcutAndWidgetContainer container = mCellLayout.getShortcutsAndWidgets();
        for (int i = 0; i < container.getChildCount(); i++) {
            CellLayoutLayoutParams childLp =
                    (CellLayoutLayoutParams) container.getChildAt(i).getLayoutParams();
            childLp.setTmpCellX(childLp.getCellX());
            childLp.setTmpCellY(childLp.getCellY());
            childLp.useTmpCoords = false;
        }
        container.requestLayout();
    }

    @Override
    protected boolean isOfType(int type) {
        return (type & TYPE_WIDGET_RESIZE_FRAME) != 0;
    }
}
