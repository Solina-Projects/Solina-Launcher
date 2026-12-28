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
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Today
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.LawnchairApp
import app.lawnchair.data.iconoverride.IconOverrideRepository
import app.lawnchair.feed.FeedCardType
import app.lawnchair.feed.SolinaFeedStore
import app.lawnchair.nexuslauncher.OverlayCallbackImpl
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.previews.SolinaDesktopPreviews
import app.lawnchair.theme.color.ColorMode
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.FeedPreference
import app.lawnchair.ui.preferences.components.HomeLayoutSettings
import app.lawnchair.ui.preferences.components.HomeLivePreview
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ChoiceCard
import app.lawnchair.ui.preferences.components.controls.ChoiceCardsPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.AdvancedSection
import app.lawnchair.ui.preferences.components.layout.DividerColumn
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.layout.ResetSectionPreference
import app.lawnchair.ui.preferences.components.layout.reset
import app.lawnchair.ui.preferences.navigation.HomeScreenGrid
import app.lawnchair.ui.preferences.navigation.Predictions
import app.lawnchair.ui.preferences.navigation.Smartspace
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
        SectionHeader(
            style = SectionStyle.Home,
            status = stringResource(
                R.string.header_home_status,
                prefs.workspaceColumns.getAdapter().state.value,
                prefs.workspaceRows.getAdapter().state.value,
            ),
        )
        PreferenceGroup {
            HomeStylePreference(prefs.homeClassic.getAdapter())
        }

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

        val columns by prefs.workspaceColumns.getAdapter()
        val rows by prefs.workspaceRows.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.layout)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.home_screen_grid),
                icon = Icons.Rounded.GridView,
                destination = HomeScreenGrid,
                subtitle = stringResource(id = R.string.x_by_y, columns, rows),
            )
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
            // Home spacing is automatic and adaptive (HomeAdaptiveSpacing);
            // there are no manual horizontal/vertical padding sliders.
            SwitchPreference(
                adapter = lockHomeScreenAdapter,
                label = stringResource(id = R.string.home_screen_lock),
                description = stringResource(id = R.string.home_screen_lock_description),
            )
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
        PreferenceGroup {
            NavigationActionPreference(
                label = stringResource(id = R.string.smartspace_widget),
                icon = Icons.Rounded.Today,
                destination = Smartspace,
            )
            // With the deck layout the App drawer category is hidden, so keep suggestions reachable.
            if (prefs2.deckLayout.getAdapter().state.value) {
                NavigationActionPreference(
                    label = stringResource(id = R.string.suggestion_pref_screen_title),
                    icon = Icons.Rounded.AutoAwesome,
                    destination = Predictions,
                )
            }
        }

        PreferenceGroup(heading = stringResource(id = R.string.solina_home_wallpaper_heading)) {
            HomeScreenTextColorPreference()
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
        val feedAvailable = OverlayCallbackImpl.minusOneAvailable(LocalContext.current)
        val enableFeedAdapter = prefs2.enableFeed.getAdapter()
        val solinaFeedAdapter = prefs.solinaFeedEnabled.getAdapter()
        val solinaFeedEnabled = solinaFeedAdapter.state.value
        PreferenceGroup(heading = stringResource(id = R.string.minus_one)) {
            FeedSourcePreference(
                systemFeedAdapter = enableFeedAdapter,
                solinaFeedAdapter = solinaFeedAdapter,
                systemFeedAvailable = feedAvailable,
            )
            ExpandAndShrink(visible = feedAvailable && enableFeedAdapter.state.value && !solinaFeedEnabled) {
                FeedPreference()
            }
            ExpandAndShrink(visible = solinaFeedEnabled) {
                AdvancedSection(
                    title = stringResource(id = R.string.solina_feed_cards_heading),
                    searchLabels = listOf(
                        stringResource(id = R.string.solina_feed_card_calendar),
                        stringResource(id = R.string.solina_feed_card_media),
                        stringResource(id = R.string.solina_feed_card_contacts),
                        stringResource(id = R.string.solina_feed_card_custom),
                        stringResource(id = R.string.solina_feed_card_today),
                        stringResource(id = R.string.solina_feed_card_notes),
                        stringResource(id = R.string.solina_feed_card_countdown),
                        stringResource(id = R.string.solina_feed_card_device),
                    ),
                ) {
                    DividerColumn {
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
                        SwitchPreference(
                            checked = cardEnabled(FeedCardType.TODAY),
                            onCheckedChange = { onCardToggle(FeedCardType.TODAY, it) },
                            label = stringResource(id = R.string.solina_feed_card_today),
                            description = stringResource(id = R.string.solina_feed_card_today_description),
                        )
                        SwitchPreference(
                            checked = cardEnabled(FeedCardType.NOTES),
                            onCheckedChange = { onCardToggle(FeedCardType.NOTES, it) },
                            label = stringResource(id = R.string.solina_feed_card_notes),
                            description = stringResource(id = R.string.solina_feed_card_notes_description),
                        )
                        SwitchPreference(
                            checked = cardEnabled(FeedCardType.COUNTDOWN),
                            onCheckedChange = { onCardToggle(FeedCardType.COUNTDOWN, it) },
                            label = stringResource(id = R.string.solina_feed_card_countdown),
                            description = stringResource(id = R.string.solina_feed_card_countdown_description),
                        )
                        SwitchPreference(
                            checked = cardEnabled(FeedCardType.DEVICE),
                            onCheckedChange = { onCardToggle(FeedCardType.DEVICE, it) },
                            label = stringResource(id = R.string.solina_feed_card_device),
                            description = stringResource(id = R.string.solina_feed_card_device_description),
                        )
                    }
                }
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.solina_home_gestures_heading)) {
            SwitchPreference(
                prefs.infiniteScrolling.getAdapter(),
                label = stringResource(id = R.string.infinite_scrolling_label),
                description = stringResource(id = R.string.infinite_scrolling_description),
            )
            SwitchPreference(
                prefs.pinchDesktopPreviews.getAdapter(),
                label = stringResource(id = R.string.solina_pinch_previews),
                description = stringResource(id = R.string.solina_pinch_previews_description),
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
            SwitchPreference(
                prefs.homeMenuTiles.getAdapter(),
                label = stringResource(id = R.string.solina_home_menu_tiles),
                description = stringResource(id = R.string.solina_home_menu_tiles_description),
            )
            LauncherPopupPreferenceItem()
            SwitchPreference(
                prefs.dropHaptics.getAdapter(),
                label = stringResource(id = R.string.solina_drop_haptics),
                description = stringResource(id = R.string.solina_drop_haptics_description),
            )
            SwitchPreference(
                prefs.dropSpring.getAdapter(),
                label = stringResource(id = R.string.solina_drop_spring),
                description = stringResource(id = R.string.solina_drop_spring_description),
            )
        }
        HomeSelectionPreferences()

        AdvancedSection(
            title = stringResource(id = R.string.widget_button_text),
            searchLabels = listOf(
                stringResource(id = R.string.force_rounded_widgets),
                stringResource(id = R.string.allow_widget_overlap),
                stringResource(id = R.string.widget_unlimited_size_label),
                stringResource(id = R.string.force_widget_resize_label),
                stringResource(id = R.string.widget_padding_label),
            ),
        ) {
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
        ResetSectionPreference {
            prefs.wallpaperScrolling.reset()
            prefs.infiniteScrolling.reset()
            prefs2.homeIconSizeFactor.set(prefs2.homeIconSizeFactor.defaultValue)
            prefs2.showIconLabelsOnHomeScreen.set(prefs2.showIconLabelsOnHomeScreen.defaultValue)
            prefs2.homeIconLabelSizeFactor.set(prefs2.homeIconLabelSizeFactor.defaultValue)
            prefs2.homeIconLabelVerticalOffset.set(prefs2.homeIconLabelVerticalOffset.defaultValue)
            prefs2.homeIconLabelColor.set(prefs2.homeIconLabelColor.defaultValue)
            prefs2.widgetPaddingFactor.set(prefs2.widgetPaddingFactor.defaultValue)
            prefs2.roundedWidgets.set(prefs2.roundedWidgets.defaultValue)
            prefs2.allowWidgetOverlap.set(prefs2.allowWidgetOverlap.defaultValue)
            prefs2.widgetUnlimitedSize.set(prefs2.widgetUnlimitedSize.defaultValue)
            prefs2.forceWidgetResize.set(prefs2.forceWidgetResize.defaultValue)
            prefs2.showStatusBar.set(prefs2.showStatusBar.defaultValue)
            prefs2.darkStatusBar.set(prefs2.darkStatusBar.defaultValue)
            prefs2.statusBarClock.set(prefs2.statusBarClock.defaultValue)
            prefs2.showTopShadow.set(prefs2.showTopShadow.defaultValue)
            prefs2.wallpaperDepthEffect.set(prefs2.wallpaperDepthEffect.defaultValue)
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
private fun HomeStylePreference(classicAdapter: PreferenceAdapter<Boolean>) {
    ChoiceCardsPreference(
        label = stringResource(id = R.string.home_style_label),
        choices = listOf(
            ChoiceCard(false, stringResource(R.string.home_style_current), Icons.Rounded.AutoAwesome),
            ChoiceCard(true, stringResource(R.string.home_style_classic), Icons.Rounded.History),
        ),
        value = classicAdapter.state.value,
        onValueChange = classicAdapter::onChange,
    )
}

@Composable
private fun FeedSourcePreference(
    systemFeedAdapter: PreferenceAdapter<Boolean>,
    solinaFeedAdapter: PreferenceAdapter<Boolean>,
    systemFeedAvailable: Boolean,
    modifier: Modifier = Modifier,
) {
    val current = when {
        solinaFeedAdapter.state.value -> "solina"
        systemFeedAvailable && systemFeedAdapter.state.value -> "system"
        else -> "off"
    }
    val choices = listOfNotNull(
        ChoiceCard("off", stringResource(R.string.feed_source_off), Icons.Rounded.Block),
        ChoiceCard("system", stringResource(R.string.feed_source_system), Icons.Rounded.Public)
            .takeIf { systemFeedAvailable },
        ChoiceCard("solina", stringResource(R.string.solina_feed_enable), Icons.Rounded.DynamicFeed),
    )
    ChoiceCardsPreference(
        label = stringResource(id = R.string.minus_one),
        choices = choices,
        value = current,
        onValueChange = { choice ->
            solinaFeedAdapter.onChange(choice == "solina")
            systemFeedAdapter.onChange(choice == "system")
        },
        modifier = modifier,
    )
}
