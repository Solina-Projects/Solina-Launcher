package app.lawnchair.allapps

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.PopupMenu
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import app.lawnchair.data.folder.service.FolderService
import app.lawnchair.launcher
import app.lawnchair.security.AppUnlockActivity
import app.lawnchair.security.HiddenReveal
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.AppDrawerAppListToFolder
import app.lawnchair.ui.preferences.navigation.AppDrawerFolder
import com.android.launcher3.R
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.allapps.AlphabeticalAppsList
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * Solina drawer tabs (Supernova borrow batch 5).
 *
 * Idea and behavior only — a tab bar at the top of the app drawer with All, user
 * groups and Work tabs, swipeable left/right. Every line here is written from
 * scratch for Solina; no Supernova code was read or copied.
 *
 * The tabs live on the personal (MAIN) app list and reuse the existing category
 * bar ([AllAppsCategoryBar]) and the existing drawer-folder store ([FolderService]).
 * The Work tab does not filter: it switches the drawer ViewPager to the platform
 * work-profile page, the same page the legacy Personal/Work header buttons open.
 */
object SolinaDrawerTabs {

    /** Id of the "All" tab — same value as the category bar's CATEGORY_ALL. */
    const val TAB_ALL = AllAppsCategoryBar.CATEGORY_ALL

    /** Id of the Work tab; selecting it switches the drawer pager, it is not a filter. */
    const val TAB_WORK = "__WORK__"

    /** Group tab ids look like "group:<folderId>". */
    const val GROUP_TAB_PREFIX = "group:"

    /**
     * Drawer pager pages. These mirror
     * ActivityAllAppsContainerView.AdapterHolder.MAIN/WORK; kept as plain ints so
     * this file never has to reference the non-static inner AdapterHolder class.
     */
    const val PAGE_MAIN = 0
    const val PAGE_WORK = 1

    fun groupTabId(folderId: Int): String = "$GROUP_TAB_PREFIX$folderId"

    fun isGroupTab(tabId: String): Boolean = tabId.startsWith(GROUP_TAB_PREFIX)

    fun groupIdFromTabId(tabId: String): Int? = if (isGroupTab(tabId)) {
        tabId.substring(GROUP_TAB_PREFIX.length).toIntOrNull()
    } else {
        null
    }

    // -- horizontal swipe between tabs -------------------------------------------

    private val swipeAttached: MutableSet<RecyclerView> =
        Collections.newSetFromMap(WeakHashMap<RecyclerView, Boolean>())

    /**
     * Attaches a horizontal-fling detector to the main drawer RecyclerView. A swipe
     * left moves to the next tab, a swipe right to the previous one. The listener
     * never consumes touches, so vertical scrolling is untouched.
     *
     * Note: when a work profile exists the drawer is a ViewPager and its own
     * horizontal swipe switches Personal/Work pages, so tab swipes only fire on
     * the single-page drawer (no work profile). Group tabs still switch by tap.
     */
    @JvmStatic
    fun attachTabSwipe(recyclerView: RecyclerView, appsList: AlphabeticalAppsList<*>) {
        val tabsList = appsList as? LawnchairAlphabeticalAppsList<*> ?: return
        if (!swipeAttached.add(recyclerView)) return
        val detector = GestureDetector(
            recyclerView.context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float,
                ): Boolean {
                    if (e1 == null) return false
                    val density = recyclerView.resources.displayMetrics.density
                    val dx = e2.x - e1.x
                    val minDistance = 72f * density
                    val minVelocity =
                        ViewConfiguration.get(recyclerView.context).scaledMinimumFlingVelocity * 2
                    if (abs(dx) < minDistance) return false
                    if (abs(velocityX) < minVelocity) return false
                    if (abs(velocityX) < abs(velocityY) * 1.5f) return false
                    tabsList.onSwipeTab(if (dx < 0) 1 else -1)
                    return true
                }
            },
        )
        recyclerView.addOnItemTouchListener(
            object : RecyclerView.OnItemTouchListener {
                override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                    detector.onTouchEvent(e)
                    return false
                }

                override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
                    detector.onTouchEvent(e)
                }

                override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) = Unit
            },
        )
    }

    /** Keeps the tab bar in sync when the pager page changes (buttons or pager swipe). */
    @JvmStatic
    fun syncSelectedTabWithPage(container: ActivityAllAppsContainerView<*>, page: Int) {
        val tabsList = container.personalAppList as? LawnchairAlphabeticalAppsList<*> ?: return
        tabsList.syncTabWithPage(page)
    }

    // -- tab switch animation ----------------------------------------------------

    /**
     * Slides the drawer list in from the swipe/tap direction. Skipped entirely
     * when the Solina motion master switch is off.
     */
    fun animateTabSwitch(recyclerView: RecyclerView?, direction: Int, motionEnabled: Boolean) {
        val rv = recyclerView ?: return
        if (!motionEnabled || direction == 0) return
        rv.animate().cancel()
        val density = rv.resources.displayMetrics.density
        rv.translationX = direction * 48f * density
        rv.alpha = 0.55f
        rv.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(180L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    // -- long-press menu on the tab bar ------------------------------------------

    private const val MENU_NEW_GROUP = 1
    private const val MENU_RENAME_GROUP = 2
    private const val MENU_MANAGE_GROUP_APPS = 3
    private const val MENU_DELETE_GROUP = 4
    private const val MENU_MANAGE_GROUPS = 5
    private const val MENU_SELECT = 6
    private const val MENU_REVEAL = 7

    /**
     * Long-press menu for a tab. Group tabs offer rename / manage apps / delete;
     * every tab offers creating a new group and opening group management.
     */
    @JvmStatic
    fun showTabLongPressMenu(anchor: View, tabId: String, list: LawnchairAlphabeticalAppsList<*>) {
        val context = anchor.context
        val groupId = groupIdFromTabId(tabId)
        val popup = PopupMenu(context, anchor)
        if (groupId != null) {
            popup.menu.add(0, MENU_RENAME_GROUP, 0, R.string.drawer_tab_rename_group)
            popup.menu.add(0, MENU_MANAGE_GROUP_APPS, 1, R.string.drawer_tab_manage_apps)
            popup.menu.add(0, MENU_DELETE_GROUP, 2, R.string.drawer_tab_delete_group)
            popup.menu.add(0, MENU_NEW_GROUP, 3, R.string.drawer_tab_new_group)
            popup.menu.add(0, MENU_MANAGE_GROUPS, 4, R.string.drawer_tab_manage_groups)
        } else {
            popup.menu.add(0, MENU_NEW_GROUP, 0, R.string.drawer_tab_new_group)
            popup.menu.add(0, MENU_MANAGE_GROUPS, 1, R.string.drawer_tab_manage_groups)
        }
        popup.menu.add(0, MENU_SELECT, 10, R.string.drawer_select_title)
        popup.menu.add(
            0,
            MENU_REVEAL,
            11,
            if (HiddenReveal.active()) R.string.drawer_reveal_hide else R.string.drawer_reveal_show,
        )
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_NEW_GROUP -> {
                    showGroupNameDialog(context, groupId = null, list)
                    true
                }

                MENU_RENAME_GROUP -> {
                    if (groupId != null) showGroupNameDialog(context, groupId, list)
                    true
                }

                MENU_MANAGE_GROUP_APPS -> {
                    if (groupId != null) openGroupApps(context, groupId)
                    true
                }

                MENU_DELETE_GROUP -> {
                    if (groupId != null) showDeleteGroupDialog(context, groupId, list)
                    true
                }

                MENU_MANAGE_GROUPS -> {
                    openManageGroups(context)
                    true
                }

                MENU_SELECT -> {
                    DrawerSelect.show(context, list)
                    true
                }

                MENU_REVEAL -> {
                    if (HiddenReveal.active()) {
                        HiddenReveal.end()
                    } else {
                        context.startActivity(
                            Intent(context, AppUnlockActivity::class.java)
                                .putExtra(
                                    AppUnlockActivity.EXTRA_TARGET_INTENT,
                                    Intent(HiddenReveal.ACTION_REVEAL_HIDDEN),
                                ),
                        )
                    }
                    true
                }

                else -> false
            }
        }
        popup.show()
    }

    private fun showGroupNameDialog(
        context: Context,
        groupId: Int?,
        list: LawnchairAlphabeticalAppsList<*>,
    ) {
        val isNew = groupId == null
        val density = context.resources.displayMetrics.density
        val editText = EditText(context).apply {
            if (!isNew) {
                setText(list.groupTitle(groupId!!) ?: "")
                selectAll()
            }
            hint = context.getString(R.string.drawer_tab_group_name)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine()
        }
        val container = FrameLayout(context).apply {
            val horizontalPad = (24f * density).toInt()
            setPadding(horizontalPad, (8f * density).toInt(), horizontalPad, 0)
            addView(
                editText,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        AlertDialog.Builder(context)
            .setTitle(
                if (isNew) {
                    R.string.drawer_tab_new_group
                } else {
                    R.string.drawer_tab_rename_group
                },
            )
            .setView(container)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val title = editText.text.toString().trim()
                if (title.isEmpty()) return@setPositiveButton
                saveGroup(context, groupId, title)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showDeleteGroupDialog(
        context: Context,
        groupId: Int,
        list: LawnchairAlphabeticalAppsList<*>,
    ) {
        val title = list.groupTitle(groupId) ?: return
        AlertDialog.Builder(context)
            .setTitle(R.string.drawer_tab_delete_group)
            .setMessage(context.getString(R.string.drawer_tab_delete_confirm, title))
            .setPositiveButton(R.string.delete_label) { _, _ ->
                val launcher = context.launcher
                launcher.lifecycleScope.launch {
                    FolderService.INSTANCE.get(launcher.application).deleteFolderInfo(groupId)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun saveGroup(context: Context, groupId: Int?, title: String) {
        val launcher = context.launcher
        launcher.lifecycleScope.launch {
            val service = FolderService.INSTANCE.get(launcher.application)
            if (groupId == null) {
                service.saveFolderInfo(title)
            } else {
                service.renameFolderInfo(groupId, title)
            }
        }
    }

    private fun openManageGroups(context: Context) {
        context.startActivity(PreferenceActivity.createIntent(context, AppDrawerFolder))
    }

    private fun openGroupApps(context: Context, groupId: Int) {
        context.startActivity(
            PreferenceActivity.createIntent(context, AppDrawerAppListToFolder(groupId)),
        )
    }
}
