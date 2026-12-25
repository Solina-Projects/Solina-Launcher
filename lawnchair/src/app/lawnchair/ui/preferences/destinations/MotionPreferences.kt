package app.lawnchair.ui.preferences.destinations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.LawnchairApp
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.AppOpenStylePreview
import app.lawnchair.ui.preferences.components.HomeScrollEffectPreview
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.OverlayHandlerPreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PlayablePreview
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.layout.ResetSectionPreference
import app.lawnchair.ui.preferences.components.layout.reset
import app.lawnchair.ui.preferences.navigation.Gestures
import app.lawnchair.ui.preferences.navigation.Quickstep
import com.android.launcher3.BuildConfig
import com.android.launcher3.R

@Composable
fun MotionPreferences(modifier: Modifier = Modifier) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val showLivePreview = prefs.livePreviewsInSettings.getAdapter().state.value
    val solinaMotionEnabled = prefs.solimaMotion.getAdapter().state.value
    val openAnimStyleEntries = remember {
        listOf(
            ListPreferenceEntry("dock_morph") { stringResource(R.string.drawer_anim_style_dock_morph) },
            ListPreferenceEntry("cascade_wave") { stringResource(R.string.drawer_anim_style_cascade_wave) },
            ListPreferenceEntry("instant_snap") { stringResource(R.string.drawer_anim_style_instant_snap) },
            ListPreferenceEntry("classic") { stringResource(R.string.drawer_anim_style_classic) },
        )
    }

    val pageTransitionEntries = remember {
        listOf(
            ListPreferenceEntry("none") { stringResource(R.string.workspace_transition_none) },
            ListPreferenceEntry("simple") { stringResource(R.string.workspace_transition_simple) },
            ListPreferenceEntry("zoom") { stringResource(R.string.workspace_transition_zoom) },
            ListPreferenceEntry("accordion") { stringResource(R.string.workspace_transition_accordion) },
            ListPreferenceEntry("flip") { stringResource(R.string.workspace_transition_flip) },
            ListPreferenceEntry("depth") { stringResource(R.string.workspace_transition_depth_effect) },
            ListPreferenceEntry("cube") { stringResource(R.string.workspace_transition_cube) },
            ListPreferenceEntry("card_stack") { stringResource(R.string.workspace_transition_card_stack) },
            ListPreferenceEntry("tablet") { stringResource(R.string.workspace_transition_tablet) },
            ListPreferenceEntry("revolving_door") { stringResource(R.string.workspace_transition_revolving_door) },
            ListPreferenceEntry("flip_vertical") { stringResource(R.string.workspace_transition_flip_vertical) },
            ListPreferenceEntry("in_and_out") { stringResource(R.string.workspace_transition_in_and_out) },
            ListPreferenceEntry("glass") { stringResource(R.string.workspace_transition_glass) },
            ListPreferenceEntry("wipe") { stringResource(R.string.workspace_transition_wipe) },
            ListPreferenceEntry("zoom_fade") { stringResource(R.string.workspace_transition_zoom_fade) },
            ListPreferenceEntry("throw") { stringResource(R.string.workspace_transition_throw) },
            ListPreferenceEntry("depth_stack") { stringResource(R.string.workspace_transition_depth) },
            ListPreferenceEntry("carousel") { stringResource(R.string.workspace_transition_carousel) },
            ListPreferenceEntry("windmill") { stringResource(R.string.workspace_transition_windmill) },
        )
    }
    val pageTransitionAdapter = prefs.workspacePageTransition.getAdapter()
    val transitionIntensityAdapter = prefs.workspaceTransitionIntensity.getAdapter()

    PreferenceLayout(
        label = stringResource(id = R.string.settings_motion_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        SectionHeader(
            style = SectionStyle.Motion,
            status = stringResource(
                if (solinaMotionEnabled) R.string.header_motion_on else R.string.header_motion_off,
            ),
        )
        PreferenceGroup {
            SwitchPreference(
                adapter = prefs.solimaMotion.getAdapter(),
                label = stringResource(id = R.string.solima_motion_label),
                description = stringResource(id = R.string.solima_motion_summary),
            )
        }
        PreferenceGroup {
            NavigationActionPreference(
                label = stringResource(id = R.string.gestures_label),
                icon = Icons.Rounded.Gesture,
                destination = Gestures,
                subtitle = stringResource(id = R.string.gestures_description),
            )
            if (LawnchairApp.isQuickstepBuild || LawnchairApp.isRecentsEnabled || BuildConfig.DEBUG) {
                NavigationActionPreference(
                    label = stringResource(id = R.string.quickstep_label),
                    icon = Icons.Rounded.ViewCarousel,
                    destination = Quickstep,
                    subtitle = stringResource(id = R.string.quickstep_description),
                )
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.settings_app_animations_heading)) {
            // Solina app-open animation styles + global animation speed (batch 2).
            val appOpenStyleEntries = remember {
                listOf(
                    ListPreferenceEntry("system") { stringResource(R.string.app_open_animation_system) },
                    ListPreferenceEntry("circle") { stringResource(R.string.app_open_animation_circle) },
                    ListPreferenceEntry("adaptive_icon") { stringResource(R.string.app_open_animation_adaptive_icon) },
                    ListPreferenceEntry("reveal") { stringResource(R.string.app_open_animation_reveal) },
                    ListPreferenceEntry("slide_up") { stringResource(R.string.app_open_animation_slide_up) },
                    ListPreferenceEntry("zoom") { stringResource(R.string.app_open_animation_zoom) },
                    ListPreferenceEntry("blink") { stringResource(R.string.app_open_animation_blink) },
                    ListPreferenceEntry("slide_left") { stringResource(R.string.app_open_animation_slide_left) },
                )
            }
            val appOpenStyleAdapter = prefs.appOpenAnimationStyle.getAdapter()
            val animationSpeedEntries = remember {
                listOf(
                    ListPreferenceEntry("relaxed") { stringResource(R.string.animation_speed_relaxed) },
                    ListPreferenceEntry("fast") { stringResource(R.string.animation_speed_fast) },
                )
            }
            val animationSpeedAdapter = prefs.solinaAnimationSpeed.getAdapter()
            ListPreference(
                adapter = appOpenStyleAdapter,
                entries = appOpenStyleEntries,
                label = stringResource(id = R.string.app_open_animation_label),
            )
            ListPreference(
                adapter = animationSpeedAdapter,
                entries = animationSpeedEntries,
                label = stringResource(id = R.string.animation_speed_label),
            )
            ExpandAndShrink(visible = showLivePreview) {
                PlayablePreview {
                    AppOpenStylePreview(
                        style = appOpenStyleAdapter.state.value,
                        speed = animationSpeedAdapter.state.value,
                        motionEnabled = solinaMotionEnabled,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            OverlayHandlerPreference(
                adapter = prefs2.closingAppOverlay.getAdapter(),
                label = stringResource(id = R.string.app_closing_animation),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.workspace_page_transition_label)) {
            ListPreference(
                adapter = pageTransitionAdapter,
                entries = pageTransitionEntries,
                label = stringResource(id = R.string.workspace_page_transition_label),
            )
            ExpandAndShrink(visible = pageTransitionAdapter.state.value != "none") {
                SliderPreference(
                    label = stringResource(id = R.string.workspace_transition_intensity_label),
                    adapter = transitionIntensityAdapter,
                    step = 0.1f,
                    valueRange = 0.5f..1.5f,
                    showAsPercentage = true,
                )
            }
            ExpandAndShrink(visible = showLivePreview && pageTransitionAdapter.state.value != "none") {
                PlayablePreview {
                    HomeScrollEffectPreview(
                        effect = pageTransitionAdapter.state.value,
                        intensity = transitionIntensityAdapter.state.value,
                        motionEnabled = solinaMotionEnabled,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
        val openAnimStyleAdapter = prefs.drawerOpenAnimationStyle.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.drawer_open_animation_heading)) {
            ListPreference(
                adapter = openAnimStyleAdapter,
                entries = openAnimStyleEntries,
                label = stringResource(id = R.string.drawer_open_animation_style_label),
            )
            SliderPreference(
                label = stringResource(id = R.string.drawer_animation_speed_label),
                adapter = prefs.drawerAnimationSpeedFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0.7f..1.5f,
                showAsPercentage = true,
            )
            ExpandAndShrink(visible = openAnimStyleAdapter.state.value != "classic") {
                Column {
                    SliderPreference(
                        label = stringResource(id = R.string.drawer_dock_rise_factor_label),
                        adapter = prefs.drawerDockRiseFactor.getAdapter(),
                        step = 0.05f,
                        valueRange = 0.30f..0.85f,
                        showAsPercentage = true,
                    )
                    SliderPreference(
                        label = stringResource(id = R.string.drawer_cascade_stagger_label),
                        adapter = prefs.drawerCascadeStaggerFactor.getAdapter(),
                        step = 0.1f,
                        valueRange = 0.0f..2.0f,
                        showAsPercentage = true,
                    )
                    SwitchPreference(
                        adapter = prefs.drawerOpenSpringBounce.getAdapter(),
                        label = stringResource(id = R.string.drawer_open_spring_bounce_label),
                        description = stringResource(id = R.string.drawer_open_spring_bounce_summary),
                    )
                    SwitchPreference(
                        adapter = prefs.drawerIconScaleBloom.getAdapter(),
                        label = stringResource(id = R.string.drawer_icon_scale_bloom_label),
                        description = stringResource(id = R.string.drawer_icon_scale_bloom_summary),
                    )
                }
            }
        }
        ResetSectionPreference {
            prefs.solimaMotion.reset()
            prefs.appOpenAnimationStyle.reset()
            prefs.solinaAnimationSpeed.reset()
            prefs.workspacePageTransition.reset()
            prefs.workspaceTransitionIntensity.reset()
            prefs.drawerOpenAnimationStyle.reset()
            prefs.drawerAnimationSpeedFactor.reset()
            prefs.drawerDockRiseFactor.reset()
            prefs.drawerCascadeStaggerFactor.reset()
            prefs.drawerOpenSpringBounce.reset()
            prefs.drawerIconScaleBloom.reset()
            prefs2.closingAppOverlay.set(prefs2.closingAppOverlay.defaultValue)
        }
    }
}
