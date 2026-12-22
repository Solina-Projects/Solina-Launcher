package app.lawnchair.ui.popup

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.AppGlobals
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.SuspendDialogInfo
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.net.Uri
import android.os.RemoteException
import android.os.UserHandle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.lawnchair.SolinaLauncher
import app.lawnchair.override.CustomizeAppDialog
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.AppDrawerAppListToFolder
import app.lawnchair.views.ComposeBottomSheet
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.CellLayout
import com.android.launcher3.ItemResizeFrame
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP
import com.android.launcher3.LauncherSettings.Favorites.ITEM_TYPE_APPLICATION
import com.android.launcher3.LauncherSettings.Favorites.ITEM_TYPE_DEEP_SHORTCUT
import com.android.launcher3.LauncherSettings.Favorites.ITEM_TYPE_TASK
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.icons.LauncherIcons
import com.android.launcher3.logging.StatsLogManager
import com.android.launcher3.model.data.AppInfo as ModelAppInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.popup.SystemShortcut
import com.android.launcher3.util.ApplicationInfoWrapper
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.PackageManagerHelper
import com.android.launcher3.views.ActivityContext
import com.android.launcher3.views.OptionsPopupView
import java.net.URISyntaxException

class LawnchairShortcut {

    companion object {

        fun showAppDrawerFolderPopup(
            launcher: SolinaLauncher,
            folderIcon: FolderIcon,
        ): Boolean {
            val folderId = folderIcon.mInfo.id
            if (folderId == ItemInfo.NO_ID) return false

            val bounds = Rect()
            launcher.dragLayer.getDescendantRectRelativeToSelf(folderIcon, bounds)
            // Unlike regular app, folder does not have any code that would allow it to be showing
            // any popup we have to create our own.
            //
            // In the future we should perhaps move this entire code to a dedicated file like
            // LawnchairFolderShortcut.kt
            return OptionsPopupView.show<SolinaLauncher>(
                launcher,
                RectF(bounds),
                listOf(
                    OptionsPopupView.OptionItem(
                        launcher,
                        R.string.edit_folder,
                        R.drawable.ic_edit,
                        StatsLogManager.LauncherEvent.IGNORE,
                    ) {
                        launcher.startActivity(
                            PreferenceActivity.createIntent(
                                launcher,
                                AppDrawerAppListToFolder(folderId),
                            ),
                        )
                        true
                    },
                ),
                true,
            ) != null
        }

        val CUSTOMIZE =
            SystemShortcut.Factory { activity: SolinaLauncher, itemInfo, originalView ->
                val prefs2 = PreferenceManager2.getInstance(activity)
                if (prefs2.lockHomeScreen.firstCached()) {
                    null
                } else {
                    getAppInfo(activity, itemInfo)?.let { Customize(activity, it, itemInfo, originalView) }
                }
            }

        private fun getAppInfo(launcher: SolinaLauncher, itemInfo: ItemInfo): ModelAppInfo? {
            if (itemInfo is ModelAppInfo) return itemInfo
            if (itemInfo.itemType != ITEM_TYPE_APPLICATION) return null
            val key = ComponentKey(itemInfo.targetComponent, itemInfo.user)
            return launcher.appsView.appsStore.getApp(key)
        }

        // Multi-select (POCO borrow): enter edit mode with this desktop item selected.
        // Desktop items only in phase 1; hidden when the home screen is locked, the
        // feature is off, or the entry point is set to edit mode only.
        val SELECT =
            SystemShortcut.Factory { activity: SolinaLauncher, itemInfo, originalView ->
                val prefs = PreferenceManager.getInstance(activity)
                val prefs2 = PreferenceManager2.getInstance(activity)
                val entry = prefs.multiSelectEntryPoint.get()
                if (prefs.homeClassic.get() ||
                    !prefs.multiSelectEnabled.get() ||
                    (entry != "both" && entry != "popup") ||
                    prefs2.lockHomeScreen.firstCached() ||
                    itemInfo.container != CONTAINER_DESKTOP ||
                    (
                        itemInfo.itemType != ITEM_TYPE_APPLICATION &&
                            itemInfo.itemType != ITEM_TYPE_DEEP_SHORTCUT
                        )
                ) {
                    null
                } else {
                    Select(activity, itemInfo, originalView)
                }
            }

        // Super icon (POCO borrow): resize a single desktop app to 2x1 / 1x2 / 2x2.
        // Desktop apps/deep shortcuts only; hidden when locked or the feature is
        // off, except that an already-enlarged icon keeps the entry so it can be
        // shrunk back to 1x1.
        val ICON_SIZE =
            SystemShortcut.Factory { activity: SolinaLauncher, itemInfo, originalView ->
                val prefs = PreferenceManager.getInstance(activity)
                val prefs2 = PreferenceManager2.getInstance(activity)
                val enlarged = itemInfo.spanX > 1 || itemInfo.spanY > 1
                if (((!prefs.superIconEnabled.get() || prefs.homeClassic.get()) && !enlarged) ||
                    prefs2.lockHomeScreen.firstCached() ||
                    itemInfo.container != CONTAINER_DESKTOP ||
                    (
                        itemInfo.itemType != ITEM_TYPE_APPLICATION &&
                            itemInfo.itemType != ITEM_TYPE_DEEP_SHORTCUT
                        )
                ) {
                    null
                } else {
                    IconSize(activity, itemInfo, originalView)
                }
            }

        val UNINSTALL =
            SystemShortcut.Factory { activity: ActivityContext, itemInfo: ItemInfo, view: View ->
                val prefs2 = PreferenceManager2.INSTANCE.get(activity.asContext())
                if (prefs2.lockHomeScreen.firstCached()) {
                    return@Factory null
                }
                if (itemInfo.targetComponent == null) {
                    return@Factory null
                }
                if (ApplicationInfoWrapper(
                        activity.asContext(),
                        itemInfo.targetComponent!!.packageName,
                        itemInfo.user,
                    ).isSystem()
                ) {
                    return@Factory null
                }
                UnInstall(activity, itemInfo, view)
            }

        private val SUPPORTED_STORES = setOf(
            "com.android.vending",
            "com.aurora.store",
            "org.fdroid.fdroid",
            "org.gdroid.gdroid",
            "com.looker.droidify",
            "com.github.librecaptcha.apps.fdroidclient",
        )

        private const val SUSPEND_APPS_PERMISSION = "android.permission.SUSPEND_APPS"
        private const val INTERACT_ACROSS_USERS_FULL_PERMISSION = "android.permission.INTERACT_ACROSS_USERS_FULL"

        val OPEN_IN_STORE =
            SystemShortcut.Factory { activity: ActivityContext, itemInfo: ItemInfo, originalView: View ->
                if (itemInfo.itemType != ITEM_TYPE_APPLICATION) return@Factory null
                val packageName = itemInfo.targetComponent?.packageName ?: return@Factory null
                val context = activity.asContext()
                val installer = PackageManagerHelper.INSTANCE.get(context)
                    .getAppInstallerPackage(packageName) ?: return@Factory null
                if (installer !in SUPPORTED_STORES) return@Factory null
                OpenInStore(activity, itemInfo, originalView, packageName, installer)
            }

        val PAUSE_APPS = SystemShortcut.Factory { activity: SolinaLauncher, itemInfo: ItemInfo, originalView: View ->
            val context = activity.asContext()
            if (context.checkCallingOrSelfPermission(SUSPEND_APPS_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
                return@Factory null
            }
            // Work profile app can lose its Pause Apps shortcut.
            if (itemInfo.user.identifier != context.userId &&
                (
                    !Utilities.ATLEAST_U || context.checkCallingOrSelfPermission(INTERACT_ACROSS_USERS_FULL_PERMISSION)
                        != PackageManager.PERMISSION_GRANTED
                    )
            ) {
                return@Factory null
            }
            val targetCmp = itemInfo.targetComponent
            val packageName = targetCmp?.packageName ?: return@Factory null

            val unsuspendableApps = try {
                AppGlobals.getPackageManager().getUnsuspendablePackagesForUser(
                    arrayOf(packageName),
                    itemInfo.user.identifier,
                )
            } catch (e: RemoteException) {
                Log.e("LawnchairShortcut", "Fail to query suspension authority for $packageName", e)
                return@Factory null
            }
            if (packageName in unsuspendableApps) {
                return@Factory null
            }

            if (ApplicationInfoWrapper(
                    context,
                    packageName,
                    itemInfo.user,
                ).isSuspended()
            ) {
                return@Factory null
            }

            PauseApps(activity, itemInfo, originalView)
        }
    }

    class Customize(
        private val launcher: SolinaLauncher,
        private val appInfo: ModelAppInfo,
        itemInfo: ItemInfo,
        originalView: View,
    ) : SystemShortcut<SolinaLauncher>(R.drawable.ic_edit, R.string.action_customize, launcher, itemInfo, originalView) {

        override fun onClick(v: View) {
            val outObj = Array<Any?>(1) { null }
            var icon = Utilities.loadFullDrawableWithoutTheme(launcher, appInfo, 0, 0, outObj)
            if (mItemInfo.screenId != NO_ID && Utilities.ATLEAST_T) {
                val adaptiveIcon = icon as? AdaptiveIconDrawable
                    ?: LauncherIcons.obtain(launcher).use { it.wrapToAdaptiveIcon(icon) }
                if (adaptiveIcon != null) {
                    val themeController = ThemeManager.INSTANCE.get(launcher).themeController
                    themeController?.createThemedAdaptiveIcon(
                        launcher,
                        adaptiveIcon,
                        appInfo.bitmap,
                    )?.let {
                        icon = it
                    }
                }
            }
            val launcherActivityInfo = outObj[0] as LauncherActivityInfo?
            if (launcherActivityInfo != null) {
                val defaultTitle = launcherActivityInfo.label.toString()

                AbstractFloatingView.closeAllOpenViews(launcher)
                ComposeBottomSheet.show(
                    context = launcher,
                    contentPaddings = PaddingValues(bottom = 64.dp),
                ) {
                    CustomizeAppDialog(
                        icon = icon,
                        defaultTitle = defaultTitle,
                        componentKey = appInfo.toComponentKey(),
                    ) { close(true) }
                }
            } else {
                Toast.makeText(launcher, R.string.activity_not_found, Toast.LENGTH_SHORT).show()
                AbstractFloatingView.closeAllOpenViews(launcher)
            }
        }
    }

    class Select(
        private val launcher: SolinaLauncher,
        itemInfo: ItemInfo,
        originalView: View,
    ) : SystemShortcut<SolinaLauncher>(
        R.drawable.ic_tick,
        R.string.multi_select_select,
        launcher,
        itemInfo,
        originalView,
    ) {
        override fun onClick(v: View) {
            AbstractFloatingView.closeAllOpenViews(launcher)
            launcher.multiSelectController?.enterWithItem(mItemInfo)
        }
    }

    class IconSize(
        private val launcher: SolinaLauncher,
        itemInfo: ItemInfo,
        originalView: View,
    ) : SystemShortcut<SolinaLauncher>(
        R.drawable.ic_aspect_ratio,
        R.string.super_icon_icon_size,
        launcher,
        itemInfo,
        originalView,
    ) {
        override fun onClick(v: View) {
            AbstractFloatingView.closeAllOpenViews(launcher)
            showSizeMenu()
        }

        private fun cellLayout(): CellLayout? {
            val parent = mOriginalView.parent
            return (parent?.parent as? CellLayout)
        }

        private fun showSizeMenu() {
            val prefs = PreferenceManager.getInstance(launcher)
            val allowSquare = prefs.superIconMaxSize.get() == "2x2" ||
                (mItemInfo.spanX == 2 && mItemInfo.spanY == 2)
            val sizes = mutableListOf(
                Triple(1, 1, R.string.folder_size_regular),
                Triple(2, 1, R.string.folder_size_wide),
                Triple(1, 2, R.string.folder_size_tall),
            )
            if (allowSquare) {
                sizes.add(Triple(2, 2, R.string.folder_size_enlarged))
            }
            val items = sizes.map { (spanX, spanY, labelRes) ->
                val current = mItemInfo.spanX == spanX && mItemInfo.spanY == spanY
                val label = (if (current) "\u2713 " else "") + launcher.getString(labelRes)
                OptionsPopupView.OptionItem(
                    label,
                    ContextCompat.getDrawable(launcher, R.drawable.ic_aspect_ratio),
                    StatsLogManager.LauncherEvent.IGNORE,
                ) {
                    resizeIcon(spanX, spanY)
                    true
                }
            }.toMutableList()
            if (prefs.superIconEnabled.get() && prefs.folderCornerResizeEnabled.get()) {
                items.add(
                    OptionsPopupView.OptionItem(
                        launcher.getString(R.string.folder_resize_by_dragging),
                        ContextCompat.getDrawable(launcher, R.drawable.ic_aspect_ratio),
                        StatsLogManager.LauncherEvent.IGNORE,
                    ) {
                        // Post so the popup finishes closing before the frame opens.
                        mOriginalView.post { startCornerResize() }
                        true
                    },
                )
            }
            val bounds = Rect()
            launcher.dragLayer.getDescendantRectRelativeToSelf(mOriginalView, bounds)
            OptionsPopupView.show<SolinaLauncher>(
                launcher,
                RectF(bounds),
                items,
                true,
            )
        }

        /** Applies a new span, reordering neighbours; toasts when there is no room. */
        private fun resizeIcon(spanX: Int, spanY: Int) {
            if (mItemInfo.spanX == spanX && mItemInfo.spanY == spanY) {
                return
            }
            val layout = cellLayout()
            if (layout == null || !layout.resizeItemInPlace(mOriginalView, spanX, spanY)) {
                Toast.makeText(launcher, R.string.super_icon_no_space, Toast.LENGTH_SHORT)
                    .show()
                return
            }
            // resizeItemInPlace persisted span/cell via ModelWriter; mirror the span
            // immediately so rendering updates before the model thread runs.
            mItemInfo.spanX = spanX
            mItemInfo.spanY = spanY
            (mOriginalView as? BubbleTextView)?.applySuperIconSizing()
            mOriginalView.requestLayout()
        }

        private fun startCornerResize() {
            val layout = cellLayout() ?: return
            val prefs = PreferenceManager.getInstance(launcher)
            val maxArea = if (prefs.superIconMaxSize.get() == "2x2") 4 else 2
            ItemResizeFrame.show(
                launcher,
                mOriginalView,
                layout,
                mItemInfo,
                1,
                1,
                2,
                2,
                maxArea,
            ) { spanX, spanY, changed ->
                if (changed) {
                    // The frame already persisted and mirrored span/cell.
                    mItemInfo.spanX = spanX
                    mItemInfo.spanY = spanY
                    (mOriginalView as? BubbleTextView)?.applySuperIconSizing()
                    mOriginalView.requestLayout()
                }
            }
        }
    }

    class PauseApps(
        target: SolinaLauncher,
        itemInfo: ItemInfo,
        originalView: View,
    ) : SystemShortcut<SolinaLauncher>(
        R.drawable.ic_hourglass_top,
        R.string.paused_apps_drop_target_label,
        target,
        itemInfo,
        originalView,
    ) {
        @SuppressLint("NewApi")
        override fun onClick(view: View) {
            val context = view.context
            val packageName = mItemInfo.targetComponent?.packageName ?: return
            val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return
            val appInfo = launcherApps.getApplicationInfo(packageName, 0, mItemInfo.user)
            val appLabel = context.packageManager.getApplicationLabel(appInfo)
            AlertDialog.Builder(context)
                .setIcon(R.drawable.ic_hourglass_top)
                .setTitle(context.getString(R.string.pause_apps_dialog_title, appLabel))
                .setMessage(context.getString(R.string.pause_apps_dialog_message, appLabel))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.pause) { _, _ ->
                    try {
                        AppGlobals.getPackageManager().setPackagesSuspendedAsUser(
                            arrayOf(mItemInfo.targetComponent?.packageName ?: ""),
                            true, null, null,
                            SuspendDialogInfo.Builder()
                                .setIcon(R.drawable.ic_hourglass_top)
                                .setTitle(R.string.paused_apps_dialog_title)
                                .setMessage(R.string.paused_apps_dialog_message)
                                .setNeutralButtonAction(SuspendDialogInfo.BUTTON_ACTION_UNSUSPEND)
                                .build(),
                            0,
                            context.opPackageName,
                            context.userId,
                            mItemInfo.user.identifier,
                        )
                    } catch (e: Throwable) {
                        Log.e("LawnchairShortcut", "Failed to pause app", e)
                    }
                }
                .show()
            AbstractFloatingView.closeAllOpenViews(mTarget)
        }
    }

    class UnInstall(private var target: ActivityContext?, private var itemInfo: ItemInfo?, originalView: View?) :
        SystemShortcut<ActivityContext>(
            R.drawable.ic_uninstall_no_shadow,
            R.string.uninstall_drop_target_label,
            target,
            itemInfo,
            originalView,
        ) {

        /**
         * @return the component name that should be uninstalled or null.
         */
        private fun getUninstallTarget(item: ItemInfo?, context: Context): ComponentName? {
            var intent: Intent? = null
            var user: UserHandle? = null
            if (item != null &&
                (item.itemType == ITEM_TYPE_APPLICATION || item.itemType == ITEM_TYPE_TASK)
            ) {
                intent = item.intent
                user = item.user
            }
            if (intent != null) {
                val info: LauncherActivityInfo? =
                    context.getSystemService(LauncherApps::class.java)
                        ?.resolveActivity(intent, user)
                if (info != null && (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0) {
                    return info.componentName
                }
            }
            return null
        }

        override fun onClick(view: View) {
            val cn = getUninstallTarget(itemInfo, view.context)
            if (cn == null) {
                // System applications cannot be installed. For now, show a toast explaining that.
                // We may give them the option of disabling apps this way.
                Toast.makeText(
                    view.context,
                    R.string.uninstall_system_app_text,
                    Toast.LENGTH_SHORT,
                ).show()
                return
            }
            try {
                val intent = Intent.parseUri(
                    view.context.getString(R.string.delete_package_intent),
                    0,
                )
                    .setData(
                        Uri.fromParts(
                            "package",
                            itemInfo?.targetComponent?.packageName,
                            itemInfo?.targetComponent?.className,
                        ),
                    )
                    .putExtra(Intent.EXTRA_USER, itemInfo?.user)
                target?.startActivitySafely(view, intent, itemInfo)
                AbstractFloatingView.closeAllOpenViews(target)
            } catch (e: URISyntaxException) {
                // Do nothing.
            }
        }
    }

    class OpenInStore(
        target: ActivityContext,
        itemInfo: ItemInfo,
        originalView: View,
        private val packageName: String,
        private val installerPackage: String,
    ) : SystemShortcut<ActivityContext>(
        R.drawable.ic_open_in_store,
        R.string.open_in_store_drop_target_label,
        target,
        itemInfo,
        originalView,
    ) {
        override fun onClick(v: View) {
            dismissTaskMenuView()
            val intent = buildIntent() ?: return
            mTarget.startActivitySafely(v, intent, mItemInfo)
        }

        private fun buildIntent(): Intent? {
            val uri = when (installerPackage) {
                "com.android.vending",
                "org.gdroid.gdroid",
                "com.aurora.store",
                -> "market://details?id=$packageName"

                "org.fdroid.fdroid" -> "https://f-droid.org/packages/$packageName/"

                "com.github.librecaptcha.apps.fdroidclient",
                "com.looker.droidify",
                -> "droidify://details?id=$packageName"

                else -> return null
            }
            return Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(installerPackage)
        }
    }
}
