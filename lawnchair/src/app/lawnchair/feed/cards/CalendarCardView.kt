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

package app.lawnchair.feed.cards

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.icu.text.SimpleDateFormat
import android.provider.CalendarContract
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.TextView
import androidx.core.content.ContextCompat
import app.lawnchair.feed.FeedCardType
import app.lawnchair.feed.JalaliDate
import app.lawnchair.feed.JalaliDate.toPersianDigits
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Calendar card: today's Jalali date plus today's events from the system
 * calendar. READ_CALENDAR is requested only when the user enables this card
 * (or taps its allow button) — never up front.
 */
class CalendarCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SolinaFeedCardView(context, attrs, defStyleAttr) {

    override val cardTitleRes: Int = R.string.solina_feed_card_calendar

    private val dateView: TextView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setTextColor(resolveThemeColor(android.R.attr.textColorPrimary))
    }

    init {
        contentLayout.addView(dateView)
    }

    override fun refreshContent() {
        dateView.text = JalaliDate.localizedToday(context)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            clearEvents()
            contentLayout.addView(
                makeBodyText(context.getString(R.string.solina_feed_calendar_no_permission)),
            )
            contentLayout.addView(
                makeActionButton(context.getString(R.string.solina_feed_calendar_allow)) {
                    host?.requestCardPermission(FeedCardType.CALENDAR)
                },
            )
            return
        }
        loadInBackground(::readTodayEvents, ::showEvents)
    }

    /** Keeps the date line and removes everything below it. */
    private fun clearEvents() {
        while (contentLayout.childCount > 1) {
            contentLayout.removeViewAt(1)
        }
    }

    private fun showEvents(events: List<String>) {
        clearEvents()
        if (events.isEmpty()) {
            contentLayout.addView(
                makeBodyText(context.getString(R.string.solina_feed_calendar_no_events)),
            )
        } else {
            events.take(3).forEach { event ->
                contentLayout.addView(
                    makeBodyText(event).apply {
                        setPadding(0, dp(4), 0, dp(4))
                        setOnClickListener { openCalendarApp() }
                    },
                )
            }
        }
    }

    private fun openCalendarApp() {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // No calendar app installed.
        }
    }

    private fun readTodayEvents(): List<String> {
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = start + 24L * 60L * 60L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, start)
        ContentUris.appendId(builder, end)
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY,
        )
        val locale = resources.configuration.locales[0]
        val isPersian = locale.language == "fa"
        val timeFormat = SimpleDateFormat("HH:mm", locale)
        val events = mutableListOf<String>()
        try {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val titleIndex = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val allDayIndex = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                while (cursor.moveToNext()) {
                    val title = if (titleIndex >= 0) cursor.getString(titleIndex) ?: "" else ""
                    if (title.isBlank()) continue
                    val allDay = allDayIndex >= 0 && cursor.getInt(allDayIndex) == 1
                    val whenText = if (allDay) {
                        context.getString(R.string.solina_feed_calendar_all_day)
                    } else {
                        val begin = if (beginIndex >= 0) cursor.getLong(beginIndex) else 0L
                        val time = timeFormat.format(Date(begin))
                        if (isPersian) time.toPersianDigits() else time
                    }
                    events.add("$whenText — $title")
                }
            }
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the query.
            return emptyList()
        } catch (_: IllegalArgumentException) {
            return emptyList()
        }
        return events
    }
}
