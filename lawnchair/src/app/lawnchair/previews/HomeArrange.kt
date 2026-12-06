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
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.model.data.ItemInfo

/**
 * Tidies the icons of the current home page. Widgets stay where they are; apps, shortcuts and
 * folders (one cell each) are re-laid into the free cells. Every run can be undone.
 */
object HomeArrange {

    private enum class Mode { TOP, BOTTOM, ALPHABETICAL }

    private class Slot(val item: ItemInfo, val cellX: Int, val cellY: Int) {
        val id = item.id
    }

    @JvmStatic
    fun show(launcher: Launcher) {
        if (launcher.isWorkspaceLoading) return
        val labels = arrayOf(
            launcher.getString(R.string.solina_arrange_top),
            launcher.getString(R.string.solina_arrange_bottom),
            launcher.getString(R.string.solina_arrange_alphabetical),
        )
        AlertDialog.Builder(launcher)
            .setTitle(R.string.solina_arrange_title)
            .setItems(labels) { _, which -> arrange(launcher, Mode.entries[which]) }
            .show()
    }

    private fun arrange(launcher: Launcher, mode: Mode) {
        val workspace = launcher.workspace
        val page = workspace.getPageAt(workspace.currentPage) as? CellLayout ?: return
        val screenId = workspace.getScreenIdForPageIndex(workspace.currentPage)
        val container = page.shortcutsAndWidgets
        val countX = page.countX
        val countY = page.countY

        val occupied = Array(countX) { BooleanArray(countY) }
        val movable = mutableListOf<ItemInfo>()
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            val info = child.tag as? ItemInfo
            val isIcon = info != null && info.spanX == 1 && info.spanY == 1 &&
                (
                    info.itemType == Favorites.ITEM_TYPE_APPLICATION ||
                        info.itemType == Favorites.ITEM_TYPE_DEEP_SHORTCUT ||
                        info.itemType == Favorites.ITEM_TYPE_FOLDER
                    )
            if (isIcon) {
                movable.add(info!!)
            } else {
                // Anything else on the page (widgets, the pinned smartspace) keeps its cells.
                val lp = child.layoutParams as? CellLayoutLayoutParams ?: continue
                for (x in maxOf(0, lp.cellX) until minOf(countX, lp.cellX + lp.cellHSpan)) {
                    for (y in maxOf(0, lp.cellY) until minOf(countY, lp.cellY + lp.cellVSpan)) {
                        occupied[x][y] = true
                    }
                }
            }
        }
        if (movable.size < 2) {
            Toast.makeText(launcher, R.string.solina_arrange_nothing, Toast.LENGTH_SHORT).show()
            return
        }

        val ordered = when (mode) {
            Mode.ALPHABETICAL -> movable.sortedBy { it.title?.toString().orEmpty().lowercase() }
            else -> movable.sortedWith(compareBy({ it.cellY }, { it.cellX }))
        }
        val free = buildList {
            for (y in 0 until countY) for (x in 0 until countX) if (!occupied[x][y]) add(x to y)
        }
        if (free.size < ordered.size) return
        val cells = if (mode == Mode.BOTTOM) free.takeLast(ordered.size) else free.take(ordered.size)

        val before = ordered.map { Slot(it, it.cellX, it.cellY) }
        val after = ordered.mapIndexed { index, item -> Slot(item, cells[index].first, cells[index].second) }
        if (before.zip(after).all { (b, a) -> b.cellX == a.cellX && b.cellY == a.cellY }) {
            Toast.makeText(launcher, R.string.solina_arrange_already, Toast.LENGTH_SHORT).show()
            return
        }
        apply(launcher, screenId, after)
        AlertDialog.Builder(launcher)
            .setTitle(R.string.solina_arrange_done)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(R.string.solina_arrange_undo) { _, _ ->
                // The model reloads after arranging, so look the items up again by id.
                val current = currentItems(launcher)
                apply(launcher, screenId, before.mapNotNull { slot -> current[slot.id]?.let { Slot(it, slot.cellX, slot.cellY) } })
            }
            .show()
    }

    private fun currentItems(launcher: Launcher): Map<Int, ItemInfo> {
        val items = HashMap<Int, ItemInfo>()
        val workspace = launcher.workspace
        for (page in 0 until workspace.pageCount) {
            val children = (workspace.getPageAt(page) as? CellLayout)?.shortcutsAndWidgets ?: continue
            for (i in 0 until children.childCount) {
                (children.getChildAt(i).tag as? ItemInfo)?.let { items[it.id] = it }
            }
        }
        return items
    }

    private fun apply(launcher: Launcher, screenId: Int, slots: List<Slot>) {
        val writer = launcher.modelWriter
        slots.forEach { writer.moveItemInDatabase(it.item, Favorites.CONTAINER_DESKTOP, screenId, it.cellX, it.cellY) }
        // The loader reads the database after the queued writes, then redraws the page.
        LauncherAppState.INSTANCE.get(launcher).model.reloadIfActive()
    }
}
