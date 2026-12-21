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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import com.android.launcher3.R

/**
 * Runs a looping animation preview only after the user asks for it, so the
 * settings screen does not animate (and use battery) all the time.
 */
@Composable
fun PlayablePreview(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var playing by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        ClickablePreference(
            label = stringResource(
                id = if (playing) R.string.settings_preview_stop else R.string.settings_preview_play,
            ),
            onClick = { playing = !playing },
        )
        if (playing) content()
    }
}
