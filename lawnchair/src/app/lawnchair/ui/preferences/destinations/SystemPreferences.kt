package app.lawnchair.ui.preferences.destinations

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.asState
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.theme.color.ColorOption
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.NotificationDotsPreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorContrastWarning
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.notificationDotsEnabled
import app.lawnchair.ui.preferences.components.notificationServiceEnabled
import app.lawnchair.ui.preferences.data.liveinfo.liveInformationManager
import app.lawnchair.ui.preferences.navigation.AppLock
import app.lawnchair.ui.preferences.navigation.BackupAndRestore
import app.lawnchair.ui.preferences.navigation.ExperimentalFeatures
import app.lawnchair.ui.preferences.navigation.Permissions
import app.lawnchair.util.isDefaultLauncher
import com.android.launcher3.BuildConfig
import com.android.launcher3.R

@Composable
fun SystemPreferences(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val liveInfoManager = liveInformationManager()

    PreferenceLayout(
        label = stringResource(id = R.string.settings_system_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        SectionHeader(
            style = SectionStyle.System,
            status = stringResource(
                if (context.isDefaultLauncher()) R.string.header_default_launcher else R.string.header_not_default_launcher,
            ),
        )
        PreferenceGroup(heading = stringResource(id = R.string.settings_privacy_heading)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.app_lock_title),
                icon = Icons.Rounded.Lock,
                destination = AppLock,
                subtitle = stringResource(id = R.string.app_lock_description),
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.settings_permissions_label),
                icon = Icons.Rounded.VerifiedUser,
                destination = Permissions,
                subtitle = stringResource(id = R.string.settings_permissions_description),
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.backup_and_restore_label),
                icon = Icons.Rounded.Backup,
                destination = BackupAndRestore,
                subtitle = stringResource(id = R.string.backup_and_restore_description),
            )
        }
        PreferenceGroup {
            SwitchPreference(
                adapter = prefs.allowRotation.getAdapter(),
                label = stringResource(id = R.string.home_screen_rotation_label),
                description = stringResource(id = R.string.home_screen_rotation_description),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.regional_settings)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClickablePreference(
                    label = stringResource(id = R.string.app_language_label),
                    subtitle = stringResource(id = R.string.app_language_description),
                ) {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        },
                    )
                }
            }
            SmartspaceCalendarPreference()
            SwitchPreference(
                adapter = prefs2.smartspacePersianNumerals.getAdapter(),
                label = stringResource(id = R.string.persian_numerals_label),
                description = stringResource(id = R.string.persian_numerals_description),
            )
        }
        val notificationEnabled by remember { notificationDotsEnabled(context) }.collectAsStateWithLifecycle(initialValue = false)
        val serviceEnabled = notificationServiceEnabled()
        val showNotificationCountAdapter = prefs2.showNotificationCount.getAdapter()
        val showNotificationCount = showNotificationCountAdapter.state.value
        val dotColor = prefs2.notificationDotColor.asState().value
        val dotTextColor = prefs2.notificationDotTextColor.asState().value

        PreferenceGroup(heading = stringResource(id = R.string.notification_dots)) {
            NotificationDotsPreference(enabled = notificationEnabled, serviceEnabled = serviceEnabled)
            val canDisplayNotificationDot = notificationEnabled && serviceEnabled
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                ColorPreference(preference = prefs2.notificationDotColor)
            }
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                SwitchPreference(
                    adapter = showNotificationCountAdapter,
                    label = stringResource(id = R.string.show_notification_count),
                )
            }
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                SwitchPreference(
                    adapter = prefs.solimaShortcutBadges.getAdapter(),
                    label = stringResource(id = R.string.solina_shortcut_badges),
                    description = stringResource(id = R.string.solina_shortcut_badges_desc),
                )
            }
            ExpandAndShrink(visible = canDisplayNotificationDot && showNotificationCount) {
                ColorPreference(preference = prefs2.notificationDotTextColor)
            }
            ExpandAndShrink(visible = canDisplayNotificationDot && showNotificationCount) {
                NotificationDotColorContrastWarnings(
                    dotColor = dotColor,
                    dotTextColor = dotTextColor,
                )
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.settings_ui_customization_heading)) {
            SwitchPreference(
                adapter = prefs.settingsColorfulIcons.getAdapter(),
                label = stringResource(id = R.string.settings_colorful_icons_label),
                description = stringResource(id = R.string.settings_colorful_icons_desc),
            )
            SwitchPreference(
                adapter = prefs.settingsStepperSliders.getAdapter(),
                label = stringResource(id = R.string.settings_stepper_sliders_label),
                description = stringResource(id = R.string.settings_stepper_sliders_desc),
            )
            SwitchPreference(
                adapter = prefs.livePreviewsInSettings.getAdapter(),
                label = stringResource(id = R.string.live_previews_in_settings_label),
                description = stringResource(id = R.string.live_previews_in_settings_desc),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.updater)) {
            if (BuildConfig.APPLICATION_ID.contains("nightly")) {
                SwitchPreference(
                    adapter = prefs2.autoUpdaterNightly.getAdapter(),
                    label = stringResource(id = R.string.auto_updater_label),
                    description = stringResource(id = R.string.auto_updater_description),
                )
            }
            SwitchPreference(
                adapter = liveInfoManager.enabled.getAdapter(),
                label = stringResource(id = R.string.live_information_label),
                description = stringResource(id = R.string.live_information_description),
            )
        }
        PreferenceGroup {
            NavigationActionPreference(
                label = stringResource(id = R.string.experimental_features_label),
                icon = Icons.Rounded.Science,
                destination = ExperimentalFeatures,
            )
        }
    }
}

@Composable
private fun NotificationDotColorContrastWarnings(
    dotColor: ColorOption,
    dotTextColor: ColorOption,
    modifier: Modifier = Modifier,
) {
    val dotColorIsDynamic = when (dotColor) {
        is ColorOption.SystemAccent,
        is ColorOption.WallpaperPrimary,
        is ColorOption.Default,
        -> true

        else -> false
    }

    if (dotColorIsDynamic && dotTextColor !is ColorOption.Default) {
        WarningPreference(
            text = stringResource(id = R.string.notification_dots_color_contrast_warning_sometimes),
            modifier = modifier,
        )
    } else {
        ColorContrastWarning(
            foregroundColor = dotTextColor,
            backgroundColor = dotColor,
            text = stringResource(id = R.string.notification_dots_color_contrast_warning_always),
            modifier = modifier,
        )
    }
}
