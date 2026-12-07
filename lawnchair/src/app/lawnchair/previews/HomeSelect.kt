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
import android.widget.Toast
import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.folder.Folder
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo

/** Pick several icons of the current page, then move them to another page or remove them. */
object HomeSelect {

    @JvmStatic
    fun show(launcher: Launcher) {
        if (launcher.isWorkspaceLoading) return
        val workspace = launcher.workspace
        val page = workspace.getPageAt(workspace.currentPage) as? CellLayout ?: return
        val container = page.shortcutsAndWidgets
        val items = (0 until container.childCount)
            .mapNotNull { container.getChildAt(it).tag as? ItemInfo }
            .filter {
                it.spanX == 1 && it.spanY == 1 &&
                    (
                        it.itemType == Favorites.ITEM_TYPE_APPLICATION ||
                            it.itemType == Favorites.ITEM_TYPE_DEEP_SHORTCUT ||
                            it.itemType == Favorites.ITEM_TYPE_FOLDER
                        )
            }
            .sortedWith(compareBy({ it.cellY }, { it.cellX }))
        if (items.isEmpty()) {
            Toast.makeText(launcher, R.string.solina_select_nothing, Toast.LENGTH_SHORT).show()
            return
        }
        val checked = BooleanArray(items.size)
        val labels = items.map { it.title?.toString().orEmpty().ifBlank { "?" } }.toTypedArray()
        AlertDialog.Builder(launcher)
            .setTitle(R.string.solina_select_title)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton(R.string.solina_select_next) { _, _ ->
                val chosen = items.filterIndexed { index, _ -> checked[index] }
                if (chosen.isEmpty()) {
                    Toast.makeText(launcher, R.string.solina_select_none_chosen, Toast.LENGTH_SHORT).show()
                } else {
                    chooseAction(launcher, chosen, workspace.getScreenIdForPageIndex(workspace.currentPage))
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun chooseAction(launcher: Launcher, chosen: List<ItemInfo>, fromScreen: Int) {
        val actions = arrayOf(
            launcher.getString(R.string.solina_select_move),
            launcher.getString(R.string.solina_select_folder),
            launcher.getString(R.string.solina_select_remove),
        )
        AlertDialog.Builder(launcher)
            .setTitle(launcher.getString(R.string.solina_select_chosen, chosen.size))
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> chooseTargetPage(launcher, chosen, fromScreen)
                    1 -> makeFolder(launcher, chosen)
                    else -> confirmRemove(launcher, chosen)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun chooseTargetPage(launcher: Launcher, chosen: List<ItemInfo>, fromScreen: Int) {
        val workspace = launcher.workspace
        val pages = (0 until workspace.pageCount).filter { workspace.getScreenIdForPageIndex(it) != fromScreen }
        if (pages.isEmpty()) {
            Toast.makeText(launcher, R.string.solina_select_no_page, Toast.LENGTH_SHORT).show()
            return
        }
        val labels = pages.map { launcher.getString(R.string.solina_desktop_previews_page, it + 1) }.toTypedArray()
        AlertDialog.Builder(launcher)
            .setTitle(R.string.solina_select_move)
            .setItems(labels) { _, which -> move(launcher, chosen, pages[which]) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun move(launcher: Launcher, chosen: List<ItemInfo>, pageIndex: Int) {
        val workspace = launcher.workspace
        val target = workspace.getPageAt(pageIndex) as? CellLayout ?: return
        val screenId = workspace.getScreenIdForPageIndex(pageIndex)
        val occupied = Array(target.countX) { BooleanArray(target.countY) }
        val children = target.shortcutsAndWidgets
        for (i in 0 until children.childCount) {
            val lp = children.getChildAt(i).layoutParams as? com.android.launcher3.celllayout.CellLayoutLayoutParams
                ?: continue
            for (x in maxOf(0, lp.cellX) until minOf(target.countX, lp.cellX + lp.cellHSpan)) {
                for (y in maxOf(0, lp.cellY) until minOf(target.countY, lp.cellY + lp.cellVSpan)) {
                    occupied[x][y] = true
                }
            }
        }
        val free = buildList {
            for (y in 0 until target.countY) for (x in 0 until target.countX) if (!occupied[x][y]) add(x to y)
        }
        if (free.size < chosen.size) {
            Toast.makeText(launcher, R.string.solina_select_page_full, Toast.LENGTH_SHORT).show()
            return
        }
        // Remember where everything was, so the move can be undone.
        val before = chosen.map { Triple(it.id, it.cellX, it.cellY) }
        val fromScreen = chosen.first().screenId
        val writer = launcher.modelWriter
        chosen.forEachIndexed { index, item ->
            writer.moveItemInDatabase(item, Favorites.CONTAINER_DESKTOP, screenId, free[index].first, free[index].second)
        }
        LauncherAppState.INSTANCE.get(launcher).model.reloadIfActive()
        AlertDialog.Builder(launcher)
            .setTitle(R.string.solina_select_moved)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(R.string.solina_arrange_undo) { _, _ -> undoMove(launcher, before, fromScreen) }
            .show()
    }

    private fun undoMove(launcher: Launcher, before: List<Triple<Int, Int, Int>>, fromScreen: Int) {
        // The model reloaded after the move, so find the items again by id.
        val workspace = launcher.workspace
        val current = HashMap<Int, ItemInfo>()
        for (page in 0 until workspace.pageCount) {
            val children = (workspace.getPageAt(page) as? CellLayout)?.shortcutsAndWidgets ?: continue
            for (i in 0 until children.childCount) {
                (children.getChildAt(i).tag as? ItemInfo)?.let { current[it.id] = it }
            }
        }
        before.forEach { (id, x, y) ->
            current[id]?.let { launcher.modelWriter.moveItemInDatabase(it, Favorites.CONTAINER_DESKTOP, fromScreen, x, y) }
        }
        LauncherAppState.INSTANCE.get(launcher).model.reloadIfActive()
    }

    /** Puts the chosen apps and shortcuts into one new folder, at the spot of the first one. */
    private fun makeFolder(launcher: Launcher, chosen: List<ItemInfo>) {
        val apps = chosen.filter { it !is FolderInfo && Folder.willAccept(it) }
        if (apps.size < 2) {
            Toast.makeText(launcher, R.string.solina_select_folder_min, Toast.LENGTH_SHORT).show()
            return
        }
        val workspace = launcher.workspace
        val page = workspace.getPageAt(workspace.currentPage) as? CellLayout ?: return
        val screenId = workspace.getScreenIdForPageIndex(workspace.currentPage)
        val container = page.shortcutsAndWidgets
        val ordered = apps.sortedWith(compareBy({ it.cellY }, { it.cellX }))
        val x = ordered.first().cellX
        val y = ordered.first().cellY
        val views = (0 until container.childCount).map { container.getChildAt(it) }
            .filter { view -> ordered.any { it === view.tag } }
        views.forEach { page.removeView(it) }
        val icon = launcher.addFolder(page, Favorites.CONTAINER_DESKTOP, screenId, x, y)
        ordered.forEach {
            it.cellX = -1
            it.cellY = -1
            icon.folder.addFolderContent(it)
        }
    }

    private fun confirmRemove(launcher: Launcher, chosen: List<ItemInfo>) {
        AlertDialog.Builder(launcher)
            .setTitle(launcher.getString(R.string.solina_select_remove_confirm, chosen.size))
            .setPositiveButton(R.string.solina_select_remove) { _, _ ->
                // Folders go together with what is inside them, like the stock remove action.
                val (folders, others) = chosen.partition { it is com.android.launcher3.model.data.FolderInfo }
                folders.forEach {
                    launcher.modelWriter.deleteCollectionAndContentsFromDatabase(it as com.android.launcher3.model.data.FolderInfo)
                }
                if (others.isNotEmpty()) {
                    launcher.modelWriter.deleteItemsFromDatabase(others, "solina multi-select remove")
                }
                LauncherAppState.INSTANCE.get(launcher).model.reloadIfActive()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
