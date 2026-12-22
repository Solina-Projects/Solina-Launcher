/*
 * Copyright 2026, Solina-Projects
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
import androidx.annotation.StringRes
import app.lawnchair.LawnchairApp
import app.lawnchair.ui.preferences.navigation.About
import app.lawnchair.ui.preferences.navigation.AppDrawer
import app.lawnchair.ui.preferences.navigation.Dock
import app.lawnchair.ui.preferences.navigation.Folders
import app.lawnchair.ui.preferences.navigation.General
import app.lawnchair.ui.preferences.navigation.Gestures
import app.lawnchair.ui.preferences.navigation.HomeScreen
import app.lawnchair.ui.preferences.navigation.LiquidGlass
import app.lawnchair.ui.preferences.navigation.Motion
import app.lawnchair.ui.preferences.navigation.Predictions
import app.lawnchair.ui.preferences.navigation.PreferenceRootRoute
import app.lawnchair.ui.preferences.navigation.Quickstep
import app.lawnchair.ui.preferences.navigation.Search
import app.lawnchair.ui.preferences.navigation.Smartspace
import app.lawnchair.ui.preferences.navigation.SystemPrivacy
import com.android.launcher3.R
import java.util.Locale

internal data class SettingsSearchEntry(
    @StringRes val label: Int,
    val route: PreferenceRootRoute,
    @StringRes val category: Int,
)

private val drawerSearch = Search(SearchRoute.DRAWER_SEARCH)

/** Every setting the dashboard search can find. Add a line here when a setting is added. */
private val settingsSearchIndex = listOf(
    SettingsSearchEntry(R.string.theme_label, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.accent_color, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.color_style_label, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.icon_pack, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.themed_icon_title, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.icon_shape_label, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.advanced_icon_settings_title, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.font_label, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.font_picker_label, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.liquid_glass_studio_title, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.popup_menu_style_title, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.settings_surface_style_heading, General, R.string.settings_appearance_label),
    SettingsSearchEntry(R.string.home_style_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.folders_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.smartspace_widget, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.home_screen_grid, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.home_screen_lock, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.auto_add_shortcuts_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.infinite_scrolling_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.solina_home_menu_tiles, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.solina_pinch_previews, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.solina_drop_haptics, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.solina_drop_spring, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.solina_desktop_previews, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.remove_all_views_from_home_screen, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.minus_one, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.solina_feed_enable, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.home_screen_text_color, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.wallpaper_scrolling_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.wallpaper_depth_effect_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.show_sys_ui_scrim, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.horizontal_padding_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.vertical_padding_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.popup_menu, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.show_status_bar, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.dark_status_bar_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.icon_sizes, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.show_labels, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.force_rounded_widgets, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.allow_widget_overlap, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.widget_unlimited_size_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.force_widget_resize_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.widget_padding_label, HomeScreen, R.string.home_screen_label),
    SettingsSearchEntry(R.string.show_hotseat_title, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.hotseat_background, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.hotseat_style_presets_title, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.dock_icons, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.dock_rows, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.dock_pages, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.dock_icon_spacing, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.dock_vertical_padding, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.hotseat_bottom_space_label, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.page_indicator_height, Dock, R.string.dock_label),
    SettingsSearchEntry(R.string.drawer_look_heading, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_remember_tab_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_new_tab_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_unused_tab_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_sort_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_lock_badge_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_look_glass, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_look_minimal, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_look_colorful, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_list_mode_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_auto_hide_search_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_entry_animations_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_scroller_pop_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.app_drawer_columns, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.row_height_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.hidden_apps_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_tabs_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_show_category_bar_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.drawer_caddy_card_style_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.background_opacity, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.pref_all_apps_remember_position_title, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.pref_all_apps_show_scrollbar_title, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.suggestion_pref_screen_title, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.twoline_label, AppDrawer, R.string.app_drawer_label),
    SettingsSearchEntry(R.string.search_bar_settings, Search(), R.string.search_bar_label),
    SettingsSearchEntry(R.string.show_app_search_bar, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.pref_search_auto_show_keyboard, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.search_card_style_label, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.show_search_result_types, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.search_pref_result_people_title, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.search_pref_result_files_title, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.search_pref_result_sms_title, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.search_pref_result_web_title, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.all_apps_search_result_calculator, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.app_search_algorithm, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.search_scope_label, drawerSearch, R.string.search_bar_label),
    SettingsSearchEntry(R.string.solima_motion_label, Motion, R.string.settings_motion_label),
    SettingsSearchEntry(R.string.app_open_animation_label, Motion, R.string.settings_motion_label),
    SettingsSearchEntry(R.string.animation_speed_label, Motion, R.string.settings_motion_label),
    SettingsSearchEntry(R.string.app_closing_animation, Motion, R.string.settings_motion_label),
    SettingsSearchEntry(R.string.workspace_page_transition_label, Motion, R.string.settings_motion_label),
    SettingsSearchEntry(R.string.drawer_open_animation_heading, Motion, R.string.settings_motion_label),
    SettingsSearchEntry(R.string.gestures_label, Motion, R.string.settings_motion_label),
    SettingsSearchEntry(R.string.quickstep_label, Motion, R.string.settings_motion_label),
    SettingsSearchEntry(R.string.gesture_double_tap, Gestures, R.string.gestures_label),
    SettingsSearchEntry(R.string.gesture_swipe_up, Gestures, R.string.gestures_label),
    SettingsSearchEntry(R.string.gesture_swipe_down, Gestures, R.string.gestures_label),
    SettingsSearchEntry(R.string.gesture_two_finger_swipe_up, Gestures, R.string.gestures_label),
    SettingsSearchEntry(R.string.gesture_two_finger_swipe_down, Gestures, R.string.gestures_label),
    SettingsSearchEntry(R.string.gesture_home_tap, Gestures, R.string.gestures_label),
    SettingsSearchEntry(R.string.gesture_back_tap, Gestures, R.string.gestures_label),
    SettingsSearchEntry(R.string.sleep_mode_label, Gestures, R.string.gestures_label),
    SettingsSearchEntry(R.string.app_lock_title, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.settings_permissions_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.backup_and_restore_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.home_screen_rotation_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.app_language_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.smartspace_calendar, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.persian_numerals_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.notification_dots, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.show_notification_count, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.solina_shortcut_badges, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.settings_colorful_icons_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.settings_stepper_sliders_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.live_previews_in_settings_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.live_information_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.experimental_features_label, SystemPrivacy, R.string.settings_system_label),
    SettingsSearchEntry(R.string.about_label, About, R.string.about_solina_label),
    SettingsSearchEntry(R.string.folder_shape_label, Folders, R.string.folders_label),
    SettingsSearchEntry(R.string.folder_surface_style_label, Folders, R.string.folders_label),
    SettingsSearchEntry(R.string.max_folder_columns, Folders, R.string.folders_label),
    SettingsSearchEntry(R.string.max_folder_rows, Folders, R.string.folders_label),
    SettingsSearchEntry(R.string.solina_folder_nesting_label, Folders, R.string.folders_label),
    SettingsSearchEntry(R.string.solina_folder_swipe_open_label, Folders, R.string.folders_label),
    SettingsSearchEntry(R.string.smartspace_mode_label, Smartspace, R.string.smartspace_widget),
    SettingsSearchEntry(R.string.smartspace_date, Smartspace, R.string.smartspace_widget),
    SettingsSearchEntry(R.string.smartspace_time, Smartspace, R.string.smartspace_widget),
    SettingsSearchEntry(R.string.smartspace_time_format, Smartspace, R.string.smartspace_widget),
    SettingsSearchEntry(R.string.smartspace_card_style_label, Smartspace, R.string.smartspace_widget),
    SettingsSearchEntry(R.string.liquid_glass_tint_swatch_label, LiquidGlass, R.string.liquid_glass_studio_title),
    SettingsSearchEntry(R.string.liquid_glass_blur_label, LiquidGlass, R.string.liquid_glass_studio_title),
    SettingsSearchEntry(R.string.liquid_glass_density_label, LiquidGlass, R.string.liquid_glass_studio_title),
    SettingsSearchEntry(R.string.suggestion_strip_enabled, Predictions, R.string.suggestion_pref_screen_title),
    SettingsSearchEntry(R.string.prediction_mode_label, Predictions, R.string.suggestion_pref_screen_title),
    SettingsSearchEntry(R.string.dismissed_prediction_apps_label, Predictions, R.string.suggestion_pref_screen_title),
    SettingsSearchEntry(R.string.translucent_background, Quickstep, R.string.quickstep_label),
    SettingsSearchEntry(R.string.window_corner_radius_label, Quickstep, R.string.quickstep_label),
    SettingsSearchEntry(R.string.recents_clear_all, Quickstep, R.string.quickstep_label),
)

/** Matches in the current language, or in English whatever the current language is. */
internal fun searchSettings(context: Context, query: String): List<SettingsSearchEntry> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    val english = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) },
    )
    val recentsAvailable = LawnchairApp.isQuickstepBuild || LawnchairApp.isRecentsEnabled
    return settingsSearchIndex.filter { entry ->
        (recentsAvailable || entry.route != Quickstep) &&
            (
                context.getString(entry.label).contains(needle, ignoreCase = true) ||
                    english.getString(entry.label).contains(needle, ignoreCase = true)
                )
    }
}
