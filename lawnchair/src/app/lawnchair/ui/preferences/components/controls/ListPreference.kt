/*
 * Copyright 2021, Lawnchair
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

package app.lawnchair.ui.preferences.components.controls

import android.R as AndroidR
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.ui.ModalBottomSheetContent
import app.lawnchair.ui.preferences.components.layout.PreferenceDivider
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.preferences.components.layout.searchHighlight
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.ui.util.bottomSheetHandler
import app.lawnchair.ui.util.preview.PreferenceGroupPreviewContainer
import app.lawnchair.ui.util.preview.PreviewLawnchair
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken

@Composable
fun <T> ListPreference(
    adapter: PreferenceAdapter<T>,
    entries: List<ListPreferenceEntry<T>>,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
    endWidget: (@Composable () -> Unit)? = null,
) {
    val value = adapter.state.value
    ListPreference(
        entries = entries,
        value = value,
        onValueChange = adapter::onChange,
        label = label,
        modifier = modifier,
        enabled = enabled,
        description = description,
        endWidget = endWidget,
    )
}

@Composable
fun <T> ListPreference(
    entries: List<ListPreferenceEntry<T>>,
    value: T,
    onValueChange: (T) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
    endWidget: (@Composable () -> Unit)? = null,
) {
    if (entries.size in 2..3 && endWidget == null && entries.all { it.enabled && it.endWidget == null }) {
        InlineChoicePreference(entries, value, onValueChange, label, modifier, enabled, description)
        return
    }
    val bottomSheetHandler = bottomSheetHandler
    val currentDescription = description ?: entries
        .firstOrNull { it.value == value }
        ?.label?.invoke()
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)

    PreferenceTemplate(
        title = { Text(text = label) },
        modifier = modifier.searchHighlight(label),
        enabled = enabled,
        description = currentDescription?.let { { Text(text = it) } },
        endWidget = endWidget,
        onClick = if (enabled) {
            {
                mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                bottomSheetHandler.show {
                    ModalBottomSheetContent(
                        title = { Text(label) },
                        buttons = {
                            OutlinedButton(
                                onClick = { bottomSheetHandler.hide() },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(text = stringResource(id = AndroidR.string.cancel))
                            }
                        },
                    ) {
                        LazyColumn {
                            itemsIndexed(entries) { index, item ->
                                if (index > 0) {
                                    PreferenceDivider(startIndent = 40.dp)
                                }
                                PreferenceTemplate(
                                    enabled = item.enabled,
                                    title = { Text(item.label()) },
                                    onClick = {
                                        mMSDLPlayerWrapper.playToken(MSDLToken.TAP_LOW_EMPHASIS)
                                        if (item.enabled) {
                                            onValueChange(item.value)
                                            bottomSheetHandler.hide()
                                        }
                                    },
                                    startWidget = {
                                        RadioButton(
                                            selected = item.value == value,
                                            onClick = null,
                                            enabled = item.enabled,
                                        )
                                    },
                                    endWidget = item.endWidget,
                                    colors = ListItemDefaults.colors(
                                        containerColor = Color.Transparent,
                                        disabledContainerColor = Color.Transparent,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            null
        },
    )
}

/** Short lists need no bottom sheet: all choices are visible and one tap applies. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> InlineChoicePreference(
    entries: List<ListPreferenceEntry<T>>,
    value: T,
    onValueChange: (T) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
) {
    val haptics = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .searchHighlight(label),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEach { item ->
                    val selected = item.value == value
                    FilterChip(
                        selected = selected,
                        enabled = enabled,
                        onClick = {
                            haptics.playToken(MSDLToken.TAP_LOW_EMPHASIS)
                            onValueChange(item.value)
                        },
                        label = { Text(item.label()) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

class ListPreferenceEntry<T>(
    val value: T,
    val enabled: Boolean = true,
    val endWidget: (@Composable () -> Unit)? = null,
    val label: @Composable () -> String,
)

@PreviewLawnchair
@Composable
private fun ListPreferencePreview() {
    val entries = listOf(
        ListPreferenceEntry(value = "option1", label = { "Option 1" }),
        ListPreferenceEntry(value = "option2", label = { "Option 2" }),
        ListPreferenceEntry(value = "option3", label = { "Option 3" }, enabled = false),
    )
    LawnchairTheme {
        PreferenceGroupPreviewContainer {
            ListPreference(
                entries = entries,
                value = "option1",
                onValueChange = {},
                label = "List Preference",
                description = "Description",
            )
        }
    }
}
