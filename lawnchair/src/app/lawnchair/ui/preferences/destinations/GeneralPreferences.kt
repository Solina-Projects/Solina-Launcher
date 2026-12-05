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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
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
import app.lawnchair.ui.preferences.components.SunriseSunsetThemePreference
import app.lawnchair.ui.preferences.components.ThemePreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.data.liveinfo.liveInformationManager
import app.lawnchair.ui.preferences.destinations.icons.ThemedIconsState
import app.lawnchair.ui.preferences.navigation.GeneralAdvancedIcons
import app.lawnchair.ui.preferences.navigation.GeneralIconPack
import app.lawnchair.ui.preferences.navigation.GeneralIconShape
import app.lawnchair.ui.preferences.navigation.GeneralPopupMenus
import app.lawnchair.ui.preferences.navigation.GeneralThemedIcons
import app.lawnchair.ui.preferences.navigation.LiquidGlass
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
        label = stringResource(id = R.string.settings_appearance_label),
        modifier = modifier,
    ) {
        SectionHeader(
            style = SectionStyle.Appearance,
            status = stringResource(R.string.settings_appearance_description),
        )
        val accentColorAdapter = prefs2.accentColor.getAdapter()
        val showColorStyle = !(Utilities.ATLEAST_S && accentColorAdapter.state.value == ColorOption.SystemAccent) ||
            !Utilities.ATLEAST_S

        PreferenceGroup(heading = stringResource(id = R.string.colors)) {
            ThemePreference()
            SunriseSunsetThemePreference()
            ColorPreference(preference = prefs2.accentColor)
            ExpandAndShrink(visible = showColorStyle) {
                ColorStylePreference(prefs2.colorStyle.getAdapter())
            }
            NavigationActionPreference(
                label = stringResource(id = R.string.liquid_glass_studio_title),
                icon = Icons.Rounded.BlurOn,
                destination = LiquidGlass,
                subtitle = stringResource(id = R.string.liquid_glass_studio_description),
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.popup_menu_style_title),
                icon = Icons.Rounded.Menu,
                destination = GeneralPopupMenus,
                subtitle = stringResource(id = R.string.popup_menu_style_description),
            )
        }
        SurfaceStyleSection()
        PreferenceGroup {
            SwitchPreference(
                adapter = prefs2.enableFontSelection.getAdapter(),
                label = stringResource(id = R.string.font_picker_label),
                description = stringResource(id = R.string.font_picker_description),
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
                icon = Icons.Rounded.Apps,
                destination = GeneralIconPack,
                subtitle = currentIconPackName,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.themed_icon_title),
                icon = Icons.Rounded.Palette,
                destination = GeneralThemedIcons,
                subtitle = themedIconsSubtitle,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.icon_shape_label),
                icon = Icons.Rounded.Category,
                destination = GeneralIconShape(ShapeRoute.APP_SHAPE),
                subtitle = iconShapeSubtitle,
                endWidget = {
                    IconShapePreview(iconShape = iconShapeAdapter.state.value)
                },
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.advanced_icon_settings_title),
                icon = Icons.Rounded.Tune,
                destination = GeneralAdvancedIcons,
            )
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
