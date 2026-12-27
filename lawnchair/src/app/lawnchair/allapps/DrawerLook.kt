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

import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import app.lawnchair.preferences.PreferenceManager
import kotlin.math.max
import kotlin.math.min

/**
 * Solina drawer look: three one-tap presets (glass, minimal, colorful), a search bar that
 * tucks away while scrolling down, and soft entrance animations. Each preset only writes
 * the existing drawer preferences, so everything stays editable afterwards.
 */
object DrawerLook {

    const val PRESET_GLASS = "glass"
    const val PRESET_MINIMAL = "minimal"
    const val PRESET_COLORFUL = "colorful"
    const val PRESET_CUSTOM = "custom"

    @JvmStatic
    fun applyPreset(prefs: PreferenceManager, preset: String) {
        when (preset) {
            PRESET_GLASS -> {
                prefs.drawerOpacity.set(0.55f)
                prefs.liquidGlassEnabled.set(true)
                prefs.drawerCategoryBarStyle.set("liquid_glass")
                prefs.drawerCaddyCardStyle.set("liquid_glass")
                prefs.drawerCaddyCardRadius.set(24)
                prefs.drawerApplyCardToApps.set(true)
                prefs.searchCardStyle.set("liquid_glass")
                prefs.searchCardCornerRadius.set(28)
                prefs.searchCardAlpha.set(88)
            }

            PRESET_MINIMAL -> {
                prefs.drawerOpacity.set(0.92f)
                prefs.drawerCategoryBarStyle.set("classic_tabs")
                prefs.drawerCaddyCardStyle.set("none")
                prefs.drawerCaddyCardRadius.set(16)
                prefs.drawerApplyCardToApps.set(false)
                prefs.searchCardStyle.set("flat")
                prefs.searchCardCornerRadius.set(22)
                prefs.searchCardAlpha.set(100)
            }

            PRESET_COLORFUL -> {
                prefs.drawerOpacity.set(0.85f)
                prefs.drawerCategoryBarStyle.set("tonal_segmented")
                prefs.drawerCaddyCardStyle.set("tonal_pod")
                prefs.drawerCaddyCardRadius.set(32)
                prefs.drawerApplyCardToApps.set(true)
                prefs.searchCardStyle.set("glass_card")
                prefs.searchCardCornerRadius.set(30)
                prefs.searchCardAlpha.set(100)
            }

            else -> return
        }
        prefs.drawerLookPreset.set(preset)
    }

    /**
     * Drawer background opacity: the manual slider value. Applying a look
     * preset writes its opacity (glass 0.55, minimal 0.92, colorful 0.85)
     * into the same pref, so presets still set it and the slider then
     * shows and can override it.
     */
    @JvmStatic
    fun opacity(prefs: PreferenceManager): Float = prefs.drawerOpacity.get().coerceIn(0f, 1f)

    private const val TAG_HIDE_OFFSET = 0x534f4c01

    /**
     * Moves the search bar up while the list scrolls down and brings it back as soon as the
     * list scrolls up. Never touches the bar while searching or when the list is at the top.
     */
    @JvmStatic
    fun onListScrolled(searchContainer: View?, dy: Int, scrollOffset: Int, searching: Boolean) {
        val view = searchContainer ?: return
        if (searching || scrollOffset <= 0) {
            restore(view)
            return
        }
        if (!PreferenceManager.getInstance(view.context).drawerAutoHideSearch.get()) {
            restore(view)
            return
        }
        val range = view.height.toFloat()
        if (range <= 0f) return
        val current = (view.getTag(TAG_HIDE_OFFSET) as? Float) ?: 0f
        val next = min(range, max(0f, current + dy))
        view.setTag(TAG_HIDE_OFFSET, next)
        view.translationY = -next
        view.alpha = 1f - 0.85f * (next / range)
    }

    @JvmStatic
    fun restore(view: View?) {
        val v = view ?: return
        if (v.getTag(TAG_HIDE_OFFSET) == null) return
        v.setTag(TAG_HIDE_OFFSET, null)
        v.animate().cancel()
        v.animate().translationY(0f).alpha(1f).setDuration(160L).start()
    }

    /**
     * Soft entrance for the visible rows after a tab switch: each child fades and slides
     * up a little, one after another. Skipped when the entrance animations are off.
     */
    @JvmStatic
    fun staggerChildren(list: ViewGroup?, motionEnabled: Boolean) {
        val rv = list ?: return
        if (!motionEnabled) return
        if (!PreferenceManager.getInstance(rv.context).drawerEntryAnimations.get()) return
        val density = rv.resources.displayMetrics.density
        val count = min(rv.childCount, 14)
        for (i in 0 until count) {
            val child = rv.getChildAt(i)
            child.animate().cancel()
            child.alpha = 0f
            child.translationY = 18f * density
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(i * 22L)
                .setDuration(220L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }
}
