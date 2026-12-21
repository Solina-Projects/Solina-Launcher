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
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.statemanager.StateManager
import java.lang.ref.WeakReference

/** Shrinks the home pages towards the bottom corner of the thumb so the top is within reach. */
object SolinaOneHanded {

    private const val SCALE = 0.78f

    // Tied to one launcher instance: a recreated launcher starts at normal size again.
    private var activeFor: WeakReference<Launcher>? = null
    private var listeningFor: WeakReference<Launcher>? = null

    private fun isActive(launcher: Launcher) = activeFor?.get() === launcher

    @JvmStatic
    fun toggle(launcher: Launcher) {
        if (isActive(launcher)) {
            reset(launcher)
            return
        }
        val labels = arrayOf(
            launcher.getString(R.string.solina_one_handed_right),
            launcher.getString(R.string.solina_one_handed_left),
        )
        AlertDialog.Builder(launcher)
            .setTitle(R.string.solina_one_handed_title)
            .setItems(labels) { _, which -> enter(launcher, rightHand = which == 0) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun enter(launcher: Launcher, rightHand: Boolean) {
        if (!launcher.isInState(LauncherState.NORMAL)) return
        val workspace = launcher.workspace
        if (listeningFor?.get() !== launcher) {
            listeningFor = WeakReference(launcher)
            // Any state change (edit mode, all apps, ...) restores the normal layout first.
            launcher.stateManager.addStateListener(object : StateManager.StateListener<LauncherState> {
                override fun onStateTransitionStart(toState: LauncherState) = reset(launcher, animate = false)
            })
        }
        activeFor = WeakReference(launcher)
        workspace.pivotX = if (rightHand) workspace.width.toFloat() else 0f
        workspace.pivotY = workspace.height.toFloat()
        workspace.animate().scaleX(SCALE).scaleY(SCALE).setDuration(220).start()
    }

    /** Back to the normal size; also called whenever the launcher comes back to the front. */
    @JvmStatic
    @JvmOverloads
    fun reset(launcher: Launcher, animate: Boolean = true) {
        if (!isActive(launcher)) return
        activeFor = null
        val workspace = launcher.workspace
        workspace.animate().cancel()
        if (animate) {
            workspace.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
        } else {
            workspace.scaleX = 1f
            workspace.scaleY = 1f
        }
    }
}
