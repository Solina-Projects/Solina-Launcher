/*
 * Copyright 2022, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.preferences.destinations

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.LawnchairApp
import app.lawnchair.data.iconoverride.IconOverrideRepository
import app.lawnchair.feed.FeedCardType
import app.lawnchair.feed.SolinaFeedStore
import app.lawnchair.nexuslauncher.OverlayCallbackImpl
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.previews.SolinaDesktopPreviews
import app.lawnchair.theme.color.ColorMode
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.AppOpenStylePreview
import app.lawnchair.ui.preferences.components.DummyLauncherBox
import app.lawnchair.ui.preferences.components.DummyLauncherLayout
import app.lawnchair.ui.preferences.components.FeedPreference
import app.lawnchair.ui.preferences.components.GestureHandlerPreference
import app.lawnchair.ui.preferences.components.HomeLayoutSettings
import app.lawnchair.ui.preferences.components.HomeLivePreview
import app.lawnchair.ui.preferences.components.HomeScrollEffectPreview
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.OverlayHandlerPreference
import app.lawnchair.ui.preferences.components.WallpaperPreview
import app.lawnchair.ui.preferences.components.WithWallpaper
import app.lawnchair.ui.preferences.components.clipToPercentage
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.createPreviewIdp
import app.lawnchair.ui.preferences.components.layout.DividerColumn
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceGroupHeading
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.HomeScreenGrid
import app.lawnchair.util.collectAsStateBlocking
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.celllayout.CellPosMapper
import kotlinx.coroutines.launch

object HomeScreenRoutes {
    const val GRID = "grid"
    const val POPUP_EDITOR = "popup_editor"
}

@Composable
fun HomeScreenPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    PreferenceLayout(
        label = stringResource(id = R.string.home_screen_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        val lockHomeScreenAdapter = prefs2.lockHomeScreen.getAdapter()
        val showDeckLayout = prefs2.showDeckLayout.getAdapter().state.value

        if (showDeckLayout) {
            HomeLayoutSettings()
        }

        // Live home preview (batch 8): reads the same preferences the
        // settings below write, so it updates as the user changes them.
        val showLivePreview = prefs.livePreviewsInSettings.getAdapter().state.value
        val homeColumns by prefs.workspaceColumns.getAdapter()
        val homeRows by prefs.workspaceRows.getAdapter()
        val homeIconSizeFactor by prefs2.homeIconSizeFactor.getAdapter()
        val showHomeLabels = prefs2.showIconLabelsOnHomeScreen.getAdapter().state.value
        ExpandAndShrink(visible = showLivePreview) {
            HomeLivePreview(
                columns = homeColumns,
                rows = homeRows,
                iconSizeFactor = homeIconSizeFactor,
                showLabels = showHomeLabels,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        PreferenceGroup(heading = stringResource(id = R.string.general_label)) {
            val addIconToHomeAdapter = prefs.addIconToHome.getAdapter()
            val isDeckLayoutAdapter = prefs2.deckLayout.getAdapter()
            ExpandAndShrink(visible = !isDeckLayoutAdapter.state.value) {
                SwitchPreference(
                    checked = (!lockHomeScreenAdapter.state.value && addIconToHomeAdapter.state.value) || isDeckLayoutAdapter.state.value,
                    onCheckedChange = addIconToHomeAdapter::onChange,
                    label = stringResource(id = R.string.auto_add_shortcuts_label),
                    description = if (lockHomeScreenAdapter.state.value) stringResource(id = R.string.home_screen_locked) else null,
                    enabled = lockHomeScreenAdapter.state.value.not(),
                )
            }
            GestureHandlerPreference(
                adapter = prefs2.doubleTapGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_double_tap),
            )
            SwitchPreference(
                prefs.infiniteScrolling.getAdapter(),
                label = stringResource(id = R.string.infinite_scrolling_label),
                description = stringResource(id = R.string.infinite_scrolling_description),
            )
            // Solina (Supernova borrow batch 9): Desktop Previews — an overlay with a
            // thumbnail of every home page; tapping one jumps to that page.
            ClickablePreference(
                label = stringResource(id = R.string.solina_desktop_previews),
                subtitle = stringResource(id = R.string.solina_desktop_previews_description),
                onClick = {
                    val launcher = Launcher.ACTIVITY_TRACKER.getCreatedContext() as? Launcher
                    if (launcher != null) {
                        SolinaDesktopPreviews.show(launcher)
                    } else {
                        Toast.makeText(
                            context,
                            R.string.solina_desktop_previews_unavailable,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.home_screen_actions)) {
            ClickablePreference(
                label = stringResource(id = R.string.remove_all_views_from_home_screen),
                // Solina (Supernova borrow batch 9): removing every view changes the
                // layout, so it is guarded while the desktop is locked.
                confirmationText = if (lockHomeScreenAdapter.state.value) {
                    null
                } else {
                    stringResource(id = R.string.remove_all_views_from_home_screen_desc)
                },
                onClick = {
                    if (lockHomeScreenAdapter.state.value) {
                        Toast.makeText(
                            context,
                            R.string.home_screen_locked,
                            Toast.LENGTH_SHORT,
                        ).show()
                    } else {
                        scope.launch {
                            clearAllViewsFromHomeScreen(
                                context,
                                LauncherSettings.Favorites.CONTAINER_DESKTOP,
                            )
                        }
                    }
                },
            )
        }
        val feedAvailable = OverlayCallbackImpl.minusOneAvailable(LocalContext.current)
        val enableFeedAdapter = prefs2.enableFeed.getAdapter()
        val solinaFeedAdapter = prefs.solinaFeedEnabled.getAdapter()
        val solinaFeedEnabled = solinaFeedAdapter.state.value
        PreferenceGroup(heading = stringResource(id = R.string.minus_one)) {
            SwitchPreference(
                adapter = enableFeedAdapter,
                label = stringResource(id = R.string.minus_one_enable),
                description = if (feedAvailable) null else stringResource(id = R.string.minus_one_unavailable),
                enabled = feedAvailable && !solinaFeedEnabled,
            )
            ExpandAndShrink(visible = feedAvailable && enableFeedAdapter.state.value && !solinaFeedEnabled) {
                FeedPreference()
            }
            SwitchPreference(
                adapter = solinaFeedAdapter,
                label = stringResource(id = R.string.solina_feed_enable),
                description = stringResource(id = R.string.solina_feed_enable_description),
            )
            ExpandAndShrink(visible = solinaFeedEnabled) {
                var feedCards by remember(solinaFeedEnabled) {
                    mutableStateOf(SolinaFeedStore.load(context))
                }
                val cardEnabled = { type: FeedCardType ->
                    feedCards.find { it.type == type }?.enabled == true
                }
                val onCardToggle = { type: FeedCardType, enabled: Boolean ->
                    SolinaFeedStore.setEnabled(context, type, enabled)
                    feedCards = SolinaFeedStore.load(context)
                }
                SwitchPreference(
                    checked = cardEnabled(FeedCardType.CALENDAR),
                    onCheckedChange = { onCardToggle(FeedCardType.CALENDAR, it) },
                    label = stringResource(id = R.string.solina_feed_card_calendar),
                    description = stringResource(id = R.string.solina_feed_card_calendar_description),
                )
                SwitchPreference(
                    checked = cardEnabled(FeedCardType.MEDIA),
                    onCheckedChange = { onCardToggle(FeedCardType.MEDIA, it) },
                    label = stringResource(id = R.string.solina_feed_card_media),
                    description = stringResource(id = R.string.solina_feed_card_media_description),
                )
                SwitchPreference(
                    checked = cardEnabled(FeedCardType.CONTACTS),
                    onCheckedChange = { onCardToggle(FeedCardType.CONTACTS, it) },
                    label = stringResource(id = R.string.solina_feed_card_contacts),
                    description = stringResource(id = R.string.solina_feed_card_contacts_description),
                )
                SwitchPreference(
                    checked = cardEnabled(FeedCardType.CUSTOM),
                    onCheckedChange = { onCardToggle(FeedCardType.CUSTOM, it) },
                    label = stringResource(id = R.string.solina_feed_card_custom),
                    description = stringResource(id = R.string.solina_feed_card_custom_description),
                )
            }
        }
        val pageTransitionEntries = remember {
            listOf(
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("none") { stringResource(R.string.workspace_transition_none) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("simple") { stringResource(R.string.workspace_transition_simple) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("zoom") { stringResource(R.string.workspace_transition_zoom) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("accordion") { stringResource(R.string.workspace_transition_accordion) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("flip") { stringResource(R.string.workspace_transition_flip) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("depth") { stringResource(R.string.workspace_transition_depth_effect) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("cube") { stringResource(R.string.workspace_transition_cube) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("card_stack") { stringResource(R.string.workspace_transition_card_stack) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("tablet") { stringResource(R.string.workspace_transition_tablet) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("revolving_door") { stringResource(R.string.workspace_transition_revolving_door) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("flip_vertical") { stringResource(R.string.workspace_transition_flip_vertical) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("in_and_out") { stringResource(R.string.workspace_transition_in_and_out) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("glass") { stringResource(R.string.workspace_transition_glass) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("wipe") { stringResource(R.string.workspace_transition_wipe) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("zoom_fade") { stringResource(R.string.workspace_transition_zoom_fade) },
                app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("throw") { stringResource(R.string.workspace_transition_throw) },
            )
        }
        val pageTransitionAdapter = prefs.workspacePageTransition.getAdapter()
        val transitionIntensityAdapter = prefs.workspaceTransitionIntensity.getAdapter()
        val solinaMotionEnabled = prefs.solimaMotion.getAdapter().state.value
        PreferenceGroup(heading = stringResource(R.string.style)) {
            HomeScreenTextColorPreference()
            OverlayHandlerPreference(
                adapter = prefs2.closingAppOverlay.getAdapter(),
                label = stringResource(id = R.string.app_closing_animation),
            )
            app.lawnchair.ui.preferences.components.controls.ListPreference(
                adapter = pageTransitionAdapter,
                entries = pageTransitionEntries,
                label = stringResource(id = R.string.workspace_page_transition_label),
            )
            ExpandAndShrink(visible = pageTransitionAdapter.state.value != "none") {
                SliderPreference(
                    label = stringResource(id = R.string.workspace_transition_intensity_label),
                    adapter = transitionIntensityAdapter,
                    step = 0.1f,
                    valueRange = 0.5f..1.5f,
                    showAsPercentage = true,
                )
            }
            ExpandAndShrink(visible = showLivePreview && pageTransitionAdapter.state.value != "none") {
                HomeScrollEffectPreview(
                    effect = pageTransitionAdapter.state.value,
                    intensity = transitionIntensityAdapter.state.value,
                    motionEnabled = solinaMotionEnabled,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            // Solina app-open animation styles + global animation speed (batch 2).
            val appOpenStyleEntries = remember {
                listOf(
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("system") { stringResource(R.string.app_open_animation_system) },
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("circle") { stringResource(R.string.app_open_animation_circle) },
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("adaptive_icon") { stringResource(R.string.app_open_animation_adaptive_icon) },
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("reveal") { stringResource(R.string.app_open_animation_reveal) },
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("slide_up") { stringResource(R.string.app_open_animation_slide_up) },
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("zoom") { stringResource(R.string.app_open_animation_zoom) },
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("blink") { stringResource(R.string.app_open_animation_blink) },
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("slide_left") { stringResource(R.string.app_open_animation_slide_left) },
                )
            }
            val appOpenStyleAdapter = prefs.appOpenAnimationStyle.getAdapter()
            val animationSpeedEntries = remember {
                listOf(
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("relaxed") { stringResource(R.string.animation_speed_relaxed) },
                    app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry("fast") { stringResource(R.string.animation_speed_fast) },
                )
            }
            val animationSpeedAdapter = prefs.solinaAnimationSpeed.getAdapter()
            ListPreference(
                adapter = appOpenStyleAdapter,
                entries = appOpenStyleEntries,
                label = stringResource(id = R.string.app_open_animation_label),
            )
            ListPreference(
                adapter = animationSpeedAdapter,
                entries = animationSpeedEntries,
                label = stringResource(id = R.string.animation_speed_label),
            )
            ExpandAndShrink(visible = showLivePreview) {
                AppOpenStylePreview(
                    style = appOpenStyleAdapter.state.value,
                    speed = animationSpeedAdapter.state.value,
                    motionEnabled = solinaMotionEnabled,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.wallpaper)) {
            SwitchPreference(
                prefs.wallpaperScrolling.getAdapter(),
                label = stringResource(id = R.string.wallpaper_scrolling_label),
            )
            ExpandAndShrink(visible = Utilities.ATLEAST_R) {
                SwitchPreference(
                    prefs2.wallpaperDepthEffect.getAdapter(),
                    label = stringResource(id = R.string.wallpaper_depth_effect_label),
                    description = stringResource(id = R.string.wallpaper_depth_effect_description),
                )
            }
            SwitchPreference(
                adapter = prefs2.showTopShadow.getAdapter(),
                label = stringResource(id = R.string.show_sys_ui_scrim),
            )
        }
        val columns by prefs.workspaceColumns.getAdapter()
        val rows by prefs.workspaceRows.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.layout)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.home_screen_grid),
                destination = HomeScreenGrid,
                subtitle = stringResource(id = R.string.x_by_y, columns, rows),
            )
            SliderPreference(
                label = stringResource(id = R.string.horizontal_padding_label),
                adapter = prefs2.workspacePaddingHorizontalFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0F..2F,
                showAsPercentage = true,
            )
            SliderPreference(
                label = stringResource(id = R.string.vertical_padding_label),
                adapter = prefs2.workspacePaddingVerticalFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0F..2F,
                showAsPercentage = true,
            )
            SwitchPreference(
                adapter = lockHomeScreenAdapter,
                label = stringResource(id = R.string.home_screen_lock),
                description = stringResource(id = R.string.home_screen_lock_description),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.popup_menu)) {
            LauncherPopupPreferenceItem()
        }
        val showStatusBarAdapter = prefs2.showStatusBar.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.status_bar_label)) {
            SwitchPreference(
                adapter = showStatusBarAdapter,
                label = stringResource(id = R.string.show_status_bar),
            )
            ExpandAndShrink(visible = showStatusBarAdapter.state.value) {
                SwitchPreference(
                    adapter = prefs2.darkStatusBar.getAdapter(),
                    label = stringResource(id = R.string.dark_status_bar_label),
                )
            }
            ExpandAndShrink(visible = showStatusBarAdapter.state.value && LawnchairApp.isRecentsEnabled) {
                SwitchPreference(
                    adapter = prefs2.statusBarClock.getAdapter(),
                    label = stringResource(id = R.string.status_bar_clock_label),
                    description = stringResource(id = R.string.status_bar_clock_description),
                )
            }
        }
        val homeScreenLabelsAdapter = prefs2.showIconLabelsOnHomeScreen.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.icons)) {
            SliderPreference(
                label = stringResource(id = R.string.icon_sizes),
                adapter = prefs2.homeIconSizeFactor.getAdapter(),
                step = 0.1f,
                valueRange = 0.5F..1.5F,
                showAsPercentage = true,
            )
            SwitchPreference(
                adapter = homeScreenLabelsAdapter,
                label = stringResource(id = R.string.show_labels),
            )
            ExpandAndShrink(visible = homeScreenLabelsAdapter.state.value) {
                Column {
                    SliderPreference(
                        label = stringResource(id = R.string.label_size),
                        adapter = prefs2.homeIconLabelSizeFactor.getAdapter(),
                        step = 0.1f,
                        valueRange = 0.5F..1.5F,
                        showAsPercentage = true,
                    )
                    SliderPreference(
                        label = stringResource(id = R.string.home_label_vertical_offset),
                        adapter = prefs2.homeIconLabelVerticalOffset.getAdapter(),
                        step = 1f,
                        valueRange = -16f..16f,
                        showUnit = "dp",
                    )
                    ColorPreference(preference = prefs2.homeIconLabelColor)
                }
            }
        }
        val overrideRepo = IconOverrideRepository.INSTANCE.get(LocalContext.current)
        val customIconsCount by remember { overrideRepo.observeCount() }.collectAsStateBlocking()
        if (customIconsCount > 0) {
            PreferenceGroup {
                ClickablePreference(
                    label = stringResource(id = R.string.reset_custom_icons),
                    confirmationText = stringResource(id = R.string.reset_custom_icons_confirmation),
                    onClick = { scope.launch { overrideRepo.deleteAll() } },
                )
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.widget_button_text)) {
            SwitchPreference(
                adapter = prefs2.roundedWidgets.getAdapter(),
                label = stringResource(id = R.string.force_rounded_widgets),
            )
            SwitchPreference(
                adapter = prefs2.allowWidgetOverlap.getAdapter(),
                label = stringResource(id = R.string.allow_widget_overlap),
            )
            SwitchPreference(
                adapter = prefs2.widgetUnlimitedSize.getAdapter(),
                label = stringResource(id = R.string.widget_unlimited_size_label),
                description = stringResource(id = R.string.widget_unlimited_size_description),
            )
            SwitchPreference(
                adapter = prefs2.forceWidgetResize.getAdapter(),
                label = stringResource(id = R.string.force_widget_resize_label),
                description = stringResource(id = R.string.force_widget_resize_description),
            )
            SliderPreference(
                label = stringResource(id = R.string.widget_padding_label),
                adapter = prefs2.widgetPaddingFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0F..2F,
                showAsPercentage = true,
            )
        }
    }
}

private fun clearAllViewsFromHomeScreen(context: Context, type: Int) {
    val launcherModel = LauncherAppState.getInstance(context).model
    val modelWriter = launcherModel.getWriter(
        verifyChanges = false,
        cellPosMapper = CellPosMapper.DEFAULT,
        owner = null,
    )
    val isViewsRemoved = modelWriter.clearAllHomeScreenViewsByType(type)
    if (isViewsRemoved) {
        launcherModel.forceReload()
        Toast.makeText(
            context,
            R.string.home_screen_all_views_removed_msg,
            Toast.LENGTH_SHORT,
        ).show()
    }
}

@Composable
fun HomeScreenTextColorPreference(
    modifier: Modifier = Modifier,
) {
    ListPreference(
        adapter = preferenceManager2().workspaceTextColor.getAdapter(),
        entries = ColorMode.entries(),
        label = stringResource(id = R.string.home_screen_text_color),
        modifier = modifier,
    )
}

@Composable
fun ColumnScope.HomeScreenPreferencesPreview(modifier: Modifier = Modifier) {
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT) {
        val prefs = preferenceManager()
        val prefs2 = preferenceManager2()
        val adapters = listOf(
            prefs.workspaceColumns.getAdapter(),
            prefs.workspaceRows.getAdapter(),
            prefs2.homeIconSizeFactor.getAdapter(),
            prefs2.showIconLabelsOnHomeScreen.getAdapter(),
            prefs2.homeIconLabelSizeFactor.getAdapter(),
            prefs2.homeIconLabelVerticalOffset.getAdapter(),
            prefs2.homeIconLabelColor.getAdapter(),
            prefs2.workspacePaddingHorizontalFactor.getAdapter(),
            prefs2.workspacePaddingVerticalFactor.getAdapter(),
            prefs2.workspaceTextColor.getAdapter(),
            prefs2.showStatusBar.getAdapter(),
            prefs2.darkStatusBar.getAdapter(),
            prefs2.showTopShadow.getAdapter(),
        )
        PreferenceGroupHeading(
            heading = stringResource(id = R.string.preview_label),
        )
        DividerColumn(
            modifier = modifier.padding(horizontal = 16.dp),
        ) {
            WithWallpaper { wallpaper ->
                DummyLauncherBox(
                    modifier = Modifier
                        .weight(1f)
                        .align(Alignment.CenterHorizontally)
                        .clip(MaterialTheme.shapes.large)
                        .clipToPercentage(0.55f),
                ) {
                    WallpaperPreview(
                        wallpaper = wallpaper,
                        modifier = Modifier.fillMaxSize(),
                    )
                    key(adapters.map { it.state.value }.toTypedArray()) {
                        DummyLauncherLayout(
                            idp = createPreviewIdp {
                                copy(
                                    numColumns = prefs.workspaceColumns.get(),
                                    numRows = prefs.workspaceRows.get(),
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}
