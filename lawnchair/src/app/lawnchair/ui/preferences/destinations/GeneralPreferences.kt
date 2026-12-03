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

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.asState
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.theme.color.ColorOption
import app.lawnchair.theme.color.ColorStyle
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalPreferenceInteractor
import app.lawnchair.ui.preferences.components.FontPreference
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.NotificationDotsPreference
import app.lawnchair.ui.preferences.components.SunriseSunsetThemePreference
import app.lawnchair.ui.preferences.components.ThemePreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorContrastWarning
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.notificationDotsEnabled
import app.lawnchair.ui.preferences.components.notificationServiceEnabled
import app.lawnchair.ui.preferences.data.liveinfo.liveInformationManager
import app.lawnchair.ui.preferences.destinations.icons.ThemedIconsState
import app.lawnchair.ui.preferences.navigation.GeneralAdvancedIcons
import app.lawnchair.ui.preferences.navigation.GeneralIconPack
import app.lawnchair.ui.preferences.navigation.GeneralIconShape
import app.lawnchair.ui.preferences.navigation.GeneralPopupMenus
import app.lawnchair.ui.preferences.navigation.GeneralThemedIcons
import app.lawnchair.ui.preferences.navigation.LiquidGlass
import app.lawnchair.ui.theme.isSelectedThemeDark
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import com.android.launcher3.Utilities

@Composable
fun GeneralPreferences(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val liveInfoManager = liveInformationManager()
    val iconPacks by LocalPreferenceInteractor.current.iconPacks.collectAsStateWithLifecycle()
    val themedIconsAdapter = prefs.themedIcons.getAdapter()
    val drawerThemedIconsAdapter = prefs.drawerThemedIcons.getAdapter()
    val launcherThemeAdapter = prefs.launcherTheme.getAdapter()
    val iconShapeAdapter = prefs2.iconShape.getAdapter()

    val currentIconPackName = iconPacks
        .find { it.packageName == preferenceManager().iconPackPackage.get() }
        ?.name
    val themedIconsState = ThemedIconsState.getForSettings(
        themedIcons = themedIconsAdapter.state.value,
        drawerThemedIcons = drawerThemedIconsAdapter.state.value,
    )
    val themedIconsSubtitle = stringResource(id = themedIconsState.labelResourceId)
    val iconShapeSubtitle = iconShapeEntries(context)
        .firstOrNull { it.value == iconShapeAdapter.state.value }
        ?.label?.invoke()
        ?: stringResource(id = R.string.custom)

    PreferenceLayout(
        backArrowVisible = !LocalIsExpandedScreen.current,
        label = stringResource(id = R.string.general_label),
        modifier = modifier,
    ) {
        PreferenceGroup {
            SwitchPreference(
                adapter = prefs.allowRotation.getAdapter(),
                label = stringResource(id = R.string.home_screen_rotation_label),
                description = stringResource(id = R.string.home_screen_rotation_description),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.settings_ui_customization_heading)) {
            SettingsLayoutPreference(adapter = prefs.settingsDashboardLayout.getAdapter())
            SwitchPreference(
                adapter = prefs.settingsShowQuickStatusHeader.getAdapter(),
                label = stringResource(id = R.string.settings_show_status_header_label),
                description = stringResource(id = R.string.settings_show_status_header_desc),
            )
            SwitchPreference(
                adapter = prefs.settingsSearchBarEnabled.getAdapter(),
                label = stringResource(id = R.string.settings_search_bar_label),
                description = stringResource(id = R.string.settings_search_bar_desc),
            )
            SwitchPreference(
                adapter = prefs.settingsColorfulIcons.getAdapter(),
                label = stringResource(id = R.string.settings_colorful_icons_label),
                description = stringResource(id = R.string.settings_colorful_icons_desc),
            )
            SwitchPreference(
                adapter = prefs.settingsStepperSliders.getAdapter(),
                label = stringResource(id = R.string.settings_stepper_sliders_label),
                description = stringResource(id = R.string.settings_stepper_sliders_desc),
            )
            SwitchPreference(
                adapter = prefs.livePreviewsInSettings.getAdapter(),
                label = stringResource(id = R.string.live_previews_in_settings_label),
                description = stringResource(id = R.string.live_previews_in_settings_desc),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.regional_settings)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClickablePreference(
                    label = stringResource(id = R.string.app_language_label),
                    subtitle = stringResource(id = R.string.app_language_description),
                ) {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        },
                    )
                }
            }
            SmartspaceCalendarPreference()
            SwitchPreference(
                adapter = prefs2.smartspacePersianNumerals.getAdapter(),
                label = stringResource(id = R.string.persian_numerals_label),
                description = stringResource(id = R.string.persian_numerals_description),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.updater)) {
            if (BuildConfig.APPLICATION_ID.contains("nightly")) {
                SwitchPreference(
                    adapter = prefs2.autoUpdaterNightly.getAdapter(),
                    label = stringResource(id = R.string.auto_updater_label),
                    description = stringResource(id = R.string.auto_updater_description),
                )
            }
            SwitchPreference(
                adapter = liveInfoManager.enabled.getAdapter(),
                label = stringResource(id = R.string.live_information_label),
                description = stringResource(id = R.string.live_information_description),
            )
        }
        ExpandAndShrink(visible = prefs2.enableFontSelection.asState().value) {
            PreferenceGroup(heading = stringResource(id = R.string.font_label)) {
                FontPreference(
                    fontPref = prefs.fontWorkspace,
                    label = stringResource(R.string.fontWorkspace),
                )
                FontPreference(
                    fontPref = prefs.fontHeading,
                    label = stringResource(R.string.fontHeading),
                )
                FontPreference(
                    fontPref = prefs.fontHeadingMedium,
                    label = stringResource(R.string.fontHeadingMedium),
                )
                FontPreference(
                    fontPref = prefs.fontBody,
                    label = stringResource(R.string.fontBody),
                )
                FontPreference(
                    fontPref = prefs.fontBodyMedium,
                    label = stringResource(R.string.fontBodyMedium),
                )
            }
        }

        PreferenceGroup(
            modifier = Modifier,
            heading = stringResource(id = R.string.icons),
        ) {
            NavigationActionPreference(
                label = stringResource(id = R.string.icon_pack),
                destination = GeneralIconPack,
                subtitle = currentIconPackName,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.themed_icon_title),
                destination = GeneralThemedIcons,
                subtitle = themedIconsSubtitle,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.icon_shape_label),
                destination = GeneralIconShape(ShapeRoute.APP_SHAPE),
                subtitle = iconShapeSubtitle,
                endWidget = {
                    IconShapePreview(iconShape = iconShapeAdapter.state.value)
                },
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.advanced_icon_settings_title),
                destination = GeneralAdvancedIcons,
            )
        }

        val accentColorAdapter = prefs2.accentColor.getAdapter()
        val showColorStyle = !(Utilities.ATLEAST_S && accentColorAdapter.state.value == ColorOption.SystemAccent) ||
            !Utilities.ATLEAST_S

        PreferenceGroup(heading = stringResource(id = R.string.colors)) {
            ThemePreference()
            SunriseSunsetThemePreference()
            // Solina motion (d3motion Theme Switcher): the switch thumb slides with a
            // spring; the sun/moon icon in the Settings top bar spins 180 degrees.
            SwitchPreference(
                checked = isSelectedThemeDark,
                onCheckedChange = { dark ->
                    launcherThemeAdapter.onChange(if (dark) "dark" else "light")
                },
                label = stringResource(id = R.string.theme_dark),
            )
            ColorPreference(preference = prefs2.accentColor)
            ExpandAndShrink(visible = showColorStyle) {
                ColorStylePreference(prefs2.colorStyle.getAdapter())
            }
            NavigationActionPreference(
                label = stringResource(id = R.string.liquid_glass_studio_title),
                destination = LiquidGlass,
                subtitle = stringResource(id = R.string.liquid_glass_studio_description),
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.popup_menu_style_title),
                destination = GeneralPopupMenus,
                subtitle = stringResource(id = R.string.popup_menu_style_description),
            )
        }

        val notificationEnabled by remember { notificationDotsEnabled(context) }.collectAsStateWithLifecycle(initialValue = false)
        val serviceEnabled = notificationServiceEnabled()
        val showNotificationCountAdapter = prefs2.showNotificationCount.getAdapter()
        val showNotificationCount = showNotificationCountAdapter.state.value
        val dotColor = prefs2.notificationDotColor.asState().value
        val dotTextColor = prefs2.notificationDotTextColor.asState().value

        PreferenceGroup(heading = stringResource(id = R.string.notification_dots)) {
            NotificationDotsPreference(enabled = notificationEnabled, serviceEnabled = serviceEnabled)
            val canDisplayNotificationDot = notificationEnabled && serviceEnabled
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                ColorPreference(preference = prefs2.notificationDotColor)
            }
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                SwitchPreference(
                    adapter = showNotificationCountAdapter,
                    label = stringResource(id = R.string.show_notification_count),
                )
            }
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                SwitchPreference(
                    adapter = prefs.solimaShortcutBadges.getAdapter(),
                    label = stringResource(id = R.string.solina_shortcut_badges),
                    description = stringResource(id = R.string.solina_shortcut_badges_desc),
                )
            }
            ExpandAndShrink(visible = canDisplayNotificationDot && showNotificationCount) {
                ColorPreference(preference = prefs2.notificationDotTextColor)
            }
            ExpandAndShrink(visible = canDisplayNotificationDot && showNotificationCount) {
                NotificationDotColorContrastWarnings(
                    dotColor = dotColor,
                    dotTextColor = dotTextColor,
                )
            }
        }
    }
}

@Composable
private fun ColorStylePreference(
    adapter: PreferenceAdapter<ColorStyle>,
    modifier: Modifier = Modifier,
) {
    val entries = remember {
        ColorStyle.values().map { mode ->
            ListPreferenceEntry(
                value = mode,
                label = { stringResource(id = mode.nameResourceId) },
            )
        }
    }

    ListPreference(
        adapter = adapter,
        entries = entries,
        label = stringResource(id = R.string.color_style_label),
        modifier = modifier,
    )
}

@Composable
private fun NotificationDotColorContrastWarnings(
    dotColor: ColorOption,
    dotTextColor: ColorOption,
    modifier: Modifier = Modifier,
) {
    val dotColorIsDynamic = when (dotColor) {
        is ColorOption.SystemAccent,
        is ColorOption.WallpaperPrimary,
        is ColorOption.Default,
        -> true

        else -> false
    }

    if (dotColorIsDynamic && dotTextColor !is ColorOption.Default) {
        WarningPreference(
            text = stringResource(id = R.string.notification_dots_color_contrast_warning_sometimes),
            modifier = modifier,
        )
    } else {
        ColorContrastWarning(
            foregroundColor = dotTextColor,
            backgroundColor = dotColor,
            text = stringResource(id = R.string.notification_dots_color_contrast_warning_always),
            modifier = modifier,
        )
    }
}

@Composable
private fun SettingsLayoutPreference(
    adapter: PreferenceAdapter<String>,
    modifier: Modifier = Modifier,
) {
    val entries = remember {
        listOf(
            ListPreferenceEntry("bento") { stringResource(id = R.string.settings_layout_bento) },
            ListPreferenceEntry("grouped") { stringResource(id = R.string.settings_layout_grouped) },
            ListPreferenceEntry("classic") { stringResource(id = R.string.settings_layout_classic) },
        )
    }
    ListPreference(
        adapter = adapter,
        entries = entries,
        label = stringResource(id = R.string.settings_dashboard_layout_label),
        modifier = modifier,
    )
}
