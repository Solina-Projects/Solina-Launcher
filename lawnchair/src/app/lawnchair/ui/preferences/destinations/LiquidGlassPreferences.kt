package app.lawnchair.ui.preferences.destinations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexBoxConfig
import androidx.compose.foundation.layout.FlexDirection
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.glass.LiquidGlassConfig
import app.lawnchair.glass.LiquidGlassStyleHelper
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.observeAsState
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.theme.color.tokens.ColorTokens
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.MainSwitchPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R

@Composable
fun LiquidGlassPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val enabledAdapter = prefs.liquidGlassEnabled.getAdapter()

    val preset by prefs.liquidGlassPreset.observeAsState()
    val tintSwatch by prefs.liquidGlassTintSwatch.observeAsState()

    val liveConfig = remember(enabledAdapter.state.value, preset, tintSwatch) {
        val optics = app.lawnchair.glass.LiquidGlassStyleHelper.opticsForPreset(preset)
        LiquidGlassConfig(
            enabled = enabledAdapter.state.value,
            preset = preset,
            tintSwatch = tintSwatch,
            density = optics.density,
            blurPx = optics.blurPx,
            rimLight = optics.rimLight,
            bevel = optics.bevel,
            refraction = optics.refraction,
            dispersion = optics.dispersion,
            rimWidthDp = optics.rimWidthDp,
            shadow = optics.shadow,
        )
    }

    val swatchEntries = remember {
        listOf(
            ListPreferenceEntry("auto_theme") { stringResource(R.string.liquid_glass_swatch_auto) },
            ListPreferenceEntry("accent") { stringResource(R.string.liquid_glass_swatch_accent) },
            ListPreferenceEntry("clear_white") { stringResource(R.string.liquid_glass_swatch_clear) },
            ListPreferenceEntry("warm_sand") { stringResource(R.string.liquid_glass_swatch_warm) },
            ListPreferenceEntry("sky_ice") { stringResource(R.string.liquid_glass_swatch_sky) },
            ListPreferenceEntry("rose_quartz") { stringResource(R.string.liquid_glass_swatch_rose) },
            ListPreferenceEntry("mint_jade") { stringResource(R.string.liquid_glass_swatch_mint) },
            ListPreferenceEntry("lilac_mist") { stringResource(R.string.liquid_glass_swatch_lilac) },
            ListPreferenceEntry("obsidian_night") { stringResource(R.string.liquid_glass_swatch_obsidian) },
            ListPreferenceEntry("ocean_deep") { stringResource(R.string.liquid_glass_swatch_ocean) },
        )
    }

    // Hoisted: getAdapter() is @Composable, so it must be called here in the
    // composable scope — not inside the onSelectSwatch click callback below.
    val tintSwatchAdapter = prefs.liquidGlassTintSwatch.getAdapter()

    PreferenceLayout(
        label = stringResource(id = R.string.liquid_glass_studio_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        MainSwitchPreference(
            adapter = enabledAdapter,
            label = stringResource(id = R.string.liquid_glass_master_enable_label),
            description = stringResource(id = R.string.liquid_glass_master_enable_desc),
        ) {
            LiquidGlassLivePreviewCard(
                config = liveConfig,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            PreferenceGroup(heading = stringResource(id = R.string.liquid_glass_presets_heading)) {
                LiquidGlassPresetRow(
                    selectedPreset = preset,
                    onSelectPreset = { selectedId ->
                        LiquidGlassStyleHelper.applyPreset(prefs, selectedId)
                    },
                )
                ListPreference(
                    adapter = tintSwatchAdapter,
                    entries = swatchEntries,
                    label = stringResource(id = R.string.liquid_glass_tint_swatch_label),
                )
                LiquidGlassTintSwatchGrid(
                    entries = swatchEntries,
                    selectedSwatch = tintSwatch,
                    onSelectSwatch = { swatchId ->
                        tintSwatchAdapter.onChange(newValue = swatchId)
                    },
                )
            }

            PreferenceGroup {
                ClickablePreference(
                    label = stringResource(id = R.string.settings_reset_section),
                    confirmationText = stringResource(id = R.string.settings_reset_confirm),
                    onClick = {
                        prefs.liquidGlassTintSwatch.set(prefs.liquidGlassTintSwatch.defaultValue)
                        prefs.liquidGlassPreset.set(prefs.liquidGlassPreset.defaultValue)
                    },
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassLivePreviewCard(
    config: LiquidGlassConfig,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = LiquidGlassStyleHelper.isDarkConfiguration(context)
    val accentColor = remember(context) { ColorTokens.ColorAccent.resolveColor(context) }
    val baseTint = remember(config.tintSwatch, isDark, accentColor) {
        LiquidGlassStyleHelper.resolveTintColor(config.tintSwatch, isDark, 0, accentColor)
    }
    val previewTitle = stringResource(id = R.string.liquid_glass_preview_card_title)
    val previewSubtitle = stringResource(
        id = R.string.liquid_glass_preview_card_metrics,
        (config.rimLight * 100).toInt(),
        (config.refraction * 100).toInt(),
        (config.dispersion * 100).toInt(),
    )
    val searchHint = stringResource(id = R.string.liquid_glass_preview_search_hint)

    Surface(
        shape = RoundedCornerShape(28.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(RoundedCornerShape(28.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0F172A),
                            Color(0xFF1E1B4B),
                            Color(0xFF0D9488),
                            Color(0xFF4C1D95),
                        ),
                    ),
                ),
        ) {
            Canvas(
                // Progressive blur: the backdrop orbs stay sharp at the top and
                // soften toward the bottom edge of the preview card.
                // No-op below Android 13.
                modifier = Modifier
                    .fillMaxSize()
                    .blur {
                        blurRadiusSpec = BlurRadiusSpec.verticalGradient(
                            listOf(
                                BlurStop(fraction = 0.55f, radius = 0.dp),
                                BlurStop(fraction = 1f, radius = 12.dp),
                            ),
                        )
                    },
            ) {
                // Colorful backdrop orbs so optical refraction, bevel, and rim light stand out vividly
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(size.width * 0.22f, size.height * 0.28f),
                        radius = size.minDimension * 0.45f,
                    ),
                    radius = size.minDimension * 0.45f,
                    center = Offset(size.width * 0.22f, size.height * 0.28f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF43F5E).copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.36f),
                        radius = size.minDimension * 0.42f,
                    ),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.78f, size.height * 0.36f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFBBF24).copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.50f, size.height * 0.78f),
                        radius = size.minDimension * 0.48f,
                    ),
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.50f, size.height * 0.78f),
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val densityScale = density
                val hPad = 20.dp.toPx()

                // 1. Top Liquid Glass Slab Card
                val cardTop = 16.dp.toPx()
                val cardBottom = 96.dp.toPx()
                val cardRadius = 24.dp.toPx()
                val cardDrawable = app.lawnchair.glass.LiquidGlassDrawable(
                    config = config,
                    baseTintColor = baseTint,
                    accentColor = accentColor,
                    isDarkTheme = isDark,
                    densityScale = densityScale,
                    cornerRadiusPx = cardRadius,
                )
                cardDrawable.setBounds(
                    hPad.toInt(),
                    cardTop.toInt(),
                    (size.width - hPad).toInt(),
                    cardBottom.toInt(),
                )

                // 2. Middle Liquid Glass Search Pill
                val qsbTop = 108.dp.toPx()
                val qsbBottom = 152.dp.toPx()
                val qsbRadius = 22.dp.toPx()
                val qsbDrawable = app.lawnchair.glass.LiquidGlassDrawable(
                    config = config,
                    baseTintColor = baseTint,
                    accentColor = accentColor,
                    isDarkTheme = isDark,
                    densityScale = densityScale,
                    cornerRadiusPx = qsbRadius,
                )
                qsbDrawable.setBounds(
                    (hPad + 8.dp.toPx()).toInt(),
                    qsbTop.toInt(),
                    (size.width - hPad - 8.dp.toPx()).toInt(),
                    qsbBottom.toInt(),
                )

                // 3. Bottom Liquid Glass Dock Bar
                val dockTop = 164.dp.toPx()
                val dockBottom = 216.dp.toPx()
                val dockRadius = 26.dp.toPx()
                val dockDrawable = app.lawnchair.glass.LiquidGlassDrawable(
                    config = config,
                    baseTintColor = baseTint,
                    accentColor = accentColor,
                    isDarkTheme = isDark,
                    densityScale = densityScale,
                    cornerRadiusPx = dockRadius,
                )
                dockDrawable.setBounds(
                    hPad.toInt(),
                    dockTop.toInt(),
                    (size.width - hPad).toInt(),
                    dockBottom.toInt(),
                )

                drawIntoCanvas { canvas ->
                    cardDrawable.draw(canvas.nativeCanvas)
                    qsbDrawable.draw(canvas.nativeCanvas)
                    dockDrawable.draw(canvas.nativeCanvas)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 34.dp, vertical = 26.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = previewTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = previewSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "G   $searchHint",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.90f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val iconColors = listOf(
                        Color(0xFF38BDF8),
                        Color(0xFF34D399),
                        Color(0xFFF472B6),
                        Color(0xFFFBBF24),
                    )
                    iconColors.forEach { dotColor ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(dotColor.copy(alpha = 0.88f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassPresetRow(
    selectedPreset: String,
    onSelectPreset: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val presets = listOf(
        "lumno" to stringResource(id = R.string.liquid_glass_preset_lumno),
        "clear" to stringResource(id = R.string.liquid_glass_preset_clear),
        "frosted" to stringResource(id = R.string.liquid_glass_preset_frosted),
        "thick_slab" to stringResource(id = R.string.liquid_glass_preset_thick_slab),
        "vivid" to stringResource(id = R.string.liquid_glass_preset_vivid),
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        presets.forEach { (id, label) ->
            val isSelected = selectedPreset == id
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    },
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectPreset(id) },
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/**
 * A wrapping color grid of the liquid glass tint swatches, laid out with the
 * stable [FlexBox] layout so swatches flow onto multiple lines on narrow
 * screens. Tapping a swatch applies it immediately.
 */
@Composable
private fun LiquidGlassTintSwatchGrid(
    entries: List<ListPreferenceEntry<String>>,
    selectedSwatch: String,
    onSelectSwatch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = LiquidGlassStyleHelper.isDarkConfiguration(context)
    val accentColor = remember(context) { ColorTokens.ColorAccent.resolveColor(context) }

    FlexBox(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        config = FlexBoxConfig {
            direction(FlexDirection.Row)
            wrap(FlexWrap.Wrap)
            gap(12.dp)
        },
    ) {
        entries.forEach { entry ->
            LiquidGlassSwatchDot(
                entry = entry,
                isSelected = entry.value == selectedSwatch,
                isDark = isDark,
                accentColor = accentColor,
                onSelect = { onSelectSwatch(entry.value) },
            )
        }
    }
}

@Composable
private fun LiquidGlassSwatchDot(
    entry: ListPreferenceEntry<String>,
    isSelected: Boolean,
    isDark: Boolean,
    accentColor: Int,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = remember(entry.value, isDark, accentColor) {
        Color(LiquidGlassStyleHelper.resolveTintColor(entry.value, isDark, 0, accentColor))
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(tint)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape,
            )
            .clickable { onSelect() },
    )
}
