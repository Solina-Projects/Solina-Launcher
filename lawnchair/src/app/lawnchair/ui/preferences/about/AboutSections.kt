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

package app.lawnchair.ui.preferences.about

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.preferences.destinations.SearchRoute
import app.lawnchair.ui.preferences.navigation.AppLock
import app.lawnchair.ui.preferences.navigation.BackupAndRestore
import app.lawnchair.ui.preferences.navigation.Folders
import app.lawnchair.ui.preferences.navigation.Gestures
import app.lawnchair.ui.preferences.navigation.HomeScreen
import app.lawnchair.ui.preferences.navigation.LiquidGlass
import app.lawnchair.ui.preferences.navigation.Permissions
import app.lawnchair.ui.preferences.navigation.PreferenceRoute
import app.lawnchair.ui.preferences.navigation.Search
import app.lawnchair.ui.preferences.navigation.Smartspace
import app.lawnchair.util.isDefaultLauncher
import app.lawnchair.util.restartLauncher
import com.android.launcher3.R
import kotlinx.coroutines.launch

private const val TELEGRAM_URL = "https://t.me/N2Solina"
private const val SOURCE_URL = "https://github.com/Solina-Projects/Solina-Launcher"
private const val PROJECTS_URL = "https://github.com/Solina-Projects"

private data class Feature(
    val icon: ImageVector,
    @StringRes val label: Int,
    val route: PreferenceRoute,
)

private val features = listOf(
    Feature(Icons.Rounded.DynamicFeed, R.string.solina_feed_enable, HomeScreen),
    Feature(Icons.Rounded.BlurOn, R.string.liquid_glass_studio_title, LiquidGlass),
    Feature(Icons.Rounded.Gesture, R.string.gestures_label, Gestures),
    Feature(Icons.Rounded.Lock, R.string.app_lock_title, AppLock),
    Feature(Icons.Rounded.Search, R.string.about_feature_search, Search(SearchRoute.DRAWER_SEARCH)),
    Feature(Icons.Rounded.Folder, R.string.folders_label, Folders),
    Feature(Icons.Rounded.Today, R.string.smartspace_widget, Smartspace),
    Feature(Icons.Rounded.VerifiedUser, R.string.settings_permissions_label, Permissions),
)

/** What the launcher is, and a card for each of its features that opens it. */
@Composable
internal fun AboutFeatures(modifier: Modifier = Modifier) {
    val navController = LocalNavController.current
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.about_solina_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        PreferenceGroup(heading = stringResource(R.string.about_features_heading)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                features.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { feature ->
                            Surface(
                                onClick = { navController.navigate(route = feature.route) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(20.dp),
                                color = colors.primaryContainer,
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Icon(
                                        imageVector = feature.icon,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(feature.label),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onPrimaryContainer,
                                        minLines = 2,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Default launcher, restart, backup and the full reset. */
@Composable
internal fun AboutTools(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 0: closed, 1: what will happen, 2: last chance.
    var resetStep by rememberSaveable { mutableIntStateOf(0) }

    PreferenceGroup(modifier = modifier, heading = stringResource(R.string.about_tools_heading)) {
        LinkRow(
            icon = Icons.Rounded.Home,
            title = stringResource(R.string.about_default_title),
            summary = stringResource(
                if (context.isDefaultLauncher()) R.string.about_default_yes else R.string.about_default_no,
            ),
            onClick = { context.open(Intent(Settings.ACTION_HOME_SETTINGS)) },
        )
        LinkRow(
            icon = Icons.Rounded.Refresh,
            title = stringResource(R.string.about_restart),
            summary = stringResource(R.string.about_restart_summary),
            onClick = { restartLauncher(context) },
        )
        NavigationActionPreference(
            label = stringResource(R.string.backup_and_restore_label),
            destination = BackupAndRestore,
            icon = Icons.Rounded.Backup,
        )
        LinkRow(
            icon = Icons.Rounded.RestartAlt,
            title = stringResource(R.string.about_reset),
            summary = stringResource(R.string.about_reset_summary),
            onClick = { resetStep = 1 },
        )
    }

    if (resetStep > 0) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text(stringResource(R.string.about_reset)) },
            text = {
                Text(stringResource(if (resetStep == 1) R.string.about_reset_first else R.string.about_reset_second))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (resetStep == 1) {
                            resetStep = 2
                        } else {
                            resetStep = 0
                            scope.launch {
                                resetLauncherSettings(context)
                                restartLauncher(context)
                            }
                        }
                    },
                ) {
                    Text(
                        stringResource(
                            if (resetStep == 1) R.string.about_reset_continue else R.string.about_reset_confirm_button,
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

/** The developer, under the project name only, and the projects. */
@Composable
internal fun AboutDeveloper(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        PreferenceGroup(heading = stringResource(R.string.about_developer_heading)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(colors.primaryContainer, colors.surfaceContainer)))
                    .padding(18.dp),
            ) {
                Text(
                    text = "Solina",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Text(
                    text = stringResource(R.string.developer_credit_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            LinkRow(
                icon = Icons.AutoMirrored.Rounded.Send,
                title = stringResource(R.string.about_telegram),
                summary = "t.me/N2Solina",
                onClick = { context.openLink(TELEGRAM_URL) },
            )
            LinkRow(
                icon = Icons.Rounded.Code,
                title = stringResource(R.string.about_github),
                summary = "github.com/Solina-Projects",
                onClick = { context.openLink(PROJECTS_URL) },
            )
        }
        PreferenceGroup(heading = stringResource(R.string.about_projects_heading)) {
            LinkRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.about_source),
                summary = "Solina-Projects/Solina-Launcher",
                onClick = { context.openLink(SOURCE_URL) },
            )
            LinkRow(
                icon = Icons.Rounded.Apps,
                title = stringResource(R.string.about_more_apps),
                summary = "github.com/Solina-Projects",
                onClick = { context.openLink(PROJECTS_URL) },
            )
        }
    }
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    PreferenceTemplate(
        title = { Text(text = title) },
        description = { Text(text = summary) },
        startWidget = {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        modifier = modifier,
        onClick = onClick,
    )
}

private fun Context.openLink(url: String) = open(Intent(Intent.ACTION_VIEW, url.toUri()))

private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Nothing on this device can open it.
    }
}
