/*
 * Copyright 2021, Lawnchair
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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.allapps.DrawerLook
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences.rememberTransformAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.AppDrawerHapticFeedbackPreference
import app.lawnchair.ui.preferences.components.DrawerLivePreview
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreferenceWithPreview
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.AdvancedSection
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.layout.ResetSectionPreference
import app.lawnchair.ui.preferences.components.layout.reset
import app.lawnchair.ui.preferences.navigation.AppDrawerFolder
import app.lawnchair.ui.preferences.navigation.AppDrawerHiddenApps
import app.lawnchair.ui.preferences.navigation.Motion
import app.lawnchair.ui.preferences.navigation.Predictions
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R

object AppDrawerRoutes {
    const val HIDDEN_APPS = "hiddenApps"
}

@Composable
fun AppDrawerPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val context = LocalContext.current
    val resources = context.resources

    val isFoldable = InvariantDeviceProfile.deviceType == InvariantDeviceProfile.TYPE_MULTI_DISPLAY

    val caddyDisplayModeEntries = remember {
        listOf(
            ListPreferenceEntry("folders") { stringResource(R.string.drawer_caddy_mode_folders) },
            ListPreferenceEntry("expanded_sections") { stringResource(R.string.drawer_caddy_mode_sections) },
        )
    }

    val categoryBarStyleEntries = remember {
        listOf(
            ListPreferenceEntry("liquid_glass") { stringResource(R.string.style_option_liquid_glass) },
            ListPreferenceEntry("floating_glass") { stringResource(R.string.drawer_cat_bar_style_glass) },
            ListPreferenceEntry("tonal_segmented") { stringResource(R.string.drawer_cat_bar_style_segmented) },
            ListPreferenceEntry("neon_chips") { stringResource(R.string.drawer_cat_bar_style_neon) },
            ListPreferenceEntry("classic_tabs") { stringResource(R.string.drawer_cat_bar_style_classic) },
        )
    }

    val cardStyleEntries = remember {
        listOf(
            ListPreferenceEntry("none") { stringResource(R.string.drawer_card_style_none) },
            ListPreferenceEntry("liquid_glass") { stringResource(R.string.style_option_liquid_glass) },
            ListPreferenceEntry("tonal_pod") { stringResource(R.string.drawer_card_style_tonal) },
            ListPreferenceEntry("glass_card") { stringResource(R.string.drawer_card_style_glass) },
            ListPreferenceEntry("elevated_3d") { stringResource(R.string.drawer_card_style_3d) },
        )
    }

    PreferenceLayout(
        label = stringResource(id = R.string.app_drawer_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        SectionHeader(
            style = SectionStyle.Drawer,
            status = stringResource(R.string.header_drawer_status, prefs2.drawerColumns.getAdapter().state.value),
        )
        // Live drawer preview (batch 8): reads the same preferences the
        // settings below write, so it updates as the user changes them.
        val showLivePreview = prefs.livePreviewsInSettings.getAdapter().state.value
        val drawerLayoutValue = prefs.drawerLayoutMode.getAdapter().state.value
        val drawerListValue = drawerLayoutValue.startsWith("classic")
        val drawerColumnsValue by prefs2.drawerColumns.getAdapter()
        val drawerIconSizeFactorValue by prefs2.drawerIconSizeFactor.getAdapter()
        val showDrawerLabelsValue = prefs2.showIconLabelsInDrawer.getAdapter().state.value
        val drawerBarValue = prefs.drawerBarMode.getAdapter().state.value
        val drawerTabsValue = drawerBarValue == "tabs"
        val drawerCategoryBarValue = drawerBarValue == "category"
        ExpandAndShrink(visible = showLivePreview) {
            DrawerLivePreview(
                isClassicGrid = drawerListValue,
                columns = drawerColumnsValue,
                iconSizeFactor = drawerIconSizeFactorValue,
                showLabels = showDrawerLabelsValue,
                tabsEnabled = drawerTabsValue,
                showCategoryBar = drawerCategoryBarValue,
                backgroundOpacity = prefs.drawerOpacity.getAdapter().state.value,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // 1. Drawer look & background: presets, colors, opacity, background toggles.
        val lookPreset = prefs.drawerLookPreset.getAdapter().state.value
        PreferenceGroup(heading = stringResource(id = R.string.drawer_look_background_heading)) {
            listOf(
                Triple(DrawerLook.PRESET_GLASS, R.string.drawer_look_glass, R.string.drawer_look_glass_summary),
                Triple(DrawerLook.PRESET_MINIMAL, R.string.drawer_look_minimal, R.string.drawer_look_minimal_summary),
                Triple(DrawerLook.PRESET_COLORFUL, R.string.drawer_look_colorful, R.string.drawer_look_colorful_summary),
            ).forEach { (id, title, summary) ->
                val selected = lookPreset == id
                ClickablePreference(
                    label = stringResource(id = title),
                    subtitle = stringResource(id = summary) + if (selected) " \u2713" else "",
                    confirmationText = stringResource(id = R.string.drawer_look_confirm),
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    onClick = { DrawerLook.applyPreset(prefs, id) },
                )
            }
            ColorPreference(preference = prefs2.appDrawerBackgroundColor)
            SliderPreference(
                label = stringResource(id = R.string.background_opacity),
                adapter = prefs.drawerOpacity.getAdapter(),
                step = 0.05f,
                valueRange = 0f..1f,
                showAsPercentage = true,
            )
            ColorPreference(preference = prefs2.workProfileTabBackgroundColor)
            SwitchPreference(
                label = stringResource(id = R.string.work_profile_tab_container_background_label),
                adapter = prefs2.workProfileTabContainerBackground.getAdapter(),
            )
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_search_bar_background),
                adapter = prefs2.appDrawerSearchBarBackground.getAdapter(),
            )
        }

        // 2. Layout & grid: Default/Caddy, folders/caddy mode, list, columns, rows, icons.
        val drawerLayoutModeAdapter = prefs.drawerLayoutMode.getAdapter()
        val drawerListAdapter = rememberTransformAdapter(
            adapter = drawerLayoutModeAdapter,
            transformGet = { it.startsWith("classic") },
            transformSet = { classic ->
                val rendering = drawerLayoutModeAdapter.state.value.substringAfter("_")
                (if (classic) "classic" else "caddy") + "_" + rendering
            },
        )
        PreferenceGroup(heading = stringResource(id = R.string.drawer_layout_grid_heading)) {
            DrawerLayoutPreference(drawerListAdapter)
            ExpandAndShrink(visible = drawerListAdapter.state.value) {
                AppDrawerFolderPreferenceItem()
            }
            ExpandAndShrink(visible = !drawerListAdapter.state.value) {
                ListPreference(
                    adapter = prefs.drawerCaddyDisplayMode.getAdapter(),
                    entries = caddyDisplayModeEntries,
                    label = stringResource(R.string.drawer_caddy_display_mode_label),
                )
            }
            SwitchPreference(
                // Row rendering is one dimension of the canonical layout
                // value; toggling it preserves classic/caddy grouping.
                adapter = rememberTransformAdapter(
                    adapter = drawerLayoutModeAdapter,
                    transformGet = { it.endsWith("list") },
                    transformSet = { list ->
                        val grouping = drawerLayoutModeAdapter.state.value.substringBefore("_")
                        grouping + "_" + if (list) "list" else "grid"
                    },
                ),
                label = stringResource(id = R.string.drawer_list_mode_label),
                description = stringResource(id = R.string.drawer_list_mode_summary),
            )
            val drawerColumnsAdapter = prefs2.drawerColumns.getAdapter()
            val drawerColumnsUnfoldedAdapter = prefs2.drawerColumnsUnfolded.getAdapter()
            if (isFoldable) {
                SliderPreference(
                    label = stringResource(id = R.string.state_folded, stringResource(id = R.string.app_drawer_columns)),
                    adapter = drawerColumnsAdapter,
                    step = 1,
                    valueRange = 3..10,
                )
                SliderPreference(
                    label = stringResource(id = R.string.state_unfolded, stringResource(id = R.string.app_drawer_columns)),
                    adapter = drawerColumnsUnfoldedAdapter,
                    step = 1,
                    valueRange = 3..10,
                )
                ExpandAndShrink(
                    visible = drawerColumnsAdapter.state.value > drawerColumnsUnfoldedAdapter.state.value,
                ) {
                    WarningPreference(
                        text = stringResource(id = R.string.foldable_columns_error),
                    )
                }
            } else {
                SliderPreference(
                    label = stringResource(id = R.string.app_drawer_columns),
                    adapter = drawerColumnsAdapter,
                    step = 1,
                    valueRange = 3..10,
                )
            }
            SliderPreference(
                adapter = prefs2.drawerCellHeightFactor.getAdapter(),
                label = stringResource(id = R.string.row_height_label),
                valueRange = 0.3F..1.5F,
                step = 0.1F,
                showAsPercentage = true,
            )
        }
        val showDrawerLabels = prefs2.showIconLabelsInDrawer.getAdapter()
        AdvancedSection(
            title = stringResource(id = R.string.icons),
            searchLabels = listOf(
                stringResource(id = R.string.icons),
                stringResource(id = R.string.icon_sizes),
                stringResource(id = R.string.show_labels),
                stringResource(id = R.string.label_size),
                stringResource(id = R.string.drawer_label_vertical_offset),
                stringResource(id = R.string.twoline_label),
            ),
        ) {
            PreferenceGroup(heading = stringResource(id = R.string.icons)) {
                SliderPreference(
                    label = stringResource(id = R.string.icon_sizes),
                    adapter = prefs2.drawerIconSizeFactor.getAdapter(),
                    step = 0.1f,
                    valueRange = 0.5F..1.5F,
                    showAsPercentage = true,
                )
                SwitchPreference(
                    adapter = showDrawerLabels,
                    label = stringResource(id = R.string.show_labels),
                )
                ExpandAndShrink(
                    visible = showDrawerLabels.state.value,
                ) {
                    Column {
                        SliderPreference(
                            label = stringResource(id = R.string.label_size),
                            adapter = prefs2.drawerIconLabelSizeFactor.getAdapter(),
                            step = 0.1F,
                            valueRange = 0.5F..1.5F,
                            showAsPercentage = true,
                        )
                        SliderPreference(
                            label = stringResource(id = R.string.drawer_label_vertical_offset),
                            adapter = prefs2.drawerIconLabelVerticalOffset.getAdapter(),
                            step = 1f,
                            valueRange = -16f..16f,
                            showUnit = "dp",
                        )
                        ColorPreference(preference = prefs2.drawerIconLabelColor)
                    }
                }
                ExpandAndShrink(
                    visible = showDrawerLabels.state.value,
                ) {
                    SwitchPreference(
                        adapter = prefs2.twoLineAllApps.getAdapter(),
                        label = stringResource(R.string.twoline_label),
                    )
                }
            }
        }

        // 3. Tabs & groups. The tabs toggle and the category-bar toggle both
        // drive drawerBarMode; grouping them together is intentional and
        // their behavior is unchanged.
        val drawerTabsAdapter = rememberTransformAdapter(
            adapter = prefs.drawerBarMode.getAdapter(),
            transformGet = { it == "tabs" },
            transformSet = { enabled ->
                if (enabled) {
                    prefs.drawerBarLastMode.set("tabs")
                    "tabs"
                } else {
                    "none"
                }
            },
        )
        // Master on/off for the whole tabs/categories bar (the chips row
        // at the top of the drawer). Off = one all-apps list; on restores
        // the last used bar type. The switches below choose the type.
        val drawerBarMasterAdapter = rememberTransformAdapter(
            adapter = prefs.drawerBarMode.getAdapter(),
            transformGet = { it != "none" },
            transformSet = { show ->
                if (show) prefs.drawerBarLastModeOrDefault() else "none"
            },
        )
        PreferenceGroup(heading = stringResource(id = R.string.drawer_tabs_groups_heading)) {
            SwitchPreference(
                adapter = drawerBarMasterAdapter,
                label = stringResource(id = R.string.drawer_bar_master_label),
                description = stringResource(id = R.string.drawer_bar_master_summary),
            )
            SwitchPreference(
                adapter = drawerTabsAdapter,
                label = stringResource(id = R.string.drawer_tabs_label),
                description = stringResource(id = R.string.drawer_tabs_summary),
            )
            ExpandAndShrink(visible = drawerTabsAdapter.state.value) {
                NavigationActionPreference(
                    label = stringResource(id = R.string.drawer_tab_manage_groups),
                    icon = Icons.Rounded.Workspaces,
                    destination = AppDrawerFolder,
                )
            }
            SwitchPreference(
                adapter = prefs.drawerNewTab.getAdapter(),
                label = stringResource(id = R.string.drawer_new_tab_label),
                description = stringResource(id = R.string.drawer_new_tab_summary),
            )
            SwitchPreference(
                adapter = prefs.drawerUnusedTab.getAdapter(),
                label = stringResource(id = R.string.drawer_unused_tab_label),
                description = stringResource(id = R.string.drawer_unused_tab_summary),
            )
            SwitchPreference(
                adapter = prefs.drawerRememberTab.getAdapter(),
                label = stringResource(id = R.string.drawer_remember_tab_label),
                description = stringResource(id = R.string.drawer_remember_tab_summary),
            )
            ListPreference(
                adapter = prefs.drawerSortMode.getAdapter(),
                entries = listOf(
                    ListPreferenceEntry("alpha") { stringResource(R.string.drawer_sort_alpha) },
                    ListPreferenceEntry("newest") { stringResource(R.string.drawer_sort_newest) },
                    ListPreferenceEntry("most_used") { stringResource(R.string.drawer_sort_most_used) },
                    ListPreferenceEntry("color") { stringResource(R.string.drawer_sort_color) },
                ),
                label = stringResource(id = R.string.drawer_sort_label),
            )
            val hiddenApps = prefs2.hiddenApps.getAdapter().state.value
            NavigationActionPreference(
                label = stringResource(id = R.string.hidden_apps_label),
                icon = Icons.Rounded.VisibilityOff,
                destination = AppDrawerHiddenApps,
                subtitle = resources.getQuantityString(R.plurals.apps_count, hiddenApps.size, hiddenApps.size),
            )
        }
        val drawerBarModeAdapter = prefs.drawerBarMode.getAdapter()
        val showCategoryBarAdapter = rememberTransformAdapter(
            adapter = drawerBarModeAdapter,
            transformGet = { it == "category" },
            transformSet = { show ->
                if (show) {
                    prefs.drawerBarLastMode.set("category")
                    "category"
                } else {
                    "none"
                }
            },
        )
        val cardStyleAdapter = prefs.drawerCaddyCardStyle.getAdapter()
        AdvancedSection(
            title = stringResource(id = R.string.drawer_caddy_and_cards_heading),
            searchLabels = listOf(
                stringResource(id = R.string.drawer_caddy_and_cards_heading),
                stringResource(id = R.string.drawer_show_category_bar_label),
                stringResource(id = R.string.drawer_show_category_bar_summary),
                stringResource(id = R.string.drawer_category_bar_style_label),
                stringResource(id = R.string.drawer_caddy_show_counts_label),
                stringResource(id = R.string.drawer_caddy_show_counts_summary),
                stringResource(id = R.string.drawer_caddy_card_style_label),
                stringResource(id = R.string.drawer_caddy_card_radius_label),
                stringResource(id = R.string.drawer_apply_card_to_apps_label),
                stringResource(id = R.string.drawer_apply_card_to_apps_summary),
            ),
        ) {
            PreferenceGroup(heading = stringResource(id = R.string.drawer_caddy_and_cards_heading)) {
                SwitchPreference(
                    adapter = showCategoryBarAdapter,
                    label = stringResource(id = R.string.drawer_show_category_bar_label),
                    description = stringResource(id = R.string.drawer_show_category_bar_summary),
                )
                ExpandAndShrink(visible = showCategoryBarAdapter.state.value) {
                    ListPreference(
                        adapter = prefs.drawerCategoryBarStyle.getAdapter(),
                        entries = categoryBarStyleEntries,
                        label = stringResource(id = R.string.drawer_category_bar_style_label),
                    )
                }
                SwitchPreference(
                    adapter = prefs.drawerCaddyShowCounts.getAdapter(),
                    label = stringResource(id = R.string.drawer_caddy_show_counts_label),
                    description = stringResource(id = R.string.drawer_caddy_show_counts_summary),
                )
                ListPreference(
                    adapter = cardStyleAdapter,
                    entries = cardStyleEntries,
                    label = stringResource(id = R.string.drawer_caddy_card_style_label),
                )
                ExpandAndShrink(visible = cardStyleAdapter.state.value != "none") {
                    Column {
                        SliderPreference(
                            label = stringResource(id = R.string.drawer_caddy_card_radius_label),
                            adapter = prefs.drawerCaddyCardRadius.getAdapter(),
                            step = 2,
                            valueRange = 8..32,
                            showUnit = "dp",
                        )
                        SwitchPreference(
                            adapter = prefs.drawerApplyCardToApps.getAdapter(),
                            label = stringResource(id = R.string.drawer_apply_card_to_apps_label),
                            description = stringResource(id = R.string.drawer_apply_card_to_apps_summary),
                        )
                    }
                }
            }
        }

        // 4. Search & suggestions.
        PreferenceGroup(heading = stringResource(id = R.string.drawer_search_suggestions_heading)) {
            SearchBarPreference(SearchRoute.DRAWER_SEARCH, showLabel = false)
            SwitchPreference(
                adapter = prefs.drawerAutoHideSearch.getAdapter(),
                label = stringResource(id = R.string.drawer_auto_hide_search_label),
                description = stringResource(id = R.string.drawer_auto_hide_search_summary),
            )
            NavigationActionPreference(
                label = stringResource(R.string.suggestion_pref_screen_title),
                icon = Icons.Rounded.AutoAwesome,
                destination = Predictions,
            )
        }

        // 5. Behavior.
        PreferenceGroup(heading = stringResource(id = R.string.drawer_behavior_heading)) {
            SwitchPreference(
                adapter = prefs.drawerEntryAnimations.getAdapter(),
                label = stringResource(id = R.string.drawer_entry_animations_label),
                description = stringResource(id = R.string.drawer_entry_animations_summary),
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.drawer_open_animation_heading),
                icon = Icons.Rounded.Animation,
                subtitle = stringResource(id = R.string.settings_motion_label),
                destination = Motion,
            )
            AppDrawerHapticFeedbackPreference()
            SwitchPreference(
                adapter = prefs.drawerLockBadge.getAdapter(),
                label = stringResource(id = R.string.drawer_lock_badge_label),
                description = stringResource(id = R.string.drawer_lock_badge_summary),
            )
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_remember_position_title),
                description = stringResource(id = R.string.pref_all_apps_remember_position_description),
                adapter = prefs2.rememberPosition.getAdapter(),
            )
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_show_scrollbar_title),
                adapter = prefs2.showScrollbar.getAdapter(),
            )
            SwitchPreference(
                adapter = prefs.drawerScrollerPop.getAdapter(),
                label = stringResource(id = R.string.drawer_scroller_pop_label),
                description = stringResource(id = R.string.drawer_scroller_pop_summary),
            )
        }

        // 6. Reset: everything it reset before, plus the restored opacity.
        ResetSectionPreference {
            prefs.drawerOpacity.reset()
            prefs.drawerCaddyCardRadius.reset()
            prefs.drawerCaddyCardStyle.reset()
            prefs.drawerCaddyDisplayMode.reset()
            prefs.drawerCaddyShowCounts.reset()
            prefs.drawerCategoryBarStyle.reset()
            // Old reset only turned the category bar off (tabs untouched):
            // category -> none, other bar modes unchanged. The remembered
            // bar type is kept, so the master switch can restore it.
            if (prefs.drawerBarMode.get() == "category") {
                prefs.drawerBarMode.set("none")
            }
            prefs.drawerApplyCardToApps.reset()
            prefs2.drawerIconSizeFactor.set(prefs2.drawerIconSizeFactor.defaultValue)
            prefs2.showIconLabelsInDrawer.set(prefs2.showIconLabelsInDrawer.defaultValue)
            prefs2.drawerIconLabelSizeFactor.set(prefs2.drawerIconLabelSizeFactor.defaultValue)
            prefs2.drawerIconLabelVerticalOffset.set(prefs2.drawerIconLabelVerticalOffset.defaultValue)
            prefs2.drawerIconLabelColor.set(prefs2.drawerIconLabelColor.defaultValue)
            prefs2.drawerCellHeightFactor.set(prefs2.drawerCellHeightFactor.defaultValue)
            prefs2.twoLineAllApps.set(prefs2.twoLineAllApps.defaultValue)
            prefs2.showScrollbar.set(prefs2.showScrollbar.defaultValue)
            prefs2.rememberPosition.set(prefs2.rememberPosition.defaultValue)
            prefs2.appDrawerBackgroundColor.set(prefs2.appDrawerBackgroundColor.defaultValue)
            prefs2.appDrawerSearchBarBackground.set(prefs2.appDrawerSearchBarBackground.defaultValue)
            prefs2.workProfileTabBackgroundColor.set(prefs2.workProfileTabBackgroundColor.defaultValue)
            prefs2.workProfileTabContainerBackground.set(prefs2.workProfileTabContainerBackground.defaultValue)
        }
    }
}

@Composable
private fun DrawerLayoutPreference(drawerListAdapter: PreferenceAdapter<Boolean>) {
    SwitchPreferenceWithPreview(
        label = stringResource(id = R.string.layout),
        checked = !drawerListAdapter.state.value,
        onCheckedChange = { drawerListAdapter.onChange(!it) },
        disabledLabel = stringResource(id = R.string.feed_default),
        disabledContent = {
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .fillMaxWidth(0.8f)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(16.dp),
                    ),
            )

            Column(modifier = Modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(4) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape,
                                ),
                        )
                    }
                }
            }
        },
        enabledLabel = stringResource(id = R.string.caddy_beta),
        enabledContent = {
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .fillMaxWidth(0.8f)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(16.dp),
                    ),
            )
            Row(modifier = Modifier, horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(2) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier) {
                        repeat(2) {
                            Row(
                                modifier = Modifier,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                repeat(2) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant,
                                                CircleShape,
                                            ),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
            }
        },
    )
}
