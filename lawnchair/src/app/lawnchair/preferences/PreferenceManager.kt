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

package app.lawnchair.preferences

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.lawnchair.LawnchairApp
import app.lawnchair.SolinaLauncher
import app.lawnchair.font.FontCache
import app.lawnchair.util.getApkVersionComparison
import app.lawnchair.util.isGestureNavContractCompatible
import app.lawnchair.util.isOnePlusStock
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.InvariantDeviceProfile.INDEX_DEFAULT
import com.android.launcher3.LauncherAppState
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.dagger.LauncherAppComponent
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.icons.LauncherIcons
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.DaggerSingletonObject
import com.android.launcher3.util.DisplayController
import com.android.launcher3.util.Executors
import com.android.launcher3.util.SafeCloseable
import com.android.quickstep.RecentsModel
import com.google.android.msdl.data.model.FeedbackLevel
import com.google.android.msdl.domain.MSDLPlayer
import javax.inject.Inject

@LauncherAppSingleton
class PreferenceManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : BasePreferenceManager(context),
    SafeCloseable {
    private val idp get() = InvariantDeviceProfile.INSTANCE.get(context)
    private val dc get() = DisplayController.INSTANCE.get(context)
    private val mRecentsModel get() = RecentsModel.INSTANCE.get(context)
    private val las get() = LauncherAppState.INSTANCE.get(context)
    private val reloadIcons: () -> Unit = {
        mRecentsModel.onThemeChanged()
        Executors.MODEL_EXECUTOR.execute {
            // All of this is like refreshAndReloadLauncher in ModelInitializer
            LauncherIcons.clearPool(context)
            las.iconCache.clearMemoryCache()
            las.iconCache.updateIconParams(idp.fillResIconDpi, idp.iconBitmapSize)
            las.model.forceReload()
        }
    }
    private val reloadGrid: () -> Unit = { idp.onPreferencesChanged(context) }

    private val deviceType = dc.info.deviceType

    private val recreate = {
        SolinaLauncher.instance?.recreateIfNotScheduled()
        Unit
    }

    val iconPackPackage = StringPref("pref_iconPackPackage", "", reloadIcons)
    val themedIconPackPackage = StringPref("pref_themedIconPackPackage", "", reloadIcons)
    val allowRotation = BoolPref("pref_allowRotation", false)
    val wrapAdaptiveIcons = BoolPref("prefs_wrapAdaptive", true)
    val transparentIconBackground = BoolPref("prefs_transparentIconBackground", false)
    val shadowBGIcons = BoolPref("pref_shadowBGIcons", true)
    val addIconToHome = BoolPref("pref_add_icon_to_home", true)

    private val isPhone: Boolean get() = deviceType == InvariantDeviceProfile.TYPE_PHONE
    private val isTablet: Boolean get() = deviceType == InvariantDeviceProfile.TYPE_TABLET
    private val isFoldable: Boolean get() = deviceType == InvariantDeviceProfile.TYPE_MULTI_DISPLAY
    private val isDesktop: Boolean get() = deviceType == InvariantDeviceProfile.TYPE_DESKTOP

    val calculatedGridSpec = when {
        // This grid configuration is perfect for Phone, tested against Pixel 7,
        // alternative dense configuration can be 5x5x7
        isPhone -> LayoutConfig(4, 4, 6)

        // This grid configuration is perfect for Tablet, tested against Pixel Tablet
        isTablet -> LayoutConfig(6, 6, 5)

        // This grid configuration is perfect for Foldable, tested against Pixel 10 Pro Fold
        // Note: Hotseat column is 4 when folded, unfolded uses hotseatColumns + 2 or higher number
        // defined in numExtendedHotseatIcons from device profile
        isFoldable -> LayoutConfig(4, 4, 6, 6)

        // This grid configuration is not tested against actual desktop devices,
        // but tablet configuration works perfectly when displayed via emulator
        isDesktop -> LayoutConfig(6, 6, 5)

        // This grid configuration is the fallback for all devices type, this shouldn't be possible
        else -> LayoutConfig(4, 4, 7)
    }

    val hotseatColumns = IntPref("pref_hotseatColumns", 5, reloadGrid)
    val hotseatColumnsUnfolded = IntPref("pref_hotseatColumnsUnfolded", 4, reloadGrid)
    val hotseatRows = IntPref("pref_hotseatRows", 2, reloadGrid)
    val dockPages = IntPref("pref_dockPages", 1, reloadGrid)
    val workspaceColumns = IntPref("pref_workspaceColumns", 5)
    val workspaceRows = IntPref("pref_workspaceRows", 5)
    val workspaceIncreaseMaxGridSize = BoolPref("pref_workspace_increase_max_grid_size", false)
    val folderRows = IdpIntPref("pref_folderRows", { numFolderRows[INDEX_DEFAULT] }, reloadGrid)

    val coloredBackgroundLightness = FloatPref("pref_coloredBackgroundLightness", 1F)
    val feedProvider = StringPref("pref_feedProvider", "")
    val ignoreFeedWhitelist = BoolPref("pref_ignoreFeedWhitelist", false)
    val launcherTheme = StringPref("pref_launcherTheme", "light")
    val overrideWindowCornerRadius = BoolPref("pref_overrideWindowCornerRadius", false, recreate)
    val windowCornerRadius = IntPref("pref_windowCornerRadius", 80, recreate)
    val autoLaunchRoot = BoolPref("pref_autoLaunchRoot", false)
    val wallpaperScrolling = BoolPref("pref_wallpaperScrolling", true)
    val infiniteScrolling = BoolPref("pref_infiniteScrolling", false)

    /** Home screen behaves like Solina 1.5.5 instead of the current design. */
    val homeClassic = BoolPref("pref_solinaHomeClassic", false, recreate)
    val homeMenuTiles = BoolPref("pref_homeMenuTiles", false)
    val pinchDesktopPreviews = BoolPref("pref_pinchDesktopPreviews", true)
    val dropHaptics = BoolPref("pref_dropHaptics", true)
    val dropSpring = BoolPref("pref_dropSpring", true)
    val enableDebugMenu = BoolPref("pref_enableDebugMenu", false)
    val vibrationFeedbackLevel: IntPref = IntPref(
        "pref_vibrationFeedbackLevel",
        FeedbackLevel.DEFAULT.ordinal,
    ) {
        normalizeVibrationFeedbackLevel()
    }
    val customAppName = object : MutableMapPref<ComponentKey, String>("pref_appNameMap", reloadGrid) {
        override fun flattenKey(key: ComponentKey) = key.toString()
        override fun unflattenKey(key: String) = ComponentKey.fromString(key)!!
        override fun flattenValue(value: String) = value
        override fun unflattenValue(value: String) = value
    }

    val recentActionOrder = StringPref("pref_recentActionOrder", "0,1,2,3,4", recreate)

    private val fontCache = FontCache.INSTANCE.get(context)
    val fontWorkspace = FontPref("pref_workspaceFont", fontCache.uiText, recreate)
    val fontHeading = FontPref("pref_fontHeading", fontCache.uiRegular, recreate)
    val fontHeadingMedium = FontPref("pref_fontHeadingMedium", fontCache.uiMedium, recreate)
    val fontBody = FontPref("pref_fontBody", fontCache.uiText, recreate)
    val fontBodyMedium = FontPref("pref_fontBodyMedium", fontCache.uiTextMedium, recreate)

    // TODO REMOVE
    val deviceSearch = BoolPref("device_search", false, recreate)
    val searchResultShortcuts = BoolPref("pref_searchResultShortcuts", false)
    val searchResultPeople = BoolPref("pref_searchResultPeople", false, recreate)
    val searchResultSms = BoolPref("pref_searchResultSms", false, recreate)
    val searchResultPixelTips = BoolPref("pref_searchResultPixelTips", false)
    val searchResultSettings = BoolPref("pref_searchResultSettings", false)
    val searchResultCalculator = BoolPref("pref_searchResultCalculator", false)

    val searchResultApps = BoolPref("pref_searchResultApps", true, recreate)
    val searchResultFilesToggle = BoolPref("pref_searchResultFiles", false, recreate)
    val searchResultAllFiles = BoolPref("pref_searchResultAllFiles", false, recreate)
    val searchResultAudio = BoolPref("pref_searchResultAudio", false, recreate)
    val searchResultVisualMedia = BoolPref("pref_searchResultVisualMedia", false, recreate)
    val searchResultStartPageSuggestion = BoolPref("pref_searchResultStartPageSuggestion", false, recreate)
    val searchResultSettingsEntry = BoolPref("pref_searchResultSettingsEntry", true, recreate)
    val searchResulRecentSuggestion = BoolPref("pref_searchResultRecentSuggestion", false, recreate)

    val themedIcons = BoolPref("themed_icons", false, reloadIcons)
    val drawerThemedIcons = BoolPref("drawer_themed_icons", false, reloadIcons)

    val hotseatQsbCornerRadius = FloatPref("pref_hotseatQsbCornerRadius", 1F, recreate)
    val hotseatQsbAlpha = IntPref("pref_searchHotseatTranparency", 100, recreate)
    val hotseatQsbStrokeWidth = FloatPref("pref_searchStrokeWidth", 0F, recreate)
    val hotseatBG = BoolPref("pref_hotseatBG", true, recreate)
    val hotseatBGStylePreset = StringPref("pref_hotseatBGStylePreset", "liquid_glass", recreate)
    val hotseatBGGlossySheen = BoolPref("pref_hotseatBGGlossySheen", true, recreate)
    val hotseatBGHorizontalInsetLeft = IntPref("pref_hotseatBGHRinsetLeft", 5, recreate)
    val hotseatBGVerticalInsetTop = IntPref("pref_hotseatBGVRinsetTop", 0, recreate)
    val hotseatBGHorizontalInsetRight = IntPref("pref_hotseatBGHRinsetRight", 5, recreate)
    val hotseatBGVerticalInsetBottom = IntPref("pref_hotseatBGVRinsetBottom", 10, recreate)

    val hotseatBGAlpha = IntPref("pref_hotseatBGTransparency", 82, recreate)

    val enableWallpaperBlur = BoolPref("pref_enableWallpaperBlur", false, recreate)
    val wallpaperBlur = IntPref("pref_wallpaperBlur", 25, recreate)
    val wallpaperBlurFactorThreshold = FloatPref("pref_wallpaperBlurFactor", 3.0F, recreate)

    val folderApps = BoolPref("pref_hideFolderApps", true, reloadGrid)

    val recentsActionScreenshot = BoolPref("pref_recentsActionScreenshot", !isOnePlusStock)
    val recentsActionShare = BoolPref("pref_recentsActionShare", isOnePlusStock)
    val recentsActionLens = BoolPref("pref_recentsActionLens", true)
    val recentsActionClearAll = BoolPref("pref_clearAllAsAction", false)
    val recentsActionLocked = BoolPref("pref_lockedAsAction", false)
    val recentsTranslucentBackground = BoolPref("pref_recentsTranslucentBackground", false, recreate)
    val recentsTranslucentBackgroundAlpha = FloatPref("pref_recentTranslucentBackgroundAlpha", .8f, recreate)

    val hideVersionInfo = BoolPref("pref_hideVersionInfo", false)
    val pseudonymVersion = StringPref("pref_pseudonymVersion", "Bubble Tea")
    val enableGnc = BoolPref("pref_enableGnc", isGestureNavContractCompatible, recreate)
    val hasOpenedSettings = BoolPref("pref_hasOpenedSettings", false)

    val lawnchairMajorVersion = IntPref(
        "pref_lawnchairMajorVersion",
        context.getApkVersionComparison().first[0],
    )

    val forceIconMonochrome = BoolPref("pref_forceIconMonochrome", false)
    val settingsColorfulIcons = BoolPref("pref_settingsColorfulIcons", true)
    val settingsStepperSliders = BoolPref("pref_settingsStepperSliders", true)

    // Solina live previews (Supernova borrow batch 8): one master switch
    // (default on) that shows/hides the live home, drawer and scroll-effect
    // previews inside Settings. Generalizes batch 1's home-only switch.
    val livePreviewsInSettings = BoolPref("pref_livePreviewsInSettings", true)
    val qsbSurfaceStyle = StringPref("pref_qsbSurfaceStyle", "liquid_glass", recreate)
    val qsbShowHintText = BoolPref("pref_qsbShowHintText", false, recreate)
    val qsbEndIconPillBg = BoolPref("pref_qsbEndIconPillBg", false, recreate)
    val smartspaceCardStyle = StringPref("pref_smartspaceCardStyle", "liquid_glass", recreate)
    val smartspaceCardAlpha = IntPref("pref_smartspaceCardAlpha", 80, recreate)
    val smartspaceCardCornerRadius = IntPref("pref_smartspaceCardCornerRadius", 22, recreate)
    val smartspaceDatePillBadge = BoolPref("pref_smartspaceDatePillBadge", false, recreate)
    val smartspaceDateTextSizeScale = IntPref("pref_smartspaceDateTextSizeScale", 100, recreate)

    // Canonical drawer layout (settings cleanup): one key for the two old
    // booleans pref_drawerList (classic vs caddy grouping) and
    // pref_drawerListMode (grid vs row rendering), which were orthogonal
    // dimensions, so all four combinations survive as values:
    // "classic_grid" (default, old defaults), "classic_list", "caddy_grid",
    // "caddy_list". Legacy values are migrated in migrateLegacyDrawerPrefs().
    val drawerLayoutMode = StringPref("pref_drawerLayoutMode", "classic_grid", recreate)

    // Canonical drawer top bar (settings cleanup): one key for the two old
    // booleans pref_drawerTabsEnabled (default on) and
    // pref_drawerShowCategoryBar (default off). The bar had three visible
    // states, kept as values: "tabs" (default; All + groups + Work swipeable
    // tabs, Supernova borrow batch 5), "category" (quick category chips) and
    // "none". When tabs were on the category bar was never shown, so the old
    // tabs+category combination migrates to "tabs" with identical behavior.
    val drawerBarMode = StringPref("pref_drawerBarMode", "tabs", recreate)

    // Last visible drawer bar type ("tabs" or "category"), remembered so
    // the master "show tabs & categories bar" switch can turn the bar off
    // (drawerBarMode = "none") and back on to the type the user last used.
    val drawerBarLastMode = StringPref("pref_drawerBarLastMode", "tabs")
    val drawerCategoryBarStyle = StringPref("pref_drawerCategoryBarStyle", "liquid_glass", recreate)
    val drawerCaddyShowCounts = BoolPref("pref_drawerCaddyShowCounts", true, recreate)
    val drawerCaddyDisplayMode = StringPref("pref_drawerCaddyDisplayMode", "folders", recreate)
    val drawerCaddyCardStyle = StringPref("pref_drawerCaddyCardStyle", "glass_card", recreate)
    val drawerCaddyCardRadius = IntPref("pref_drawerCaddyCardRadius", 20, recreate)
    val drawerApplyCardToApps = BoolPref("pref_drawerApplyCardToApps", true, recreate)
    val drawerOpenAnimationStyle = StringPref("pref_drawerOpenAnimationStyle", "dock_morph", recreate)
    val drawerAnimationSpeedFactor = FloatPref("pref_drawerAnimationSpeedFactor", 1.15f, recreate)
    val drawerOpenSpringBounce = BoolPref("pref_drawerOpenSpringBounce", true, recreate)

    // Drawer redesign: which look preset was applied last ("custom" = hand-tuned), list layout,
    // search bar that hides while scrolling down, soft entrance animations, scroller bubble pop.
    val drawerLookPreset = StringPref("pref_drawerLookPreset", "custom")

    // Manual drawer background opacity (restored 2026-12-27 at Nasser's order;
    // same key as before the glass simplification, so his stored value revives).
    val drawerOpacity = FloatPref("pref_drawerOpacity", 0.7f, recreate)
    val drawerAutoHideSearch = BoolPref("pref_drawerAutoHideSearch", true)
    val drawerEntryAnimations = BoolPref("pref_drawerEntryAnimations", true)
    val drawerScrollerPop = BoolPref("pref_drawerScrollerPop", true)
    val drawerRememberTab = BoolPref("pref_drawerRememberTab", false)
    val drawerNewTab = BoolPref("pref_drawerNewTab", true, recreate)
    val drawerUnusedTab = BoolPref("pref_drawerUnusedTab", false, recreate)
    val searchScope = StringPref("pref_searchScope", "all")
    val drawerSortMode = StringPref("pref_drawerSortMode", "alpha", recreate)
    val drawerLockBadge = BoolPref("pref_drawerLockBadge", true, recreate)
    val cardsPlayerEnabled = BoolPref("pref_cardsPlayerEnabled", false, recreate)
    val cardsPlayerStyle = StringPref("pref_cardsPlayerStyle", "surface", recreate)
    val cardsPlayerProgress = StringPref("pref_cardsPlayerProgress", "wavy", recreate)
    val cardsPlayerArtwork = BoolPref("pref_cardsPlayerArtwork", true, recreate)
    val cardsPlayerCorner = IntPref("pref_cardsPlayerCorner", 28, recreate)
    val drawerLastTab = StringPref("pref_drawerLastTab", "")

    // Solina motion: master switch for the d3motion-inspired animations
    // (icon press spring, folder icon stagger, drawer icon stagger, theme switch).
    val solimaMotion = BoolPref("pref_solimaMotion", true, recreate)

    // Solina folders: a folder can contain another folder (one level of nesting).
    // On by default; turning it off only stops new nesting, existing nested
    // folders keep working. Recreates so folder icons rebind cleanly.
    val solinaFolderNesting = BoolPref("pref_solinaFolderNesting", true, recreate)

    // Solina folders: swiping up on a folder icon opens it, same as a tap.
    // On by default; read live on every touch, so no recreate is needed.
    val solinaFolderSwipeOpen = BoolPref("pref_solinaFolderSwipeOpen", true)

    // Solina badges: each pinned shortcut shows its own notification count
    // (only notifications matching the shortcut's id or person keys).
    // On by default; app badges are unaffected. Recreates so shortcut dots
    // rebind cleanly when the switch is flipped.
    val solimaShortcutBadges = BoolPref("pref_solimaShortcutBadges", true, recreate)

    // Solina Feed: built-in card feed page on the left of the first home page.
    // Off by default (opt-in); enabling recreates the launcher so the overlay
    // manager switches from the Google feed to the in-process Solina feed.
    val solinaFeedEnabled = BoolPref("pref_solinaFeedEnabled", false, recreate)

    // Solina app-open animation style (batch 2): system (stock Launcher3 reveal),
    // circle, adaptive_icon, reveal, slide_up, zoom, blink, slide_left.
    // Default "system" preserves the current behavior.
    val appOpenAnimationStyle = StringPref("pref_appOpenAnimationStyle", "system", recreate)

    // Solina global animation speed (batch 2): "relaxed" (1.0x, default, current timing)
    // or "fast" (0.6x). Read through SolinaMotion.scaleDuration so the factor lives in
    // exactly one place.
    val solinaAnimationSpeed = StringPref("pref_solinaAnimationSpeed", "relaxed", recreate)
    val drawerDockRiseFactor = FloatPref("pref_drawerDockRiseFactor", 0.56f, recreate)
    val drawerCascadeStaggerFactor = FloatPref("pref_drawerCascadeStaggerFactor", 1.0f, recreate)
    val drawerIconScaleBloom = BoolPref("pref_drawerIconScaleBloom", true, recreate)
    val forceEnableRecents = BoolPref("pref_forceEnableRecents", false) {
        LawnchairApp.instance.refreshRecentsState()
        recreate()
    }
    val recentsActionBarStyle = StringPref("pref_recentsActionBarStyle", "liquid_glass", recreate)
    val recentsActionBarRadius = IntPref("pref_recentsActionBarRadius", 24, recreate)
    val searchCardStyle = StringPref("pref_searchCardStyle", "liquid_glass", recreate)
    val searchCardCornerRadius = IntPref("pref_searchCardCornerRadius", 22, recreate)
    val searchCardAlpha = IntPref("pref_searchCardAlpha", 88, recreate)
    val searchResultAnimateIn = BoolPref("pref_searchResultAnimateIn", true, recreate)
    val workspacePageTransition = StringPref("pref_workspacePageTransition", "none", recreate)
    val workspaceTransitionIntensity = FloatPref("pref_workspaceTransitionIntensity", 1.0f, recreate)
    val folderSurfaceStyle = StringPref("pref_folderSurfaceStyle", "liquid_glass", recreate)
    val folderCornerRadiusDp = IntPref("pref_folderCornerRadiusDp", 28, recreate)

    // Large folders (POCO borrow): per-folder 2x2 / 3x3 size chosen from the folder
    // long-press menu. Default on, but existing folders stay 1x1 until resized, so the
    // current layout is untouched.
    val largeFoldersEnabled = BoolPref("pref_largeFoldersEnabled", true, recreate)
    val largeFolderDirectLaunch = BoolPref("pref_largeFolderDirectLaunch", true, recreate)
    val largeFolderPreviewIconSize =
        StringPref("pref_largeFolderPreviewIconSize", "standard", recreate)

    // Corner-drag resize (POCO borrow): long-press menu entry opens a frame whose
    // corners drag the folder to free sizes up to 4 wide x 2 tall. Default on; nothing
    // changes until the menu entry is used. No recreate: read when the menu opens.
    val folderCornerResizeEnabled = BoolPref("pref_folderCornerResizeEnabled", true)
    val folderCornerResizeMaxSpan = IntPref("pref_folderCornerResizeMaxSpan", 4)

    // Multi-select (POCO borrow): tap apps in edit mode to select, then group/move/
    // add to folder/remove. Default on; normal-mode behavior is untouched and edit
    // mode single-item drag still works while nothing is selected.
    val multiSelectEnabled = BoolPref("pref_multiSelectEnabled", true, recreate)
    val multiSelectEntryPoint = StringPref("pref_multiSelectEntryPoint", "both", recreate)
    val multiSelectConfirmRemove = BoolPref("pref_multiSelectConfirmRemove", true, recreate)
    val multiSelectBadgeStyle = StringPref("pref_multiSelectBadgeStyle", "check", recreate)

    // Super icons (POCO borrow): a single desktop app can span 2x1 / 1x2 / 2x2 via
    // the long-press "Icon size" entry. Default on; existing icons stay 1x1 until
    // resized, so the current layout is untouched.
    val superIconEnabled = BoolPref("pref_superIconEnabled", true, recreate)
    val superIconMaxSize = StringPref("pref_superIconMaxSize", "2x2", recreate)
    val superIconShowLabel = BoolPref("pref_superIconShowLabel", true, recreate)

    // Glass folder frame (POCO borrow): liquid-glass frame around the closed-folder
    // preview, with an optional forced light/dark variant (dark = dark folder).
    // Default off so the current closed-folder look is unchanged until enabled.

    // Per-folder color/shape (POCO borrow): long-press a folder to give it its own
    // color, shape or glass frame. Default on; nothing changes until used, and
    // turning it off falls back to the global folder style without erasing values.
    val perFolderCustomizationEnabled =
        BoolPref("pref_perFolderCustomizationEnabled", true, recreate)

    // Expandable folder in place (POCO borrow): a folder whose long-press menu has
    // "Expand in place" on (itemStyle bit 5) opens anchored at its icon over the
    // live home screen, without dimming or scaling it. Default on, but no folder
    // expands until the per-folder toggle is used, so opening is unchanged. No
    // recreate: read when a folder opens and when its menu is built.
    val expandableFolderEnabled = BoolPref("pref_expandableFolderEnabled", true)
    val expandableFolderMaxRows = IntPref("pref_expandableFolderMaxRows", 4)

    val popupSurfaceStyle = StringPref("pref_popupSurfaceStyle", "glass_card", recreate)
    val popupCornerRadiusDp = IntPref("pref_popupCornerRadiusDp", 24, recreate)

    // When true every long-press menu shares the two popup* prefs above (plus shared colors).
    // When false each menu kind below has its own style and radius.
    val popupMenuLinked = BoolPref("pref_popupMenuLinked", true, recreate)
    val popupSharedProfile = PopupProfilePrefs(popupSurfaceStyle, popupCornerRadiusDp)
    val popupProfiles: Map<String, PopupProfilePrefs> = listOf("home_menu", "app_drawer", "app_home", "app_dock")
        .associateWith { id ->
            PopupProfilePrefs(
                StringPref("pref_popupSurfaceStyle_$id", "glass_card", recreate),
                IntPref("pref_popupCornerRadiusDp_$id", 24, recreate),
            )
        }
    val appLockScreenStyle = StringPref("pref_appLockScreenStyle", "glass_modern")
    val appLockAutoBiometric = BoolPref("pref_appLockAutoBiometric", false)
    val liquidGlassEnabled = BoolPref("pref_liquidGlassEnabled", true, recreate)
    val liquidGlassPreset = StringPref("pref_liquidGlassPreset", "lumno", recreate)
    val liquidGlassTintSwatch = StringPref("pref_liquidGlassTintSwatch", "auto_theme", recreate)

    override fun close() {
        TODO("Not yet implemented")
    }

    private fun normalizeVibrationFeedbackLevel() {
        val storedLevel = vibrationFeedbackLevel.get()
        val normalizedLevel = storedLevel.toFeedbackLevel().ordinal
        if (storedLevel != normalizedLevel) {
            vibrationFeedbackLevel.set(normalizedLevel)
        }
        MSDLPlayer.SYSTEM_FEEDBACK_LEVEL = FeedbackLevel.entries[normalizedLevel]
    }

    /** Classic grouping (user folders + remaining apps) vs caddy sections. */
    fun isDrawerClassicLayout() = drawerLayoutMode.get().startsWith("classic")

    /** Row rendering instead of the icon grid. */
    fun isDrawerListLayout() = drawerLayoutMode.get().endsWith("list")

    fun isDrawerTabsEnabled() = drawerBarMode.get() == "tabs"

    fun isDrawerCategoryBarEnabled() = drawerBarMode.get() == "category"

    /** Bar type the master switch restores when turned back on. */
    fun drawerBarLastModeOrDefault(): String = drawerBarLastMode.get().takeIf { it == "tabs" || it == "category" } ?: "tabs"

    /** Sets the bar mode, remembering visible types for the master switch. */
    fun setDrawerBarMode(mode: String) {
        if (mode == "tabs" || mode == "category") {
            drawerBarLastMode.set(mode)
        }
        drawerBarMode.set(mode)
    }

    /**
     * Migrates the legacy drawer booleans (pref_drawerList,
     * pref_drawerListMode, pref_drawerTabsEnabled, pref_drawerShowCategoryBar)
     * into the canonical drawerLayoutMode / drawerBarMode keys and removes the
     * legacy keys. Idempotent and presence-based (not version-based), so it
     * also translates old backups that restore the legacy keys directly;
     * ModularBackupData calls this after a restore. If legacy keys are
     * present they win over the canonical value: a modular restore removes
     * the canonical key before writing legacy ones, and legacy keys can only
     * reappear from an old backup or a downgrade, both newer user intent.
     * Missing legacy keys fall back to their old defaults, preserving the
     * exact previous behavior. Invalid canonical values reset to defaults.
     */
    fun migrateLegacyDrawerPrefs() {
        fun legacyBoolean(key: String, default: Boolean): Boolean = try {
            sp.getBoolean(key, default)
        } catch (_: ClassCastException) {
            default
        }
        val editor = sp.edit()
        var changed = false
        if (sp.contains("pref_drawerList") || sp.contains("pref_drawerListMode")) {
            val classic = legacyBoolean("pref_drawerList", true)
            val list = legacyBoolean("pref_drawerListMode", false)
            editor.putString(
                "pref_drawerLayoutMode",
                (if (classic) "classic" else "caddy") + "_" + (if (list) "list" else "grid"),
            )
            editor.remove("pref_drawerList")
            editor.remove("pref_drawerListMode")
            changed = true
        } else if (sp.contains("pref_drawerLayoutMode") &&
            sp.getString("pref_drawerLayoutMode", null) !in
            setOf("classic_grid", "classic_list", "caddy_grid", "caddy_list")
        ) {
            editor.putString("pref_drawerLayoutMode", "classic_grid")
            changed = true
        }
        var effectiveBarMode = sp.getString("pref_drawerBarMode", null)
        if (sp.contains("pref_drawerTabsEnabled") || sp.contains("pref_drawerShowCategoryBar")) {
            val tabs = legacyBoolean("pref_drawerTabsEnabled", true)
            val category = legacyBoolean("pref_drawerShowCategoryBar", false)
            effectiveBarMode = when {
                tabs -> "tabs"
                category -> "category"
                else -> "none"
            }
            editor.putString("pref_drawerBarMode", effectiveBarMode)
            editor.remove("pref_drawerTabsEnabled")
            editor.remove("pref_drawerShowCategoryBar")
            changed = true
        } else if (sp.contains("pref_drawerBarMode") &&
            sp.getString("pref_drawerBarMode", null) !in setOf("tabs", "category", "none")
        ) {
            editor.putString("pref_drawerBarMode", "tabs")
            effectiveBarMode = "tabs"
            changed = true
        }
        // Seed the master switch's remembered bar type from the current
        // visible mode, so turning the bar off and on restores the type
        // the user already had (e.g. category) instead of the default.
        val currentBarMode = effectiveBarMode
        if (!sp.contains("pref_drawerBarLastMode") &&
            (currentBarMode == "tabs" || currentBarMode == "category")
        ) {
            editor.putString("pref_drawerBarLastMode", currentBarMode)
            changed = true
        } else if (sp.contains("pref_drawerBarLastMode") &&
            sp.getString("pref_drawerBarLastMode", null) !in setOf("tabs", "category")
        ) {
            editor.putString("pref_drawerBarLastMode", "tabs")
            changed = true
        }
        if (changed) {
            // Commit (not apply) so a crash cannot leave legacy keys removed
            // without the canonical value, or vice versa. On failure the
            // legacy keys stay and migration retries on next launch/restore.
            editor.commit()
            drawerLayoutMode.invalidate()
            drawerBarMode.invalidate()
            drawerBarLastMode.invalidate()
        }
    }

    init {
        // Before registering the change listener, so migration does not
        // trigger a launcher recreate during construction.
        migrateLegacyDrawerPrefs()
        sp.registerOnSharedPreferenceChangeListener(this)
        migratePrefs(CURRENT_VERSION) { oldVersion ->
            if (oldVersion < 2) {
                val gridState = DeviceGridState(context).toProtoMessage()
                if (gridState.hotseatCount != -1) {
                    val colsAndRows = gridState.gridSize.split(",")
                    workspaceColumns.set(colsAndRows[0].toInt())
                    workspaceRows.set(colsAndRows[1].toInt())
                    hotseatColumns.set(gridState.hotseatCount)
                }
            }
        }
        normalizeVibrationFeedbackLevel()
    }

    companion object {
        private const val CURRENT_VERSION = 2

        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getPreferenceManager)

        @JvmStatic
        fun getInstance(context: Context) = INSTANCE.get(context)!!
    }
}

private fun Int.toFeedbackLevel() = FeedbackLevel.entries.getOrNull(this) ?: FeedbackLevel.DEFAULT

@Composable
fun preferenceManager() = PreferenceManager.getInstance(LocalContext.current)

/**
 * Grid layout configuration for a device's workspace.
 *
 * @param hotseatColumns The amount of column the dock can contain
 * @param workspaceColumns The amount of column the home screen can contain
 * @param workspaceRows The amount of row the home screen can contain
 * @param hotseatColumnsUnfolded The amount of column the dock can contain when unfolded (foldables only)
 */
data class LayoutConfig(
    /**
     * Hotseat columns refer to the amount of column the dock can contain.
     * For foldables, this is the folded (closed) state.
     */
    val hotseatColumns: Int,

    /**
     * Workspace columns refer to the amount of column the home screen can contain.
     */
    val workspaceColumns: Int,

    /**
     * Workspace rows refer to the amount of row the home screen can contain.
     */
    val workspaceRows: Int,

    /**
     * Hotseat columns when the foldable is in unfolded (opened) state.
     * For non-foldable devices, this must be equals to [hotseatColumns].
     */
    val hotseatColumnsUnfolded: Int = hotseatColumns,
)

/** Style and corner radius of one long-press menu kind. */
class PopupProfilePrefs(
    val style: BasePreferenceManager.StringPref,
    val radiusDp: BasePreferenceManager.IntPref,
)
