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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.ui.preferences.components.controls.ChoiceCard
import app.lawnchair.ui.preferences.components.controls.ChoiceCardsPreference
import app.lawnchair.ui.preferences.components.controls.PreferenceClickConfirmation
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.util.bottomSheetHandler
import com.android.launcher3.R

/**
 * One tap to give drawer, search results, folders and menus the same look.
 * Each of them can still be changed on its own page afterwards.
 */
@Composable
fun SurfaceStyleSection(modifier: Modifier = Modifier) {
    val prefs = preferenceManager()
    PreferenceGroup(
        modifier = modifier,
        heading = stringResource(id = R.string.settings_surface_style_heading),
    ) {
        val sheet = bottomSheetHandler
        val enabled = prefs.liquidGlassEnabled.getAdapter().state.value
        val search = prefs.searchCardStyle.getAdapter().state.value
        val folder = prefs.folderSurfaceStyle.getAdapter().state.value
        val current = when {
            enabled && search == "liquid_glass" && folder == "liquid_glass" -> "glass"
            search == "flat" && folder == "classic" -> "plain"
            else -> "mixed"
        }
        val glassLabel = stringResource(id = R.string.settings_surface_glass)
        val plainLabel = stringResource(id = R.string.settings_surface_plain)
        val confirmation = stringResource(id = R.string.settings_surface_confirm)
        ChoiceCardsPreference(
            label = stringResource(id = R.string.style),
            choices = listOf(
                ChoiceCard("glass", glassLabel, Icons.Rounded.BlurOn),
                ChoiceCard("plain", plainLabel, Icons.Rounded.CropSquare),
            ),
            value = current,
            onValueChange = { choice ->
                sheet.show {
                    PreferenceClickConfirmation(
                        title = if (choice == "glass") glassLabel else plainLabel,
                        text = confirmation,
                        onDismissRequest = { sheet.hide() },
                        onConfirm = { applySurfaceStyle(prefs, glass = choice == "glass") },
                    )
                }
            },
        )
    }
}

private fun applySurfaceStyle(prefs: PreferenceManager, glass: Boolean) {
    prefs.liquidGlassEnabled.set(glass)
    prefs.drawerCategoryBarStyle.set(if (glass) "liquid_glass" else "classic_tabs")
    prefs.drawerCaddyCardStyle.set(if (glass) "liquid_glass" else "none")
    prefs.searchCardStyle.set(if (glass) "liquid_glass" else "flat")
    prefs.folderSurfaceStyle.set(if (glass) "liquid_glass" else "classic")
    prefs.popupSurfaceStyle.set(if (glass) "liquid_glass" else "classic")
    prefs.popupProfiles.values.forEach { it.style.set(if (glass) "liquid_glass" else "classic") }
}
