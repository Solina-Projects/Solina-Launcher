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

package app.lawnchair.security

import android.os.Handler
import android.os.Looper

/**
 * Hidden apps can be shown for a short time after the owner confirms with the screen lock.
 * The reveal ends by itself; nothing is stored.
 */
object HiddenReveal {
    private const val DURATION_MS = 60_000L
    const val ACTION_REVEAL_HIDDEN = "app.lawnchair.security.REVEAL_HIDDEN"

    private val handler = Handler(Looper.getMainLooper())
    private var until = 0L

    /** Called whenever the reveal starts or ends, so the drawer can refresh. */
    @Volatile
    var onChanged: Runnable? = null

    fun active(): Boolean = System.currentTimeMillis() < until

    fun grant() {
        until = System.currentTimeMillis() + DURATION_MS
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ end() }, DURATION_MS)
        onChanged?.run()
    }

    fun end() {
        if (until == 0L) return
        until = 0L
        handler.removeCallbacksAndMessages(null)
        onChanged?.run()
    }
}
