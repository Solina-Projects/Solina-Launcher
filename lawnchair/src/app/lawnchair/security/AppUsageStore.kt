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

package app.lawnchair.security

import android.content.Context

/**
 * Counts how often each app is opened from this launcher and when it was opened last. Kept on
 * the phone only and used to rank search results, for the "most used" order and to find apps
 * that were not opened for a long time. No usage-access permission is needed.
 */
object AppUsageStore {
    private const val PREFS = "solina_app_usage"
    private const val LAST_PREFIX = "last:"
    private const val KEY_SINCE = "tracking_since"
    private val counts = HashMap<String, Int>()
    private val lastOpened = HashMap<String, Long>()
    private var since = 0L
    private var loaded = false

    @Synchronized
    fun ensure(context: Context) {
        if (loaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.all.forEach { (key, value) ->
            when {
                key == KEY_SINCE && value is Long -> since = value
                key.startsWith(LAST_PREFIX) && value is Long -> lastOpened[key.removePrefix(LAST_PREFIX)] = value
                value is Int -> counts[key] = value
            }
        }
        if (since == 0L) {
            since = System.currentTimeMillis()
            prefs.edit().putLong(KEY_SINCE, since).apply()
        }
        loaded = true
    }

    @Synchronized
    fun record(context: Context, packageName: String) {
        ensure(context)
        val next = (counts[packageName] ?: 0) + 1
        val now = System.currentTimeMillis()
        counts[packageName] = next
        lastOpened[packageName] = now
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(packageName, next).putLong(LAST_PREFIX + packageName, now).apply()
    }

    @Synchronized
    fun count(packageName: String?): Int = if (packageName == null) 0 else counts[packageName] ?: 0

    /** 0 when the app was never opened since counting started. */
    @Synchronized
    fun lastOpened(packageName: String?): Long = if (packageName == null) 0L else lastOpened[packageName] ?: 0L

    /** How long, in milliseconds, launches have been counted. */
    @Synchronized
    fun trackedForMs(): Long = if (since == 0L) 0L else System.currentTimeMillis() - since
}
