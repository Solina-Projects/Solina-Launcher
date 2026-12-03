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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.AppDrawerHapticFeedbackPreference
import app.lawnchair.ui.preferences.components.DrawerLivePreview
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreferenceWithPreview
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.AppDrawerFolder
import app.lawnchair.ui.preferences.navigation.AppDrawerHiddenApps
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

    val openAnimStyleEntries = remember {
        listOf(
            ListPreferenceEntry("dock_morph") { stringResource(R.string.drawer_anim_style_dock_morph) },
            ListPreferenceEntry("cascade_wave") { stringResource(R.string.drawer_anim_style_cascade_wave) },
            ListPreferenceEntry("instant_snap") { stringResource(R.string.drawer_anim_style_instant_snap) },
            ListPreferenceEntry("classic") { stringResource(R.string.drawer_anim_style_classic) },
        )
    }

    PreferenceLayout(
        label = stringResource(id = R.string.app_drawer_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        // Live drawer preview (batch 8): reads the same preferences the
        // settings below write, so it updates as the user changes them.
        val showLivePreview = prefs.livePreviewsInSettings.getAdapter().state.value
        val drawerListValue = prefs.drawerList.getAdapter().state.value
        val drawerColumnsValue by prefs2.drawerColumns.getAdapter()
        val drawerIconSizeFactorValue by prefs2.drawerIconSizeFactor.getAdapter()
        val showDrawerLabelsValue = prefs2.showIconLabelsInDrawer.getAdapter().state.value
        val drawerTabsValue = prefs.drawerTabsEnabled.getAdapter().state.value
        val drawerCategoryBarValue = prefs.drawerShowCategoryBar.getAdapter().state.value
        ExpandAndShrink(visible = showLivePreview) {
            DrawerLivePreview(
                isClassicGrid = drawerListValue,
                columns = drawerColumnsValue,
                iconSizeFactor = drawerIconSizeFactorValue,
                showLabels = showDrawerLabelsValue,
                tabsEnabled = drawerTabsValue,
                showCategoryBar = drawerCategoryBarValue,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        val drawerListAdapter = prefs.drawerList.getAdapter()
        Column {
            DrawerLayoutPreference(drawerListAdapter)
            ExpandAndShrink(visible = drawerListAdapter.state.value) {
                AppDrawerFolderPreferenceItem()
            }
            ExpandAndShrink(visible = !drawerListAdapter.state.value) {
                PreferenceGroup {
                    ListPreference(
                        adapter = prefs.drawerCaddyDisplayMode.getAdapter(),
                        entries = caddyDisplayModeEntries,
                        label = stringResource(R.string.drawer_caddy_display_mode_label),
                    )
                }
            }
        }

        val showCategoryBarAdapter = prefs.drawerShowCategoryBar.getAdapter()
        val cardStyleAdapter = prefs.drawerCaddyCardStyle.getAdapter()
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

        val drawerTabsAdapter = prefs.drawerTabsEnabled.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.drawer_tabs_heading)) {
            SwitchPreference(
                adapter = drawerTabsAdapter,
                label = stringResource(id = R.string.drawer_tabs_label),
                description = stringResource(id = R.string.drawer_tabs_summary),
            )
            ExpandAndShrink(visible = drawerTabsAdapter.state.value) {
                NavigationActionPreference(
                    label = stringResource(id = R.string.drawer_tab_manage_groups),
                    destination = AppDrawerFolder,
                )
            }
        }

        val openAnimStyleAdapter = prefs.drawerOpenAnimationStyle.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.drawer_open_animation_heading)) {
            ListPreference(
                adapter = openAnimStyleAdapter,
                entries = openAnimStyleEntries,
                label = stringResource(id = R.string.drawer_open_animation_style_label),
            )
            SliderPreference(
                label = stringResource(id = R.string.drawer_animation_speed_label),
                adapter = prefs.drawerAnimationSpeedFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0.7f..1.5f,
                showAsPercentage = true,
            )
            ExpandAndShrink(visible = openAnimStyleAdapter.state.value != "classic") {
                Column {
                    SliderPreference(
                        label = stringResource(id = R.string.drawer_dock_rise_factor_label),
                        adapter = prefs.drawerDockRiseFactor.getAdapter(),
                        step = 0.05f,
                        valueRange = 0.30f..0.85f,
                        showAsPercentage = true,
                    )
                    SliderPreference(
                        label = stringResource(id = R.string.drawer_cascade_stagger_label),
                        adapter = prefs.drawerCascadeStaggerFactor.getAdapter(),
                        step = 0.1f,
                        valueRange = 0.0f..2.0f,
                        showAsPercentage = true,
                    )
                    SwitchPreference(
                        adapter = prefs.drawerOpenSpringBounce.getAdapter(),
                        label = stringResource(id = R.string.drawer_open_spring_bounce_label),
                        description = stringResource(id = R.string.drawer_open_spring_bounce_summary),
                    )
                    SwitchPreference(
                        adapter = prefs.drawerIconScaleBloom.getAdapter(),
                        label = stringResource(id = R.string.drawer_icon_scale_bloom_label),
                        description = stringResource(id = R.string.drawer_icon_scale_bloom_summary),
                    )
                    SwitchPreference(
                        adapter = prefs.solimaMotion.getAdapter(),
                        label = stringResource(id = R.string.solima_motion_label),
                        description = stringResource(id = R.string.solima_motion_summary),
                    )
                }
            }
        }

        val hiddenApps = prefs2.hiddenApps.getAdapter().state.value
        PreferenceGroup(heading = stringResource(id = R.string.general_label)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.hidden_apps_label),
                destination = AppDrawerHiddenApps,
                subtitle = resources.getQuantityString(R.plurals.apps_count, hiddenApps.size, hiddenApps.size),
            )
            SearchBarPreference(SearchRoute.DRAWER_SEARCH, showLabel = false)
            NavigationActionPreference(
                label = stringResource(R.string.suggestion_pref_screen_title),
                destination = Predictions,
            )
            AppDrawerHapticFeedbackPreference()
        }

        PreferenceGroup(heading = stringResource(R.string.style)) {
            ColorPreference(preference = prefs2.appDrawerBackgroundColor)
            SliderPreference(
                label = stringResource(id = R.string.background_opacity),
                adapter = prefs.drawerOpacity.getAdapter(),
                step = 0.1f,
                valueRange = 0F..1F,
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

        val drawerOutlineEnabledAdapter = prefs2.drawerAppsOutlineEnabled.getAdapter()
        val drawerOutlineTargetEntries = remember {
            listOf(
                ListPreferenceEntry("both") { stringResource(R.string.drawer_outline_target_both) },
                ListPreferenceEntry("cells") { stringResource(R.string.drawer_outline_target_cells) },
                ListPreferenceEntry("container") { stringResource(R.string.drawer_outline_target_container) },
            )
        }
        val drawerOutlineStyleEntries = remember {
            listOf(
                ListPreferenceEntry("solid") { stringResource(R.string.outline_style_solid) },
                ListPreferenceEntry("double_line") { stringResource(R.string.outline_style_double_line) },
                ListPreferenceEntry("dashed") { stringResource(R.string.outline_style_dashed) },
                ListPreferenceEntry("dotted") { stringResource(R.string.outline_style_dotted) },
                ListPreferenceEntry("google_rainbow") { stringResource(R.string.outline_style_google_rainbow) },
                ListPreferenceEntry("neon_glow") { stringResource(R.string.outline_style_neon_glow) },
                ListPreferenceEntry("diamond_corners") { stringResource(R.string.outline_style_diamond_corners) },
                ListPreferenceEntry("gradient_fade") { stringResource(R.string.outline_style_gradient_fade) },
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.drawer_apps_outline_heading)) {
            SwitchPreference(
                adapter = drawerOutlineEnabledAdapter,
                label = stringResource(id = R.string.drawer_apps_outline_enabled_label),
                description = stringResource(id = R.string.drawer_apps_outline_enabled_summary),
            )
            ExpandAndShrink(visible = drawerOutlineEnabledAdapter.state.value) {
                Column {
                    ListPreference(
                        adapter = prefs2.drawerAppsOutlineTarget.getAdapter(),
                        entries = drawerOutlineTargetEntries,
                        label = stringResource(id = R.string.drawer_apps_outline_target_label),
                    )
                    ListPreference(
                        adapter = prefs2.drawerAppsOutlineStyle.getAdapter(),
                        entries = drawerOutlineStyleEntries,
                        label = stringResource(id = R.string.outline_style_label),
                    )
                    SliderPreference(
                        adapter = prefs2.drawerAppsOutlineWidthDp.getAdapter(),
                        label = stringResource(id = R.string.outline_width_label),
                        valueRange = 1f..5f,
                        step = 0.5f,
                        showUnit = "dp",
                    )
                    SliderPreference(
                        adapter = prefs2.drawerAppsOutlineRadiusDp.getAdapter(),
                        label = stringResource(id = R.string.drawer_apps_outline_radius_label),
                        valueRange = 6f..32f,
                        step = 2f,
                        showUnit = "dp",
                    )
                    ColorPreference(preference = prefs2.drawerAppsOutlineColor)
                }
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.grid)) {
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
            SliderPreference(
                adapter = prefs2.drawerLeftRightMarginFactor.getAdapter(),
                label = stringResource(id = R.string.app_drawer_indent_label),
                valueRange = 0.0F..1.5F,
                step = 0.05F,
                showAsPercentage = true,
            )
            SliderPreference(
                adapter = prefs2.drawerPaddingTopFactor.getAdapter(),
                label = stringResource(id = R.string.top_padding_label),
                valueRange = 1.0F..2.0F,
                step = 0.05F,
                showAsPercentage = true,
            )
        }
        val showDrawerLabels = prefs2.showIconLabelsInDrawer.getAdapter()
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
        PreferenceGroup(heading = stringResource(id = R.string.advanced)) {
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_remember_position_title),
                description = stringResource(id = R.string.pref_all_apps_remember_position_description),
                adapter = prefs2.rememberPosition.getAdapter(),
            )
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_show_scrollbar_title),
                adapter = prefs2.showScrollbar.getAdapter(),
            )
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
