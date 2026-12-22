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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.AdvancedSection
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.GeneralIconShape
import com.android.launcher3.R

@Composable
fun FolderPreferences(
    modifier: Modifier = Modifier,
) {
    PreferenceLayout(
        label = stringResource(id = R.string.folders_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        SectionHeader(
            style = SectionStyle.Folders,
            status = stringResource(R.string.header_folders_status),
        )
        val context = LocalContext.current
        val prefs = preferenceManager()
        val prefs2 = preferenceManager2()
        val folderIconShapeAdapter = prefs2.folderShape.getAdapter()
        val folderIconShapeSubtitle = iconShapeEntries(context)
            .firstOrNull { it.value == folderIconShapeAdapter.state.value }
            ?.label?.invoke()
            ?: stringResource(id = R.string.custom)
        val folderStyleEntries = remember {
            listOf(
                ListPreferenceEntry("liquid_glass") { stringResource(R.string.style_option_liquid_glass) },
                ListPreferenceEntry("glass_card") { stringResource(R.string.folder_style_glass_card) },
                ListPreferenceEntry("elevated_3d") { stringResource(R.string.folder_style_elevated_3d) },
                ListPreferenceEntry("neon_border") { stringResource(R.string.folder_style_neon_border) },
                ListPreferenceEntry("classic") { stringResource(R.string.folder_style_classic) },
            )
        }
        val largeFolderPreviewSizeEntries = remember {
            listOf(
                ListPreferenceEntry("compact") {
                    stringResource(R.string.large_folder_preview_compact)
                },
                ListPreferenceEntry("standard") {
                    stringResource(R.string.large_folder_preview_standard)
                },
                ListPreferenceEntry("roomy") {
                    stringResource(R.string.large_folder_preview_roomy)
                },
            )
        }
        val glassFrameThemeEntries = remember {
            listOf(
                ListPreferenceEntry("auto") {
                    stringResource(R.string.folder_glass_frame_theme_auto)
                },
                ListPreferenceEntry("light") {
                    stringResource(R.string.folder_glass_frame_theme_light)
                },
                ListPreferenceEntry("dark") {
                    stringResource(R.string.folder_glass_frame_theme_dark)
                },
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.general_label)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.folder_shape_label),
                icon = Icons.Rounded.Category,
                destination = GeneralIconShape(ShapeRoute.FOLDER_SHAPE),
                subtitle = folderIconShapeSubtitle,
                endWidget = {
                    IconShapePreview(iconShape = folderIconShapeAdapter.state.value)
                },
            )
            ListPreference(
                adapter = prefs.folderSurfaceStyle.getAdapter(),
                entries = folderStyleEntries,
                label = stringResource(id = R.string.folder_surface_style_label),
            )
            SliderPreference(
                label = stringResource(id = R.string.folder_corner_radius_label),
                adapter = prefs.folderCornerRadiusDp.getAdapter(),
                step = 2,
                valueRange = 12..44,
                showUnit = "dp",
            )
            ColorPreference(preference = prefs2.folderColor)
            SliderPreference(
                label = stringResource(id = R.string.folder_preview_bg_opacity_label),
                adapter = prefs2.folderPreviewBackgroundOpacity.getAdapter(),
                step = 0.1F,
                valueRange = 0F..1F,
                showAsPercentage = true,
            )
            SliderPreference(
                label = stringResource(id = R.string.folder_bg_opacity_label),
                adapter = prefs2.folderBackgroundOpacity.getAdapter(),
                step = 0.1F,
                valueRange = 0F..1F,
                showAsPercentage = true,
            )
            // Solina: folder-in-folder (one level) and swipe up to open a folder.
            SwitchPreference(
                adapter = prefs.solinaFolderNesting.getAdapter(),
                label = stringResource(id = R.string.solina_folder_nesting_label),
                description = stringResource(id = R.string.solina_folder_nesting_summary),
            )
            SwitchPreference(
                adapter = prefs.solinaFolderSwipeOpen.getAdapter(),
                label = stringResource(id = R.string.solina_folder_swipe_open_label),
                description = stringResource(id = R.string.solina_folder_swipe_open_summary),
            )
        }
        val glassFrameAdapter = prefs.folderGlassFrameEnabled.getAdapter()
        AdvancedSection(
            title = stringResource(id = R.string.folder_glass_frame_label),
            searchLabels = listOf(
                stringResource(id = R.string.folder_glass_frame_label),
                stringResource(id = R.string.folder_glass_frame_summary),
                stringResource(id = R.string.folder_glass_frame_theme_label),
                stringResource(id = R.string.folder_glass_frame_width_label),
                stringResource(id = R.string.folder_glass_frame_opacity_label),
            ),
        ) {
            PreferenceGroup(heading = stringResource(id = R.string.folder_glass_frame_label)) {
                SwitchPreference(
                    adapter = glassFrameAdapter,
                    label = stringResource(id = R.string.folder_glass_frame_label),
                    description = stringResource(id = R.string.folder_glass_frame_summary),
                )
                ExpandAndShrink(visible = glassFrameAdapter.state.value) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ListPreference(
                            adapter = prefs.folderGlassFrameTheme.getAdapter(),
                            entries = glassFrameThemeEntries,
                            label = stringResource(id = R.string.folder_glass_frame_theme_label),
                        )
                        SliderPreference(
                            label = stringResource(id = R.string.folder_glass_frame_width_label),
                            adapter = prefs.folderGlassFrameWidthDp.getAdapter(),
                            step = 1,
                            valueRange = 1..8,
                            showUnit = "dp",
                        )
                        SliderPreference(
                            label = stringResource(id = R.string.folder_glass_frame_opacity_label),
                            adapter = prefs.folderGlassFrameOpacity.getAdapter(),
                            step = 5,
                            valueRange = 20..100,
                            showUnit = "%",
                        )
                    }
                }
            }
        }
        PreferenceGroup(
            heading = stringResource(id = R.string.per_folder_customization_label),
        ) {
            SwitchPreference(
                adapter = prefs.perFolderCustomizationEnabled.getAdapter(),
                label = stringResource(id = R.string.per_folder_customization_label),
                description = stringResource(
                    id = R.string.per_folder_customization_summary,
                ),
            )
        }
        val expandableFolderAdapter = prefs.expandableFolderEnabled.getAdapter()
        AdvancedSection(
            title = stringResource(id = R.string.expandable_folder_label),
            searchLabels = listOf(
                stringResource(id = R.string.expandable_folder_label),
                stringResource(id = R.string.expandable_folder_summary),
                stringResource(id = R.string.expandable_folder_max_rows_label),
            ),
        ) {
            PreferenceGroup(heading = stringResource(id = R.string.expandable_folder_label)) {
                SwitchPreference(
                    adapter = expandableFolderAdapter,
                    label = stringResource(id = R.string.expandable_folder_label),
                    description = stringResource(id = R.string.expandable_folder_summary),
                )
                ExpandAndShrink(visible = expandableFolderAdapter.state.value) {
                    SliderPreference(
                        label = stringResource(
                            id = R.string.expandable_folder_max_rows_label,
                        ),
                        adapter = prefs.expandableFolderMaxRows.getAdapter(),
                        step = 1,
                        valueRange = 2..5,
                    )
                }
            }
        }
        val largeFoldersAdapter = prefs.largeFoldersEnabled.getAdapter()
        val cornerResizeAdapter = prefs.folderCornerResizeEnabled.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.large_folders_label)) {
            SwitchPreference(
                adapter = largeFoldersAdapter,
                label = stringResource(id = R.string.large_folders_label),
                description = stringResource(id = R.string.large_folders_summary),
            )
            ExpandAndShrink(visible = largeFoldersAdapter.state.value) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SwitchPreference(
                        adapter = prefs.largeFolderDirectLaunch.getAdapter(),
                        label = stringResource(id = R.string.large_folder_direct_launch_label),
                        description = stringResource(id = R.string.large_folder_direct_launch_summary),
                    )
                    ListPreference(
                        adapter = prefs.largeFolderPreviewIconSize.getAdapter(),
                        entries = largeFolderPreviewSizeEntries,
                        label = stringResource(id = R.string.large_folder_preview_icon_size_label),
                    )
                    SwitchPreference(
                        adapter = cornerResizeAdapter,
                        label = stringResource(id = R.string.folder_corner_resize_label),
                        description = stringResource(id = R.string.folder_corner_resize_summary),
                    )
                    ExpandAndShrink(visible = cornerResizeAdapter.state.value) {
                        SliderPreference(
                            label = stringResource(
                                id = R.string.folder_corner_resize_max_span_label,
                            ),
                            adapter = prefs.folderCornerResizeMaxSpan.getAdapter(),
                            step = 1,
                            valueRange = 2..4,
                        )
                    }
                }
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.grid)) {
            SliderPreference(
                label = stringResource(id = R.string.max_folder_columns),
                adapter = prefs2.folderColumns.getAdapter(),
                step = 1,
                valueRange = 2..5,
            )
            SliderPreference(
                label = stringResource(id = R.string.max_folder_rows),
                adapter = prefs.folderRows.getAdapter(),
                step = 1,
                valueRange = 2..5,
            )
        }

        val homeScreenLabelsAdapter = prefs2.showIconLabelsOnHomeScreenFolder.getAdapter()
        AdvancedSection(
            title = stringResource(id = R.string.icons),
            searchLabels = listOf(
                stringResource(id = R.string.icons),
                stringResource(id = R.string.show_labels),
                stringResource(id = R.string.label_size),
            ),
        ) {
            PreferenceGroup(heading = stringResource(id = R.string.icons)) {
                SwitchPreference(
                    adapter = homeScreenLabelsAdapter,
                    label = stringResource(id = R.string.show_labels),
                )
                ExpandAndShrink(visible = homeScreenLabelsAdapter.state.value) {
                    SliderPreference(
                        label = stringResource(id = R.string.label_size),
                        adapter = prefs2.homeIconLabelFolderSizeFactor.getAdapter(),
                        step = 0.1f,
                        valueRange = 0.5F..1.5F,
                        showAsPercentage = true,
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeSelectionPreferences() {
    val prefs = preferenceManager()
    val multiSelectEntryEntries = remember {
        listOf(
            ListPreferenceEntry("both") {
                stringResource(R.string.multi_select_entry_both)
            },
            ListPreferenceEntry("edit_mode") {
                stringResource(R.string.multi_select_entry_edit_mode)
            },
            ListPreferenceEntry("popup") {
                stringResource(R.string.multi_select_entry_popup)
            },
        )
    }
    val superIconMaxSizeEntries = remember {
        listOf(
            ListPreferenceEntry("2x1") {
                stringResource(R.string.super_icon_max_size_wide)
            },
            ListPreferenceEntry("2x2") {
                stringResource(R.string.super_icon_max_size_square)
            },
        )
    }
    val multiSelectBadgeEntries = remember {
        listOf(
            ListPreferenceEntry("check") {
                stringResource(R.string.multi_select_badge_check)
            },
            ListPreferenceEntry("dot") {
                stringResource(R.string.multi_select_badge_dot)
            },
        )
    }
    val multiSelectAdapter = prefs.multiSelectEnabled.getAdapter()
    PreferenceGroup(heading = stringResource(id = R.string.multi_select_label)) {
        SwitchPreference(
            adapter = multiSelectAdapter,
            label = stringResource(id = R.string.multi_select_label),
            description = stringResource(id = R.string.multi_select_summary),
        )
        ExpandAndShrink(visible = multiSelectAdapter.state.value) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ListPreference(
                    adapter = prefs.multiSelectEntryPoint.getAdapter(),
                    entries = multiSelectEntryEntries,
                    label = stringResource(id = R.string.multi_select_entry_point_label),
                )
                SwitchPreference(
                    adapter = prefs.multiSelectConfirmRemove.getAdapter(),
                    label = stringResource(id = R.string.multi_select_confirm_remove_label),
                    description = stringResource(
                        id = R.string.multi_select_confirm_remove_summary,
                    ),
                )
                ListPreference(
                    adapter = prefs.multiSelectBadgeStyle.getAdapter(),
                    entries = multiSelectBadgeEntries,
                    label = stringResource(id = R.string.multi_select_badge_style_label),
                )
            }
        }
    }
    val superIconAdapter = prefs.superIconEnabled.getAdapter()
    PreferenceGroup(heading = stringResource(id = R.string.super_icon_label)) {
        SwitchPreference(
            adapter = superIconAdapter,
            label = stringResource(id = R.string.super_icon_label),
            description = stringResource(id = R.string.super_icon_summary),
        )
        ExpandAndShrink(visible = superIconAdapter.state.value) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ListPreference(
                    adapter = prefs.superIconMaxSize.getAdapter(),
                    entries = superIconMaxSizeEntries,
                    label = stringResource(id = R.string.super_icon_max_size_label),
                )
                SwitchPreference(
                    adapter = prefs.superIconShowLabel.getAdapter(),
                    label = stringResource(id = R.string.super_icon_show_label_label),
                    description = stringResource(
                        id = R.string.super_icon_show_label_summary,
                    ),
                )
            }
        }
    }
}
