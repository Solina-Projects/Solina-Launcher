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

package app.lawnchair.ui.preferences.destinations

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.ui.preferences.components.ThemeChoice
import app.lawnchair.ui.preferences.navigation.BackupAndRestore
import app.lawnchair.ui.preferences.navigation.Dock
import app.lawnchair.ui.preferences.navigation.HomeScreen
import app.lawnchair.ui.preferences.navigation.Permissions
import app.lawnchair.ui.preferences.navigation.PreferenceRootRoute
import app.lawnchair.ui.preferences.navigation.Search
import app.lawnchair.ui.preferences.navigation.Smartspace
import com.android.launcher3.R
import com.android.launcher3.Utilities
import java.util.Calendar
import kotlinx.coroutines.delay

/** The small drawing on a category tile, a hint of what the category changes. */
internal enum class DashboardArt { Palette, HomeGrid, Folders, Dock, Drawer, Cards, Search, Motion, Shield, About }

private const val ENTRANCE_STAGGER_MS = 45L

/**
 * Greeting and a miniature phone. Each part of the phone opens the settings of
 * that part, so a user who does not know a setting's name can point at it.
 */
@Composable
internal fun DashboardHero(
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> R.string.settings_greeting_morning
            in 12..16 -> R.string.settings_greeting_afternoon
            in 17..20 -> R.string.settings_greeting_evening
            else -> R.string.settings_greeting_night
        }
    }
    Row(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer)))
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            ThemeToggle()
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(greeting),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onPrimaryContainer,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_phone_map_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onPrimaryContainer,
            )
            Spacer(modifier = Modifier.height(12.dp))
            HeroChip(label = stringResource(R.string.settings_permissions_label)) { onNavigate(Permissions) }
            Spacer(modifier = Modifier.height(6.dp))
            HeroChip(label = stringResource(R.string.backup_and_restore_label)) { onNavigate(BackupAndRestore) }
        }
        Spacer(modifier = Modifier.width(14.dp))
        PhoneMap(onNavigate = onNavigate)
    }
}

@Composable
private fun HeroChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/** Sun in the light theme, moon in the dark one. A tap swaps them, a long press follows the system. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThemeToggle(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val themeAdapter = preferenceManager().launcherTheme.getAdapter()
    val colors = MaterialTheme.colorScheme
    // What is on screen, which also covers the "system" and "sunrise" choices.
    val dark = colors.surface.luminance() < 0.5f
    val description = stringResource(R.string.settings_theme_toggle)
    val followsSystem = stringResource(R.string.settings_theme_follows_system)
    Box(
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = 0.6f))
            .combinedClickable(
                onClick = { themeAdapter.onChange(if (dark) ThemeChoice.LIGHT else ThemeChoice.DARK) },
                onLongClick = {
                    if (Utilities.ATLEAST_O_MR1) {
                        themeAdapter.onChange(ThemeChoice.SYSTEM)
                        Toast.makeText(context, followsSystem, Toast.LENGTH_SHORT).show()
                    }
                },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (dark) {
            Icon(
                imageVector = Icons.Rounded.DarkMode,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(34.dp),
            )
        } else {
            SunMark(color = colors.primary, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun SunMark(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val core = size.minDimension * 0.22f
        drawCircle(color = color, radius = core)
        val inner = core * 1.55f
        val outer = size.minDimension / 2f
        repeat(8) { index ->
            val angle = Math.PI * index / 4
            val direction = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            drawLine(
                color = color,
                start = center + direction * inner,
                end = center + direction * outer,
                strokeWidth = core * 0.4f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun PhoneMap(
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = modifier
            .width(132.dp)
            .clip(shape)
            .background(colors.surface.copy(alpha = 0.85f))
            .border(BorderStroke(3.dp, colors.onSurface.copy(alpha = 0.75f)), shape)
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PhoneZone(stringResource(R.string.smartspace_widget), onClick = { onNavigate(Smartspace) }) {
            Box(Modifier.width(62.dp).height(9.dp).clip(CircleShape).background(colors.primary))
            Spacer(modifier = Modifier.height(4.dp))
            Box(Modifier.width(40.dp).height(5.dp).clip(CircleShape).background(colors.outlineVariant))
        }
        PhoneZone(stringResource(R.string.home_screen_label), onClick = { onNavigate(HomeScreen) }) {
            val dots = listOf(colors.primary, colors.tertiary, colors.secondary, colors.error)
            repeat(3) { row ->
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(4) { column ->
                        Box(
                            Modifier
                                .size(17.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(dots[(row + column) % dots.size].copy(alpha = 0.8f)),
                        )
                    }
                }
            }
        }
        PhoneZone(stringResource(R.string.search_bar_label), onClick = { onNavigate(Search()) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(colors.secondaryContainer)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).border(1.5.dp, colors.onSecondaryContainer, CircleShape))
            }
        }
        PhoneZone(stringResource(R.string.dock_label), onClick = { onNavigate(Dock) }) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                repeat(4) {
                    Box(Modifier.size(17.dp).clip(CircleShape).background(colors.primary))
                }
            }
        }
    }
}

@Composable
private fun PhoneZone(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** Every category full width, one per row, compact (about 25% shorter than the old paired tiles). */
@Composable
internal fun DashboardBento(
    items: List<DashboardCategoryItem>,
    currentRoute: PreferenceRootRoute,
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = preferenceManager().solimaMotion.getAdapter().state.value
    var entered by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { index, item ->
            val progress = remember { Animatable(if (entered || !motion) 1f else 0f) }
            LaunchedEffect(Unit) {
                if (progress.value < 1f) {
                    delay(index * ENTRANCE_STAGGER_MS)
                    progress.animateTo(
                        1f,
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
                entered = true
            }
            DashboardTile(
                item = item,
                selected = currentRoute == item.route ||
                    currentRoute in item.children ||
                    (item.route is Search && currentRoute is Search),
                onClick = { onNavigate(item.route) },
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = progress.value.coerceIn(0f, 1f)
                        translationY = (1f - progress.value) * 28.dp.toPx()
                        val entranceScale = 0.96f + 0.04f * progress.value
                        scaleX = entranceScale
                        scaleY = entranceScale
                    },
            )
        }
    }
}

@Composable
private fun DashboardTile(
    item: DashboardCategoryItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val motion = preferenceManager().solimaMotion.getAdapter().state.value
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = if (motion) {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        } else {
            tween(durationMillis = 0)
        },
        label = "tile press",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = if (motion) spring(stiffness = Spring.StiffnessMediumLow) else tween(0),
        label = "tile border width",
    )
    val borderColor by animateColorAsState(
        targetValue = item.accentColor.copy(alpha = if (selected) 1f else 0.25f),
        animationSpec = if (motion) tween(durationMillis = 220) else tween(0),
        label = "tile border color",
    )
    val base = colors.surfaceContainer
    val shape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(lerp(base, item.accentColor, 0.30f), lerp(base, item.accentColor, 0.07f)),
                ),
            )
            .border(width = borderWidth, color = borderColor, shape = shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(item.accentColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(item.iconResource),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp),
            ) {
                drawArt(item.art, item.accentColor)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = item.description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun DrawScope.drawArt(art: DashboardArt, color: Color) {
    val h = size.height
    val w = size.width
    val soft = color.copy(alpha = 0.35f)
    val dot = h * 0.13f
    when (art) {
        DashboardArt.Palette -> {
            val swatches = listOf(0xFFEF5350, 0xFFFFB300, 0xFF66BB6A, 0xFF26C6DA, 0xFF4F8EF7, 0xFFAB47BC)
            val radius = minOf(h * 0.32f, w / (swatches.size * 1.6f))
            swatches.forEachIndexed { index, value ->
                drawCircle(Color(value), radius, Offset(w - radius - index * radius * 1.5f, h / 2f))
            }
        }

        DashboardArt.HomeGrid -> repeat(2) { row ->
            repeat(4) { column ->
                drawRoundRect(
                    color = if ((row + column) % 3 == 0) color else soft,
                    topLeft = Offset(w - (column + 1) * h * 0.48f, row * h * 0.52f),
                    size = Size(h * 0.38f, h * 0.38f),
                    cornerRadius = CornerRadius(h * 0.11f),
                )
            }
        }

        DashboardArt.Folders -> {
            // Folder outline with four mini icons inside, right-aligned like the other art.
            val folderW = h * 1.7f
            val left = w - folderW
            drawRoundRect(
                color = soft,
                topLeft = Offset(left, h * 0.08f),
                size = Size(folderW, h * 0.84f),
                cornerRadius = CornerRadius(h * 0.24f),
            )
            repeat(2) { row ->
                repeat(2) { column ->
                    drawRoundRect(
                        color = if ((row + column) % 2 == 0) color else color.copy(alpha = 0.55f),
                        topLeft = Offset(
                            left + h * (0.22f + column * 0.62f),
                            h * (0.24f + row * 0.42f),
                        ),
                        size = Size(h * 0.42f, h * 0.34f),
                        cornerRadius = CornerRadius(h * 0.12f),
                    )
                }
            }
        }

        DashboardArt.Dock -> {
            drawRoundRect(
                color = soft,
                topLeft = Offset(w - h * 1.9f, h * 0.45f),
                size = Size(h * 1.9f, h * 0.5f),
                cornerRadius = CornerRadius(h * 0.2f),
            )
            repeat(4) { drawCircle(color, dot, Offset(w - h * (0.3f + it * 0.44f), h * 0.7f)) }
        }

        DashboardArt.Drawer -> repeat(3) { row ->
            repeat(5) { column ->
                drawCircle(
                    color = color.copy(alpha = 1f - row * 0.3f),
                    radius = dot * 0.8f,
                    center = Offset(w - h * 0.15f - column * h * 0.36f, h * (0.15f + row * 0.35f)),
                )
            }
        }

        DashboardArt.Cards -> {
            drawRoundRect(
                color = soft,
                topLeft = Offset(w - h * 1.9f, h * 0.08f),
                size = Size(h * 1.9f, h * 0.84f),
                cornerRadius = CornerRadius(h * 0.22f),
            )
            drawCircle(color, h * 0.2f, Offset(w - h * 0.42f, h * 0.42f))
            drawLine(color, Offset(w - h * 1.65f, h * 0.7f), Offset(w - h * 0.85f, h * 0.7f), h * 0.08f, StrokeCap.Round)
        }

        DashboardArt.Search -> {
            drawRoundRect(
                color = soft,
                topLeft = Offset(w - h * 1.9f, h * 0.22f),
                size = Size(h * 1.9f, h * 0.56f),
                cornerRadius = CornerRadius(h * 0.28f),
            )
            val lens = Offset(w - h * 0.42f, h * 0.47f)
            drawCircle(color, h * 0.13f, lens, style = Stroke(width = h * 0.07f))
            drawLine(color, lens + Offset(h * 0.09f, h * 0.09f), lens + Offset(h * 0.19f, h * 0.19f), h * 0.07f, StrokeCap.Round)
        }

        DashboardArt.Motion -> {
            val start = w - h * 1.9f
            val path = Path().apply {
                moveTo(start, h * 0.85f)
                cubicTo(start + h * 0.8f, h * 0.85f, start + h * 0.7f, h * 0.15f, w - dot * 1.6f, h * 0.15f)
            }
            drawPath(path, color, style = Stroke(width = h * 0.07f, cap = StrokeCap.Round))
            drawCircle(soft, dot, Offset(start, h * 0.85f))
            drawCircle(color, dot * 1.3f, Offset(w - dot * 1.6f, h * 0.15f))
        }

        DashboardArt.About -> {
            val middle = Offset(w - h * 0.5f, h * 0.5f)
            drawCircle(color, h * 0.22f, middle)
            repeat(8) { index ->
                val angle = Math.PI * index / 4
                val direction = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
                drawLine(color, middle + direction * (h * 0.33f), middle + direction * (h * 0.48f), h * 0.08f, StrokeCap.Round)
            }
            repeat(3) { drawCircle(soft, dot * 0.7f, Offset(w - h * (1.35f + it * 0.38f), h * 0.5f)) }
        }

        DashboardArt.Shield -> {
            val left = w - h
            val path = Path().apply {
                moveTo(left + h * 0.5f, 0f)
                lineTo(left + h * 0.92f, h * 0.18f)
                cubicTo(left + h * 0.92f, h * 0.65f, left + h * 0.72f, h * 0.88f, left + h * 0.5f, h)
                cubicTo(left + h * 0.28f, h * 0.88f, left + h * 0.08f, h * 0.65f, left + h * 0.08f, h * 0.18f)
                close()
            }
            drawPath(path, soft)
            val tick = Path().apply {
                moveTo(left + h * 0.32f, h * 0.5f)
                lineTo(left + h * 0.45f, h * 0.64f)
                lineTo(left + h * 0.7f, h * 0.36f)
            }
            drawPath(tick, color, style = Stroke(width = h * 0.08f, cap = StrokeCap.Round))
        }
    }
}
