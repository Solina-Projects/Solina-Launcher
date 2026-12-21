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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import com.android.launcher3.R

/** Rarely used settings, folded until the user asks for them. Not composed while folded. */
@Composable
fun AdvancedSection(
    modifier: Modifier = Modifier,
    title: String = stringResource(id = R.string.advanced),
    searchLabels: List<String> = emptyList(),
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val searched = searchLabels.any { SettingsHighlight.isPending(it) }
    LaunchedEffect(searched) {
        if (searched) expanded = true
    }
    Column(modifier = modifier) {
        PreferenceGroup {
            ClickablePreference(
                label = title,
                subtitle = stringResource(
                    id = if (expanded) R.string.settings_section_hide else R.string.settings_section_show,
                ),
                onClick = { expanded = !expanded },
            )
        }
        ExpandAndShrink(visible = expanded) {
            Column { content() }
        }
    }
}
