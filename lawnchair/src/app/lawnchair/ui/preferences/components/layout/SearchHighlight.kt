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

package app.lawnchair.ui.preferences.components.layout

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import kotlinx.coroutines.delay

private const val REQUEST_LIFETIME_MS = 5_000L
private const val LAYOUT_SETTLE_MS = 350L
private const val HOLD_MS = 1_200L
private const val PEAK_ALPHA = 0.24f

/** The setting picked in the settings search, until its screen has pointed it out. */
object SettingsHighlight {
    private var label by mutableStateOf<String?>(null)
    private var expiresAt = 0L

    fun request(value: String) {
        label = value
        expiresAt = SystemClock.uptimeMillis() + REQUEST_LIFETIME_MS
    }

    fun isPending(value: String): Boolean = label == value && SystemClock.uptimeMillis() < expiresAt

    fun consume() {
        label = null
    }
}

/** Scrolls to the setting the user searched for and tints it for a moment. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.searchHighlight(label: String): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val alpha = remember { Animatable(0f) }
    val color = MaterialTheme.colorScheme.primary
    val pending = SettingsHighlight.isPending(label)
    val started = remember { mutableStateOf(false) }
    if (pending) started.value = true
    if (!started.value) return this

    LaunchedEffect(Unit) {
        delay(LAYOUT_SETTLE_MS)
        requester.bringIntoView()
        alpha.animateTo(PEAK_ALPHA, tween(durationMillis = 250))
        delay(HOLD_MS)
        alpha.animateTo(0f, tween(durationMillis = 500))
        SettingsHighlight.consume()
        started.value = false
    }

    return bringIntoViewRequester(requester).drawWithContent {
        drawContent()
        drawRect(color = color, alpha = alpha.value)
    }
}
