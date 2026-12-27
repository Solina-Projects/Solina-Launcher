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

import static com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP;
import static com.android.launcher3.LauncherSettings.Favorites.ITEM_TYPE_APPLICATION;
import static com.android.launcher3.LauncherSettings.Favorites.ITEM_TYPE_DEEP_SHORTCUT;
import static com.android.launcher3.LauncherState.EDIT_MODE;
import static com.android.launcher3.LauncherState.NORMAL;

import android.app.AlertDialog;
import android.app.Dialog;
import android.widget.ScrollView;
import android.graphics.drawable.ColorDrawable;
import com.android.launcher3.views.OptionsPopupView;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.animation.ValueAnimator;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import com.android.launcher3.popup.PopupContainerWithArrow;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import com.android.launcher3.dragndrop.DragLayer;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import app.lawnchair.preferences.PreferenceManager;
import app.lawnchair.preferences2.PreferenceCacheExtensionsKt;
import app.lawnchair.preferences2.PreferenceManager2;
import app.lawnchair.views.EditModePageStrip;

import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.util.IntArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Multi-select in home edit mode (POCO borrow): tap desktop apps/shortcuts/folders to
 * select them, then group them into a folder, add them to an existing folder, move them
 * to another screen, or remove them. Selection is kept as item ids only, never on
 * {@link ItemInfo}, so it survives paging and rebinding. Desktop items only: hotseat
 * items, widgets, app pairs, predictions and private-space items are not selectable.
 * Everything is gated by the multi-select preferences and the home-screen lock; with
 * the feature off, edit mode behaves exactly as before.
 */
public class MultiSelectController {

    private static final float DISABLED_ALPHA = 0.45f;

    private final Launcher mLauncher;
    private final MultiSelectState<Integer> mSelection = new MultiSelectState<>();
    private final WeakHashMap<View, Drawable> mBadges = new WeakHashMap<>();

    private boolean mSelectionModeActive;
    private int mPendingSelectId = ItemInfo.NO_ID;

    private LinearLayout mActionBar;
    private TextView mCountLabel;
    private ImageButton mMore;
    private LinearLayout mTools;
    private LinearLayout mPageActions;
    private TextView mSelectPageButton;
    private TextView mClearButton;
    private Dialog mSheet;
    private int mLastCount = -1;

    public MultiSelectController(Launcher launcher) {
        mLauncher = launcher;
    }

    // ------------------------------------------------------------------ lifecycle

    /** Called when the launcher starts transitioning into {@link LauncherState#EDIT_MODE}. */
    public void onEnterEditMode() {
        if (!isEnabled() || isHomeLocked()) {
            mSelectionModeActive = false;
            mPendingSelectId = ItemInfo.NO_ID;
            clearSelection();
            updateActionBar();
            return;
        }
        String entry = entryPoint();
        mSelectionModeActive = mPendingSelectId != ItemInfo.NO_ID
                || "both".equals(entry) || "edit_mode".equals(entry);
        if (mPendingSelectId != ItemInfo.NO_ID) {
            mSelection.select(mPendingSelectId);
            mPendingSelectId = ItemInfo.NO_ID;
        }
        refreshBadges();
        updateActionBar();
    }

    /** Called when the launcher leaves edit mode (Back, Done, state change). */
    public void onExitEditMode() {
        clearPreview();
        if (mSheet != null) mSheet.dismiss();
        mSelectionModeActive = false;
        mPendingSelectId = ItemInfo.NO_ID;
        clearSelection();
        updateActionBar();
    }

    /**
     * Entry from the app long-press popup ("Select"): enter edit mode with the given
     * desktop item already selected.
     */
    public void enterWithItem(ItemInfo info) {
        if (!isEnabled() || isHomeLocked() || !isSelectable(info)) {
            return;
        }
        if (mLauncher.isInState(EDIT_MODE)) {
            mSelectionModeActive = true;
            mSelection.select(info.id);
            refreshBadges();
            updateActionBar();
            return;
        }
        mPendingSelectId = info.id;
        mLauncher.getStateManager().goToState(EDIT_MODE);
    }

    // ------------------------------------------------------------------ input gates

    /**
     * Top gate for workspace item clicks. Returns true when the click was consumed by
     * selection mode; only ever consumes inside edit mode with selection active.
     */
    public boolean handleItemClick(View view) {
        if (!mSelectionModeActive || !mLauncher.isInState(EDIT_MODE) || !isEnabled()) {
            return false;
        }
        if (view instanceof FolderIcon) {
            // Drop any recorded large-folder direct-launch tap so it cannot fire later.
            ((FolderIcon) view).consumeDirectLaunchItem();
        }
        if (isHomeLocked()) {
            toast(R.string.multi_select_locked);
            return true;
        }
        Object tag = view.getTag();
        if (tag instanceof ItemInfo && isSelectable((ItemInfo) tag)) {
            toggle((ItemInfo) tag);
            pulseItem(view);
        } else {
            toast(R.string.multi_select_not_supported);
        }
        return true;
    }

    public boolean enterFromEmptySpace() {
        if (!isEnabled() || isHomeLocked() || "popup".equals(entryPoint())
                || mLauncher.isSplitSelectionActive() || mLauncher.getDragController().isDragging()) {
            return false;
        }
        mLauncher.getStateManager().goToState(EDIT_MODE);
        return true;
    }

    /** Normal mode delegates icon holds to the workspace drag controller. */
    public boolean handleItemLongClick(View view) {
        if (!mSelectionModeActive || !(view.getTag() instanceof ItemInfo info)
                || !isSelectable(info)) return false;
        if (!canAct()) return false;
        view.animate().cancel();
        view.setScaleX(1f);
        view.setScaleY(1f);
        if (!mSelection.contains(info.id)) {
            toggle(info);
        }
        SelectionDrag drag = new SelectionDrag(mLauncher, this, view, info.id, mSelection.size());
        if (!view.startDragAndDrop(null, drag, drag, 0)) toast(R.string.multi_select_failed);
        return true;
    }

    private void toggle(ItemInfo info) {
        mSelection.toggle(info.id);
        refreshBadges();
        updateActionBar();
    }

    private void clearSelection() {
        mSelection.clear();
        refreshBadges();
    }

    // ------------------------------------------------------------------ selection model

    private boolean isEnabled() {
        return !app.lawnchair.preferences.SolinaHomeStyle.isClassic(mLauncher)
                && PreferenceManager.getInstance(mLauncher).getMultiSelectEnabled().get();
    }

    private String entryPoint() {
        return PreferenceManager.getInstance(mLauncher).getMultiSelectEntryPoint().get();
    }

    private boolean isHomeLocked() {
        PreferenceManager2 prefs2 = PreferenceManager2.getInstance(mLauncher);
        return PreferenceCacheExtensionsKt.firstCached(prefs2.getLockHomeScreen());
    }

    boolean canAct() {
        return mSelectionModeActive && mLauncher.isInState(EDIT_MODE) && isEnabled()
                && !isHomeLocked() && !mLauncher.getDragController().isDragging();
    }

    /** Desktop apps, deep shortcuts and folders only (phase 1 scope). */
    static boolean isSelectable(@Nullable ItemInfo info) {
        if (info == null || info.id == ItemInfo.NO_ID || info.container != CONTAINER_DESKTOP) {
            return false;
        }
        if (info instanceof FolderInfo) {
            return true;
        }
        return info instanceof WorkspaceItemInfo
                && (info.itemType == ITEM_TYPE_APPLICATION
                        || info.itemType == ITEM_TYPE_DEEP_SHORTCUT);
    }

    private static class SelectedItem {
        final ItemInfo info;
        final View view;

        SelectedItem(ItemInfo info, View view) {
            this.info = info;
            this.view = view;
        }
    }

    /**
     * Resolves selected ids to live views, prunes ids whose item is gone or no longer
     * selectable, and sorts in reading order (screen, then row, then column).
     */
    private List<SelectedItem> resolveSelected() {
        Workspace<?> workspace = mLauncher.getWorkspace();
        List<SelectedItem> result = new ArrayList<>();
        Set<Integer> stale = new HashSet<>();
        for (int id : mSelection.snapshot()) {
            View view = workspace.getViewByItemId(id);
            Object tag = view == null ? null : view.getTag();
            if (tag instanceof ItemInfo && isSelectable((ItemInfo) tag)) {
                result.add(new SelectedItem((ItemInfo) tag, view));
            } else {
                stale.add(id);
            }
        }
        if (!stale.isEmpty()) {
            mSelection.removeAll(stale);
            refreshBadges();
        }
        // MultiSelectState preserves badge order across pages and rebindings.
        return result;
    }

    // ------------------------------------------------------------------ badges

    /** Reapplies selection badges to every desktop item view; safe to call after bind. */
    public void refreshBadges() {
        Workspace<?> workspace = mLauncher.getWorkspace();
        if (workspace == null) {
            return;
        }
        IntArray screenOrder = workspace.getScreenOrder();
        for (int i = 0; i < screenOrder.size(); i++) {
            CellLayout layout = workspace.getScreenWithId(screenOrder.get(i));
            if (layout == null) {
                continue;
            }
            ShortcutAndWidgetContainer container = layout.getShortcutsAndWidgets();
            for (int j = 0; j < container.getChildCount(); j++) {
                View child = container.getChildAt(j);
                if (child instanceof FolderIcon folder) folder.updateEditGrip(mSelectionModeActive);
                Object tag = child.getTag();
                boolean selected = mSelectionModeActive && tag instanceof ItemInfo
                        && mSelection.contains(((ItemInfo) tag).id);
                applyBadge(child, selected);
            }
        }
        // Views that left the workspace (grouped/moved/removed) lose their badge too.
        for (View view : new ArrayList<>(mBadges.keySet())) {
            Object tag = view.getTag();
            boolean selected = mSelectionModeActive && tag instanceof ItemInfo
                    && mSelection.contains(((ItemInfo) tag).id)
                    && view.getParent() instanceof ShortcutAndWidgetContainer;
            if (!selected) {
                applyBadge(view, false);
            }
        }
    }

    private void applyBadge(View view, boolean selected) {
        Drawable existing = mBadges.get(view);
        if (!selected) {
            if (existing != null) {
                view.getOverlay().remove(existing);
                mBadges.remove(view);
            }
            if (view.isSelected()) {
                view.setSelected(false);
            }
            return;
        }
        view.setSelected(true);
        if (view.getWidth() == 0 || view.getHeight() == 0) {
            view.post(this::refreshBadges);
            return;
        }
        int number = selectionNumber(((ItemInfo) view.getTag()).id);
        boolean dot = "dot".equals(
                PreferenceManager.getInstance(mLauncher).getMultiSelectBadgeStyle().get());
        Drawable badge = existing;
        if (badge == null || ((BadgeDrawable) badge).number != number) {
            if (existing != null) {
                view.getOverlay().remove(existing);
            }
            badge = new BadgeDrawable(number, dot ? 0xFF353249 : accentColor());
            mBadges.put(view, badge);
            view.getOverlay().add(badge);
            if (motionEnabled()) ((BadgeDrawable) badge).pop();
        }
        int size = dp(26);
        int margin = dp(2);
        boolean rtl = view.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int left = rtl ? margin : view.getWidth() - size - margin;
        int top = margin;
        Rect icon = new Rect();
        if (view instanceof BubbleTextView bubble) bubble.getIconBounds(icon);
        if (view instanceof FolderIcon folder) folder.getPreviewBounds(icon);
        if (!icon.isEmpty()) {
            left = rtl ? icon.left - size / 3 : icon.right - size + size / 3;
            left = Math.max(0, Math.min(view.getWidth() - size, left));
            top = Math.max(0, icon.top - size / 3);
        }
        badge.setBounds(left, top, left + size, top + size);
        view.invalidate();
    }

    private int accentColor() {
        boolean night = (mLauncher.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return mLauncher.getColor(night ? R.color.accent_dark : R.color.accent_light);
    }

    private int selectionNumber(int id) {
        return mSelection.numberOf(id);
    }

    private static class BadgeDrawable extends Drawable {
        final int number;
        private final String label;
        private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mCheck = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float scale = 1f;

        BadgeDrawable(int number, int accent) {
            this.number = number;
            label = java.text.NumberFormat.getIntegerInstance().format(number);
            mFill.setColor(accent);
            mStroke.setColor(Color.WHITE);
            mStroke.setStyle(Paint.Style.STROKE);
            mCheck.setColor(Color.luminance(accent) > .18 ? Color.BLACK : Color.WHITE);
            mCheck.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            mCheck.setTextAlign(Paint.Align.CENTER);
        }

        void pop() {
            ValueAnimator animator = ValueAnimator.ofFloat(.45f, 1.12f, 1f);
            animator.setDuration(240);
            animator.addUpdateListener(a -> {
                scale = (float) a.getAnimatedValue();
                invalidateSelf();
            });
            animator.start();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            float cx = bounds.exactCenterX();
            float cy = bounds.exactCenterY();
            float radius = Math.min(bounds.width(), bounds.height()) * .45f * scale;
            canvas.drawCircle(cx, cy, radius, mFill);
            mStroke.setStrokeWidth(radius * .12f);
            canvas.drawCircle(cx, cy, radius, mStroke);
            mCheck.setTextSize(radius * (number > 99 ? .83f : 1.18f));
            canvas.drawText(label, cx, cy - (mCheck.ascent() + mCheck.descent()) / 2f, mCheck);
        }

        @Override
        public void setAlpha(int alpha) {
            mFill.setAlpha(alpha);
            mStroke.setAlpha(alpha);
            mCheck.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            mFill.setColorFilter(colorFilter);
            mStroke.setColorFilter(colorFilter);
            mCheck.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // ------------------------------------------------------------------ action bar

    private ImageButton action(int icon, int description, int tint, int fill, Runnable onClick) {
        ImageButton button = new ImageButton(mLauncher);
        button.setImageResource(icon);
        button.setColorFilter(tint);
        button.setContentDescription(mLauncher.getString(description));
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(fill);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x447F80FF), circle, null));
        button.setOnClickListener(v -> onClick.run());
        pressFeedback(button);
        mActionBar.addView(button, new LinearLayout.LayoutParams(dp(48), dp(48)));
        return button;
    }

    private void ensureActionBar() {
        if (mActionBar != null) return;
        boolean night = (mLauncher.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int ink = night ? 0xFFF9F7FF : 0xFF211F2A;
        mActionBar = new LinearLayout(mLauncher);
        mActionBar.setGravity(Gravity.CENTER_VERTICAL);
        mActionBar.setPadding(dp(6), 0, dp(6), 0);
        mActionBar.setClickable(true);
        GradientDrawable surface = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                night ? new int[]{0xF52A2735, 0xF51F2B2A}
                        : new int[]{0xF5F3EFFF, 0xF5E4F7F1});
        surface.setCornerRadius(dp(32));
        surface.setStroke(dp(1), night ? 0x33FFFFFF : 0xC0FFFFFF);
        mActionBar.setBackground(surface);
        mActionBar.setElevation(dp(6));
        mActionBar.setVisibility(View.GONE);
        // Solina: settings button opens launcher settings directly; the options
        // menu is redundant here (the tools cards below already cover it).
        action(R.drawable.ic_selection_settings, R.string.settings_button_text, ink,
                0x147F80FF, () -> OptionsPopupView.startSettings(mActionBar));
        mCountLabel = new TextView(mLauncher);
        mCountLabel.setTextColor(ink);
        mCountLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        mCountLabel.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        mCountLabel.setGravity(Gravity.CENTER);
        mCountLabel.setSingleLine();
        mCountLabel.setEllipsize(TextUtils.TruncateAt.END);
        mCountLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        mCountLabel.setPadding(dp(10), dp(5), dp(10), dp(5));
        GradientDrawable countPill = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                night ? new int[]{0xFF39304F, 0xFF193D3A}
                        : new int[]{0xFFF0EAFF, 0xFFD8F6F0});
        countPill.setCornerRadius(dp(20));
        mCountLabel.setBackground(countPill);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        countLp.setMargins(dp(6), 0, dp(6), 0);
        mActionBar.addView(mCountLabel, countLp);
        mMore = action(R.drawable.ic_selection_more, R.string.selection_more, ink,
                Color.TRANSPARENT, this::showActions);
        action(R.drawable.ic_tick, R.string.multi_select_done, night ? Color.BLACK : Color.WHITE,
                accentColor(), this::done);
        int height = mLauncher.getResources().getDimensionPixelSize(R.dimen.edit_selection_height);
        DragLayer.LayoutParams params = new DragLayer.LayoutParams(
                DragLayer.LayoutParams.MATCH_PARENT, height);
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.setMargins(dp(16), dp(8), dp(16), 0);
        mLauncher.getDragLayer().addView(mActionBar, params);
        mPageActions = new LinearLayout(mLauncher);
        mPageActions.setGravity(Gravity.CENTER);
        mPageActions.setVisibility(View.GONE);
        mSelectPageButton = pageButton(R.string.solina_select_page, ink,
                night ? 0xFF193D3A : 0xFFD8F6F0, () -> {
                    if (!canAct()) return;
                    Workspace<?> workspace = mLauncher.getWorkspace();
                    for (int id : workspace.getCurrentPageScreenIds()) {
                        CellLayout page = workspace.getScreenWithId(id);
                        if (page == null) continue;
                        ShortcutAndWidgetContainer children = page.getShortcutsAndWidgets();
                        List<ItemInfo> items = new ArrayList<>();
                        for (int i = 0; i < children.getChildCount(); i++) {
                            if (children.getChildAt(i).getTag() instanceof ItemInfo item
                                    && isSelectable(item)) {
                                items.add(item);
                            }
                        }
                        items.sort(Comparator.comparingInt((ItemInfo item) -> item.cellY)
                                .thenComparingInt(item -> item.cellX));
                        for (ItemInfo item : items) mSelection.select(item.id);
                    }
                    refreshBadges();
                    updateActionBar();
                });
        mClearButton = pageButton(R.string.solina_clear_selection, ink,
                night ? 0xFF39304F : 0xFFF0EAFF, () -> {
                    if (!canAct()) return;
                    clearSelection();
                    updateActionBar();
                });
        // Two equal halves in their own row directly above the page strip, so
        // the strip keeps the full width and chips never clip under the buttons.
        DragLayer.LayoutParams bottom = new DragLayer.LayoutParams(
                DragLayer.LayoutParams.MATCH_PARENT, dp(48));
        bottom.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        bottom.setMarginStart(dp(12));
        bottom.setMarginEnd(dp(12));
        int stripHeight = mLauncher.getResources()
                .getDimensionPixelSize(R.dimen.edit_mode_page_strip_height);
        int bottomGap = mLauncher.getResources()
                .getDimensionPixelSize(R.dimen.edit_mode_workspace_bottom_gap);
        bottom.bottomMargin = stripHeight + bottomGap;
        mLauncher.getDragLayer().addView(mPageActions, bottom);
        int toolsHeight = mLauncher.getResources().getDimensionPixelSize(R.dimen.edit_tools_height);
        if (toolsHeight > 0) {
            mTools = new LinearLayout(mLauncher);
            mTools.setGravity(Gravity.CENTER);
            mTools.setVisibility(View.GONE);
            tile(mTools, R.drawable.ic_wallpaper, R.string.wallpapers, 0,
                    () -> OptionsPopupView.startWallpaperPicker(mActionBar));
            tile(mTools, R.drawable.ic_widget, R.string.widget_button_text, 1, () -> {
                done();
                mLauncher.openWidgetPicker();
            });
            tile(mTools, R.drawable.ic_home_screen, R.string.settings_button_text, 2,
                    () -> OptionsPopupView.startSettings(mActionBar));
            DragLayer.LayoutParams layout = new DragLayer.LayoutParams(
                    DragLayer.LayoutParams.MATCH_PARENT, toolsHeight);
            layout.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            layout.setMargins(dp(12), height + dp(12), dp(12), 0);
            mLauncher.getDragLayer().addView(mTools, layout);
        }
    }

    private TextView pageButton(int label, int ink, int fill, Runnable action) {
        TextView button = new TextView(mLauncher);
        button.setGravity(Gravity.CENTER);
        button.setText(label);
        button.setTextColor(ink);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        button.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        button.setSingleLine();
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setPadding(dp(12), 0, dp(12), 0);
        button.setElevation(dp(3));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(fill);
        pill.setCornerRadius(dp(24));
        pill.setStroke(dp(1), 0x60FFFFFF);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x337F80FF), pill, null));
        button.setOnClickListener(v -> action.run());
        pressFeedback(button);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        mPageActions.addView(button, lp);
        return button;
    }

    private void setPageActionsVisible(boolean visible) {
        if (visible) {
            mPageActions.animate().cancel();
            mPageActions.setAlpha(1f);
            mPageActions.setTranslationY(0f);
            mPageActions.setScaleX(1f);
            mPageActions.setScaleY(1f);
            mPageActions.setVisibility(View.VISIBLE);
        } else {
            disappear(mPageActions);
        }
        // The strip always keeps the full width; the actions live above it now.
        View strip = mLauncher.getDragLayer().findViewById(R.id.edit_mode_page_strip);
        if (strip != null && strip.getLayoutParams() instanceof DragLayer.LayoutParams lp
                && lp.getMarginEnd() != 0) {
            lp.setMarginEnd(0);
            strip.setLayoutParams(lp);
        }
        if (visible) {
            mPageActions.bringToFront();
            for (int i = 0; i < mPageActions.getChildCount(); i++) {
                View child = mPageActions.getChildAt(i);
                appear(child, i + 1, child.isEnabled() ? 1f : DISABLED_ALPHA);
            }
        }
    }

    private void updateActionBar() {
        if (!mSelectionModeActive) {
            mLastCount = -1;
            if (mActionBar != null) {
                setPageActionsVisible(false);
                disappear(mActionBar);
                if (mTools != null) disappear(mTools);
            }
            return;
        }
        ensureActionBar();
        int count = mSelection.size();
        mCountLabel.setText(count == 0 ? mLauncher.getString(R.string.multi_select_tap_hint)
                : mLauncher.getString(R.string.multi_select_selected_count, count));
        if (count != mLastCount) {
            if (mLastCount >= 0 && mActionBar.getVisibility() == View.VISIBLE) popCount();
            mLastCount = count;
        }
        if (count == 0) {
            mMore.animate().cancel();
            mMore.setVisibility(View.GONE);
        } else if (mMore.getVisibility() != View.VISIBLE) {
            mMore.setVisibility(View.VISIBLE);
            if (motionEnabled()) {
                mMore.setAlpha(0f);
                mMore.setScaleX(0.55f);
                mMore.setScaleY(0.55f);
                mMore.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f))
                        .start();
            }
        }
        updatePageButtonState(mClearButton, count > 0);
        updatePageButtonState(mSelectPageButton, hasUnselectedSelectableOnCurrentPage());
        if (mActionBar.getVisibility() != View.VISIBLE) {
            mActionBar.animate().cancel();
            mActionBar.setClickable(true);
            setPageActionsVisible(true);
            if (mTools != null) {
                mTools.animate().cancel();
                mTools.setAlpha(1f);
                mTools.setTranslationY(0f);
                mTools.setScaleX(1f);
                mTools.setScaleY(1f);
                mTools.setVisibility(View.VISIBLE);
                mTools.bringToFront();
                for (int i = 0; i < mTools.getChildCount(); i++) {
                    appear(mTools.getChildAt(i), i);
                }
            }
            mActionBar.setVisibility(View.VISIBLE);
            if (motionEnabled()) {
                mActionBar.setAlpha(0f);
                mActionBar.setTranslationY(-dp(18));
                mActionBar.setScaleX(0.94f);
                mActionBar.setScaleY(0.94f);
                mActionBar.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f)
                        .setDuration(340)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.15f))
                        .start();
            } else {
                mActionBar.setAlpha(1f);
                mActionBar.setTranslationY(0f);
                mActionBar.setScaleX(1f);
                mActionBar.setScaleY(1f);
            }
        }
        mActionBar.bringToFront();
    }

    /** Page settled on a new screen: Select page availability may have changed. */
    public void onPageChanged() {
        if (mSelectionModeActive) {
            updateActionBar();
        }
    }

    private void updatePageButtonState(TextView button, boolean enabled) {
        button.setEnabled(enabled);
        float alpha = enabled ? 1f : DISABLED_ALPHA;
        if (motionEnabled() && mPageActions.getVisibility() == View.VISIBLE) {
            button.animate().alpha(alpha).setDuration(180).start();
        } else {
            button.animate().cancel();
            button.setAlpha(alpha);
        }
    }

    private boolean hasUnselectedSelectableOnCurrentPage() {
        Workspace<?> workspace = mLauncher.getWorkspace();
        if (workspace == null) return false;
        for (int id : workspace.getCurrentPageScreenIds()) {
            CellLayout page = workspace.getScreenWithId(id);
            if (page == null) continue;
            ShortcutAndWidgetContainer children = page.getShortcutsAndWidgets();
            for (int i = 0; i < children.getChildCount(); i++) {
                if (children.getChildAt(i).getTag() instanceof ItemInfo item
                        && isSelectable(item) && !mSelection.contains(item.id)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean motionEnabled() {
        return PreferenceManager.getInstance(mLauncher).getSolimaMotion().get();
    }

    /** Count pill pops when the selected count changes. */
    private void popCount() {
        if (!motionEnabled() || mCountLabel == null) return;
        mCountLabel.animate().cancel();
        mCountLabel.setScaleX(1f);
        mCountLabel.setScaleY(1f);
        mCountLabel.animate().scaleX(1.16f).scaleY(1.16f).setDuration(110)
                .withEndAction(() -> mCountLabel.animate().scaleX(1f).scaleY(1f)
                        .setDuration(190)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(2f))
                        .start())
                .start();
    }

    /** Subtle scale pulse on the tapped item; always settles back to 1. */
    private void pulseItem(View view) {
        if (!motionEnabled() || mLauncher.getDragController().isDragging()) return;
        view.animate().cancel();
        view.setScaleX(0.92f);
        view.setScaleY(0.92f);
        view.animate().scaleX(1f).scaleY(1f).setDuration(260)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.8f))
                .withEndAction(() -> {
                    view.setScaleX(1f);
                    view.setScaleY(1f);
                })
                .start();
    }

    /** Press scale that never consumes the touch, so clicks/ripples still work. */
    private void pressFeedback(View view) {
        view.setOnTouchListener((v, event) -> {
            if (motionEnabled()) {
                switch (event.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(90).start();
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                .setInterpolator(
                                        new android.view.animation.OvershootInterpolator(1.6f))
                                .start();
                        break;
                    default:
                        break;
                }
            }
            return false;
        });
    }

    /** Brief exit instead of vanishing; ends GONE with transforms reset. */
    private void disappear(View v) {
        v.animate().cancel();
        if (v.getVisibility() != View.VISIBLE || !motionEnabled()) {
            v.setVisibility(View.GONE);
            v.setAlpha(1f);
            v.setTranslationY(0f);
            v.setScaleX(1f);
            v.setScaleY(1f);
            return;
        }
        v.setClickable(false);
        v.animate().alpha(0f).translationY(-dp(10)).scaleX(0.96f).scaleY(0.96f)
                .setDuration(150)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> {
                    v.setVisibility(View.GONE);
                    v.setAlpha(1f);
                    v.setTranslationY(0f);
                    v.setScaleX(1f);
                    v.setScaleY(1f);
                })
                .start();
    }

    private static int blend(int color, int other, float fraction) {
        int r = Math.round(Color.red(color) + (Color.red(other) - Color.red(color)) * fraction);
        int g = Math.round(Color.green(color) + (Color.green(other) - Color.green(color)) * fraction);
        int b = Math.round(Color.blue(color) + (Color.blue(other) - Color.blue(color)) * fraction);
        return Color.argb(Color.alpha(color), r, g, b);
    }

    private void appear(View v, int index) {
        appear(v, index, 1f);
    }

    private void appear(View v, int index, float targetAlpha) {
        v.animate().cancel();
        if (!motionEnabled()) {
            v.setTranslationY(0f);
            v.setAlpha(targetAlpha);
            v.setScaleX(1f);
            v.setScaleY(1f);
            return;
        }
        v.setTranslationY(dp(16));
        v.setAlpha(0f);
        v.setScaleX(0.9f);
        v.setScaleY(0.9f);
        v.animate().translationY(0).alpha(targetAlpha).scaleX(1f).scaleY(1f)
                .setStartDelay(index * 42L).setDuration(300)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.25f)).start();
    }

    private void tile(LinearLayout row, int icon, int title, int tone, Runnable action) {
        boolean night = (mLauncher.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int[] light = {0xFFF0EAFF, 0xFFD8F6F0, 0xFFE4EDFF, 0xFFFFE6E9};
        int[] dark = {0xFF39304F, 0xFF193D3A, 0xFF243550, 0xFF512732};
        int ink = tone == 3 ? (night ? 0xFFFFBDC7 : 0xFFA01636)
                : (night ? 0xFFF9F7FF : 0xFF272339);
        TextView button = new TextView(mLauncher);
        button.setGravity(Gravity.CENTER);
        button.setText(title);
        button.setTextColor(ink);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        button.setMaxLines(2);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setPadding(dp(6), dp(6), dp(6), dp(6));
        Drawable graphic = mLauncher.getDrawable(icon).mutate();
        graphic.setTint(ink);
        graphic.setBounds(0, 0, dp(24), dp(24));
        button.setCompoundDrawables(null, graphic, null, null);
        button.setCompoundDrawablePadding(dp(4));
        int tileColor = (night ? dark : light)[tone];
        GradientDrawable shape = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{tileColor, blend(tileColor, night ? 0xFF000000 : 0xFFFFFFFF, 0.14f)});
        shape.setCornerRadius(dp(22));
        shape.setStroke(dp(1), night ? 0x20FFFFFF : 0xA0FFFFFF);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x337F80FF), shape, null));
        button.setOnClickListener(v -> action.run());
        pressFeedback(button);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.addView(button, lp);
    }

    private void showActions() {
        if (!canAct() || (mSheet != null && mSheet.isShowing())) return;
        List<SelectedItem> selection = resolveSelected();
        if (selection.isEmpty()) {
            updateActionBar();
            return;
        }
        boolean night = (mLauncher.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        Dialog sheet = new Dialog(mLauncher);
        mSheet = sheet;
        sheet.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        sheet.setOnDismissListener(d -> { if (mSheet == sheet) mSheet = null; });
        sheet.setCanceledOnTouchOutside(true);
        ScrollView scroll = new ScrollView(mLauncher);
        LinearLayout body = new LinearLayout(mLauncher);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), dp(12), dp(12), dp(20));
        GradientDrawable surface = new GradientDrawable();
        surface.setCornerRadii(new float[]{dp(32), dp(32), dp(32), dp(32), 0, 0, 0, 0});
        surface.setColor(night ? 0xFF201E27 : 0xFFFAF9FF);
        scroll.setBackground(surface);
        scroll.addView(body);
        TextView heading = new TextView(mLauncher);
        heading.setText(mCountLabel.getText());
        heading.setTextColor(night ? Color.WHITE : 0xFF242136);
        heading.setTextSize(18);
        heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.CENTER);
        body.addView(heading, -1, dp(48));
        appear(heading, 0);
        List<Runnable> actions = new ArrayList<>();
        List<Integer> titles = new ArrayList<>();
        List<Integer> icons = new ArrayList<>();
        if (selection.size() == 1 && selection.get(0).view instanceof BubbleTextView icon
                && icon.canShowLongPressPopup()) {
            titles.add(R.string.selection_shortcuts);
            icons.add(R.drawable.ic_edit);
            actions.add(() -> {
                if (icon.isAttachedToWindow()) PopupContainerWithArrow.showForIcon(icon);
            });
        }
        if (allFolderAcceptable(selection)) {
            if (selection.size() > 1) {
                titles.add(R.string.multi_select_group);
                icons.add(R.drawable.ic_apps);
                actions.add(this::groupSelected);
            }
            titles.add(R.string.multi_select_add_to_folder);
            icons.add(R.drawable.ic_folder);
            actions.add(this::showAddToFolderPicker);
        }
        titles.add(R.string.multi_select_move_to_screen);
        icons.add(R.drawable.ic_home_pin);
        actions.add(this::showMoveToScreenPicker);
        titles.add(R.string.multi_select_remove);
        icons.add(R.drawable.ic_remove_no_shadow);
        actions.add(this::removeSelected);
        LinearLayout row = null;
        for (int i = 0; i < titles.size(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(mLauncher);
                body.addView(row, -1, dp(104));
            }
            Runnable action = actions.get(i);
            tile(row, icons.get(i), titles.get(i), i == titles.size() - 1 ? 3 : i, () -> {
                sheet.dismiss();
                if (canAct()) action.run();
            });
            appear(row.getChildAt(row.getChildCount() - 1), i);
        }
        TextView cancel = new TextView(mLauncher);
        cancel.setText(android.R.string.cancel);
        cancel.setGravity(Gravity.CENTER);
        cancel.setTextColor(night ? Color.WHITE : 0xFF37314D);
        cancel.setTextSize(16);
        cancel.setOnClickListener(v -> sheet.dismiss());
        pressFeedback(cancel);
        body.addView(cancel, -1, dp(52));
        appear(cancel, titles.size() + 1);
        sheet.setContentView(scroll);
        android.view.Window window = sheet.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        window.setDimAmount(.32f);
        window.setLayout(Math.min(mLauncher.getDragLayer().getWidth(), dp(560)), -2);
        sheet.show();
        if (motionEnabled()) {
            scroll.setTranslationY(dp(44));
            scroll.setAlpha(0f);
            scroll.animate().translationY(0f).alpha(1f).setDuration(320)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f))
                    .start();
        }
    }

    private void done() {
        mLauncher.getStateManager().goToState(NORMAL);
    }

    // ------------------------------------------------------------------ actions

    /** Group: create a new folder at the first selected item and put all selected in it. */
    private void groupSelected() {
        if (!canAct()) {
            return;
        }
        List<SelectedItem> items = resolveSelected();
        if (items.size() < 2) {
            toast(R.string.multi_select_need_two);
            updateActionBar();
            return;
        }
        if (!allFolderAcceptable(items)) {
            toast(R.string.multi_select_folder_not_allowed);
            return;
        }
        SelectedItem anchor = items.get(0);
        CellLayout layout = mLauncher.getWorkspace().getScreenWithId(anchor.info.screenId);
        if (layout == null) {
            toast(R.string.multi_select_failed);
            return;
        }
        try {
            Workspace<?> workspace = mLauncher.getWorkspace();
            for (SelectedItem item : items) {
                workspace.removeWorkspaceItem(item.view);
            }
            FolderIcon folderIcon = mLauncher.addFolder(layout, CONTAINER_DESKTOP,
                    anchor.info.screenId, anchor.info.cellX, anchor.info.cellY);
            int rank = 0;
            for (SelectedItem item : items) {
                item.info.cellX = -1;
                item.info.cellY = -1;
                folderIcon.getFolder().addFolderContent(item.info, rank++, false);
            }
        } catch (RuntimeException e) {
            toast(R.string.multi_select_failed);
            return;
        }
        finishAction();
    }

    /** Add to folder: pick an existing desktop folder, then move all selected into it. */
    private void showAddToFolderPicker() {
        if (!canAct()) {
            return;
        }
        List<SelectedItem> items = resolveSelected();
        if (items.isEmpty()) {
            updateActionBar();
            return;
        }
        if (!allFolderAcceptable(items)) {
            toast(R.string.multi_select_folder_not_allowed);
            return;
        }
        List<FolderIcon> folders = desktopFolders();
        if (folders.isEmpty()) {
            toast(R.string.multi_select_no_folders);
            return;
        }
        CharSequence[] labels = new CharSequence[folders.size()];
        for (int i = 0; i < folders.size(); i++) {
            FolderInfo info = folders.get(i).mInfo;
            CharSequence title = TextUtils.isEmpty(info.title)
                    ? mLauncher.getString(R.string.multi_select_folder_fallback)
                    : info.title;
            labels[i] = mLauncher.getString(R.string.multi_select_folder_entry,
                    title, info.getContents().size());
        }
        new AlertDialog.Builder(mLauncher)
                .setTitle(R.string.multi_select_choose_folder)
                .setItems(labels, (dialog, which) -> addToFolder(folders.get(which)))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void addToFolder(FolderIcon folderIcon) {
        if (!canAct()) {
            return;
        }
        List<SelectedItem> items = resolveSelected();
        if (items.isEmpty() || !allFolderAcceptable(items)
                || mSelection.contains(folderIcon.mInfo.id)) {
            toast(R.string.multi_select_failed);
            return;
        }
        try {
            Workspace<?> workspace = mLauncher.getWorkspace();
            for (SelectedItem item : items) {
                workspace.removeWorkspaceItem(item.view);
            }
            int rank = folderIcon.mInfo.getContents().size();
            for (SelectedItem item : items) {
                item.info.cellX = -1;
                item.info.cellY = -1;
                folderIcon.getFolder().addFolderContent(item.info, rank++, false);
            }
        } catch (RuntimeException e) {
            toast(R.string.multi_select_failed);
            return;
        }
        finishAction();
    }

    private List<FolderIcon> desktopFolders() {
        List<FolderIcon> folders = new ArrayList<>();
        Workspace<?> workspace = mLauncher.getWorkspace();
        IntArray screenOrder = workspace.getScreenOrder();
        for (int i = 0; i < screenOrder.size(); i++) {
            CellLayout layout = workspace.getScreenWithId(screenOrder.get(i));
            if (layout == null) {
                continue;
            }
            ShortcutAndWidgetContainer container = layout.getShortcutsAndWidgets();
            for (int j = 0; j < container.getChildCount(); j++) {
                View child = container.getChildAt(j);
                if (child instanceof FolderIcon
                        && ((FolderIcon) child).mInfo.container == CONTAINER_DESKTOP) {
                    folders.add((FolderIcon) child);
                }
            }
        }
        return folders;
    }

    /** Move to screen: pick an existing screen; preflight space before moving anything. */
    private void showMoveToScreenPicker() {
        if (!canAct()) {
            return;
        }
        if (resolveSelected().isEmpty()) {
            updateActionBar();
            return;
        }
        IntArray screenOrder = mLauncher.getWorkspace().getScreenOrder();
        CharSequence[] labels = new CharSequence[screenOrder.size()];
        for (int i = 0; i < screenOrder.size(); i++) {
            labels[i] = mLauncher.getString(R.string.edit_mode_page_strip_page, i + 1);
        }
        new AlertDialog.Builder(mLauncher)
                .setTitle(R.string.multi_select_choose_screen)
                .setItems(labels, (dialog, which) -> moveToScreen(screenOrder.get(which)))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void moveToScreen(int targetScreenId) {
        if (!canAct()) {
            return;
        }
        Workspace<?> workspace = mLauncher.getWorkspace();
        CellLayout target = workspace.getScreenWithId(targetScreenId);
        List<SelectedItem> items = resolveSelected();
        if (target == null || items.isEmpty()) {
            toast(R.string.multi_select_failed);
            return;
        }
        // Occupancy preflight: reserve cells sequentially, abort-all if anything
        // does not fit. Items already on the target screen stay where they are.
        int countX = target.getCountX();
        int countY = target.getCountY();
        boolean[][] occupied = new boolean[countY][countX];
        ShortcutAndWidgetContainer container = target.getShortcutsAndWidgets();
        for (int i = 0; i < container.getChildCount(); i++) {
            Object tag = container.getChildAt(i).getTag();
            if (tag instanceof ItemInfo) {
                ItemInfo info = (ItemInfo) tag;
                markOccupied(occupied, info.cellX, info.cellY, info.spanX, info.spanY);
            }
        }
        List<SelectedItem> moving = new ArrayList<>();
        List<int[]> destinations = new ArrayList<>();
        for (SelectedItem item : items) {
            if (item.info.screenId == targetScreenId) {
                continue;
            }
            int[] cell = findVacant(occupied, item.info.spanX, item.info.spanY);
            if (cell == null) {
                toast(R.string.multi_select_no_space);
                return;
            }
            markOccupied(occupied, cell[0], cell[1], item.info.spanX, item.info.spanY);
            moving.add(item);
            destinations.add(cell);
        }
        if (moving.isEmpty()) {
            finishAction();
            return;
        }
        applyMove(target, moving, destinations);
    }

    private CellLayout previewTarget;
    private int previewX, previewY;
    private final List<Drawable> preview = new ArrayList<>();

    void clearPreview() {
        if (previewTarget == null) return;
        for (Drawable d : preview) previewTarget.getOverlay().remove(d);
        preview.clear();
        previewTarget = null;
    }

    private void showPreview(CellLayout target, int x, int y,
            List<SelectedItem> moving, List<int[]> destinations) {
        previewTarget = target;
        previewX = x;
        previewY = y;
        boolean valid = moving != null;
        for (int i = 0; i < (valid ? moving.size() : 1); i++) {
            Rect rect = new Rect();
            ItemInfo info = valid ? moving.get(i).info : null;
            int[] cell = valid ? destinations.get(i) : new int[]{x, y};
            int span = valid ? info.spanX : 1;
            int column = target.getShortcutsAndWidgets().invertLayoutHorizontally()
                    ? target.getCountX() - cell[0] - span : cell[0];
            target.cellToRect(column, cell[1], span, valid ? info.spanY : 1, rect);
            rect.inset(dp(4), dp(4));
            GradientDrawable tile = new GradientDrawable();
            tile.setColor(valid ? 0x5034DCCA : 0x60F93754);
            tile.setStroke(dp(2), valid ? 0xFFF3FFFD : 0xFFFF6273);
            tile.setCornerRadius(dp(18));
            tile.setBounds(rect);
            preview.add(tile);
            target.getOverlay().add(tile);
            if (valid) {
                BadgeDrawable number = new BadgeDrawable(selectionNumber(info.id), 0xFF145953);
                int cx = rect.centerX(), cy = rect.centerY(), r = dp(14);
                number.setBounds(cx - r, cy - r, cx + r, cy + r);
                preview.add(number);
                target.getOverlay().add(number);
            }
        }
    }

    boolean placeSelection(CellLayout target, int anchorId, int count, int x, int y, boolean commit) {
        if (!commit && previewTarget == target && previewX == x && previewY == y) return true;
        clearPreview();
        if (!canAct() || mLauncher.isWorkspaceLoading()) return false;
        List<SelectedItem> moving = resolveSelected();
        if (moving.size() != count || !mSelection.contains(anchorId)) {
            updateActionBar();
            return false;
        }
        // Place the held icon first, then larger spans before single cells.
        moving.sort(Comparator.comparingInt((SelectedItem item) ->
                item.info.id == anchorId ? Integer.MIN_VALUE : -item.info.spanX * item.info.spanY));
        ItemInfo anchor = moving.get(0).info;
        int startX = Math.max(0, Math.min(x - anchor.spanX / 2, target.getCountX() - anchor.spanX));
        int startY = Math.max(0, Math.min(y - anchor.spanY / 2, target.getCountY() - anchor.spanY));
        boolean[][] occupied = new boolean[target.getCountY()][target.getCountX()];
        ShortcutAndWidgetContainer container = target.getShortcutsAndWidgets();
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child.getTag() instanceof ItemInfo info && mSelection.contains(info.id)) continue;
            if (!(child.getLayoutParams() instanceof
                    com.android.launcher3.celllayout.CellLayoutLayoutParams lp)) return false;
            markOccupied(occupied, lp.getCellX(), lp.getCellY(), lp.cellHSpan, lp.cellVSpan);
        }
        List<int[]> destinations = new ArrayList<>();
        for (SelectedItem item : moving) {
            ItemInfo info = item.info;
            if (!(item.view.getParent() instanceof ShortcutAndWidgetContainer)) return false;
            int[] cell = SelectionPlacement.reserve(occupied, info.spanX, info.spanY,
                    startX, startY, info == anchor);
            if (cell == null) {
                if (commit) toast(R.string.multi_select_no_space);
                else showPreview(target, x, y, null, null);
                return false;
            }
            destinations.add(cell);
        }
        if (commit) return applyMove(target, moving, destinations);
        showPreview(target, x, y, moving, destinations);
        return true;
    }

    private boolean applyMove(CellLayout target, List<SelectedItem> moving,
            List<int[]> destinations) {
        Workspace<?> workspace = mLauncher.getWorkspace();
        int targetScreenId = workspace.getCellLayoutId(target);
        if (WorkspaceLayoutManager.EXTRA_EMPTY_SCREEN_IDS.contains(targetScreenId)) {
            workspace.commitExtraEmptyScreens();
            targetScreenId = workspace.getCellLayoutId(target);
        }
        if (targetScreenId < 0 || workspace.getScreenWithId(targetScreenId) != target) return false;
        // Vacate every source first. A destination can overlap another selected source.
        for (SelectedItem item : moving) workspace.removeWorkspaceItem(item.view);
        ArrayList<ItemInfo> movedInfos = new ArrayList<>();
        for (int i = 0; i < moving.size(); i++) {
            SelectedItem item = moving.get(i);
            int[] cell = destinations.get(i);
            item.info.cellX = cell[0];
            item.info.cellY = cell[1];
            item.info.screenId = targetScreenId;
            workspace.addInScreen(item.view, CONTAINER_DESKTOP, targetScreenId,
                    cell[0], cell[1], item.info.spanX, item.info.spanY);
            movedInfos.add(item.info);
            if (!motionEnabled()) continue;
            android.view.animation.Animation settle = new android.view.animation.ScaleAnimation(
                    .74f, 1f, .74f, 1f, android.view.animation.Animation.RELATIVE_TO_SELF, .5f,
                    android.view.animation.Animation.RELATIVE_TO_SELF, .5f);
            settle.setInterpolator(new android.view.animation.OvershootInterpolator(1.35f));
            settle.setStartOffset(Math.min(i, 8) * 26L);
            settle.setDuration(260);
            item.view.startAnimation(settle);
        }
        mLauncher.getModelWriter().moveItemsInDatabase(movedInfos, CONTAINER_DESKTOP,
                targetScreenId);
        finishAction();
        return true;
    }

    private static void markOccupied(boolean[][] occupied, int x, int y, int spanX, int spanY) {
        for (int dy = 0; dy < spanY; dy++) {
            for (int dx = 0; dx < spanX; dx++) {
                int cx = x + dx;
                int cy = y + dy;
                if (cy >= 0 && cy < occupied.length && cx >= 0 && cx < occupied[cy].length) {
                    occupied[cy][cx] = true;
                }
            }
        }
    }

    @Nullable
    private static int[] findVacant(boolean[][] occupied, int spanX, int spanY) {
        int countY = occupied.length;
        int countX = countY == 0 ? 0 : occupied[0].length;
        for (int y = 0; y + spanY <= countY; y++) {
            for (int x = 0; x + spanX <= countX; x++) {
                boolean free = true;
                for (int dy = 0; dy < spanY && free; dy++) {
                    for (int dx = 0; dx < spanX; dx++) {
                        if (occupied[y + dy][x + dx]) {
                            free = false;
                            break;
                        }
                    }
                }
                if (free) {
                    return new int[]{x, y};
                }
            }
        }
        return null;
    }

    /** Remove: confirm (per preference), then remove each selected item from home. */
    private void removeSelected() {
        if (!canAct()) {
            return;
        }
        List<SelectedItem> items = resolveSelected();
        if (items.isEmpty()) {
            updateActionBar();
            return;
        }
        boolean confirm = PreferenceManager.getInstance(mLauncher)
                .getMultiSelectConfirmRemove().get();
        if (!confirm) {
            doRemove(items);
            return;
        }
        new AlertDialog.Builder(mLauncher)
                .setTitle(R.string.multi_select_remove_title)
                .setMessage(mLauncher.getString(
                        R.string.multi_select_remove_message, items.size()))
                .setPositiveButton(R.string.multi_select_remove,
                        (dialog, which) -> doRemove(resolveSelected()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void doRemove(List<SelectedItem> items) {
        if (!canAct()) {
            return;
        }
        for (SelectedItem item : items) {
            mLauncher.removeItem(item.view, item.info, true, "multi-select remove");
        }
        finishAction();
    }

    private boolean allFolderAcceptable(List<SelectedItem> items) {
        for (SelectedItem item : items) {
            if (!FolderInfo.willAcceptItemType(item.info.itemType)
                    || item.info instanceof FolderInfo) {
                return false;
            }
        }
        return true;
    }

    /** After a successful action: clear selection, tidy empty screens and the page strip. */
    private void finishAction() {
        clearSelection();
        updateActionBar();
        Workspace<?> workspace = mLauncher.getWorkspace();
        workspace.removeExtraEmptyScreenDelayed(600, false, null);
        workspace.postDelayed(() -> {
            refreshBadges();
            View strip = mLauncher.getDragLayer().findViewById(R.id.edit_mode_page_strip);
            if (strip instanceof EditModePageStrip) {
                ((EditModePageStrip) strip).refreshItems();
            }
        }, 700);
    }

    // ------------------------------------------------------------------ helpers

    private int dp(int value) {
        return Math.round(value * mLauncher.getResources().getDisplayMetrics().density);
    }

    private void toast(int messageRes) {
        Toast.makeText(mLauncher, messageRes, Toast.LENGTH_SHORT).show();
    }
}
