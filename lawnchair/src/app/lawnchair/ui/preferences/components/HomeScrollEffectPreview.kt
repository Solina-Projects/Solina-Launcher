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

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.launcher3.R
import kotlin.math.abs

/**
 * Live preview of a home page-scroll effect: two miniature home pages loop
 * back and forth through the selected effect, using the same transform math
 * as Workspace (translated to Compose graphicsLayer).
 *
 * Unlike Workspace, the two pages are stacked in one box, so the natural
 * slide offset (-p * pageWidth) is part of the transform here.
 */
@Composable
fun HomeScrollEffectPreview(
    effect: String,
    intensity: Float,
    motionEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    val activeEffect = if (motionEnabled) effect else "none"
    val transition = rememberInfiniteTransition(label = "home_scroll_effect_preview")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scroll_progress",
    )
    var pageWidthPx by remember { mutableIntStateOf(0) }
    val width = pageWidthPx.toFloat()
    val clampedIntensity = intensity.coerceIn(0.4f, 1.6f)

    // The miniature pages and the frame are shared with the home and drawer
    // live previews (LivePreviewShared.kt); only the scroll-effect transform
    // math below is specific to this preview.
    LivePreviewFrame(
        label = stringResource(id = R.string.workspace_transition_preview_label),
        modifier = modifier,
        contentModifier = Modifier.height(200.dp),
    ) {
        // Page A: the page leaving to the left (p goes 0 -> 1).
        MiniHomePageContent(
            columns = 4,
            rows = 3,
            iconSize = 26.dp,
            showLabels = true,
            pageIndex = 0,
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { pageWidthPx = it.width }
                .graphicsLayer {
                    applyHomeScrollEffect(
                        effect = activeEffect,
                        p = t,
                        pageWidth = width,
                        intensity = clampedIntensity,
                        density = density,
                    )
                },
        )
        // Page B: the page entering from the right (p goes -1 -> 0), drawn on top.
        MiniHomePageContent(
            columns = 4,
            rows = 3,
            iconSize = 26.dp,
            showLabels = true,
            pageIndex = 1,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    applyHomeScrollEffect(
                        effect = activeEffect,
                        p = t - 1f,
                        pageWidth = width,
                        intensity = clampedIntensity,
                        density = density,
                    )
                },
        )
    }
}

private fun GraphicsLayerScope.applyHomeScrollEffect(
    effect: String,
    p: Float,
    pageWidth: Float,
    intensity: Float,
    density: Float,
) {
    val absP = abs(p)
    cameraDistance = 12f * density
    // Natural slide: the page sits -p * pageWidth from its centered spot.
    translationX = -p * pageWidth
    when (effect) {
        "simple" -> {
            val scale = (1f - 0.06f * absP * intensity).coerceIn(0.85f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - 0.25f * absP).coerceIn(0.5f, 1f)
        }

        "zoom" -> {
            val scale = (1f - 0.30f * absP * intensity).coerceIn(0.70f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - 0.50f * absP).coerceIn(0.4f, 1f)
        }

        "accordion" -> {
            transformOrigin = TransformOrigin(if (p < 0f) 0f else 1f, 0.5f)
            scaleX = (1f - 0.82f * absP * intensity).coerceIn(0.15f, 1f)
            alpha = (1f - 0.30f * absP).coerceIn(0.25f, 1f)
        }

        "flip" -> {
            rotationY = 180f * p
        }

        "depth" -> {
            if (p > 0f) {
                // Cancel the slide so the page stays, then sink and fade.
                translationX = 0f
                val scale = (1f - 0.30f * p * intensity).coerceIn(0.70f, 1f)
                scaleX = scale
                scaleY = scale
                alpha = (1f - p).coerceIn(0f, 1f)
            }
        }

        "cube" -> {
            transformOrigin = TransformOrigin(if (p < 0f) 0f else 1f, 0.5f)
            rotationY = -90f * p
            alpha = (1f - 0.30f * absP).coerceIn(0.25f, 1f)
        }

        "card_stack" -> {
            if (p > 0f) {
                translationX = -p * pageWidth + p * pageWidth * 0.85f
                translationY = p * 12f * density * intensity
                val scale = (1f - 0.15f * p * intensity).coerceIn(0.85f, 1f)
                scaleX = scale
                scaleY = scale
                alpha = (1f - 0.40f * p).coerceIn(0.3f, 1f)
            }
        }

        "tablet" -> {
            rotationY = -30f * p * intensity
            val scale = (1f - 0.10f * absP * intensity).coerceIn(0.85f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - 0.15f * absP).coerceIn(0.6f, 1f)
        }

        "revolving_door" -> {
            transformOrigin = TransformOrigin(if (p < 0f) 0f else 1f, 0.5f)
            rotationY = -100f * p
            val scale = (1f - 0.05f * absP).coerceIn(0.9f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - 0.55f * absP).coerceIn(0.2f, 1f)
        }

        "flip_vertical" -> {
            rotationX = 180f * p
        }

        "in_and_out" -> {
            val scale = (1f - 0.55f * absP * intensity).coerceIn(0.45f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - 0.70f * absP).coerceIn(0.15f, 1f)
        }

        "glass" -> {
            rotationY = -10f * p
            translationY = absP * 8f * density * intensity
            val scale = (1f - 0.08f * absP * intensity).coerceIn(0.85f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - 0.45f * absP).coerceIn(0.4f, 1f)
        }

        "wipe" -> {
            if (p > 0f) {
                translationX = 0f
                alpha = (1f - 0.30f * p).coerceIn(0.4f, 1f)
            }
        }

        "zoom_fade" -> {
            val scale = (1f - 0.35f * absP * intensity).coerceIn(0.65f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - absP).coerceIn(0f, 1f)
        }

        "throw" -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationZ = 28f * p * intensity
            translationY = absP * 36f * density * intensity
            val scale = (1f - 0.12f * absP * intensity).coerceIn(0.8f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - 0.20f * absP).coerceIn(0.5f, 1f)
        }

        "depth_stack" -> {
            if (p < 0f) {
                // Workspace pulls the entering page partway towards the
                // center (translationX = +p * w * 0.52 * intensity on top of
                // the natural slide) while it sinks and fades in.
                translationX = -p * pageWidth + p * pageWidth * 0.52f * intensity
                val scale = (1f - 0.24f * absP * intensity).coerceIn(0.65f, 1f)
                scaleX = scale
                scaleY = scale
                alpha = (1f - absP).coerceIn(0f, 1f)
            }
        }

        "carousel" -> {
            rotationY = -26f * p * intensity
            translationY = absP * 18f * density * intensity
            val scale = (1f - 0.22f * absP * intensity).coerceIn(0.68f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - 0.35f * absP).coerceIn(0.25f, 1f)
        }

        "windmill" -> {
            transformOrigin = TransformOrigin(0.5f, 1.15f)
            rotationZ = -18f * p * intensity
            translationY = absP * 22f * density * intensity
            alpha = (1f - 0.30f * absP).coerceIn(0.25f, 1f)
        }
    }
}
