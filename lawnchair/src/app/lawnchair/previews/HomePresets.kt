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
package app.lawnchair.previews

import android.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import app.lawnchair.SolinaLauncher
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.Launcher
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** One-tap looks for the home screen: icon labels, dock labels and icon size. Can be undone. */
object HomePresets {

    private class Look(val labels: Boolean, val dockLabels: Boolean, val iconSize: Float)

    private val looks = listOf(
        Look(labels = false, dockLabels = false, iconSize = 1f),
        Look(labels = true, dockLabels = false, iconSize = 1f),
        Look(labels = true, dockLabels = true, iconSize = 1.15f),
    )

    @JvmStatic
    fun show(launcher: Launcher) {
        val names = arrayOf(
            launcher.getString(R.string.solina_preset_minimal),
            launcher.getString(R.string.solina_preset_standard),
            launcher.getString(R.string.solina_preset_large),
        )
        AlertDialog.Builder(launcher)
            .setTitle(R.string.solina_presets_title)
            .setItems(names) { _, which -> apply(launcher, looks[which], askUndo = true) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun apply(launcher: Launcher, look: Look, askUndo: Boolean) {
        val solina = launcher as? SolinaLauncher ?: return
        val prefs = PreferenceManager2.getInstance(launcher)
        val previous = Look(
            labels = prefs.showIconLabelsOnHomeScreen.firstCached(),
            dockLabels = prefs.enableLabelInDock.firstCached(),
            iconSize = prefs.homeIconSizeFactor.firstCached(),
        )
        solina.lifecycleScope.launch {
            prefs.showIconLabelsOnHomeScreen.set(look.labels)
            prefs.enableLabelInDock.set(look.dockLabels)
            prefs.homeIconSizeFactor.set(look.iconSize)
        }
        if (askUndo) {
            AlertDialog.Builder(launcher)
                .setTitle(R.string.solina_presets_applied)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(R.string.solina_arrange_undo) { _, _ -> apply(launcher, previous, askUndo = false) }
                .show()
        }
    }
}
