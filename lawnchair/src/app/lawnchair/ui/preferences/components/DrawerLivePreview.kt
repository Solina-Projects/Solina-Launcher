/*
 * Copyright 2026, Lawnchair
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

package app.lawnchair.ui.preferences.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.launcher3.R

/**
 * Live preview of the app drawer for the App Drawer settings screen (Solina
 * borrow batch 8). It reads the same preferences the settings below it
 * write, so it updates live:
 * - [isClassicGrid]: `pref_drawerLayoutMode` — true is the classic drawer,
 *   false is the caddy drawer with apps grouped into sections.
 * - [columns] and [iconSizeFactor]: the drawer grid and icon size.
 * - [showLabels]: icon labels on/off.
 * - [tabsEnabled]: the batch-5 drawer tabs row (All + groups + Work);
 *   when tabs are off, the category bar is shown instead if
 *   [showCategoryBar] is on.
 *
 * Static mock content only — no real apps are loaded.
 */
@Composable
fun DrawerLivePreview(
    isClassicGrid: Boolean,
    columns: Int,
    iconSizeFactor: Float,
    showLabels: Boolean,
    tabsEnabled: Boolean,
    showCategoryBar: Boolean,
    backgroundOpacity: Float = 0.7f,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tileColors = miniTileColors()
    val iconSize = (26f * iconSizeFactor).coerceIn(16f, 32f).dp
    LivePreviewFrame(
        label = stringResource(id = R.string.drawer_live_preview_label),
        modifier = modifier,
        // The opacity slider drives the preview frame live (mapped so the
        // mock content stays readable at both ends).
        frameAlpha = 0.15f + 0.75f * backgroundOpacity.coerceIn(0f, 1f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MiniSearchBar()
            if (tabsEnabled) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Selected "All" tab.
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(id = R.string.all_apps_category_all),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onPrimary,
                        )
                    }
                    // Two more mock tabs.
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant.copy(alpha = 0.7f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 28.dp, height = 6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.onSurfaceVariant.copy(alpha = 0.5f)),
                            )
                        }
                    }
                }
            } else if (showCategoryBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceVariant.copy(alpha = 0.7f))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.onSurfaceVariant.copy(alpha = 0.5f)),
                    )
                }
            }
            if (isClassicGrid) {
                MiniHomeGrid(
                    columns = columns.coerceIn(3, 6),
                    rows = 3,
                    iconSize = iconSize,
                    showLabels = showLabels,
                    pageIndex = 0,
                )
            } else {
                // Caddy drawer: apps grouped into sections, each with a
                // header and a row of icons.
                repeat(2) { section ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(tileColors[section % tileColors.size]),
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 52.dp, height = 6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.onSurface.copy(alpha = 0.35f)),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            repeat(3) { col ->
                                MiniAppIcon(
                                    color = tileColors[(section * 3 + col + 1) % tileColors.size],
                                    size = iconSize,
                                    showLabel = showLabels,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
