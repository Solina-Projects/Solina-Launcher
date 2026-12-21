/*
 * Copyright (C) 2017 The Android Open Source Project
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

package com.android.launcher3.folder;

import static com.android.app.animation.Interpolators.ACCELERATE_DECELERATE;
import static com.android.app.animation.Interpolators.EMPHASIZED_DECELERATE;
import static com.android.launcher3.folder.ClippedFolderIconLayoutRule.ICON_OVERLAP_FACTOR;
import static com.android.launcher3.icons.GraphicsUtils.setColorAlphaBound;
import static com.android.launcher3.icons.IconNormalizer.ICON_VISIBLE_AREA_FACTOR;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Region;
import android.graphics.Shader;
import android.util.Property;
import android.view.View;
import android.view.animation.Interpolator;

import androidx.annotation.VisibleForTesting;

import com.android.launcher3.CellLayout;
import com.android.launcher3.DeviceProfile;
import com.android.launcher3.Flags;
import com.android.launcher3.R;
import com.android.launcher3.celllayout.DelegatedCellDrawing;
import com.android.launcher3.graphics.PathWrapper;
import com.android.launcher3.graphics.ShapeDelegate;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.util.Themes;
import com.android.launcher3.views.ActivityContext;
import app.lawnchair.preferences2.PreferenceCacheExtensionsKt;

import app.lawnchair.preferences2.PreferenceManager2;
import app.lawnchair.theme.color.ColorOption;
import app.lawnchair.theme.color.tokens.ColorTokens;
import app.lawnchair.glass.LiquidGlassDrawable;
import app.lawnchair.glass.LiquidGlassStyleHelper;
import app.lawnchair.preferences.PreferenceManager;
import app.lawnchair.util.FolderStyleResolver;

/**
 * This object represents a FolderIcon preview background. It stores drawing /
 * measurement
 * information, handles drawing, and animation (accept state <--> rest state).
 */
public class PreviewBackground extends DelegatedCellDrawing {

    private static final boolean DRAW_SHADOW = false;
    private static final boolean DRAW_STROKE = false;

    @VisibleForTesting
    protected static final int CONSUMPTION_ANIMATION_DURATION = 100;

    @VisibleForTesting
    protected static final float HOVER_SCALE = 1.1f;
    @VisibleForTesting
    protected static final int HOVER_ANIMATION_DURATION = 300;

    private final Context mContext;
    private final PorterDuffXfermode mShadowPorterDuffXfermode
            = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);
    private RadialGradient mShadowShader = null;

    private final Matrix mShaderMatrix = new Matrix();
    private final PathWrapper mPath = new PathWrapper();

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    float mScale = 1f;
    private int mBgColor;
    private int mStrokeColor;
    private int mDotColor;
    private float mStrokeWidth;
    private int mStrokeAlpha = MAX_BG_OPACITY;
    private int mShadowAlpha = 255;
    private View mInvalidateDelegate;

    private float mRectCornerPx;
    int previewSize;
    // Large folders: preview background can span multiple cells, so width/height are
    // tracked separately. For a regular 1x1 folder both equal previewSize.
    int previewWidth;
    int previewHeight;
    int basePreviewOffsetX;
    int basePreviewOffsetY;

    private CellLayout mDrawingDelegate;

    // Glass folder frame (POCO borrow): liquid-glass ring around the closed-folder
    // preview. Cached drawable rebuilt in setup(); null while the feature is off,
    // in which case drawing is exactly the historical path.
    private LiquidGlassDrawable mGlassFrameDrawable;
    // Per-folder color/shape (POCO borrow): null for temporary previews (folder
    // creation, leave-behind), which always use the global style.
    private FolderInfo mFolderInfo;
    private float mGlassFrameWidthPx;
    private final Rect mGlassFrameBounds = new Rect();

    // When the PreviewBackground is drawn under an icon (for creating a folder) the
    // border
    // should not occlude the icon
    public boolean isClipping = true;

    // Drawing / animation configurations
    @VisibleForTesting
    protected static final float ACCEPT_SCALE_FACTOR = 1.20f;

    // Expressed on a scale from 0 to 255.
    private static final int BG_OPACITY = 255;
    private static final int MAX_BG_OPACITY = 255;
    private static final int SHADOW_OPACITY = 40;

    @VisibleForTesting
    protected ValueAnimator mScaleAnimator;
    private ObjectAnimator mStrokeAlphaAnimator;
    private ObjectAnimator mShadowAnimator;

    @VisibleForTesting
    protected boolean mIsAccepting;
    @VisibleForTesting
    protected boolean mIsHovered;
    @VisibleForTesting
    protected boolean mIsHoveredOrAnimating;

    private static final Property<PreviewBackground, Integer> STROKE_ALPHA = new Property<PreviewBackground, Integer>(
            Integer.class, "strokeAlpha") {
        @Override
        public Integer get(PreviewBackground previewBackground) {
            return previewBackground.mStrokeAlpha;
        }

        @Override
        public void set(PreviewBackground previewBackground, Integer alpha) {
            previewBackground.mStrokeAlpha = alpha;
            previewBackground.invalidate();
        }
    };

    private static final Property<PreviewBackground, Integer> SHADOW_ALPHA = new Property<PreviewBackground, Integer>(
            Integer.class, "shadowAlpha") {
        @Override
        public Integer get(PreviewBackground previewBackground) {
            return previewBackground.mShadowAlpha;
        }

        @Override
        public void set(PreviewBackground previewBackground, Integer alpha) {
            previewBackground.mShadowAlpha = alpha;
            previewBackground.invalidate();
        }
    };

    public PreviewBackground(Context context) {
        mContext = context;
    }

    /**
     * Draws folder background under cell layout
     */
    @Override
    public void drawUnderItem(Canvas canvas) {
        drawBackground(canvas);
        if (!isClipping) {
            drawBackgroundStroke(canvas);
        }
    }

    /**
     * Draws folder background on cell layout
     */
    @Override
    public void drawOverItem(Canvas canvas) {
        if (isClipping) {
            drawBackgroundStroke(canvas);
        }
    }

    public void setup(Context context, ActivityContext activity, View invalidateDelegate,
            int availableSpaceX, int topPadding) {
        setup(context, activity, invalidateDelegate, availableSpaceX, 0, topPadding, 1, 1);
    }

    /**
     * Span-aware setup for large folders. With span 1x1 this is exactly the historical
     * behaviour; with a larger span the background fills the spanned cells (minus the
     * same per-cell inset a 1x1 folder has), leaving {@code availableSpaceY} for the
     * preview area above the label.
     */
    public void setup(Context context, ActivityContext activity, View invalidateDelegate,
            int availableSpaceX, int availableSpaceY, int topPadding, int spanX, int spanY) {
        mInvalidateDelegate = invalidateDelegate;
        mFolderInfo = invalidateDelegate instanceof FolderIcon
                ? ((FolderIcon) invalidateDelegate).mInfo : null;

        PreferenceManager2 preferenceManager2 = PreferenceManager2.INSTANCE.get(context);

        TypedArray ta = context.getTheme().obtainStyledAttributes(R.styleable.FolderIconPreview);
        ColorOption dotColorOption = PreferenceCacheExtensionsKt.firstCached(preferenceManager2.getNotificationDotColor());
        mDotColor = dotColorOption.getColorPreferenceEntry().getLightColor().invoke(context);
        mStrokeColor = ColorTokens.FolderIconBorderColor.resolveColor(context);
        mBgColor = FolderStyleResolver.resolvePreviewColor(context, mFolderInfo);
        ta.recycle();

        DeviceProfile grid = activity.getDeviceProfile();
        // Lawnchair: Find the correct icon size depending on which parent owned them
        if (invalidateDelegate instanceof FolderIcon && ((FolderIcon) invalidateDelegate).isInAppDrawer()) {
            int allAppsIconSize = grid.getAllAppsProfile().getIconSizePx();
            previewSize = Math.round(allAppsIconSize * ICON_VISIBLE_AREA_FACTOR);
            previewWidth = previewSize;
            previewHeight = previewSize;
            basePreviewOffsetX = (availableSpaceX - previewSize) / 2;
            basePreviewOffsetY = topPadding + (allAppsIconSize - previewSize) / 2;
        } else if (spanX > 1 || spanY > 1) {
            // Large folder: keep the same inset a 1x1 folder has inside its cell, on
            // every side of the spanned area.
            int cellWidth = availableSpaceX / Math.max(1, spanX);
            int insetX = Math.max(0, (cellWidth - grid.folderIconSizePx) / 2);
            previewWidth = Math.max(grid.folderIconSizePx, availableSpaceX - 2 * insetX);
            basePreviewOffsetX = (availableSpaceX - previewWidth) / 2;

            int previewAreaY = availableSpaceY > 0 ? availableSpaceY : previewWidth;
            int cellHeight = previewAreaY / Math.max(1, spanY);
            int insetY = Math.max(0, (cellHeight - grid.folderIconSizePx) / 2);
            previewHeight = Math.max(grid.folderIconSizePx, previewAreaY - 2 * insetY);
            basePreviewOffsetY = topPadding + (previewAreaY - previewHeight) / 2;

            previewSize = previewWidth;
        } else {
            previewSize = grid.folderIconSizePx;
            previewWidth = previewSize;
            previewHeight = previewSize;

            basePreviewOffsetX = (availableSpaceX - previewSize) / 2;
            basePreviewOffsetY = topPadding + grid.folderIconOffsetYPx;
        }

        // Stroke width is 1dp
        mStrokeWidth = context.getResources().getDisplayMetrics().density;

        rebuildGlassFrame(context);

        if (DRAW_SHADOW) {
            float radius = getScaledRadius();
            float shadowRadius = radius + mStrokeWidth;
            int shadowColor = Color.argb(SHADOW_OPACITY, 0, 0, 0);
            mShadowShader = new RadialGradient(0, 0, 1,
                    new int[] { shadowColor, Color.TRANSPARENT },
                    new float[] { radius / shadowRadius, 1 },
                    Shader.TileMode.CLAMP);
        }

        invalidate();
    }

    /**
     * Glass frame: read prefs and cache the drawable (frosted alpha, no real blur,
     * same as the open-folder liquid glass). Corner radius is set per draw because
     * the accept/hover scale animation changes the preview size. The frame shows
     * when enabled globally or for this folder alone (itemStyle glass bit); theme,
     * width and opacity always come from the global glass-frame prefs.
     */
    private void rebuildGlassFrame(Context context) {
        PreferenceManager glassPrefs = PreferenceManager.getInstance(context);
        mRectCornerPx = glassPrefs.getFolderCornerRadiusDp().get()
                * context.getResources().getDisplayMetrics().density;
        if (glassPrefs.getFolderGlassFrameEnabled().get()
                || FolderStyleResolver.hasGlassFrame(context, mFolderInfo)) {
            float density = context.getResources().getDisplayMetrics().density;
            mGlassFrameWidthPx = Math.max(1f,
                    Math.min(8, Math.max(1, glassPrefs.getFolderGlassFrameWidthDp().get()))
                            * density);
            float opacity = Math.min(100,
                    Math.max(20, glassPrefs.getFolderGlassFrameOpacity().get())) / 100f;
            mGlassFrameDrawable = LiquidGlassStyleHelper.createDrawableWithTheme(
                    context, getRadius(), mBgColor, opacity,
                    glassPrefs.getFolderGlassFrameTheme().get());
        } else {
            mGlassFrameDrawable = null;
            mGlassFrameWidthPx = 0f;
        }
    }

    /**
     * Re-resolves per-folder color/shape/glass after the user edits them from the
     * long-press menu, without waiting for a size change to re-run setup().
     */
    public void applyFolderStyle(FolderInfo info) {
        mFolderInfo = info;
        mBgColor = FolderStyleResolver.resolvePreviewColor(mContext, mFolderInfo);
        rebuildGlassFrame(mContext);
        invalidate();
    }

    void getBounds(Rect outBounds) {
        int top = basePreviewOffsetY;
        int left = basePreviewOffsetX;
        int right = left + previewWidth;
        int bottom = top + previewHeight;
        outBounds.set(left, top, right, bottom);
    }

    public int getRadius() {
        return Math.min(previewWidth, previewHeight) / 2;
    }

    private float rectCorner() {
        return Math.min(getScaledRadius(), mRectCornerPx * mScale);
    }

    boolean isRectangular() {
        return previewWidth != previewHeight;
    }

    private float scaledWidth() {
        return previewWidth * mScale;
    }

    private float scaledHeight() {
        return previewHeight * mScale;
    }

    int getScaledRadius() {
        return (int) (mScale * getRadius());
    }

    int getOffsetX() {
        if (isRectangular()) {
            return Math.round(basePreviewOffsetX - (scaledWidth() - previewWidth) / 2f);
        }
        return basePreviewOffsetX - (getScaledRadius() - getRadius());
    }

    int getOffsetY() {
        if (isRectangular()) {
            return Math.round(basePreviewOffsetY - (scaledHeight() - previewHeight) / 2f);
        }
        return basePreviewOffsetY - (getScaledRadius() - getRadius());
    }

    /**
     * Returns the progress of the scale animation to accept state, where 0 means
     * the scale is at
     * 1f and 1 means the scale is at ACCEPT_SCALE_FACTOR. Returns 0 when scaled due
     * to hover.
     */
    float getAcceptScaleProgress() {
        return mIsHoveredOrAnimating ? 0 : (mScale - 1f) / (ACCEPT_SCALE_FACTOR - 1f);
    }

    void invalidate() {
        if (mInvalidateDelegate != null) {
            mInvalidateDelegate.invalidate();
        }

        if (mDrawingDelegate != null) {
            mDrawingDelegate.invalidate();
        }
    }

    void setInvalidateDelegate(View invalidateDelegate) {
        mInvalidateDelegate = invalidateDelegate;
        invalidate();
    }

    public int getBgColor() {
        return mBgColor;
    }

    public int getDotColor() {
        return mDotColor;
    }

    public void drawBackground(Canvas canvas) {
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(getBgColor());

        if (mGlassFrameDrawable != null) {
            drawGlassFrame(canvas);
        } else if (isRectangular()) {
            float corner = rectCorner();
            canvas.drawRoundRect(getOffsetX(), getOffsetY(),
                    getOffsetX() + scaledWidth(), getOffsetY() + scaledHeight(),
                    corner, corner, mPaint);
        } else {
            getShape().drawShape(canvas, getOffsetX(), getOffsetY(), getScaledRadius(), mPaint);
        }
        drawShadow(canvas);
    }

    /**
     * Glass frame: liquid-glass surface over the whole preview bounds, then the
     * normal folder fill inset by the frame width, leaving a glass ring visible
     * around the mini icons. The frame stays inside the preview bounds so large
     * folders never overlap neighbouring cells.
     */
    private void drawGlassFrame(Canvas canvas) {
        float frame = Math.min(mGlassFrameWidthPx, getScaledRadius() * 0.45f);
        float corner = isRectangular() ? rectCorner() : getScaledRadius();
        mGlassFrameBounds.set(getOffsetX(), getOffsetY(),
                getOffsetX() + Math.round(scaledWidth()),
                getOffsetY() + Math.round(scaledHeight()));
        mGlassFrameDrawable.setCornerRadius(corner);
        mGlassFrameDrawable.setBounds(mGlassFrameBounds);
        mGlassFrameDrawable.draw(canvas);

        if (isRectangular()) {
            float innerCorner = Math.max(0f, corner - frame);
            canvas.drawRoundRect(getOffsetX() + frame, getOffsetY() + frame,
                    getOffsetX() + scaledWidth() - frame,
                    getOffsetY() + scaledHeight() - frame,
                    innerCorner, innerCorner, mPaint);
        } else {
            getShape().drawShape(canvas, getOffsetX() + frame, getOffsetY() + frame,
                    Math.max(1f, getScaledRadius() - frame), mPaint);
        }
    }

    private ShapeDelegate getShape() {
        return FolderStyleResolver.resolveShapeDelegate(mContext, mFolderInfo);
    }

    public void drawShadow(Canvas canvas) {
        if (!DRAW_SHADOW) {
            return;
        }
        if (mShadowShader == null) {
            return;
        }

        float radius = getScaledRadius();
        float shadowRadius = radius + mStrokeWidth;
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(Color.BLACK);
        int offsetX = getOffsetX();
        int offsetY = getOffsetY();
        final int saveCount;
        if (canvas.isHardwareAccelerated()) {
            saveCount = canvas.saveLayer(offsetX - mStrokeWidth, offsetY,
                    offsetX + radius + shadowRadius, offsetY + shadowRadius + shadowRadius, null);

        } else {
            saveCount = canvas.save();
            canvas.clipPath(getClipPath().getPath(), Region.Op.DIFFERENCE);
        }

        mShaderMatrix.setScale(shadowRadius, shadowRadius);
        mShaderMatrix.postTranslate(radius + offsetX, shadowRadius + offsetY);
        mShadowShader.setLocalMatrix(mShaderMatrix);
        mPaint.setAlpha(mShadowAlpha);
        mPaint.setShader(mShadowShader);
        canvas.drawPaint(mPaint);
        mPaint.setAlpha(255);
        mPaint.setShader(null);
        if (canvas.isHardwareAccelerated()) {
            mPaint.setXfermode(mShadowPorterDuffXfermode);
            getShape().drawShape(canvas, offsetX, offsetY, radius, mPaint);
            mPaint.setXfermode(null);
        }

        canvas.restoreToCount(saveCount);
    }

    public void fadeInBackgroundShadow() {
        if (!DRAW_SHADOW) {
            return;
        }
        if (mShadowAnimator != null) {
            mShadowAnimator.cancel();
        }
        mShadowAnimator = ObjectAnimator
                .ofInt(this, SHADOW_ALPHA, 0, 255)
                .setDuration(100);
        mShadowAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mShadowAnimator = null;
            }
        });
        mShadowAnimator.start();
    }

    public void animateBackgroundStroke() {
        if (!DRAW_STROKE) {
            return;
        }

        if (mStrokeAlphaAnimator != null) {
            mStrokeAlphaAnimator.cancel();
        }
        mStrokeAlphaAnimator = ObjectAnimator
                .ofInt(this, STROKE_ALPHA, MAX_BG_OPACITY / 2, MAX_BG_OPACITY)
                .setDuration(100);
        mStrokeAlphaAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mStrokeAlphaAnimator = null;
            }
        });
        mStrokeAlphaAnimator.start();
    }

    public void drawBackgroundStroke(Canvas canvas) {
        if (!DRAW_STROKE) {
            return;
        }
        mPaint.setColor(setColorAlphaBound(mStrokeColor, mStrokeAlpha));
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(mStrokeWidth);

        float inset = 1f;
        if (isRectangular()) {
            float corner = Math.max(0, rectCorner() - inset);
            canvas.drawRoundRect(getOffsetX() + inset, getOffsetY() + inset,
                    getOffsetX() + scaledWidth() - inset,
                    getOffsetY() + scaledHeight() - inset, corner, corner, mPaint);
        } else {
            getShape().drawShape(canvas,
                    getOffsetX() + inset, getOffsetY() + inset, getScaledRadius() - inset, mPaint);
        }
    }

    /**
     * Draws the leave-behind circle on the given canvas and in the given color.
     */
    public void drawLeaveBehind(Canvas canvas, int color) {
        float originalScale = mScale;
        mScale = 0.5f;

        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(color);
        if (isRectangular()) {
            float corner = rectCorner();
            canvas.drawRoundRect(getOffsetX(), getOffsetY(),
                    getOffsetX() + scaledWidth(), getOffsetY() + scaledHeight(),
                    corner, corner, mPaint);
        } else {
            getShape().drawShape(canvas, getOffsetX(), getOffsetY(), getScaledRadius(), mPaint);
        }

        mScale = originalScale;
    }

    public PathWrapper getClipPath() {
        mPath.reset();
        if (isRectangular()) {
            float corner = rectCorner();
            mPath.getPath().addRoundRect(getOffsetX(), getOffsetY(),
                    getOffsetX() + scaledWidth(), getOffsetY() + scaledHeight(),
                    corner, corner, android.graphics.Path.Direction.CW);
            mPath.setBounds(getOffsetX(), getOffsetY(),
                    getOffsetX() + scaledWidth(), getOffsetY() + scaledHeight());
            mPath.setCornerRadius(corner);
            return mPath;
        }
        float radius = getScaledRadius();
        if (!Flags.enableLauncherIconShapes()) {
            radius = radius * ICON_OVERLAP_FACTOR;
        }
        // Find the difference in radius so that the clip path remains centered.
        float radiusDifference = radius - getRadius();
        float offsetX = basePreviewOffsetX - radiusDifference;
        float offsetY = basePreviewOffsetY - radiusDifference;
        getShape().addToPath(mPath, offsetX, offsetY, radius);
        return mPath;
    }

    private void delegateDrawing(CellLayout delegate, int cellX, int cellY) {
        if (mDrawingDelegate != delegate) {
            delegate.addDelegatedCellDrawing(this);
        }

        mDrawingDelegate = delegate;
        mDelegateCellX = cellX;
        mDelegateCellY = cellY;

        invalidate();
    }

    private void clearDrawingDelegate() {
        if (mDrawingDelegate != null) {
            mDrawingDelegate.removeDelegatedCellDrawing(this);
        }

        mDrawingDelegate = null;
        isClipping = false;
        invalidate();
    }

    boolean drawingDelegated() {
        return mDrawingDelegate != null;
    }

    protected void animateScale(boolean isAccepting, boolean isHovered) {
        if (mScaleAnimator != null) {
            mScaleAnimator.cancel();
        }

        final float startScale = mScale;
        final float endScale = isAccepting ? ACCEPT_SCALE_FACTOR : (isHovered ? HOVER_SCALE : 1f);
        Interpolator interpolator = isAccepting != mIsAccepting ? ACCELERATE_DECELERATE : EMPHASIZED_DECELERATE;
        int duration = isAccepting != mIsAccepting ? CONSUMPTION_ANIMATION_DURATION
                : HOVER_ANIMATION_DURATION;
        mIsAccepting = isAccepting;
        mIsHovered = isHovered;
        if (startScale == endScale) {
            if (!mIsAccepting) {
                clearDrawingDelegate();
            }
            mIsHoveredOrAnimating = mIsHovered;
            return;
        }

        mScaleAnimator = ValueAnimator.ofFloat(0f, 1.0f);
        mScaleAnimator.addUpdateListener(animation -> {
            float prog = animation.getAnimatedFraction();
            mScale = prog * endScale + (1 - prog) * startScale;
            invalidate();
        });
        mScaleAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animation) {
                if (mIsHovered) {
                    mIsHoveredOrAnimating = true;
                }
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!mIsAccepting) {
                    clearDrawingDelegate();
                }
                mIsHoveredOrAnimating = mIsHovered;
                mScaleAnimator = null;
            }
        });
        mScaleAnimator.setInterpolator(interpolator);
        mScaleAnimator.setDuration(duration);
        mScaleAnimator.start();
    }

    public void animateToAccept(CellLayout cl, int cellX, int cellY) {
        delegateDrawing(cl, cellX, cellY);
        animateScale(/* isAccepting= */ true, mIsHovered);
    }

    public void animateToRest() {
        animateScale(/* isAccepting= */ false, mIsHovered);
    }

    public float getStrokeWidth() {
        return mStrokeWidth;
    }

    protected void setHovered(boolean hovered) {
        animateScale(mIsAccepting, /* isHovered= */ hovered);
    }
}
