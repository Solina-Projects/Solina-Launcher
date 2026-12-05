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

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R

private data class PermissionRow(
    val label: Int,
    val reason: Int,
    /** Null for notification access, which is not a runtime permission. */
    val permission: String?,
)

private val permissionRows = listOf(
    PermissionRow(R.string.permission_notifications, R.string.permission_notifications_reason, null),
    PermissionRow(R.string.permission_contacts, R.string.permission_contacts_reason, Manifest.permission.READ_CONTACTS),
    PermissionRow(R.string.permission_calendar, R.string.permission_calendar_reason, Manifest.permission.READ_CALENDAR),
    PermissionRow(R.string.permission_sms, R.string.permission_sms_reason, Manifest.permission.READ_SMS),
    PermissionRow(R.string.permission_location, R.string.permission_location_reason, Manifest.permission.ACCESS_COARSE_LOCATION),
)

/** What each sensitive permission is used for, and whether it is granted. */
@Composable
fun PermissionsPreferences(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var resumeCount by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumeCount++
        onPauseOrDispose {}
    }

    PreferenceLayout(
        label = stringResource(id = R.string.settings_permissions_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup {
            permissionRows.forEach { row ->
                val granted = remember(resumeCount) { isGranted(context, row.permission) }
                val state = stringResource(
                    id = if (granted) R.string.permission_granted else R.string.permission_not_granted,
                )
                ClickablePreference(
                    label = stringResource(id = row.label),
                    subtitle = state + " · " + stringResource(id = row.reason),
                    onClick = { openPermissionSettings(context, row.permission) },
                )
            }
        }
    }
}

private fun isGranted(context: Context, permission: String?): Boolean = if (permission == null) {
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
} else {
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

private fun openPermissionSettings(context: Context, permission: String?) {
    val intent = if (permission == null) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
    }
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
