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

import android.content.Context
import android.icu.text.DateFormat
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.TextView
import app.lawnchair.feed.JalaliDate
import app.lawnchair.feed.JalaliDate.toPersianDigits
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R
import java.util.Date

/** Today in both calendars. Needs no permission. */
class TodayCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SolinaFeedCardView(context, attrs, defStyleAttr) {

    override val cardTitleRes: Int = R.string.solina_feed_card_today

    private val primary = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setTextColor(resolveThemeColor(android.R.attr.textColorPrimary))
    }
    private val secondary = makeBodyText("")

    init {
        contentLayout.addView(primary)
        contentLayout.addView(secondary)
    }

    override fun refreshContent() {
        val locale = resources.configuration.locales[0]
        val gregorian = DateFormat.getDateInstance(DateFormat.FULL, locale).format(Date())
        val jalali = JalaliDate.todayText()
        val persian = locale.language == "fa"
        primary.text = if (persian) jalali else gregorian
        secondary.text = if (persian) gregorian.toPersianDigits() else jalali
    }
}
