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

package app.lawnchair.ui.preferences.about

import android.content.Context
import androidx.core.content.edit
import androidx.datastore.preferences.core.edit
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Layout and personal data. Resetting a grid size could move or drop home screen items. */
private val keptKeys = setOf(
    "pref_workspaceColumns",
    "pref_workspaceRows",
    "pref_workspace_increase_max_grid_size",
    "pref_hotseatColumns",
    "pref_hotseatColumnsUnfolded",
    "pref_hotseatRows",
    "pref_dockPages",
    "pref_appNameMap",
)

private val keptDataStoreKeys = setOf(
    "hidden_apps",
    "hidden_apps_in_search",
    "enable_lawn_deck",
    "show_deck_layout",
    "lock_home_screen",
    "legacy_popup_options_migrated",
)

/**
 * Returns every other registered setting to its default. App lock, feed cards and
 * the home screen database are stored elsewhere and are not touched. The caller
 * restarts the launcher afterwards.
 */
internal suspend fun resetLauncherSettings(context: Context) {
    val prefs = PreferenceManager.getInstance(context)
    val prefs2 = PreferenceManager2.getInstance(context)
    // Only registered keys: the same file also holds the launcher's internal state.
    prefs.suppressListeners = true
    withContext(Dispatchers.IO) {
        prefs.sp.edit(commit = true) {
            prefs.prefsMap.keys.filterNot { it in keptKeys }.forEach { remove(it) }
        }
    }
    prefs2.preferencesDataStore.edit { stored ->
        stored.asMap().keys.filterNot { it.name in keptDataStoreKeys }.forEach { stored.remove(it) }
    }
}
