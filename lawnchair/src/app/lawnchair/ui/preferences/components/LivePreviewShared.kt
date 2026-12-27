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
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Shared building blocks for the live previews in Settings (Solina borrow
 * batch 8): the home, drawer and scroll-effect previews are all built from
 * these static mock pieces, so they stay lightweight — no real apps are
 * loaded and nothing heavy runs on the UI thread.
 *
 * Colors come from the current Material theme, so the previews follow the
 * Solina purple / glass look of the rest of Settings.
 */

/** Solina tonal palette used for the fake app tiles. */
@Composable
fun miniTileColors(): List<Color> {
    val colors = MaterialTheme.colorScheme
    return listOf(
        colors.primary,
        colors.secondary,
        colors.tertiary,
        colors.primaryContainer,
        colors.secondaryContainer,
        colors.tertiaryContainer,
    )
}

/**
 * The frame every live preview sits in: a small label above a rounded,
 * frosted container.
 */
@Composable
fun LivePreviewFrame(
    label: String,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    frameAlpha: Float = 0.6f,
    content: @Composable BoxScope.() -> Unit,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = frameAlpha.coerceIn(0f, 1f)))
                .then(contentModifier),
            content = content,
        )
    }
}

/** One fake app icon: a squircle tile in a Solina tone, with an optional label bar. */
@Composable
fun MiniAppIcon(
    color: Color,
    size: Dp,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.35f))
                .background(color),
        )
        if (showLabel) {
            Box(
                modifier = Modifier
                    .size(width = (size * 0.62f).coerceAtLeast(10.dp), height = 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)),
            )
        }
    }
}

/** A fake widget card: a frosted pill with a dot and a text bar. */
@Composable
fun MiniWidgetCard(
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.primaryContainer.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.primary),
            )
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.onPrimaryContainer.copy(alpha = 0.55f)),
            )
        }
    }
}

/** A fake search bar: a frosted pill with a dot and a text bar. */
@Composable
fun MiniSearchBar(
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(colors.onSurfaceVariant.copy(alpha = 0.6f)),
            )
            Box(
                modifier = Modifier
                    .size(width = 72.dp, height = 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.onSurfaceVariant.copy(alpha = 0.4f)),
            )
        }
    }
}

/** A fake icon grid of [rows] x [columns] miniature app icons. */
@Composable
fun MiniHomeGrid(
    columns: Int,
    rows: Int,
    iconSize: Dp,
    showLabels: Boolean,
    pageIndex: Int,
    modifier: Modifier = Modifier,
) {
    val tileColors = miniTileColors()
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(rows) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                repeat(columns) { col ->
                    val index = pageIndex * columns * rows + row * columns + col
                    MiniAppIcon(
                        color = tileColors[index % tileColors.size],
                        size = iconSize,
                        showLabel = showLabels,
                    )
                }
            }
        }
    }
}

/**
 * One miniature home page: a fake widget card above a fake icon grid.
 * Shared by the scroll-effect preview (batch 1) and the home preview.
 */
@Composable
fun MiniHomePageContent(
    columns: Int,
    rows: Int,
    iconSize: Dp,
    showLabels: Boolean,
    pageIndex: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MiniWidgetCard()
        MiniHomeGrid(
            columns = columns,
            rows = rows,
            iconSize = iconSize,
            showLabels = showLabels,
            pageIndex = pageIndex,
        )
    }
}
