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

package app.lawnchair.ui.preferences.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.feed.JalaliDate
import app.lawnchair.preferences.observeAsState
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.theme.SunriseSunsetThemeManager
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import com.android.launcher3.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shown under the theme setting only while "Auto (sunrise/sunset)" is
 * selected: today's sunrise/sunset times, and the coarse-location permission
 * (asked only here, never before) when no location is known yet. Tapping the
 * times row re-reads the last known location and recomputes the times.
 */
@Composable
fun SunriseSunsetThemePreference() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val themeChoice by preferenceManager().launcherTheme.observeAsState()
    var refreshTick by remember { mutableIntStateOf(0) }
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            SunriseSunsetThemeManager.updateLocationFromLastKnown(appContext)
            SunriseSunsetThemeManager.refresh(appContext)
            permissionDenied = false
        } else {
            permissionDenied = true
        }
        refreshTick++
    }

    // When the mode is picked, pick up the last known location (if the
    // permission was already granted) and (re)schedule the sunrise/sunset switch.
    LaunchedEffect(themeChoice) {
        if (themeChoice == ThemeChoice.AUTO_SUN) {
            if (SunriseSunsetThemeManager.updateLocationFromLastKnown(appContext)) refreshTick++
            SunriseSunsetThemeManager.refresh(appContext)
        }
    }

    if (themeChoice != ThemeChoice.AUTO_SUN) return

    val dayTimes = remember(refreshTick) { SunriseSunsetThemeManager.dayTimesFor(appContext) }
    val hasLocation = remember(refreshTick) { SunriseSunsetThemeManager.hasLocation(appContext) }
    val isPersian = Locale.getDefault().language == "fa"
    val sunriseText = remember(dayTimes, isPersian) { formatTime(dayTimes.sunriseMillis, isPersian) }
    val sunsetText = remember(dayTimes, isPersian) { formatTime(dayTimes.sunsetMillis, isPersian) }
    val dateText = remember(isPersian) {
        if (isPersian) {
            JalaliDate.todayText()
        } else {
            SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
        }
    }
    val timesLabel = stringResource(
        id = if (dayTimes.isApproximate) {
            R.string.theme_auto_sun_times_approximate
        } else {
            R.string.theme_auto_sun_times
        },
        sunriseText,
        sunsetText,
    )
    val timesSubtitle = dateText + if (hasLocation) {
        " · " + stringResource(id = R.string.theme_auto_sun_location_saved)
    } else {
        ""
    }

    ClickablePreference(
        label = timesLabel,
        subtitle = timesSubtitle,
    ) {
        if (SunriseSunsetThemeManager.updateLocationFromLastKnown(appContext)) {
            SunriseSunsetThemeManager.refresh(appContext)
        }
        refreshTick++
    }

    if (!hasLocation) {
        if (permissionDenied) {
            WarningPreference(text = stringResource(id = R.string.theme_auto_sun_location_denied))
            ClickablePreference(
                label = stringResource(id = R.string.theme_auto_sun_open_settings),
            ) {
                openAppSettings(context)
            }
        } else {
            WarningPreference(text = stringResource(id = R.string.theme_auto_sun_location_needed))
            ClickablePreference(
                label = stringResource(id = R.string.theme_auto_sun_allow_location),
            ) {
                permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
    }
}

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )
}

private fun formatTime(millis: Long, persianDigits: Boolean): String {
    val text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
    return if (persianDigits) text.toPersianDigits() else text
}

private fun String.toPersianDigits(): String {
    val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return map { char -> if (char in '0'..'9') digits[char - '0'] else char }.joinToString("")
}
