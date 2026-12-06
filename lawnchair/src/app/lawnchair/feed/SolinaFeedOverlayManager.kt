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

package app.lawnchair.feed

import android.Manifest
import android.animation.ValueAnimator
import android.view.View
import android.view.ViewGroup
import androidx.core.app.ActivityCompat
import app.lawnchair.SolinaLauncher
import app.lawnchair.preferences.PreferenceManager
import com.android.launcher3.Utilities
import com.android.systemui.plugins.shared.LauncherOverlayManager
import com.android.systemui.plugins.shared.LauncherOverlayManager.LauncherOverlay
import com.android.systemui.plugins.shared.LauncherOverlayManager.LauncherOverlayCallbacks

/**
 * In-process replacement for the Google feed overlay: hosts a [SolinaFeedView]
 * in the launcher's DragLayer and slides it in from the left edge as the user
 * pulls past the first home page.
 *
 * This plugs into the same Launcher3 overlay mechanism the Google feed uses
 * ([LauncherOverlayManager] / [LauncherOverlay]): [Workspace][com.android.launcher3.Workspace]
 * creates an [com.android.launcher3.util.OverlayEdgeEffect] for us, and the
 * edge effect forwards the pull as [onScrollChange] progress in [0, 1].
 * On release the feed settles open past halfway, closed otherwise.
 *
 * Active only when `pref_solinaFeedEnabled` is on; [SolinaLauncher] returns
 * this manager from `getDefaultOverlay()` in that case, so the Google feed
 * overlay is never created alongside it. The feed page is off by default.
 *
 * The card-feed *behavior* (reorderable / resizable / recolorable cards with
 * a long-press menu) is borrowed from Supernova (AGPL-3.0) as an idea only;
 * no Supernova code was read or copied.
 */
class SolinaFeedOverlayManager(
    private val launcher: SolinaLauncher,
) : LauncherOverlayManager,
    LauncherOverlay,
    SolinaFeedViewHost {

    private var feedView: SolinaFeedView? = null
    private var callbacks: LauncherOverlayCallbacks? = null
    private var progress = 0f
    private var settleAnimator: ValueAnimator? = null
    private var feedViewWidth = 0

    private val motionEnabled: Boolean
        get() = runCatching {
            PreferenceManager.getInstance(launcher).solimaMotion.get()
        }.getOrDefault(true)

    /** True while any part of the page is on screen. */
    val isShowing: Boolean
        get() = progress > 0f

    override fun onCloseDrag(fraction: Float) {
        settleAnimator?.cancel()
        settleAnimator = null
        setProgress(1f - fraction)
    }

    override fun onCloseDragEnd(close: Boolean) {
        settle(if (close) 0f else 1f)
    }

    private val isRtl: Boolean
        get() = Utilities.isRtl(launcher.resources)

    override fun setOverlayCallbacks(callbacks: LauncherOverlayCallbacks?) {
        this.callbacks = callbacks
    }

    override fun onAttachedToWindow() {
        if (feedView == null) {
            feedView = SolinaFeedView(launcher).apply {
                host = this@SolinaFeedOverlayManager
                visibility = View.GONE
            }
            launcher.dragLayer.addView(
                feedView,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            // Start parked off-screen until the first scroll lays it out.
            feedView?.post { applyTranslation() }
        }
        launcher.setLauncherOverlay(this)
    }

    override fun onDetachedFromWindow() {
        settleAnimator?.cancel()
        settleAnimator = null
        feedView?.let { launcher.dragLayer.removeView(it) }
        feedView = null
        progress = 0f
        launcher.setLauncherOverlay(null)
    }

    override fun onScrollInteractionBegin() {
        settleAnimator?.cancel()
        settleAnimator = null
    }

    override fun onScrollChange(progress: Float, rtl: Boolean) {
        setProgress(progress.coerceIn(0f, 1f))
    }

    override fun onScrollInteractionEnd() {
        settle(if (progress >= 0.5f) 1f else 0f)
    }

    override fun openOverlay() {
        settle(1f)
    }

    override fun hideOverlay(animate: Boolean) {
        settle(0f, if (animate) SETTLE_DURATION_MS else 0L)
    }

    override fun hideOverlay(duration: Int) {
        settle(0f, duration.toLong().coerceAtLeast(0L))
    }

    override fun onActivityResumed() {
        // Permissions are granted while the launcher is paused (system dialog),
        // so re-read card data whenever we come back.
        feedView?.refreshIfChanged()
    }

    override fun requestCardPermission(type: FeedCardType) {
        val permission = when (type) {
            FeedCardType.CALENDAR -> Manifest.permission.READ_CALENDAR
            FeedCardType.CONTACTS -> Manifest.permission.READ_CONTACTS
            else -> return
        }
        val requestCode = when (type) {
            FeedCardType.CALENDAR -> REQUEST_CALENDAR
            FeedCardType.CONTACTS -> REQUEST_CONTACTS
            else -> return
        }
        ActivityCompat.requestPermissions(launcher, arrayOf(permission), requestCode)
    }

    override fun requestClose() {
        settle(0f)
    }

    private fun setProgress(value: Float) {
        // Update the cards once, as the page starts to appear.
        if (progress <= 0f && value > 0f) {
            feedView?.refreshIfChanged()
        }
        progress = value
        applyTranslation()
        callbacks?.onOverlayScrollChanged(progress)
    }

    private fun applyTranslation() {
        val view = feedView ?: return
        if (view.width > 0) {
            feedViewWidth = view.width
        }
        if (feedViewWidth == 0) {
            // Not laid out yet (a GONE view is never measured): stay invisible
            // and retry after the next layout pass instead of going GONE.
            view.visibility = View.INVISIBLE
            view.post { applyTranslation() }
            return
        }
        view.visibility = if (progress <= 0f) View.GONE else View.VISIBLE
        val hiddenOffset = if (isRtl) feedViewWidth.toFloat() else -feedViewWidth.toFloat()
        view.translationX = hiddenOffset * (1f - progress)
    }

    private fun settle(target: Float, duration: Long = SETTLE_DURATION_MS) {
        settleAnimator?.cancel()
        settleAnimator = null
        if (!motionEnabled || duration == 0L) {
            setProgress(target)
            return
        }
        val animator = ValueAnimator.ofFloat(progress, target).apply {
            this.duration = duration
            addUpdateListener { setProgress(it.animatedValue as Float) }
        }
        settleAnimator = animator
        animator.start()
    }

    companion object {
        private const val SETTLE_DURATION_MS = 250L
        private const val REQUEST_CALENDAR = 9001
        private const val REQUEST_CONTACTS = 9002
    }
}
