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

package app.lawnchair.allapps

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import app.lawnchair.data.folder.service.FolderService
import app.lawnchair.launcher
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.security.AppLockStore
import com.android.launcher3.MultiSelectState
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import kotlinx.coroutines.launch

/** Pick several apps of the drawer, then hide, lock, group or uninstall them in one go. */
object DrawerSelect {

    @JvmStatic
    fun show(context: Context, list: LawnchairAlphabeticalAppsList<*>) {
        val apps = list.selectableApps()
        if (apps.isEmpty()) {
            Toast.makeText(context, R.string.drawer_select_nothing, Toast.LENGTH_SHORT).show()
            return
        }
        // Same selection state as home edit-mode multi-select. The dialog
        // needs a BooleanArray mirror for its checkboxes; the state is the
        // source of truth for what was chosen.
        val selection = MultiSelectState<AppInfo>()
        val checked = BooleanArray(apps.size)
        val labels = apps.map { it.title?.toString().orEmpty().ifBlank { "?" } }.toTypedArray()
        AlertDialog.Builder(context)
            .setTitle(R.string.drawer_select_title)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
                if (isChecked) selection.select(apps[which]) else selection.deselect(apps[which])
            }
            .setPositiveButton(R.string.drawer_select_next) { _, _ ->
                // Drawer order, exactly as before (not tap order).
                val chosen = apps.filter { selection.contains(it) }
                if (chosen.isEmpty()) {
                    Toast.makeText(context, R.string.drawer_select_none_chosen, Toast.LENGTH_SHORT).show()
                } else {
                    chooseAction(context, list, chosen)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun chooseAction(context: Context, list: LawnchairAlphabeticalAppsList<*>, chosen: List<AppInfo>) {
        val actions = arrayOf(
            context.getString(R.string.drawer_select_hide),
            context.getString(R.string.drawer_select_lock),
            context.getString(R.string.drawer_select_unlock),
            context.getString(R.string.drawer_select_group),
            context.getString(R.string.drawer_select_uninstall),
        )
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.drawer_select_chosen, chosen.size))
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> hide(context, chosen)
                    1 -> setLocked(context, list, chosen, true)
                    2 -> setLocked(context, list, chosen, false)
                    3 -> chooseGroup(context, list, chosen)
                    else -> uninstall(context, chosen)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun hide(context: Context, chosen: List<AppInfo>) {
        val launcher = context.launcher
        val prefs2 = PreferenceManager2.getInstance(context)
        val keys = chosen.map { it.toComponentKey().toString() }
        launcher.lifecycleScope.launch {
            val current = prefs2.hiddenApps.firstCached()
            prefs2.hiddenApps.set(current + keys)
        }
        Toast.makeText(context, context.getString(R.string.drawer_select_hidden_done, chosen.size), Toast.LENGTH_SHORT).show()
    }

    private fun setLocked(
        context: Context,
        list: LawnchairAlphabeticalAppsList<*>,
        chosen: List<AppInfo>,
        locked: Boolean,
    ) {
        if (locked && !AppLockStore.hasCustomPin(context)) {
            val keyguard = context.getSystemService(android.app.KeyguardManager::class.java)
            if (keyguard?.isDeviceSecure != true) {
                Toast.makeText(context, R.string.app_lock_unavailable, Toast.LENGTH_LONG).show()
                return
            }
        }
        chosen.mapNotNull { it.targetPackage }.distinct().forEach { AppLockStore.setLocked(context, it, locked) }
        list.refresh()
        Toast.makeText(context, context.getString(R.string.drawer_select_done, chosen.size), Toast.LENGTH_SHORT).show()
    }

    private fun chooseGroup(context: Context, list: LawnchairAlphabeticalAppsList<*>, chosen: List<AppInfo>) {
        val groups = list.groups()
        if (groups.isEmpty()) {
            Toast.makeText(context, R.string.drawer_select_no_group, Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(context)
            .setTitle(R.string.drawer_select_group)
            .setItems(groups.map { it.title }.toTypedArray()) { _, which ->
                val group = groups[which]
                val launcher = context.launcher
                val merged = MultiSelectState.mergeDistinct(
                    group.itemComponentKeys,
                    chosen.map { it.toComponentKey().toString() },
                )
                launcher.lifecycleScope.launch {
                    FolderService.INSTANCE.get(launcher.application)
                        .updateFolderWithItems(group.id, group.title, merged)
                }
                Toast.makeText(context, context.getString(R.string.drawer_select_done, chosen.size), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun uninstall(context: Context, chosen: List<AppInfo>) {
        val packages = chosen.mapNotNull { it.targetPackage }.distinct().filter { it != context.packageName }
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.drawer_select_uninstall_confirm, packages.size))
            .setPositiveButton(R.string.drawer_select_uninstall) { _, _ ->
                packages.forEach { pkg ->
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (_: Exception) {
                        // System apps and protected packages cannot be removed.
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
