/*
 * Copyright 2026, Solina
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

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.android.launcher3.R

/**
 * Live preview of an app-open animation style: a miniature home screen loops the
 * selected style, with a fake app window opening from the tapped icon. The math
 * mirrors the real launch styles in QuickstepTransitionManager (translated to
 * Compose graphicsLayer), so what you see is what a launch looks like.
 *
 * The loop runs faster when the global speed is Fast, so the speed switch is
 * visible here too.
 */
@Composable
fun AppOpenStylePreview(
    style: String,
    speed: String,
    motionEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    val activeStyle = if (motionEnabled) style else "system"
    val loopMs = if (speed == "fast") 1000 else 1600
    val transition = rememberInfiniteTransition(label = "app_open_preview")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = loopMs),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "open_progress",
    )
    var boxWidthPx by remember { mutableIntStateOf(0) }
    var boxHeightPx by remember { mutableIntStateOf(0) }
    val width = boxWidthPx.toFloat()
    val height = boxHeightPx.toFloat()
    // The tapped icon sits at 37.5% across, 50% down; the window scales about it.
    val iconOrigin = TransformOrigin(0.375f, 0.5f)

    Column(modifier = modifier) {
        Text(
            text = stringResource(id = R.string.app_open_animation_preview_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f))
                .onSizeChanged {
                    boxWidthPx = it.width
                    boxHeightPx = it.height
                },
        ) {
            MiniAppOpenHome(modifier = Modifier.fillMaxSize())
            // The tapped icon.
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (width * 0.375f - 13f * density).toInt(),
                            (height * 0.5f - 13f * density).toInt(),
                        )
                    }
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .graphicsLayer {
                        applyAppOpenIconStyle(style = activeStyle, t = t, density = density)
                    },
            )
            // Circle style: a colored circle blooms out of the icon first.
            if (activeStyle == "circle") {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (width * 0.375f - 20f * density).toInt(),
                                (height * 0.5f - 20f * density).toInt(),
                            )
                        }
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .graphicsLayer {
                            val s = 0.2f + t * 7f
                            scaleX = s
                            scaleY = s
                        },
                )
            }
            // The opening app window.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        applyAppOpenWindowStyle(
                            style = activeStyle,
                            t = t,
                            width = width,
                            height = height,
                            origin = iconOrigin,
                        )
                    },
            ) {
                MiniAppWindow(modifier = Modifier.fillMaxSize())
            }
        }
    }
}

private fun GraphicsLayerScope.applyAppOpenWindowStyle(
    style: String,
    t: Float,
    width: Float,
    height: Float,
    origin: TransformOrigin,
) {
    transformOrigin = origin
    when (style) {
        "system" -> {
            // Stock Launcher3 morph: the window grows out of the icon.
            val scale = 0.12f + 0.88f * t
            scaleX = scale
            scaleY = scale
            alpha = t
        }

        "circle" -> {
            // The circle overlay does the expanding; the window fades in late.
            val scale = 0.9f + 0.1f * t
            scaleX = scale
            scaleY = scale
            alpha = ((t - 0.55f) / 0.45f).coerceIn(0f, 1f)
        }

        "adaptive_icon" -> {
            // The window scales in gently while the icon lifts away.
            val scale = 0.92f + 0.08f * t
            scaleX = scale
            scaleY = scale
            alpha = t
        }

        "reveal" -> {
            // Steady circular reveal from the icon center, icon already hidden.
            val scale = 0.05f + 0.95f * t
            scaleX = scale
            scaleY = scale
            alpha = (t * 1.2f).coerceIn(0f, 1f)
        }

        "slide_up" -> {
            translationY = (1f - t) * height
            alpha = (t * 1.5f).coerceIn(0f, 1f)
        }

        "zoom" -> {
            // The whole window zooms up from the icon.
            val scale = 0.2f + 0.8f * t
            scaleX = scale
            scaleY = scale
            alpha = t
        }

        "blink" -> {
            alpha = (t * 2.5f).coerceIn(0f, 1f)
        }

        "slide_left" -> {
            translationX = (1f - t) * width
            alpha = (t * 1.5f).coerceIn(0f, 1f)
        }
    }
}

private fun GraphicsLayerScope.applyAppOpenIconStyle(
    style: String,
    t: Float,
    density: Float,
) {
    when (style) {
        "system", "circle" -> {
            // The icon morphs into the opening window.
            val scale = 1f + t * 1.5f
            scaleX = scale
            scaleY = scale
            alpha = (1f - t * 0.8f).coerceIn(0f, 1f)
        }

        "adaptive_icon" -> {
            // The icon lifts up and fades out fast.
            translationY = -18f * density * t
            alpha = (1f - t).coerceIn(0f, 1f)
        }

        "reveal" -> {
            alpha = 0f
        }

        "slide_up", "slide_left", "zoom" -> {
            // The icon gets out of the way early.
            alpha = (1f - t * 3f).coerceIn(0f, 1f)
        }

        "blink" -> {
            // ICS blink: the icon blinks twice, then it is gone.
            alpha = if (t < 0.4f) {
                if ((t / 0.1f).toInt() % 2 == 0) 1f else 0f
            } else {
                0f
            }
        }
    }
}

@Composable
private fun MiniAppOpenHome(
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tileColors = listOf(
        colors.primary,
        colors.secondary,
        colors.tertiary,
        colors.primaryContainer,
        colors.secondaryContainer,
        colors.tertiaryContainer,
    )
    Column(
        modifier = modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.primaryContainer.copy(alpha = 0.85f)),
        )
        repeat(3) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                repeat(4) { col ->
                    val index = row * 4 + col
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    tileColors[index % tileColors.size].copy(alpha = 0.45f),
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 16.dp, height = 3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.onSurface.copy(alpha = 0.35f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAppWindow(
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .background(colors.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.primary),
        )
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f - it * 0.15f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.onSurface.copy(alpha = 0.25f)),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.secondaryContainer),
                )
            }
        }
    }
}
