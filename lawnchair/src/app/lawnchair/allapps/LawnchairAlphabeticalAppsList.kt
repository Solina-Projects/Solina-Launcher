package app.lawnchair.allapps

import android.content.Context
import android.util.Log
import android.view.View
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import app.lawnchair.data.folder.FolderEntry
import app.lawnchair.data.folder.service.FolderService
import app.lawnchair.launcher
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.security.AppUsageStore
import app.lawnchair.security.HiddenReveal
import app.lawnchair.util.categorizeAppsWithSystemAndGoogle
import com.android.launcher3.InvariantDeviceProfile.OnIDPChangeListener
import com.android.launcher3.R
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.AlphabeticalAppsList
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.PrivateProfileManager
import com.android.launcher3.allapps.WorkProfileManager
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.views.ActivityContext
import com.patrykmichalik.opto.core.onEach as onEachPreference
import java.util.Locale
import java.util.function.Predicate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen

@Suppress("SYNTHETIC_PROPERTY_WITHOUT_JAVA_ORIGIN")
class LawnchairAlphabeticalAppsList<T>(
    private val context: T,
    private val appsStore: AllAppsStore<T>,
    workProfileManager: WorkProfileManager?,
    privateProfileManager: PrivateProfileManager?,
) : AlphabeticalAppsList<T>(context, appsStore, workProfileManager, privateProfileManager),
    OnIDPChangeListener,
    DefaultLifecycleObserver
    where T : Context, T : ActivityContext {

    private var hiddenApps: Set<String> = emptySet()
    private val prefs2 = PreferenceManager2.getInstance(context)
    private val prefs = PreferenceManager.getInstance(context)

    private val folderList = mutableListOf<FolderEntry>()

    // Component keys are stable across AppInfo instances and avoid duplicate folder membership.
    private val folderedAppKeys = mutableSetOf<String>()

    private val categoryBar by lazy { AllAppsCategoryBar(context) }
    private var selectedTabId: String = if (prefs.drawerRememberTab.get()) {
        prefs.drawerLastTab.get().ifEmpty { SolinaDrawerTabs.TAB_ALL }
            .takeIf { it != SolinaDrawerTabs.TAB_WORK } ?: SolinaDrawerTabs.TAB_ALL
    } else {
        SolinaDrawerTabs.TAB_ALL
    }
    private var currentTabIds: List<String> = listOf(SolinaDrawerTabs.TAB_ALL)

    init {
        context.launcher.deviceProfile.inv.addOnChangeListener(this)
        (context as? LifecycleOwner)?.lifecycle?.addObserver(this)
        try {
            prefs2.hiddenApps.onEachPreference(launchIn = context.launcher.lifecycleScope) {
                hiddenApps = it
                onAppsUpdated()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize hidden apps", t)
        }
        observeFolders()
        HiddenReveal.onChanged = Runnable { onAppsUpdated() }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        context.launcher.deviceProfile.inv.removeOnChangeListener(this)
        HiddenReveal.onChanged = null
    }

    /**
     * Observe the StateFlow for the lifetime of the launcher instead of taking a one-time
     * LiveData snapshot. Folder edits, reordering and deletions are then reflected immediately.
     */
    private fun observeFolders() {
        FolderService.INSTANCE.get(context.launcher.application).getFoldersFlow()
            .retryWhen { cause, attempt ->
                Log.e(TAG, "Failed to observe App Drawer folders; retrying", cause)
                delay(minOf(30_000L, 1_000L * (1L shl attempt.coerceAtMost(5).toInt())))
                true
            }
            .onEach { folders ->
                folderList.clear()
                folderList.addAll(
                    folders.orEmpty().sortedWith(
                        compareBy<FolderEntry> { it.rank }
                            .thenBy { it.title.lowercase(Locale.ROOT) }
                            .thenBy { it.id },
                    ),
                )
                updateAdapterItems()
            }.launchIn(context.launcher.lifecycleScope)
    }

    override fun updateItemFilter(itemFilter: Predicate<ItemInfo>?) {
        mItemFilter = Predicate { info ->
            require(info is AppInfo) { "`info` must be an instance of `AppInfo`." }
            val componentKey = info.toComponentKey().toString()
            (itemFilter?.test(info) != false) && (componentKey !in hiddenApps || HiddenReveal.active())
        }
        onAppsUpdated()
    }

    override fun addAppsWithSections(appList: List<AppInfo?>?, startPosition: Int): Int {
        if (appList.isNullOrEmpty()) return startPosition
        val drawerListDefault = prefs.isDrawerClassicLayout()
        val showCategoryBar = prefs.isDrawerCategoryBarEnabled()
        val caddyDisplayMode = prefs.drawerCaddyDisplayMode.get()
        val tabsEnabled = prefs.isDrawerTabsEnabled()
        val hasWorkTab = try {
            context.launcher.appsView.shouldShowTabs()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read work-profile tab state", e)
            false
        }
        folderedAppKeys.clear()
        var position = startPosition

        // Keep work and private profiles on the platform implementation. Folder records belong
        // to the personal profile and must never leak across profile boundaries.
        if (isWorkOrPrivateSpace(appList)) return super.addAppsWithSections(appList, position)

        val validApps = appList.filterNotNull()
        // Categorizing asks PackageManager about every app, so only do it when a branch below
        // actually needs the categories.
        val categorizedApps by lazy { categorizeAppsWithSystemAndGoogle(validApps, context) }

        // Resolves one drawer folder to the apps it contains, skipping hidden apps
        // and apps already claimed by an earlier folder (first folder wins).
        fun resolveFolderApps(
            folderEntry: FolderEntry,
            claimedKeys: Set<String>,
        ): List<AppInfo> {
            return folderEntry.itemComponentKeys
                .asSequence()
                .filterNot { (it in hiddenApps && !HiddenReveal.active()) || it in claimedKeys }
                .distinct()
                .mapNotNull { keyString ->
                    val componentKey = ComponentKey.fromString(keyString)
                        ?: return@mapNotNull null
                    appsStore.getApp(componentKey) as? AppInfo
                }
                .distinctBy { it.toComponentKey().toString() }
                .toList()
        }

        // Resolve custom/smart folders if any exist
        val resolvedFolderEntries = mutableListOf<Pair<FolderEntry, List<AppInfo>>>()
        val assignedFolderAppKeys = mutableSetOf<String>()
        folderList.forEach { folderEntry ->
            if (folderEntry.hide) return@forEach
            val resolvedApps = resolveFolderApps(folderEntry, assignedFolderAppKeys)
            if (resolvedApps.size > 1) {
                resolvedFolderEntries.add(folderEntry to resolvedApps)
                resolvedApps.forEach { app ->
                    val key = app.toComponentKey().toString()
                    assignedFolderAppKeys.add(key)
                    if (prefs.folderApps.get()) folderedAppKeys.add(key)
                }
            }
        }

        // Tabs show every visible group — even a 1-app or empty one — while the folder
        // rendering below only folds groups of 2+ apps into a folder icon.
        val tabGroupEntries = mutableListOf<Pair<FolderEntry, List<AppInfo>>>()
        // A tab lists every app of its group, so one app can belong to several groups.
        folderList.forEach { folderEntry ->
            if (folderEntry.hide) return@forEach
            tabGroupEntries.add(folderEntry to resolveFolderApps(folderEntry, emptySet()))
        }

        val categoryLookup = linkedMapOf<String, Pair<String, List<AppInfo>>>()
        val chips = mutableListOf<DrawerCategoryChip>()
        chips.add(
            DrawerCategoryChip(
                id = AllAppsCategoryBar.CATEGORY_ALL,
                title = context.getString(R.string.all_apps_category_all),
                count = validApps.size,
            ),
        )

        if (tabsEnabled) {
            // Drawer tabs: All + user groups + smart categories + Work.
            tabGroupEntries.forEach { (entry, apps) ->
                val chipId = SolinaDrawerTabs.groupTabId(entry.id)
                val displayTitle = AllAppsCardStyler.localizeCategoryTitle(context, entry.title)
                categoryLookup[chipId] = displayTitle to apps
                chips.add(
                    DrawerCategoryChip(
                        id = chipId,
                        title = displayTitle,
                        count = apps.size,
                    ),
                )
            }
            if (prefs.drawerUnusedTab.get()) {
                val unused = unusedApps(validApps)
                if (unused.isNotEmpty()) {
                    val title = context.getString(R.string.drawer_tab_unused)
                    categoryLookup[TAB_UNUSED] = title to unused
                    chips.add(DrawerCategoryChip(id = TAB_UNUSED, title = title, count = unused.size))
                }
            }
            if (prefs.drawerNewTab.get()) {
                val newApps = recentlyInstalled(validApps)
                if (newApps.isNotEmpty()) {
                    val title = context.getString(R.string.drawer_tab_new)
                    categoryLookup[TAB_NEW] = title to newApps
                    chips.add(DrawerCategoryChip(id = TAB_NEW, title = title, count = newApps.size))
                }
            }
            categorizedApps.forEach { (category, apps) ->
                if (apps.isNotEmpty()) {
                    val chipId = "cat:$category"
                    val displayTitle = AllAppsCardStyler.localizeCategoryTitle(context, category)
                    categoryLookup[chipId] = displayTitle to apps
                    chips.add(
                        DrawerCategoryChip(
                            id = chipId,
                            title = displayTitle,
                            count = apps.size,
                        ),
                    )
                }
            }
            if (hasWorkTab) {
                chips.add(
                    DrawerCategoryChip(
                        id = SolinaDrawerTabs.TAB_WORK,
                        title = context.getString(R.string.drawer_tab_work),
                        count = 0,
                    ),
                )
            }
        } else if (drawerListDefault && resolvedFolderEntries.isNotEmpty()) {
            resolvedFolderEntries.forEach { (entry, apps) ->
                val chipId = "folder:${entry.id}"
                val displayTitle = AllAppsCardStyler.localizeCategoryTitle(context, entry.title)
                categoryLookup[chipId] = displayTitle to apps
                chips.add(
                    DrawerCategoryChip(
                        id = chipId,
                        title = displayTitle,
                        count = apps.size,
                    ),
                )
            }
        } else {
            categorizedApps.forEach { (category, apps) ->
                if (apps.isNotEmpty()) {
                    val chipId = "cat:$category"
                    val displayTitle = AllAppsCardStyler.localizeCategoryTitle(context, category)
                    categoryLookup[chipId] = displayTitle to apps
                    chips.add(
                        DrawerCategoryChip(
                            id = chipId,
                            title = displayTitle,
                            count = apps.size,
                        ),
                    )
                }
            }
        }

        if (selectedTabId != SolinaDrawerTabs.TAB_ALL &&
            selectedTabId !in chips.map { it.id }
        ) {
            selectedTabId = SolinaDrawerTabs.TAB_ALL
        }
        currentTabIds = chips.map { it.id }

        val showTabBar = if (tabsEnabled) chips.size > 1 else showCategoryBar && chips.size > 1
        if (showTabBar) {
            categoryBar.bindCategories(
                chips = chips,
                selectedId = selectedTabId,
                onSelect = { newTabId -> onTabSelected(newTabId) },
                onLongPress = { tabId ->
                    SolinaDrawerTabs.showTabLongPressMenu(categoryBar, tabId, this)
                },
            )
            mAdapterItems.add(AdapterItem.asCategoryBar(categoryBar))
            position++
        }

        val filteredSelection = if (showTabBar &&
            selectedTabId != SolinaDrawerTabs.TAB_ALL &&
            selectedTabId != SolinaDrawerTabs.TAB_WORK
        ) {
            categoryLookup[selectedTabId]
        } else {
            null
        }

        if (filteredSelection != null) {
            val (sectionTitle, sectionApps) = filteredSelection
            val headerTitle = if (sectionApps.isEmpty()) {
                context.getString(R.string.drawer_tab_empty_hint, sectionTitle)
            } else {
                sectionTitle
            }
            mAdapterItems.add(AdapterItem.asCategoryHeader(headerTitle, sectionApps.size))
            position++
            return super.addAppsWithSections(sectionApps, position)
        }

        if (!drawerListDefault) {
            if (caddyDisplayMode == "expanded_sections") {
                categorizedApps.forEach { (category, apps) ->
                    if (apps.isNotEmpty()) {
                        val displayTitle = AllAppsCardStyler.localizeCategoryTitle(context, category)
                        mAdapterItems.add(AdapterItem.asCategoryHeader(displayTitle, apps.size))
                        position++
                        apps.forEach { app ->
                            mAdapterItems.add(AdapterItem.asApp(app))
                            position++
                        }
                    }
                }
            } else {
                categorizedApps.forEach { (category, apps) ->
                    val displayTitle = AllAppsCardStyler.localizeCategoryTitle(context, category)
                    if (apps.size == 1) {
                        mAdapterItems.add(AdapterItem.asApp(apps.first()))
                    } else if (apps.size > 1) {
                        val folderInfo = FolderInfo().apply {
                            title = displayTitle
                            apps.forEach { add(it) }
                        }
                        mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                    }
                    position++
                }
            }
        } else {
            resolvedFolderEntries.forEach { (folderEntry, resolvedApps) ->
                val folderInfo = FolderInfo().apply {
                    id = folderEntry.id
                    title = AllAppsCardStyler.localizeCategoryTitle(context, folderEntry.title)
                    resolvedApps.forEach { add(it) }
                }
                mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                position++
            }

            val remainingApps = validApps.filterNot { app ->
                prefs.folderApps.get() && app.toComponentKey().toString() in folderedAppKeys
            }
            val sortMode = prefs.drawerSortMode.get()
            position = if (sortMode == "newest" || sortMode == "most_used" || sortMode == "color") {
                // Newest first. The letter scroller only makes sense for A-Z order, so these
                // rows are added without letter sections.
                val ordered = if (sortMode == "color") {
                    remainingApps.sortedWith(
                        compareBy<AppInfo> { colorBucket(it.bitmap.color) }
                            .thenBy { colorHue(it.bitmap.color) }
                            .thenBy { it.title.toString().lowercase(Locale.ROOT) },
                    )
                } else if (sortMode == "most_used") {
                    AppUsageStore.ensure(context)
                    remainingApps.sortedWith(
                        compareByDescending<AppInfo> { AppUsageStore.count(it.targetPackage) }
                            .thenBy { it.title.toString().lowercase(Locale.ROOT) },
                    )
                } else {
                    remainingApps.sortedByDescending { rawInstallTime(it.targetPackage) }
                }
                ordered
                    .forEach { app ->
                        mAdapterItems.add(AdapterItem.asApp(app))
                        position++
                    }
                position
            } else {
                super.addAppsWithSections(remainingApps, position)
            }
        }

        return position
    }

    /** Grays/near-black/near-white go last so the colorful icons form a clean rainbow. */
    private fun colorBucket(color: Int): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color, hsv)
        return if (hsv[1] < 0.15f || hsv[2] < 0.15f) 1 else 0
    }

    private fun colorHue(color: Int): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color, hsv)
        return if (colorBucket(color) == 0) hsv[0] else hsv[2]
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) {
        onAppsUpdated()
    }

    /** Switches the selected tab from a chip tap. */
    private fun onTabSelected(newTabId: String) {
        if (selectedTabId == newTabId) return
        if (prefs.drawerRememberTab.get() && newTabId != SolinaDrawerTabs.TAB_WORK) {
            prefs.drawerLastTab.set(newTabId)
        }
        val oldIndex = currentTabIds.indexOf(selectedTabId)
        val newIndex = currentTabIds.indexOf(newTabId)
        val direction = if (oldIndex >= 0 && newIndex >= 0) {
            newIndex.compareTo(oldIndex)
        } else {
            0
        }
        if (newTabId == SolinaDrawerTabs.TAB_WORK) {
            selectedTabId = newTabId
            updateAdapterItems()
            switchDrawerPage(SolinaDrawerTabs.PAGE_WORK)
            return
        }
        val wasOnWorkTab = selectedTabId == SolinaDrawerTabs.TAB_WORK
        selectedTabId = newTabId
        animateTabSwitch(direction)
        updateAdapterItems()
        (categoryBar.parent as? RecyclerView)?.let { rv ->
            rv.post { DrawerLook.staggerChildren(rv, prefs.solimaMotion.get()) }
        }
        if (wasOnWorkTab) {
            switchDrawerPage(SolinaDrawerTabs.PAGE_MAIN)
        }
    }

    /** Moves to the neighbouring tab. Called by [SolinaDrawerTabs] on a horizontal swipe. */
    fun onSwipeTab(rawDirection: Int) {
        if (!prefs.isDrawerTabsEnabled()) return
        if (currentTabIds.size < 2) return
        if (selectedTabId == SolinaDrawerTabs.TAB_WORK) return
        // Swipe left moves to the visually-next tab; in RTL that is the previous index.
        val isRtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val direction = if (isRtl) -rawDirection else rawDirection
        val currentIndex = currentTabIds.indexOf(selectedTabId).coerceAtLeast(0)
        val nextIndex = (currentIndex + direction).coerceIn(0, currentTabIds.lastIndex)
        if (nextIndex == currentIndex) return
        onTabSelected(currentTabIds[nextIndex])
    }

    /** Keeps the tab bar in sync when the drawer pager changes page. */
    fun syncTabWithPage(page: Int) {
        when (page) {
            SolinaDrawerTabs.PAGE_WORK -> {
                selectedTabId = SolinaDrawerTabs.TAB_WORK
            }

            SolinaDrawerTabs.PAGE_MAIN -> {
                if (selectedTabId == SolinaDrawerTabs.TAB_WORK) {
                    selectedTabId = SolinaDrawerTabs.TAB_ALL
                    updateAdapterItems()
                }
            }
        }
    }

    private val installTimes = HashMap<String, Long>()
    private val rawInstallTimes = HashMap<String, Long>()

    private fun rawInstallTime(pkg: String?): Long {
        if (pkg == null) return 0L
        return rawInstallTimes.getOrPut(pkg) {
            try {
                context.packageManager.getPackageInfo(pkg, 0).firstInstallTime
            } catch (e: Exception) {
                0L
            }
        }
    }

    /** Apps installed in the last week (not system apps), newest first. */
    private fun recentlyInstalled(apps: List<AppInfo>): List<AppInfo> {
        val limit = System.currentTimeMillis() - NEW_APP_WINDOW_MS
        val pm = context.packageManager
        return apps.mapNotNull { app ->
            val pkg = app.targetPackage ?: return@mapNotNull null
            val time = installTimes.getOrPut(pkg) {
                try {
                    val info = pm.getPackageInfo(pkg, 0)
                    val isSystem = (info.applicationInfo?.flags ?: 0) and
                        android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0
                    if (isSystem) 0L else info.firstInstallTime
                } catch (e: Exception) {
                    0L
                }
            }
            if (time >= limit) app to time else null
        }.sortedByDescending { it.second }.map { it.first }
    }

    /** Visible personal apps, for the multi-select dialog. */
    fun selectableApps(): List<AppInfo> {
        val me = android.os.Process.myUserHandle()
        return appsStore.apps
            .filter { it.user == me && it.toComponentKey().toString() !in hiddenApps }
            .sortedBy { it.title?.toString()?.lowercase(Locale.ROOT).orEmpty() }
    }

    /** User drawer groups, for "add to group". */
    fun groups(): List<FolderEntry> = folderList.toList()

    /** Rebuilds the list, for example after apps got locked. */
    fun refresh() = onAppsUpdated()

    /** Apps not opened from the launcher for three weeks (shown once counting has run that long). */
    private fun unusedApps(apps: List<AppInfo>): List<AppInfo> {
        AppUsageStore.ensure(context)
        if (AppUsageStore.trackedForMs() < UNUSED_WINDOW_MS) return emptyList()
        val limit = System.currentTimeMillis() - UNUSED_WINDOW_MS
        return apps.filter { app ->
            val pkg = app.targetPackage ?: return@filter false
            AppUsageStore.lastOpened(pkg) < limit && rawInstallTime(pkg) in 1 until limit && !isSystemPackage(pkg)
        }.sortedBy { rawInstallTime(it.targetPackage) }
    }

    private fun isSystemPackage(pkg: String): Boolean = try {
        val info = context.packageManager.getApplicationInfo(pkg, 0)
        info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0
    } catch (e: Exception) {
        true
    }

    /** Title of a drawer group, for the tab long-press dialogs. */
    fun groupTitle(groupId: Int): String? = folderList.firstOrNull { it.id == groupId }?.title

    private fun switchDrawerPage(page: Int) {
        try {
            context.launcher.appsView.switchToTab(page)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to switch drawer page to $page", e)
        }
    }

    private fun animateTabSwitch(direction: Int) {
        if (direction == 0) return
        val recyclerView = categoryBar.parent as? RecyclerView ?: return
        SolinaDrawerTabs.animateTabSwitch(recyclerView, direction, prefs.solimaMotion.get())
    }

    private companion object {
        const val TAB_NEW = "cat:__new__"
        const val TAB_UNUSED = "cat:__unused__"
        const val UNUSED_WINDOW_MS = 21L * 24 * 60 * 60 * 1000
        const val NEW_APP_WINDOW_MS = 7L * 24 * 60 * 60 * 1000
    }
}
