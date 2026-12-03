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

package app.lawnchair.theme

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import app.lawnchair.SolinaLauncher
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.ui.preferences.components.ThemeChoice
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Auto night mode by sunrise/sunset.
 *
 * The theme follows the sun: light from sunrise to sunset, dark at night.
 * The location is coarse only, is asked for only when this mode is enabled,
 * and is used solely to compute sunrise/sunset on the device. When no
 * location is known, or the sun does not rise/set that day (polar day or
 * night), a fixed 06:00–18:00 local window is used instead.
 *
 * The switch is driven by an inexact alarm at the next sunrise/sunset plus
 * a synchronous recomputation whenever the theme is read, so the correct
 * theme is applied even if the alarm fires late or the process restarts.
 */
object SunriseSunsetThemeManager {

    const val ACTION_SUNRISE_SUNSET_SWITCH = "app.lawnchair.theme.SUNRISE_SUNSET_SWITCH"

    private const val PREFS_NAME = "solina_sunrise_sunset"
    private const val KEY_LATITUDE = "latitude"
    private const val KEY_LONGITUDE = "longitude"
    private const val KEY_HAS_LOCATION = "has_location"

    /** Fallback window (local time) when no location is known or on polar days/nights. */
    const val FALLBACK_SUNRISE_HOUR = 6
    const val FALLBACK_SUNSET_HOUR = 18

    private const val MILLIS_PER_HOUR = 3_600_000L
    private const val MILLIS_PER_DAY = 86_400_000L

    private val isNightFlowInternal = MutableStateFlow<Boolean?>(null)

    /** Current night state; null until the first [refresh]. */
    val isNightFlow: StateFlow<Boolean?> = isNightFlowInternal.asStateFlow()

    @Volatile
    private var cachedLatitude: Double? = null

    @Volatile
    private var cachedLongitude: Double? = null

    data class DayTimes(
        val sunriseMillis: Long,
        val sunsetMillis: Long,
        /** True when the times come from the fixed fallback window. */
        val isApproximate: Boolean,
    )

    fun hasLocation(context: Context): Boolean = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_HAS_LOCATION, false)

    fun saveLocation(context: Context, latitude: Double, longitude: Double) {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        cachedLatitude = latitude
        cachedLongitude = longitude
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_LATITUDE, latitude.toString())
            .putString(KEY_LONGITUDE, longitude.toString())
            .putBoolean(KEY_HAS_LOCATION, true)
            .apply()
    }

    private fun storedLocation(context: Context): Pair<Double, Double>? {
        val cachedLat = cachedLatitude
        val cachedLon = cachedLongitude
        if (cachedLat != null && cachedLon != null) return cachedLat to cachedLon
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_HAS_LOCATION, false)) return null
        val lat = prefs.getString(KEY_LATITUDE, null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString(KEY_LONGITUDE, null)?.toDoubleOrNull() ?: return null
        cachedLatitude = lat
        cachedLongitude = lon
        return lat to lon
    }

    /**
     * Reads the last known coarse location (no fresh fix is requested) and
     * stores it for the sunrise/sunset calculation. Returns false when the
     * permission is missing or no location is known yet.
     */
    fun updateLocationFromLastKnown(context: Context): Boolean {
        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val locationManager =
            context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        var best: Location? = null
        for (provider in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
            val location = try {
                locationManager.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                return false
            } catch (_: IllegalArgumentException) {
                continue
            } ?: continue
            if (best == null || location.time > best.time) best = location
        }
        val location = best ?: return false
        saveLocation(context, location.latitude, location.longitude)
        return true
    }

    /** Today's sunrise/sunset, or the fixed fallback window when unavailable. */
    fun dayTimesFor(context: Context, dateMillis: Long = System.currentTimeMillis()): DayTimes {
        val location = storedLocation(context.applicationContext)
        if (location != null) {
            SunriseSunsetCalculator.sunTimesFor(location.first, location.second, dateMillis)?.let {
                return DayTimes(it.sunriseMillis, it.sunsetMillis, isApproximate = false)
            }
        }
        val localMidnightMillis = Calendar.getInstance().apply {
            timeInMillis = dateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return DayTimes(
            sunriseMillis = localMidnightMillis + FALLBACK_SUNRISE_HOUR * MILLIS_PER_HOUR,
            sunsetMillis = localMidnightMillis + FALLBACK_SUNSET_HOUR * MILLIS_PER_HOUR,
            isApproximate = true,
        )
    }

    /** True when it is currently night (before sunrise or after sunset). */
    // Batch 6 retry fix: Utilities.java calls this from Java with one argument.
    // The default parameter needs @JvmOverloads so the single-arg overload
    // exists for Java callers (CI: cannot find symbol isNightNow(Context)).
    @JvmStatic
    @JvmOverloads
    fun isNightNow(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val times = dayTimesFor(context, nowMillis)
        return nowMillis < times.sunriseMillis || nowMillis >= times.sunsetMillis
    }

    /** Next sunrise or sunset after [nowMillis], so the switch can be scheduled. */
    fun nextTransitionAfter(context: Context, nowMillis: Long): Long {
        val times = dayTimesFor(context, nowMillis)
        if (nowMillis < times.sunriseMillis) return times.sunriseMillis
        if (nowMillis < times.sunsetMillis) return times.sunsetMillis
        // After today's sunset: tomorrow's sunrise (recomputed for the new date).
        return dayTimesFor(context, nowMillis + MILLIS_PER_DAY).sunriseMillis
    }

    fun isAutoSunEnabled(context: Context): Boolean = PreferenceManager.getInstance(context).launcherTheme.get() == ThemeChoice.AUTO_SUN

    /**
     * Recomputes the night state, publishes it for the Compose theme, and
     * schedules the alarm for the next sunrise/sunset. When the night state
     * flipped while this mode is enabled, the launcher is recreated so the
     * night resources and icon colors reload as well.
     */
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        val night = isNightNow(appContext)
        val previous = isNightFlowInternal.value
        isNightFlowInternal.value = night
        schedule(appContext)
        if (previous != null && previous != night && isAutoSunEnabled(appContext)) {
            Handler(Looper.getMainLooper()).post {
                SolinaLauncher.instance?.recreateIfNotScheduled()
            }
        }
    }

    /** Schedules an inexact alarm for the next sunrise/sunset. */
    fun schedule(context: Context) {
        val appContext = context.applicationContext
        val alarmManager =
            appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = nextTransitionAfter(appContext, System.currentTimeMillis())
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            0,
            Intent(appContext, SunriseSunsetThemeReceiver::class.java)
                .setAction(ACTION_SUNRISE_SUNSET_SWITCH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Inexact on purpose: no exact-alarm permission is needed, and opening
        // the launcher recomputes the theme instantly anyway.
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }
}
