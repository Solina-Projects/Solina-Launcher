/*
 * Copyright (C) 2008 The Android Open Source Project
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
 *
 * Modifications copyright 2025 Lawnchair
 */

package com.android.launcher3.folder;

import static com.android.launcher3.Flags.enableCursorHoverStates;
import static com.android.launcher3.folder.ClippedFolderIconLayoutRule.ICON_OVERLAP_FACTOR;
import static com.android.launcher3.folder.ClippedFolderIconLayoutRule.MAX_NUM_ITEMS_IN_PREVIEW;
import static com.android.launcher3.folder.FolderGridOrganizer.createFolderGridOrganizer;
import static com.android.launcher3.folder.PreviewItemManager.INITIAL_ITEM_ANIMATION_DURATION;
import static com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_FOLDER_AUTO_LABELED;
import static com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_FOLDER_AUTO_LABELING_SKIPPED_EMPTY_PRIMARY;
import static com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_FOLDER_AUTO_LABELING_SKIPPED_EMPTY_SUGGESTIONS;
import static com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_FOLDER_OPEN;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.AttributeSet;
import android.util.Log;
import android.util.Property;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewDebug;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import app.lawnchair.preferences.PreferenceManager;
import app.lawnchair.preferences2.PreferenceCacheExtensionsKt;
import app.lawnchair.preferences2.PreferenceManager2;
import app.lawnchair.util.FolderStyleResolver;

import com.android.app.animation.Interpolators;
import com.android.launcher3.Alarm;
import com.android.launcher3.BubbleTextView;
import com.android.launcher3.CellLayout;
import com.android.launcher3.CheckLongPressHelper;
import com.android.launcher3.DeviceProfile;
import com.android.launcher3.DropTarget.DragObject;
import com.android.launcher3.LauncherState;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherSettings;
import com.android.launcher3.OnAlarmListener;
import com.android.launcher3.R;
import com.android.launcher3.Reorderable;
import com.android.launcher3.Utilities;
import com.android.launcher3.Workspace;
import com.android.launcher3.allapps.ActivityAllAppsContainerView;
import com.android.launcher3.celllayout.CellLayoutLayoutParams;
import com.android.launcher3.dot.FolderDotInfo;
import com.android.launcher3.dragndrop.BaseItemDragListener;
import com.android.launcher3.dragndrop.DragLayer;
import com.android.launcher3.dragndrop.DragView;
import com.android.launcher3.dragndrop.DraggableView;
import com.android.launcher3.icons.DotRenderer;
import com.android.launcher3.logger.LauncherAtom.FromState;
import com.android.launcher3.logger.LauncherAtom.ToState;
import com.android.launcher3.logging.InstanceId;
import com.android.launcher3.logging.StatsLogManager;
import com.android.launcher3.model.data.AppPairInfo;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.FolderInfo.LabelState;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemFactory;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.util.MultiTranslateDelegate;
import com.android.launcher3.util.Thunk;
import com.android.launcher3.views.ActivityContext;
import com.android.launcher3.views.FloatingIconViewCompanion;
import com.android.launcher3.views.OptionsPopupView;
import com.android.launcher3.widget.PendingAddShortcutInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import app.lawnchair.util.SolinaFolderPrefsKt;

/**
 * An icon that can appear on in the workspace representing an {@link Folder}.
 */
public class FolderIcon extends FrameLayout implements FloatingIconViewCompanion,
        DraggableView, Reorderable {

    private final MultiTranslateDelegate mTranslateDelegate = new MultiTranslateDelegate(this);
    @Thunk ActivityContext mActivity;
    @Thunk Folder mFolder;
    public FolderInfo mInfo;

    private CheckLongPressHelper mLongPressHelper;

    static final int DROP_IN_ANIMATION_DURATION = 400;

    // Solina: swipe up to open a folder — minimum upward travel and maximum
    // gesture duration. A slower or shorter movement stays a tap or a drag.
    private static final float SWIPE_TO_OPEN_MIN_DISTANCE_DP = 48f;
    private static final long SWIPE_TO_OPEN_MAX_DURATION_MS = 600;

    // Flag whether the folder should open itself when an item is dragged over is enabled.
    public static final boolean SPRING_LOADING_ENABLED = true;

    // Delay when drag enters until the folder opens, in miliseconds.
    private static final int ON_OPEN_DELAY = 800;

    @Thunk BubbleTextView mFolderName;

    PreviewBackground mBackground = new PreviewBackground(getContext());
    private boolean mBackgroundIsVisible = true;

    FolderGridOrganizer mPreviewVerifier;
    ClippedFolderIconLayoutRule mPreviewLayoutRule;
    private PreviewItemManager mPreviewItemManager;
    private PreviewItemDrawingParams mTmpParams = new PreviewItemDrawingParams(0, 0, 0);
    private List<ItemInfo> mCurrentPreviewItems = new ArrayList<>();

    boolean mAnimating = false;

    private Alarm mOpenAlarm = new Alarm(Looper.getMainLooper());

    private boolean mForceHideDot;
    @ViewDebug.ExportedProperty(category = "launcher", deepExport = true)
    private final FolderDotInfo mDotInfo = new FolderDotInfo();
    private DotRenderer mDotRenderer;
    @ViewDebug.ExportedProperty(category = "launcher", deepExport = true)
    private DotRenderer.DrawParams mDotParams;
    private float mDotScale;
    private Animator mDotScaleAnim;

    private Rect mTouchArea = new Rect();

    // Large folders (POCO borrow): last touch-down, for direct-launch preview taps.
    private float mLastTouchDownX;
    private float mLastTouchDownY;
    private long mLastTouchDownTime;
    private int mLabelReservePx;
    private Paint mOverflowPaint;
    private Paint mOverflowTextPaint;

    private float mScaleForReorderBounce = 1f;

    // Solina: swipe up on a folder icon opens it. Tracks the gesture start so a quick
    // upward swipe can be told apart from a tap (which opens via the click listener)
    // and from a long-press drag.
    private float mSwipeDownX;
    private float mSwipeDownY;
    private long mSwipeDownTime;

    private static final Property<FolderIcon, Float> DOT_SCALE_PROPERTY
            = new Property<FolderIcon, Float>(Float.TYPE, "dotScale") {
        @Override
        public Float get(FolderIcon folderIcon) {
            return folderIcon.mDotScale;
        }

        @Override
        public void set(FolderIcon folderIcon, Float value) {
            folderIcon.mDotScale = value;
            folderIcon.invalidate();
        }
    };

    public FolderIcon(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public FolderIcon(Context context) {
        super(context);
        init();
    }

    private void init() {
        mLongPressHelper = new CheckLongPressHelper(this);
        mPreviewLayoutRule = new ClippedFolderIconLayoutRule();
        mPreviewItemManager = new PreviewItemManager(this);
        mDotParams = new DotRenderer.DrawParams();
    }

    public static <T extends Context & ActivityContext> FolderIcon inflateFolderAndIcon(int resId,
            T activityContext, ViewGroup group, FolderInfo folderInfo) {
        Folder folder = Folder.fromXml(activityContext);

        FolderIcon icon = inflateIcon(resId, activityContext, group, folderInfo);
        folder.setFolderIcon(icon);
        folder.bind(folderInfo);

        icon.setFolder(folder);
        return icon;
    }

    /**
     * Builds a FolderIcon to be added to the activity.
     * This method doesn't add any listeners to the FolderInfo, and hence any changes to the info
     * will not be reflected in the folder.
     */
    public static FolderIcon inflateIcon(int resId, ActivityContext activity,
            @Nullable ViewGroup group, FolderInfo folderInfo) {
        @SuppressWarnings("all") // suppress dead code warning
        final boolean error = INITIAL_ITEM_ANIMATION_DURATION >= DROP_IN_ANIMATION_DURATION;
        if (error) {
            throw new IllegalStateException("DROP_IN_ANIMATION_DURATION must be greater than " +
                    "INITIAL_ITEM_ANIMATION_DURATION, as sequencing of adding first two items " +
                    "is dependent on this");
        }

        DeviceProfile grid = activity.getDeviceProfile();
        LayoutInflater inflater = (group != null)
                ? LayoutInflater.from(group.getContext())
                : activity.getLayoutInflater();
        FolderIcon icon = (FolderIcon) inflater.inflate(resId, group, false);

        icon.setClipToPadding(false);
        icon.mFolderName = icon.findViewById(R.id.folder_icon_name);
        icon.mFolderName.setText(folderInfo.title);
        icon.mFolderName.applyLabel(folderInfo);
        icon.mFolderName.setCompoundDrawablePadding(0);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) icon.mFolderName.getLayoutParams();
        if (folderInfo.container == ItemInfo.NO_ID) {
            lp.topMargin = grid.getAllAppsProfile().getIconSizePx() + grid.getAllAppsProfile().getIconDrawablePaddingPx();
            icon.mBackground = new PreviewBackground(activity.getDragLayer().getContext());
        } else if (folderInfo.spanX > 1 || folderInfo.spanY > 1) {
            // Large folder: label is pinned to the bottom in onMeasure.
            lp.topMargin = 0;
        } else {
            lp.topMargin = grid.iconSizePx + grid.iconDrawablePaddingPx;
        }

        icon.setTag(folderInfo);
        icon.setOnClickListener(activity.getItemOnClickListener());
        icon.mInfo = folderInfo;
        icon.mActivity = activity;
        icon.mDotRenderer = grid.mDotRendererWorkSpace;

        icon.setContentDescription(icon.getAccessiblityTitle(folderInfo.title));
        icon.updateDotInfo();

        icon.setAccessibilityDelegate(activity.getAccessibilityDelegate());

        icon.mPreviewVerifier = createFolderGridOrganizer(activity.getDeviceProfile());
        icon.mPreviewVerifier.setFolderInfo(folderInfo);
        icon.updatePreviewItems(false);

        return icon;
    }

    public void animateBgShadowAndStroke() {
        mBackground.fadeInBackgroundShadow();
        mBackground.animateBackgroundStroke();
    }

    public BubbleTextView getFolderName() {
        return mFolderName;
    }

    public void getPreviewBounds(Rect outBounds) {
        mPreviewItemManager.recomputePreviewDrawingParams();
        mBackground.getBounds(outBounds);
        if (!isLargeFolder()) {
            // The preview items go outside of the bounds of the background.
            Utilities.scaleRectAboutCenter(outBounds, ICON_OVERLAP_FACTOR);
        }
    }

    /** True when this folder occupies more than one workspace cell. */
    public boolean isLargeFolder() {
        return mInfo != null && mInfo.container == LauncherSettings.Favorites.CONTAINER_DESKTOP
                && (mInfo.spanX > 1 || mInfo.spanY > 1);
    }

    public int getFolderSpanX() {
        if (mInfo == null
                || mInfo.container != LauncherSettings.Favorites.CONTAINER_DESKTOP) {
            return 1;
        }
        return Math.max(1, Math.min(4, mInfo.spanX));
    }

    public int getFolderSpanY() {
        if (mInfo == null
                || mInfo.container != LauncherSettings.Favorites.CONTAINER_DESKTOP) {
            return 1;
        }
        return Math.max(1, Math.min(3, mInfo.spanY));
    }

    /** Preview slots: 4 for 1x1, (spanX+1)x(spanY+1) for a large folder. */
    public int getMaxPreviewItems() {
        if (!isLargeFolder()) {
            return MAX_NUM_ITEMS_IN_PREVIEW;
        }
        return (getFolderSpanX() + 1) * (getFolderSpanY() + 1);
    }

    private boolean hasPreviewOverflow() {
        return isLargeFolder() && mInfo.getContents().size() > getMaxPreviewItems();
    }

    int getLabelReservePx() {
        return isLargeFolder() ? mLabelReservePx : 0;
    }

    public float getBackgroundStrokeWidth() {
        return mBackground.getStrokeWidth();
    }

    public Folder getFolder() {
        return mFolder;
    }

    private void setFolder(Folder folder) {
        mFolder = folder;
    }

    private boolean willAcceptItem(ItemInfo item) {
        // Solina: nesting rules (depth, no cycles) live in FolderInfo; dropping a
        // folder into a folder also needs the nesting switch to be on.
        if (!mInfo.canAcceptItem(item) || mFolder.isOpen()) {
            return false;
        }
        return !(item instanceof FolderInfo
                && !SolinaFolderPrefsKt.isSolinaFolderNestingEnabled(getContext()));
    }

    public boolean acceptDrop(ItemInfo dragInfo) {
        return !mFolder.isDestroyed() && willAcceptItem(dragInfo);
    }

    public void onDragEnter(ItemInfo dragInfo) {
        if (mFolder.isDestroyed() || !willAcceptItem(dragInfo)) return;
        CellLayoutLayoutParams lp = (CellLayoutLayoutParams) getLayoutParams();
        CellLayout cl = (CellLayout) getParent().getParent();

        mBackground.animateToAccept(cl, lp.getCellX(), lp.getCellY());
        mOpenAlarm.setOnAlarmListener(mOnOpenListener);
        if (SPRING_LOADING_ENABLED &&
                ((dragInfo instanceof WorkspaceItemFactory)
                        || (dragInfo instanceof PendingAddShortcutInfo)
                        || Folder.willAccept(dragInfo))) {
            mOpenAlarm.setAlarm(ON_OPEN_DELAY);
        }
    }

    OnAlarmListener mOnOpenListener = new OnAlarmListener() {
        public void onAlarm(Alarm alarm) {
            mFolder.beginExternalDrag();
        }
    };

    public Drawable prepareCreateAnimation(final View destView) {
        return mPreviewItemManager.prepareCreateAnimation(destView);
    }

    public void performCreateAnimation(final ItemInfo destInfo, final View destView,
            final ItemInfo srcInfo, final DragObject d, Rect dstRect,
            float scaleRelativeToDragLayer) {
        prepareCreateAnimation(destView);
        getFolder().addFolderContent(destInfo);
        // This will animate the first item from it's position as an icon into its
        // position as the first item in the preview
        mPreviewItemManager.createFirstItemAnimation(false /* reverse */, null)
                .start();

        // This will animate the dragView (srcView) into the new folder
        onDrop(srcInfo, d, dstRect, scaleRelativeToDragLayer, 1,
                false /* itemReturnedOnFailedDrop */);
    }

    public void performDestroyAnimation(Runnable onCompleteRunnable) {
        // This will animate the final item in the preview to be full size.
        mPreviewItemManager.createFirstItemAnimation(true /* reverse */, onCompleteRunnable)
                .start();
    }

    public void onDragExit() {
        mBackground.animateToRest();
        mOpenAlarm.cancelAlarm();
    }

    private void onDrop(final ItemInfo item, DragObject d, Rect finalRect,
            float scaleRelativeToDragLayer, int index, boolean itemReturnedOnFailedDrop) {
        item.cellX = -1;
        item.cellY = -1;
        DragView animateView = d.dragView;
        // Typically, the animateView corresponds to the DragView; however, if this is being done
        // after a configuration activity (ie. for a Shortcut being dragged from AllApps) we
        // will not have a view to animate
        if (animateView != null && mActivity instanceof Launcher) {
            final Launcher launcher = (Launcher) mActivity;
            DragLayer dragLayer = launcher.getDragLayer();
            Rect to = finalRect;
            if (to == null && !isInAppDrawer()) {
                to = new Rect();
                Workspace<?> workspace = launcher.getWorkspace();
                // Set cellLayout and this to it's final state to compute final animation locations
                workspace.setFinalTransitionTransform();
                float scaleX = getScaleX();
                float scaleY = getScaleY();
                setScaleX(1.0f);
                setScaleY(1.0f);
                scaleRelativeToDragLayer = dragLayer.getDescendantRectRelativeToSelf(this, to);
                // Finished computing final animation locations, restore current state
                setScaleX(scaleX);
                setScaleY(scaleY);
                workspace.resetTransitionTransform();
            }

            int numItemsInPreview = Math.min(getMaxPreviewItems(), index + 1);
            boolean itemAdded = false;
            if (itemReturnedOnFailedDrop || index >= getMaxPreviewItems()) {
                List<ItemInfo> oldPreviewItems = new ArrayList<>(mCurrentPreviewItems);
                getFolder().addFolderContent(item, index, false);
                mCurrentPreviewItems.clear();
                mCurrentPreviewItems.addAll(getPreviewItemsOnPage(0));

                if (!oldPreviewItems.equals(mCurrentPreviewItems)) {
                    int newIndex = mCurrentPreviewItems.indexOf(item);
                    if (newIndex >= 0) {
                        // If the item dropped is going to be in the preview, we update the
                        // index here to reflect its position in the preview.
                        index = newIndex;
                    }

                    mPreviewItemManager.hidePreviewItem(index, true);
                    mPreviewItemManager.onDrop(oldPreviewItems, mCurrentPreviewItems, item);
                    itemAdded = true;
                } else {
                    getFolder().removeFolderContent(false, item);
                }
            }

            if (!itemAdded) {
                getFolder().addFolderContent(item, index, true);
            }

            int[] center = new int[2];
            float scale = getLocalCenterForIndex(index, numItemsInPreview, center);
            center[0] = Math.round(scaleRelativeToDragLayer * center[0]);
            center[1] = Math.round(scaleRelativeToDragLayer * center[1]);

            // Lawnchair-TODO: if to is null we skip immediately to place the item. destination can be null (or nowhere)
            if (to != null) {
                to.offset(center[0] - animateView.getMeasuredWidth() / 2,
                        center[1] - animateView.getMeasuredHeight() / 2);

                float finalAlpha = index < getMaxPreviewItems() ? 1f : 0f;

                float finalScale = scale * scaleRelativeToDragLayer;

                // Account for potentially different icon sizes with non-default grid settings
                if (d.dragSource instanceof ActivityAllAppsContainerView) {
                    DeviceProfile grid = mActivity.getDeviceProfile();
                    float containerScale = (1f * grid.iconSizePx
                            / grid.getAllAppsProfile().getIconSizePx());
                    finalScale *= containerScale;
                }

                final int finalIndex = index;
                dragLayer.animateView(animateView, to, finalAlpha,
                        finalScale, finalScale, DROP_IN_ANIMATION_DURATION,
                        Interpolators.DECELERATE_2,
                        () -> {
                            mPreviewItemManager.hidePreviewItem(finalIndex, false);
                            mFolder.showItem(item);
                        },
                        DragLayer.ANIMATION_END_DISAPPEAR, null);

                mFolder.hideItem(item);

                if (!itemAdded) mPreviewItemManager.hidePreviewItem(index, true);
            }
            d.folderNameSuggestionLoader.getSuggestedFolderName(mInfo.getAppContents(),
                    folderNameInfos -> postDelayed(() -> {
                        setLabelSuggestion(folderNameInfos, d.logInstanceId);
                        invalidate();
                    }, DROP_IN_ANIMATION_DURATION));

        } else {
            getFolder().addFolderContent(item);
        }
    }
    
    public boolean isInAppDrawer() {
        return mInfo.container == ItemInfo.NO_ID;
    }

    /**
     * Set the suggested folder name.
     */
    public void setLabelSuggestion(FolderNameInfos nameInfos, InstanceId instanceId) {
        if (!mInfo.getLabelState().equals(LabelState.UNLABELED)) {
            return;
        }
        if (nameInfos == null || !nameInfos.hasSuggestions()) {
            StatsLogManager.newInstance(getContext()).logger()
                    .withInstanceId(instanceId)
                    .withItemInfo(mInfo)
                    .log(LAUNCHER_FOLDER_AUTO_LABELING_SKIPPED_EMPTY_SUGGESTIONS);
            return;
        }
        if (!nameInfos.hasPrimary()) {
            StatsLogManager.newInstance(getContext()).logger()
                    .withInstanceId(instanceId)
                    .withItemInfo(mInfo)
                    .log(LAUNCHER_FOLDER_AUTO_LABELING_SKIPPED_EMPTY_PRIMARY);
            return;
        }
        CharSequence newTitle = nameInfos.getLabels()[0];
        FromState fromState = mInfo.getFromLabelState();

        mInfo.setTitle(newTitle, mActivity.getModelWriter());
        onTitleChanged(mInfo.title);
        mFolder.getFolderName().setText(mInfo.title);

        // Logging for folder creation flow
        StatsLogManager.newInstance(getContext()).logger()
                .withInstanceId(instanceId)
                .withItemInfo(mInfo)
                .withFromState(fromState)
                .withToState(ToState.TO_SUGGESTION0)
                // When LAUNCHER_FOLDER_LABEL_UPDATED event.edit_text does not have delimiter,
                // event is assumed to be folder creation on the server side.
                .withEditText(newTitle.toString())
                .log(LAUNCHER_FOLDER_AUTO_LABELED);
    }


    public void onDrop(DragObject d, boolean itemReturnedOnFailedDrop) {
        ItemInfo item;
        if (d.dragInfo instanceof WorkspaceItemFactory) {
            // Came from all apps -- make a copy
            item = ((WorkspaceItemFactory) d.dragInfo).makeWorkspaceItem(getContext());
        } else if (d.dragSource instanceof BaseItemDragListener){
            // Came from a different window -- make a copy
            if (d.dragInfo instanceof AppPairInfo) {
                // dragged item is app pair
                item = new AppPairInfo((AppPairInfo) d.dragInfo);
            } else {
                // dragged item is WorkspaceItemInfo
                item = new WorkspaceItemInfo((WorkspaceItemInfo) d.dragInfo);
            }
        } else {
            item = d.dragInfo;
        }
        mFolder.notifyDrop();
        onDrop(item, d, null, 1.0f,
                itemReturnedOnFailedDrop ? item.rank : mInfo.getContents().size(),
                itemReturnedOnFailedDrop
        );
    }

    /** Keep the notification dot up to date with the sum of all the content's dots. */
    public void updateDotInfo() {
        boolean hadDot = mDotInfo.hasDot();
        mDotInfo.reset();
        for (ItemInfo si : mInfo.getContents()) {
            if (si instanceof FolderInfo nested) {
                // Solina: a nested folder's dot is the sum of the apps inside it.
                for (ItemInfo child : nested.getAppContents()) {
                    mDotInfo.addDotInfo(mActivity.getDotInfoForItem(child));
                }
            } else {
                mDotInfo.addDotInfo(mActivity.getDotInfoForItem(si));
            }
        }
        boolean isDotted = mDotInfo.hasDot();
        float newDotScale = isDotted ? 1f : 0f;
        // Animate when a dot is first added or when it is removed.
        if ((hadDot ^ isDotted) && isShown()) {
            animateDotScale(newDotScale);
        } else {
            cancelDotScaleAnim();
            mDotScale = newDotScale;
            invalidate();
        }
    }

    public ClippedFolderIconLayoutRule getLayoutRule() {
        return mPreviewLayoutRule;
    }

    @Override
    public void setForceHideDot(boolean forceHideDot) {
        if (mForceHideDot == forceHideDot) {
            return;
        }
        mForceHideDot = forceHideDot;

        if (forceHideDot) {
            invalidate();
        } else if (hasDot()) {
            animateDotScale(0, 1);
        }
    }

    private void cancelDotScaleAnim() {
        if (mDotScaleAnim != null) {
            mDotScaleAnim.cancel();
        }
    }

    public void animateDotScale(float... dotScales) {
        cancelDotScaleAnim();
        mDotScaleAnim = ObjectAnimator.ofFloat(this, DOT_SCALE_PROPERTY, dotScales);
        mDotScaleAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mDotScaleAnim = null;
            }
        });
        mDotScaleAnim.start();
    }

    public boolean hasDot() {
        return mDotInfo != null && mDotInfo.hasDot();
    }

    private float getLocalCenterForIndex(int index, int curNumItems, int[] center) {
        mTmpParams = mPreviewItemManager.computePreviewItemDrawingParams(
                Math.min(getMaxPreviewItems(), index), curNumItems, mTmpParams);

        mTmpParams.transX += mBackground.basePreviewOffsetX;
        mTmpParams.transY += mBackground.basePreviewOffsetY;

        float intrinsicIconSize = mPreviewItemManager.getIntrinsicIconSize();
        float offsetX = mTmpParams.transX + (mTmpParams.scale * intrinsicIconSize) / 2;
        float offsetY = mTmpParams.transY + (mTmpParams.scale * intrinsicIconSize) / 2;

        center[0] = Math.round(offsetX);
        center[1] = Math.round(offsetY);
        return mTmpParams.scale;
    }

    public void setFolderBackground(PreviewBackground bg) {
        mBackground = bg;
        mBackground.setInvalidateDelegate(this);
    }

    @Override
    public void setIconVisible(boolean visible) {
        mBackgroundIsVisible = visible;
        invalidate();
    }

    public boolean getIconVisible() {
        return mBackgroundIsVisible;
    }

    public PreviewBackground getFolderBackground() {
        return mBackground;
    }

    public PreviewItemManager getPreviewItemManager() {
        return mPreviewItemManager;
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);

        if (!mBackgroundIsVisible) return;

        mPreviewItemManager.recomputePreviewDrawingParams();

        if (!mBackground.drawingDelegated()) {
            mBackground.drawBackground(canvas);
        }

        if (mCurrentPreviewItems.isEmpty() && !mAnimating) return;

        mPreviewItemManager.draw(canvas);

        if (!mBackground.drawingDelegated()) {
            mBackground.drawBackgroundStroke(canvas);
        }

        drawOverflowBadge(canvas);
        drawDot(canvas);
        if (canResizeHere()) drawGrip(canvas);
    }

    public void drawDot(Canvas canvas) {
        if (!mForceHideDot && ((mDotInfo != null && mDotInfo.hasDot()) || mDotScale > 0)) {
            Rect iconBounds = mDotParams.iconBounds;
            if (isLargeFolder()) {
                // Dot sits on the top-end corner of the whole preview background.
                mBackground.getBounds(iconBounds);
            } else {
                // Icon is top-aligned (with padding) & horizontally centered
                int iconSize = mActivity.getDeviceProfile().iconSizePx;
                iconBounds.left = (getWidth() - iconSize) / 2;
                iconBounds.right = iconBounds.left + iconSize;
                iconBounds.top = getPaddingTop();
                iconBounds.bottom = iconBounds.top + iconSize;

                float iconScale = (float) mBackground.previewSize / iconSize;
                Utilities.scaleRectAboutCenter(iconBounds, iconScale);
            }

            // If we are animating to the accepting state, animate the dot out.
            mDotParams.scale = Math.max(0, mDotScale - mBackground.getAcceptScaleProgress());
            mDotParams.dotColor = mBackground.getDotColor();
            mDotRenderer.draw(canvas, mDotParams);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (isLargeFolder()) {
            // Preview fills the spanned cells; the label is pinned to the bottom.
            int cellHeight = MeasureSpec.getSize(heightMeasureSpec);
            boolean hasVisibleLabel = mFolderName != null
                    && mFolderName.getVisibility() == VISIBLE
                    && mFolderName.getText() != null
                    && mFolderName.getText().length() > 0;
            if (hasVisibleLabel) {
                Paint.FontMetrics fm = mFolderName.getPaint().getFontMetrics();
                mLabelReservePx = (int) Math.ceil(fm.bottom - fm.top)
                        + mActivity.getDeviceProfile().iconDrawablePaddingPx;
            } else {
                mLabelReservePx = 0;
            }
            if (getPaddingTop() != 0) {
                setPadding(getPaddingLeft(), 0, getPaddingRight(), getPaddingBottom());
            }
            if (mFolderName != null) {
                FrameLayout.LayoutParams lp =
                        (FrameLayout.LayoutParams) mFolderName.getLayoutParams();
                int topMargin = Math.max(0, cellHeight - mLabelReservePx);
                if (lp.topMargin != topMargin) {
                    lp.topMargin = topMargin;
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        boolean shouldCenterIcon = mActivity.getDeviceProfile().iconCenterVertically;
        int iconSize = isInAppDrawer()
                ? mActivity.getDeviceProfile().getAllAppsProfile().getIconSizePx()
                : mActivity.getDeviceProfile().iconSizePx;
        int cellHeight = MeasureSpec.getSize(heightMeasureSpec);
        boolean hasVisibleLabel = mFolderName != null
                && mFolderName.getVisibility() == VISIBLE
                && mFolderName.getText() != null
                && mFolderName.getText().length() > 0;
        if (shouldCenterIcon) {
            Paint.FontMetrics fm = mFolderName.getPaint().getFontMetrics();
            int contentHeightPx = iconSize + (hasVisibleLabel
                    ? mFolderName.getCompoundDrawablePadding() + (int) Math.ceil(fm.bottom - fm.top)
                    : 0);
            setPadding(getPaddingLeft(), Math.max(0, (cellHeight - contentHeightPx) / 2),
                    getPaddingRight(), getPaddingBottom());
        } else if (!hasVisibleLabel && cellHeight > iconSize) {
            // When folder label is empty or hidden, shift the folder preview down slightly so it
            // sits balanced in its cell instead of leaving a large gap at the bottom above the dock.
            int balancedTop = Math.max(0, (cellHeight - iconSize) / 2);
            setPadding(getPaddingLeft(), balancedTop, getPaddingRight(), getPaddingBottom());
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    /** Sets the visibility of the icon's title text */
    public void setTextVisible(boolean visible) {
        if (visible) {
            mFolderName.setVisibility(VISIBLE);
        } else {
            mFolderName.setVisibility(INVISIBLE);
        }
    }

    public boolean getTextVisible() {
        return mFolderName.getVisibility() == VISIBLE;
    }

    /**
     * Returns the list of items which should be visible in the preview
     */
    public List<ItemInfo> getPreviewItemsOnPage(int page) {
        if (isLargeFolder() && page == 0) {
            // Large folder preview shows the first (spanX+1)x(spanY+1) contents in order.
            List<ItemInfo> contents = mInfo.getContents();
            int count = Math.min(getMaxPreviewItems(), contents.size());
            return new ArrayList<>(contents.subList(0, count));
        }
        return mPreviewVerifier.setFolderInfo(mInfo).previewItemsForPage(page, mInfo.getContents());
    }

    @Override
    protected boolean verifyDrawable(@NonNull Drawable who) {
        return mPreviewItemManager.verifyDrawable(who) || super.verifyDrawable(who);
    }

    private void updatePreviewItems(boolean animate) {
        mPreviewItemManager.updatePreviewItems(animate);
        mCurrentPreviewItems.clear();
        mCurrentPreviewItems.addAll(getPreviewItemsOnPage(0));
    }

    /**
     * Updates the preview items which match the provided condition
     */
    public void updatePreviewItems(Predicate<ItemInfo> itemCheck) {
        mPreviewItemManager.updatePreviewItems(itemCheck);
    }

    public void onItemsChanged(boolean animate) {
        updatePreviewItems(false);
        updateDotInfo();
        setContentDescription(getAccessiblityTitle(mInfo.title));
        updatePreviewItems(animate);
        invalidate();
        requestLayout();
    }

    public void onTitleChanged(CharSequence title) {
        mFolderName.setText(title);
        if (mInfo != null) {
            mFolderName.applyLabel(mInfo);
        }
        setContentDescription(getAccessiblityTitle(title));
        requestLayout();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (handleGrip(event)) return true;
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            mLastTouchDownX = event.getX();
            mLastTouchDownY = event.getY();
            mLastTouchDownTime = SystemClock.uptimeMillis();
            if (shouldIgnoreTouchDown(event.getX(), event.getY())) {
                return false;
            }
        }

        // Solina: swipe up on a folder icon opens it, same as a tap. Workspace and
        // hotseat only — the app drawer scrolls vertically, so a swipe there must
        // keep scrolling instead of opening the folder.
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mSwipeDownX = event.getX();
                mSwipeDownY = event.getY();
                mSwipeDownTime = event.getEventTime();
                break;
            case MotionEvent.ACTION_UP: {
                float dy = event.getY() - mSwipeDownY;
                float dx = event.getX() - mSwipeDownX;
                long duration = event.getEventTime() - mSwipeDownTime;
                float swipeThreshold =
                        getResources().getDisplayMetrics().density * SWIPE_TO_OPEN_MIN_DISTANCE_DP;
                boolean workspaceReady = !(mActivity instanceof Launcher launcher)
                        || launcher.getWorkspace().isFinishedSwitchingState();
                if (dy < -swipeThreshold
                        && Math.abs(dx) < -dy
                        && duration < SWIPE_TO_OPEN_MAX_DURATION_MS
                        && !mLongPressHelper.hasPerformedLongPress()
                        && !isInAppDrawer()
                        && workspaceReady
                        && mFolder != null
                        && !mFolder.isOpen()
                        && !mFolder.isDestroyed()
                        && SolinaFolderPrefsKt.isSolinaFolderSwipeOpenEnabled(getContext())) {
                    mFolder.animateOpen();
                    StatsLogManager.newInstance(getContext()).logger().withItemInfo(mInfo)
                            .log(LAUNCHER_FOLDER_OPEN);
                }
                break;
            }
            default:
                break;
        }

        // Call the superclass onTouchEvent first, because sometimes it changes the state to
        // isPressed() on an ACTION_UP
        super.onTouchEvent(event);
        mLongPressHelper.onTouchEvent(event);
        // Keep receiving the rest of the events
        return true;
    }

    /**
     * Returns true if the touch down at the provided position be ignored
     */
    protected boolean shouldIgnoreTouchDown(float x, float y) {
        mTouchArea.set(getPaddingLeft(), getPaddingTop(), getWidth() - getPaddingRight(),
                getHeight() - getPaddingBottom());
        return !mTouchArea.contains((int) x, (int) y);
    }

    @Override
    public void cancelLongPress() {
        super.cancelLongPress();
        mLongPressHelper.cancelLongPress();
    }

    private boolean isInHotseat() {
        return mInfo.container == LauncherSettings.Favorites.CONTAINER_HOTSEAT;
    }

    public void clearLeaveBehindIfExists() {
        if (isInAppDrawer()) return;
        if (getParent() instanceof FolderIconParent) {
            ((FolderIconParent) getParent()).clearFolderLeaveBehind(this);
        }
    }

    public void drawLeaveBehindIfExists() {
        if (isInAppDrawer()) return;
        if (getParent() instanceof FolderIconParent) {
            ((FolderIconParent) getParent()).drawFolderLeaveBehindForIcon(this);
        }
    }

    public void onFolderClose(int currentPage) {
        mPreviewItemManager.onFolderClose(currentPage);
    }

    @Override
    public MultiTranslateDelegate getTranslateDelegate() {
        return mTranslateDelegate;
    }

    @Override
    public void setReorderBounceScale(float scale) {
        mScaleForReorderBounce = scale;
        super.setScaleX(scale);
        super.setScaleY(scale);
    }

    @Override
    public float getReorderBounceScale() {
        return mScaleForReorderBounce;
    }

    @Override
    public int getViewType() {
        return DRAGGABLE_ICON;
    }

    @Override
    public void getWorkspaceVisualDragBounds(Rect bounds) {
        getPreviewBounds(bounds);
    }

    /**
     * Returns a formatted accessibility title for folder
     */
    public String getAccessiblityTitle(CharSequence title) {
        if (title == null) {
            // Avoids "Talkback -> Folder: null" announcement.
            title = getContext().getString(R.string.unnamed_folder);
        }
        int size = mInfo.getContents().size();
        if (size < getMaxPreviewItems()) {
            return getContext().getString(R.string.folder_name_format_exact, title, size);
        } else {
            return getContext().getString(R.string.folder_name_format_overflow, title,
                    getMaxPreviewItems());
        }
    }

    @Override
    public void onHoverChanged(boolean hovered) {
        super.onHoverChanged(hovered);
        if (enableCursorHoverStates()) {
            mBackground.setHovered(hovered);
        }
    }


    /**
     * Overflow badge ("+N") over the last preview cell of a large folder whose contents
     * do not all fit in the preview. Tapping that cell opens the folder.
     */
    private void drawOverflowBadge(Canvas canvas) {
        if (!hasPreviewOverflow() || mBackground.previewWidth <= 0) {
            return;
        }
        int[] rowCol = new int[2];
        if (!mPreviewLayoutRule.getGridCellForIndex(getMaxPreviewItems() - 1, rowCol)) {
            return;
        }
        float cellWidth = (float) mBackground.previewWidth / mPreviewLayoutRule.getPreviewColumns();
        float cellHeight = (float) mBackground.previewHeight / mPreviewLayoutRule.getPreviewRows();
        float miniSize = mPreviewLayoutRule.getMiniIconSize();
        float left = mBackground.basePreviewOffsetX + rowCol[1] * cellWidth
                + (cellWidth - miniSize) / 2f;
        float top = mBackground.basePreviewOffsetY + rowCol[0] * cellHeight
                + (cellHeight - miniSize) / 2f;
        RectF badge = new RectF(left, top, left + miniSize, top + miniSize);

        if (mOverflowPaint == null) {
            mOverflowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            mOverflowPaint.setColor(Color.argb(140, 0, 0, 0));
            mOverflowTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            mOverflowTextPaint.setColor(Color.WHITE);
            mOverflowTextPaint.setTextAlign(Paint.Align.CENTER);
        }
        float corner = miniSize * 0.28f;
        canvas.drawRoundRect(badge, corner, corner, mOverflowPaint);
        int hiddenCount = mInfo.getContents().size() - (getMaxPreviewItems() - 1);
        mOverflowTextPaint.setTextSize(miniSize * 0.36f);
        Paint.FontMetrics fm = mOverflowTextPaint.getFontMetrics();
        canvas.drawText("+" + hiddenCount, badge.centerX(),
                badge.centerY() - (fm.ascent + fm.descent) / 2f, mOverflowTextPaint);
    }

    /**
     * Direct launch (POCO large folders): if the last tap landed on a preview mini icon
     * of a large folder, returns that content item to launch instead of opening the
     * folder. The overflow corner, empty slots and anywhere else return null (open the
     * folder). Consumes the recorded touch so accessibility clicks open the folder.
     */
    @Nullable
    public WorkspaceItemInfo consumeDirectLaunchItem() {
        long touchTime = mLastTouchDownTime;
        mLastTouchDownTime = 0;
        if (!isLargeFolder() || touchTime == 0
                || SystemClock.uptimeMillis() - touchTime > 1500) {
            return null;
        }
        PreferenceManager prefs = PreferenceManager.getInstance(getContext());
        if (!prefs.getLargeFoldersEnabled().get()
                || !prefs.getLargeFolderDirectLaunch().get()) {
            return null;
        }
        mPreviewItemManager.recomputePreviewDrawingParams();
        float x = mLastTouchDownX - mBackground.basePreviewOffsetX;
        float y = mLastTouchDownY - mBackground.basePreviewOffsetY;
        int index = mPreviewLayoutRule.getPreviewIndexForPoint(x, y);
        List<ItemInfo> contents = mInfo.getContents();
        if (index < 0 || index >= contents.size()) {
            return null;
        }
        if (hasPreviewOverflow() && index == getMaxPreviewItems() - 1) {
            return null;
        }
        ItemInfo item = contents.get(index);
        return item instanceof WorkspaceItemInfo ? (WorkspaceItemInfo) item : null;
    }

    private void renameFolder() {
        EditText name = new EditText(getContext());
        name.setSingleLine();
        name.setText(mInfo.title);
        name.selectAll();
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.solina_rename_folder)
                .setView(name)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    if (!isAttachedToWindow() || getTag() != mInfo) return;
                    mInfo.setTitle(name.getText().toString().trim(), mActivity.getModelWriter());
                    onTitleChanged(mInfo.title);
                    mFolder.getFolderName().setText(mInfo.title);
                }).show();
    }

    @Nullable
    public OptionsPopupView<Launcher> showFolderOptions() {
        if (!isAttachedToWindow() || mInfo == null || PreferenceCacheExtensionsKt.firstCached(
                PreferenceManager2.getInstance(getContext()).getLockHomeScreen())) return null;
        PreferenceManager prefs = PreferenceManager.getInstance(getContext());
        boolean showSizeMenu = !isInHotseat() && ((prefs.getLargeFoldersEnabled().get()
                && !app.lawnchair.preferences.SolinaHomeStyle.isClassic(getContext())) || isLargeFolder());
        boolean showCustomMenu = prefs.getPerFolderCustomizationEnabled().get();
        boolean showExpandMenu = prefs.getExpandableFolderEnabled().get();
        Rect bounds = new Rect();
        mActivity.getDragLayer().getDescendantRectRelativeToSelf(this, bounds);
        List<OptionsPopupView.OptionItem> items = new ArrayList<>();
        items.add(new OptionsPopupView.OptionItem(
                getContext().getString(R.string.solina_rename_folder),
                ContextCompat.getDrawable(getContext(), R.drawable.ic_edit),
                StatsLogManager.LauncherEvent.IGNORE,
                view -> {
                    post(this::renameFolder);
                    return true;
                }));
        if (showSizeMenu) {
            items.add(new OptionsPopupView.OptionItem(
                    getContext().getString(R.string.folder_preset_size),
                    ContextCompat.getDrawable(getContext(), R.drawable.ic_aspect_ratio),
                    StatsLogManager.LauncherEvent.IGNORE,
                    view -> {
                        post(this::showSizePresets);
                        return true;
                    }));
        }
        if (showCustomMenu) {
            items.add(new OptionsPopupView.OptionItem(
                    getContext().getString(R.string.folder_custom_color),
                    ContextCompat.getDrawable(getContext(), R.drawable.ic_palette),
                    StatsLogManager.LauncherEvent.IGNORE,
                    view -> {
                        post(this::showFolderColorDialog);
                        return true;
                    }));
            items.add(new OptionsPopupView.OptionItem(
                    getContext().getString(R.string.folder_custom_shape),
                    ContextCompat.getDrawable(getContext(), R.drawable.ic_edit),
                    StatsLogManager.LauncherEvent.IGNORE,
                    view -> {
                        post(this::showFolderShapeDialog);
                        return true;
                    }));
            String glassLabel = (mInfo.hasGlassFrameStyle() ? "\u2713 " : "")
                    + getContext().getString(R.string.folder_custom_glass_frame);
            items.add(new OptionsPopupView.OptionItem(
                    glassLabel,
                    ContextCompat.getDrawable(getContext(), R.drawable.ic_aspect_ratio),
                    StatsLogManager.LauncherEvent.IGNORE,
                    view -> {
                        mInfo.itemStyle ^= FolderInfo.STYLE_GLASS_FRAME;
                        persistFolderStyle();
                        return true;
                    }));
        }
        if (showExpandMenu) {
            String expandLabel = (mInfo.hasExpandableStyle() ? "\u2713 " : "")
                    + getContext().getString(R.string.folder_expand_in_place);
            items.add(new OptionsPopupView.OptionItem(
                    expandLabel,
                    ContextCompat.getDrawable(getContext(), R.drawable.ic_folder),
                    StatsLogManager.LauncherEvent.IGNORE,
                    view -> {
                        mInfo.itemStyle ^= FolderInfo.STYLE_EXPANDABLE;
                        persistFolderStyle();
                        return true;
                    }));
        }
        OptionsPopupView<Launcher> popup = OptionsPopupView.<Launcher>show(
                mActivity, new RectF(bounds), items, true /* shouldAddArrow */);
        return popup;
    }

    private void showSizePresets() {
        if (!isAttachedToWindow()) return;
        int[][] sizes = {{1, 1}, {2, 2}, {3, 3}, {2, 1}, {1, 2}};
        int[] labelRes = {
                R.string.folder_size_regular,
                R.string.folder_size_enlarged,
                R.string.folder_size_xxl,
                R.string.folder_size_wide,
                R.string.folder_size_tall,
        };
        String[] labels = new String[sizes.length];
        int current = -1;
        for (int i = 0; i < sizes.length; i++) {
            labels[i] = getContext().getString(labelRes[i]);
            if (getFolderSpanX() == sizes[i][0] && getFolderSpanY() == sizes[i][1]) current = i;
        }
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.folder_preset_size)
                .setSingleChoiceItems(labels, current, (dialog, index) -> {
                    dialog.dismiss();
                    resizeFolder(sizes[index][0], sizes[index][1]);
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    /** Persists per-folder color/style and refreshes closed + open folder rendering. */
    private void persistFolderStyle() {
        mActivity.getModelWriter().updateItemInDatabase(mInfo);
        mBackground.applyFolderStyle(mInfo);
        if (mFolder != null) {
            mFolder.applyFolderStyle();
        }
        invalidate();
    }

    private void showFolderColorDialog() {
        int[] palette = {
                0xFF7C4DFF, 0xFF448AFF, 0xFF00BFA5, 0xFF00C853, 0xFFFFAB00,
                0xFFFF4081, 0xFFFF5252, 0xFF455A64, 0xFFECEFF1, 0xFF263238,
        };
        int[] labelRes = {
                R.string.folder_color_purple, R.string.folder_color_blue,
                R.string.folder_color_teal, R.string.folder_color_green,
                R.string.folder_color_amber, R.string.folder_color_pink,
                R.string.folder_color_red, R.string.folder_color_graphite,
                R.string.folder_color_light, R.string.folder_color_dark,
        };
        CharSequence[] items = new CharSequence[palette.length + 2];
        items[0] = (mInfo.itemColor == 0 ? "\u2713 " : "")
                + getContext().getString(R.string.folder_custom_inherit);
        for (int i = 0; i < palette.length; i++) {
            String label = (mInfo.itemColor == palette[i] ? "\u2713 " : "")
                    + "\u25CF " + getContext().getString(labelRes[i]);
            SpannableString spanned = new SpannableString(label);
            int dot = label.indexOf('\u25CF');
            spanned.setSpan(new ForegroundColorSpan(palette[i]), dot, dot + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            items[i + 1] = spanned;
        }
        items[palette.length + 1] =
                getContext().getString(R.string.folder_custom_color_custom);
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.folder_custom_color)
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        mInfo.itemColor = 0;
                        persistFolderStyle();
                    } else if (which <= palette.length) {
                        mInfo.itemColor = palette[which - 1];
                        persistFolderStyle();
                    } else {
                        showFolderHexColorDialog();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showFolderHexColorDialog() {
        EditText input = new EditText(getContext());
        input.setHint(R.string.folder_custom_color_hex_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        if (mInfo.itemColor != 0) {
            input.setText(String.format(Locale.US, "#%06X", mInfo.itemColor & 0xFFFFFF));
            input.setSelection(input.getText().length());
        }
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.folder_custom_color_hex_title)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    String hex = input.getText().toString().trim().replace("#", "");
                    try {
                        if (hex.length() == 6) {
                            mInfo.itemColor = (int) (0xFF000000L | Long.parseLong(hex, 16));
                        } else if (hex.length() == 8) {
                            mInfo.itemColor = (int) Long.parseLong(hex, 16);
                        } else {
                            throw new NumberFormatException("bad length");
                        }
                        if (mInfo.itemColor == 0) {
                            mInfo.itemColor = 0xFF000000;
                        }
                        persistFolderStyle();
                    } catch (NumberFormatException e) {
                        Toast.makeText(getContext(),
                                R.string.folder_custom_color_hex_invalid,
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showFolderShapeDialog() {
        int count = FolderStyleResolver.shapeCount();
        int current = mInfo.getStyleShapeIndex();
        if (current < 0 || current > count) {
            current = 0;
        }
        CharSequence[] items = new CharSequence[count + 1];
        items[0] = (current == 0 ? "\u2713 " : "")
                + getContext().getString(R.string.folder_custom_inherit);
        for (int i = 1; i <= count; i++) {
            items[i] = (current == i ? "\u2713 " : "")
                    + getContext().getString(FolderStyleResolver.shapeLabelRes(i));
        }
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.folder_custom_shape)
                .setItems(items, (dialog, which) -> {
                    mInfo.itemStyle = (mInfo.itemStyle & ~FolderInfo.STYLE_SHAPE_MASK)
                            | (which & FolderInfo.STYLE_SHAPE_MASK);
                    persistFolderStyle();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private final Rect gripBounds = new Rect();
    private final Paint gripPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Drawable gripGlass;
    private CellLayout resizePage;
    private Drawable resizePreview;
    private float gripX, gripY;
    private int previewWidth, previewHeight;
    private boolean previewValid;

    private boolean editGripEnabled;

    public void updateEditGrip(boolean enabled) {
        if (!enabled) finishGrip(false);
        editGripEnabled = enabled;
        invalidate();
    }

    private boolean canResizeHere() {
        if (!editGripEnabled || !(mActivity instanceof Launcher launcher) || !launcher.isInState(LauncherState.EDIT_MODE)
                || mInfo == null || mInfo.container != LauncherSettings.Favorites.CONTAINER_DESKTOP
                || isInAppDrawer()) return false;
        PreferenceManager prefs = PreferenceManager.getInstance(getContext());
        return !app.lawnchair.preferences.SolinaHomeStyle.isClassic(getContext())
                && prefs.getLargeFoldersEnabled().get() && prefs.getFolderCornerResizeEnabled().get()
                && !PreferenceCacheExtensionsKt.firstCached(
                        PreferenceManager2.getInstance(getContext()).getLockHomeScreen());
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    private void drawGrip(Canvas canvas) {
        float d = density();
        mBackground.getBounds(gripBounds);
        if (gripGlass == null) {
            gripGlass = app.lawnchair.glass.LiquidGlassStyleHelper.createDrawableWithTheme(
                    getContext(), 20 * d, 0xFFE2FCFF, .68f, "auto");
        }
        gripGlass.setBounds(gripBounds);
        gripGlass.draw(canvas);
        float x = Math.min(getWidth() - 10 * d, gripBounds.right - 4 * d);
        float y = Math.min(getHeight() - 10 * d, gripBounds.bottom - 4 * d);
        gripPaint.setStyle(Paint.Style.FILL);
        gripPaint.setColor(0xF32F455A);
        canvas.drawCircle(x, y, 9 * d, gripPaint);
        gripPaint.setStyle(Paint.Style.STROKE);
        gripPaint.setStrokeWidth(1.5f * d);
        gripPaint.setColor(0xEEFFFFFF);
        canvas.drawCircle(x, y, 9 * d, gripPaint);
        gripPaint.setStrokeCap(Paint.Cap.ROUND);
        gripPaint.setStrokeWidth(2.2f * d);
        canvas.drawLine(x - 3.5f*d, y + 3*d, x + 3*d, y + 3*d, gripPaint);
        canvas.drawLine(x + 3*d, y + 3*d, x + 3*d, y - 3.5f*d, gripPaint);
        canvas.drawLine(x - 3*d, y - 3*d, x + 3*d, y + 3*d, gripPaint);
    }

    private boolean handleGrip(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (!canResizeHere() || !(getParent().getParent() instanceof CellLayout page)) return false;
            mBackground.getBounds(gripBounds);
            float d = density();
            gripX = event.getX();
            gripY = event.getY();
            float x = Math.min(getWidth() - 13*d, gripBounds.right - 5*d);
            float y = Math.min(getHeight() - 13*d, gripBounds.bottom - 5*d);
            if (Math.hypot(gripX - x, gripY - y) > 18*d) return false;
            resizePage = page;
            mLastTouchDownTime = 0;
            cancelLongPress();
            getParent().requestDisallowInterceptTouchEvent(true);
            previewWidth = getFolderSpanX();
            previewHeight = getFolderSpanY();
            previewValid = true;
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            return true;
        }
        if (resizePage == null) return false;
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN
                || !canResizeHere()) {
            finishGrip(false);
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
            int pitchX = resizePage.getCellWidth() + mActivity.getDeviceProfile().cellLayoutBorderSpacePx.x;
            int pitchY = resizePage.getCellHeight() + mActivity.getDeviceProfile().cellLayoutBorderSpacePx.y;
            int max = PreferenceManager.getInstance(getContext()).getFolderCornerResizeMaxSpan().get();
            CellLayoutLayoutParams lp = (CellLayoutLayoutParams) getLayoutParams();
            boolean rtl = resizePage.getShortcutsAndWidgets().invertLayoutHorizontally();
            boolean atRight = rtl ? lp.getCellX() == 0
                    : lp.getCellX() + lp.cellHSpan == resizePage.getCountX();
            // The rightmost column has less than half a cell of finger travel left.
            float dx = event.getX() - gripX;
            if (atRight && dx > 0) dx *= 1.8f;
            int w = Math.round(getFolderSpanX() + dx / Math.max(1, pitchX));
            int h = Math.round(getFolderSpanY() + (event.getY() - gripY) / Math.max(1, pitchY));
            w = Math.max(1, Math.min(w, Math.min(resizePage.getCountX(),
                    Math.max(getFolderSpanX(), Math.min(4, max)))));
            h = Math.max(1, Math.min(h, Math.min(3, resizePage.getCountY())));
            if (w != previewWidth || h != previewHeight) {
                previewWidth = w;
                previewHeight = h;
                previewValid = resizePage.layoutFolder(this, w, h, false);
                updateGripPreview();
            }
            if (action == MotionEvent.ACTION_UP) finishGrip(true);
        }
        return true;
    }

    private void updateGripPreview() {
        if (resizePreview != null) resizePage.getOverlay().remove(resizePreview);
        CellLayoutLayoutParams lp = (CellLayoutLayoutParams) getLayoutParams();
        boolean rtl = resizePage.getShortcutsAndWidgets().invertLayoutHorizontally();
        int col = rtl ? resizePage.getCountX() - lp.getCellX() - lp.cellHSpan : lp.getCellX();
        Rect bounds = new Rect();
        resizePage.cellToRect(Math.min(col, resizePage.getCountX() - previewWidth),
                Math.min(lp.getCellY(), resizePage.getCountY() - previewHeight),
                previewWidth, previewHeight, bounds);
        int inset = Math.round(4 * density());
        bounds.inset(inset, inset);
        android.graphics.drawable.GradientDrawable edge = new android.graphics.drawable.GradientDrawable();
        edge.setCornerRadius(22 * density());
        edge.setColor(previewValid ? 0x308BE7EB : 0x50F43854);
        edge.setStroke(Math.round(2 * density()), previewValid ? Color.WHITE : 0xFFFF5F74);
        resizePreview = new android.graphics.drawable.LayerDrawable(new Drawable[]{
                app.lawnchair.glass.LiquidGlassStyleHelper.createDrawableWithTheme(
                        getContext(), 22 * density(), 0xFFD8FFFF, .85f, "auto"), edge});
        resizePreview.setBounds(bounds);
        resizePage.getOverlay().add(resizePreview);
        setAlpha(previewValid ? .18f : .65f);
        performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
    }

    private void finishGrip(boolean apply) {
        if (resizePage == null) return;
        CellLayout page = resizePage;
        resizePage = null;
        if (resizePreview != null) page.getOverlay().remove(resizePreview);
        resizePreview = null;
        setAlpha(1f);
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        if (apply && previewValid && getParent() == page.getShortcutsAndWidgets()
                && (previewWidth != getFolderSpanX() || previewHeight != getFolderSpanY())) {
            resizeFolder(previewWidth, previewHeight);
            return;
        }
        page.cancelFolderPreview();
        if (apply && !previewValid) {
            Toast.makeText(getContext(), R.string.folder_size_no_space, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        finishGrip(false);
        super.onDetachedFromWindow();
    }

    /** Applies a new folder span, reordering neighbours; toasts when there is no room. */
    private void resizeFolder(int spanX, int spanY) {
        if (getFolderSpanX() == spanX && getFolderSpanY() == spanY) {
            return;
        }
        CellLayout cellLayout = null;
        if (getParent() != null && getParent().getParent() instanceof CellLayout) {
            cellLayout = (CellLayout) getParent().getParent();
        }
        if (cellLayout == null || !cellLayout.layoutFolder(this, spanX, spanY, true)) {
            Toast.makeText(getContext(), R.string.folder_size_no_space, Toast.LENGTH_SHORT)
                    .show();
            return;
        }
        // commitTempPlacement already persisted span/cell via ModelWriter; mirror the
        // span immediately so rendering updates before the model thread runs.
        mInfo.spanX = spanX;
        mInfo.spanY = spanY;
        onItemsChanged(false);
        requestLayout();
        post(() -> {
            mPreviewItemManager.recomputePreviewDrawingParams();
            onItemsChanged(false);
            if (mActivity instanceof Launcher launcher && launcher.isInState(LauncherState.EDIT_MODE)) {
                launcher.getMultiSelectController().refreshBadges();
            }
            invalidate();
        });
    }

    /**
     * Interface that provides callbacks to a parent ViewGroup that hosts this FolderIcon.
     */
    public interface FolderIconParent {
        /**
         * Tells the FolderIconParent to draw a "leave-behind" when the Folder is open and leaving a
         * gap where the FolderIcon would be when the Folder is closed.
         */
        void drawFolderLeaveBehindForIcon(FolderIcon child);
        /**
         * Tells the FolderIconParent to stop drawing the "leave-behind" as the Folder is closed.
         */
        void clearFolderLeaveBehind(FolderIcon child);
    }
}
