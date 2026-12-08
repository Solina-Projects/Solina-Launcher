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
 * Counts how often each app is opened from this launcher. Kept on the phone only and used to
 * rank search results and to offer a "most used" order. No usage-access permission is needed.
 */
object AppUsageStore {
    private const val PREFS = "solina_app_usage"
    private val counts = HashMap<String, Int>()
    private var loaded = false

    @Synchronized
    fun ensure(context: Context) {
        if (loaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.all.forEach { (key, value) ->
            if (value is Int) counts[key] = value
        }
        loaded = true
    }

    @Synchronized
    fun record(context: Context, packageName: String) {
        ensure(context)
        val next = (counts[packageName] ?: 0) + 1
        counts[packageName] = next
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(packageName, next).apply()
    }

    @Synchronized
    fun count(packageName: String?): Int = if (packageName == null) 0 else counts[packageName] ?: 0
}
