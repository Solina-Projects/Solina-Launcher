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

import android.app.DatePickerDialog
import android.content.Context
import android.util.AttributeSet
import app.lawnchair.feed.JalaliDate.toPersianDigits
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Days left until a date the user picks. Tap the card to change the date. */
class CountdownCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SolinaFeedCardView(context, attrs, defStyleAttr) {

    override val cardTitleRes: Int = R.string.solina_feed_card_countdown

    private val prefs = context.getSharedPreferences("solina_feed", Context.MODE_PRIVATE)

    init {
        setOnClickListener { pickDate() }
    }

    override fun refreshContent() {
        contentLayout.removeAllViews()
        val target = prefs.getLong(KEY_TARGET, 0L)
        if (target == 0L) {
            contentLayout.addView(makeBodyText(context.getString(R.string.solina_feed_countdown_empty)))
            return
        }
        val days = TimeUnit.MILLISECONDS.toDays(target - startOfToday()).toInt()
        val text = when {
            days > 0 -> resources.getQuantityString(R.plurals.solina_feed_countdown_days, days, days)
            days == 0 -> context.getString(R.string.solina_feed_countdown_today)
            else -> resources.getQuantityString(R.plurals.solina_feed_countdown_ago, -days, -days)
        }
        val persian = resources.configuration.locales[0].language == "fa"
        contentLayout.addView(
            makeBodyText(if (persian) text.toPersianDigits() else text).apply {
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 22f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(resolveThemeColor(android.R.attr.textColorPrimary))
            },
        )
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun pickDate() {
        val now = Calendar.getInstance().apply {
            val saved = prefs.getLong(KEY_TARGET, 0L)
            if (saved != 0L) timeInMillis = saved
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val chosen = Calendar.getInstance().apply {
                    clear()
                    set(year, month, day)
                }
                prefs.edit().putLong(KEY_TARGET, chosen.timeInMillis).apply()
                refreshContent()
            },
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH),
            now.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    private companion object {
        const val KEY_TARGET = "countdown_target"
    }
}
