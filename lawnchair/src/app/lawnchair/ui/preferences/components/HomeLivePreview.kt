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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.launcher3.R

/**
 * Live preview of the home screen for the Home settings screen (Solina
 * borrow batch 8). It reads the same preferences the settings below it
 * write, so it updates live: grid size ([columns] x [rows]), icon size
 * ([iconSizeFactor]) and icon labels ([showLabels]).
 *
 * The page-scroll effect itself is previewed separately by
 * [HomeScrollEffectPreview]; this preview stays static so it costs almost
 * nothing to compose.
 *
 * Only the first five rows are drawn — a taller grid still shrinks the icons
 * the same way, keeping the miniature compact.
 */
@Composable
fun HomeLivePreview(
    columns: Int,
    rows: Int,
    iconSizeFactor: Float,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    val safeColumns = columns.coerceIn(1, 6)
    val shownRows = rows.coerceIn(1, 5)
    // Tall grids shrink the icons so the whole miniature stays compact.
    val shrink = if (rows > 4) 4f / rows else 1f
    val iconSize = (26f * iconSizeFactor * shrink).coerceIn(13f, 34f).dp
    val tileColors = miniTileColors()
    LivePreviewFrame(
        label = stringResource(id = R.string.home_live_preview_label),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MiniWidgetCard()
            MiniHomeGrid(
                columns = safeColumns,
                rows = shownRows,
                iconSize = iconSize,
                showLabels = showLabels,
                pageIndex = 0,
            )
            // Dock: a frosted pill with four mock icons.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    .padding(vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(4) { index ->
                        MiniAppIcon(
                            color = tileColors[(index + 2) % tileColors.size],
                            size = iconSize * 0.92f,
                            showLabel = false,
                        )
                    }
                }
            }
        }
    }
}
