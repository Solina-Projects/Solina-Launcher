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
package com.android.launcher3.allapps;

import android.content.Context;
import android.util.AttributeSet;
import android.view.WindowInsets;

import app.lawnchair.preferences2.PreferenceCacheExtensionsKt;
import app.lawnchair.preferences2.PreferenceManager2;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherState;
import com.android.launcher3.Utilities;
import com.android.launcher3.appprediction.PredictionRowView;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.statemanager.StateManager;

import java.util.ArrayList;
import java.util.List;

/**
 * AllAppsContainerView with launcher specific callbacks
 */
public class LauncherAllAppsContainerView extends ActivityAllAppsContainerView<Launcher> {

    public LauncherAllAppsContainerView(Context context) {
        this(context, null);
    }

    public LauncherAllAppsContainerView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LauncherAllAppsContainerView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    private final List<ItemInfo> mLatestSuggestedApps = new ArrayList<>();
    // The suggestion strip is an item of the main app list (first or last, by setting).
    private PredictionRowView<Launcher> mSuggestionView;

    private String getSuggestionPosition() {
        return PreferenceCacheExtensionsKt.firstCached(
                PreferenceManager2.getInstance(getContext()).getSuggestionPosition());
    }

    private boolean isSuggestionPositionBottom() {
        return "bottom".equals(getSuggestionPosition());
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        // floating_header_content.xml still inflates a legacy prediction row. The independent
        // suggestion component below replaces it, so keep the legacy row empty to avoid a
        // second, duplicated strip.
        PredictionRowView<?> legacyRow = getFloatingHeaderView()
                .findFixedRowByType(PredictionRowView.class);
        if (legacyRow != null) {
            legacyRow.setHeaderRowDisabled(true);
        }
        // The strip is an item of the main app list: it scrolls with the apps, stays where it
        // is while idle and is never hidden by the header's collapse behaviour.
        mSuggestionView = new PredictionRowView<>((Launcher) getContext());
        mSuggestionView.setup(null, FloatingHeaderRow.NO_ROWS, false);
        mSuggestionView.setPredictedApps(mLatestSuggestedApps);
        mAH.get(AdapterHolder.MAIN).mAppsList.setSuggestionComponent(
                mSuggestionView, !isSuggestionPositionBottom());
        if (app.lawnchair.preferences.PreferenceManager.getInstance(getContext())
                .getCardsPlayerEnabled().get()) {
            mPlayerCardController = new app.lawnchair.cards.PlayerCardController(
                    getContext(), controller -> {
                        onPlayerChanged(controller);
                        return kotlin.Unit.INSTANCE;
                    });
        }
    }

    private app.lawnchair.cards.PlayerCardController mPlayerCardController;
    private app.lawnchair.cards.PlayerCardView mPlayerCard;

    private void onPlayerChanged(android.media.session.MediaController controller) {
        if (controller != null) {
            if (mPlayerCard == null) {
                mPlayerCard = new app.lawnchair.cards.PlayerCardView(getContext());
            }
            mPlayerCard.bind(controller);
        }
        mAH.get(AdapterHolder.MAIN).mAppsList
                .setPlayerCard(controller == null ? null : mPlayerCard);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (mPlayerCardController != null) mPlayerCardController.refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mPlayerCardController != null) mPlayerCardController.stop();
        super.onDetachedFromWindow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        // Notification access may have just been granted in system settings.
        if (hasWindowFocus && mPlayerCardController != null) mPlayerCardController.refresh();
    }

    /** Returns the independent suggestion view, or null if not ready. */
    @androidx.annotation.Nullable
    public PredictionRowView<Launcher> getSuggestionView() {
        return mSuggestionView;
    }

    /** Updates the independent suggestion component with the latest model prediction items. */
    public void setSuggestedApps(List<ItemInfo> items) {
        mLatestSuggestedApps.clear();
        mLatestSuggestedApps.addAll(items);
        if (mSuggestionView != null) {
            mSuggestionView.setPredictedApps(mLatestSuggestedApps);
        }
    }

    @Override
    protected int computeNavBarScrimHeight(WindowInsets insets) {
        return Utilities.ATLEAST_Q ? insets.getTappableElementInsets().bottom : insets.getStableInsetBottom();
    }

    @Override
    public boolean isInAllApps() {
        return mActivityContext.getStateManager().isInStableState(LauncherState.ALL_APPS);
    }

    @Override
    public boolean shouldFloatingSearchBarBePillWhenUnfocused() {
        if (!isSearchBarFloating()) {
            return false;
        }
        Launcher launcher = mActivityContext;
        StateManager<LauncherState, Launcher> manager = launcher.getStateManager();
        if (manager.isInTransition() && manager.getTargetState() != null) {
            return manager.getTargetState().shouldFloatingSearchBarUsePillWhenUnfocused(launcher);
        }
        return manager.getCurrentStableState()
                .shouldFloatingSearchBarUsePillWhenUnfocused(launcher);
    }

    @Override
    public int getFloatingSearchBarRestingMarginBottom() {
        if (!isSearchBarFloating()) {
            return super.getFloatingSearchBarRestingMarginBottom();
        }
        Launcher launcher = mActivityContext;
        StateManager<LauncherState, Launcher> stateManager = launcher.getStateManager();

        // We want to rest at the current state's resting position, unless we are in transition and
        // the target state's resting position is higher (that way if we are closing the keyboard,
        // we can stop translating at that point).
        int currentStateMarginBottom = stateManager.getCurrentStableState()
                .getFloatingSearchBarRestingMarginBottom(launcher);
        int targetStateMarginBottom = -1;
        if (stateManager.isInTransition() && stateManager.getTargetState() != null) {
            targetStateMarginBottom = stateManager.getTargetState()
                    .getFloatingSearchBarRestingMarginBottom(launcher);
            if (targetStateMarginBottom < 0) {
                // Go ahead and move offscreen.
                return targetStateMarginBottom;
            }
        }
        return Math.max(targetStateMarginBottom, currentStateMarginBottom);
    }

    @Override
    public int getFloatingSearchBarRestingMarginStart() {
        if (!isSearchBarFloating()) {
            return super.getFloatingSearchBarRestingMarginStart();
        }

        StateManager<LauncherState, Launcher> stateManager = mActivityContext.getStateManager();

        // Special case to not expand the search bar when exiting All Apps on phones.
        if (stateManager.getCurrentStableState() == LauncherState.ALL_APPS
                && mActivityContext.getDeviceProfile().getDeviceProperties().isPhone()) {
            return LauncherState.ALL_APPS.getFloatingSearchBarRestingMarginStart(mActivityContext);
        }

        if (stateManager.isInTransition() && stateManager.getTargetState() != null) {
            return stateManager.getTargetState()
                    .getFloatingSearchBarRestingMarginStart(mActivityContext);
        }
        return stateManager.getCurrentStableState()
                .getFloatingSearchBarRestingMarginStart(mActivityContext);
    }

    @Override
    public int getFloatingSearchBarRestingMarginEnd() {
        if (!isSearchBarFloating()) {
            return super.getFloatingSearchBarRestingMarginEnd();
        }

        StateManager<LauncherState, Launcher> stateManager = mActivityContext.getStateManager();

        // Special case to not expand the search bar when exiting All Apps on phones.
        if (stateManager.getCurrentStableState() == LauncherState.ALL_APPS
                && mActivityContext.getDeviceProfile().getDeviceProperties().isPhone()) {
            return LauncherState.ALL_APPS.getFloatingSearchBarRestingMarginEnd(mActivityContext);
        }

        if (stateManager.isInTransition() && stateManager.getTargetState() != null) {
            return stateManager.getTargetState()
                    .getFloatingSearchBarRestingMarginEnd(mActivityContext);
        }
        return stateManager.getCurrentStableState()
                .getFloatingSearchBarRestingMarginEnd(mActivityContext);
    }
}
