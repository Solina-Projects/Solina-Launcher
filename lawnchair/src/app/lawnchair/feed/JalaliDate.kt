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

package app.lawnchair.feed

import android.content.Context
import android.icu.text.DateFormat
import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.smartspace.model.SmartspaceCalendar
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Solar Hijri (Jalali) date conversion, written from scratch for Solina
 * (same algorithm family as the Persian calendar widget, local only, no
 * network and no third-party library). The user is Persian-first, so the
 * feed shows the Jalali date first.
 */
object JalaliDate {

    private val JALALI_MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    private val FA_LOCALE = Locale("fa", "IR")

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val monthOffsets = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var jy = if (gy > 1600) 979 else 0
        val adjustedYear = if (gy > 1600) gy - 1600 else gy - 621
        val gy2 = if (gm > 2) adjustedYear + 1 else adjustedYear
        var days = 365 * adjustedYear +
            (gy2 + 3) / 4 -
            (gy2 + 99) / 100 +
            (gy2 + 399) / 400 -
            80 + gd + monthOffsets[gm - 1]
        jy += 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + days / 31
            jd = 1 + days % 31
        } else {
            jm = 7 + (days - 186) / 30
            jd = 1 + (days - 186) % 30
        }
        return Triple(jy, jm, jd)
    }

    /** Full or long Gregorian date; the locale's default calendar (Persian for fa) is overridden. */
    fun gregorianText(locale: Locale, style: Int, now: Date = Date()): String {
        val gregorian = ULocale("${ULocale.forLocale(locale).baseName}@calendar=gregorian")
        return DateFormat.getDateInstance(style, gregorian).format(now)
    }

    /**
     * Today in the calendar the user reads: Jalali for Persian phones or when At a Glance
     * is set to the Persian calendar, otherwise the full date of the system language.
     */
    fun localizedToday(context: Context): String {
        val locale = context.resources.configuration.locales[0]
        val persianCalendar = PreferenceManager2.getInstance(context)
            .smartspaceCalendar.firstCached() == SmartspaceCalendar.Persian
        return if (locale.language == "fa" || persianCalendar) {
            todayText()
        } else {
            gregorianText(locale, DateFormat.FULL)
        }
    }

    /** e.g. «پنجشنبه، ۱۲ آذر ۱۴۰۵». */
    fun todayText(now: Date = Date()): String {
        val calendar = Calendar.getInstance().apply { time = now }
        val (jy, jm, jd) = gregorianToJalali(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        )
        val weekday = SimpleDateFormat("EEEE", FA_LOCALE).format(now)
        return "$weekday، $jd ${JALALI_MONTHS[jm - 1]} $jy".toPersianDigits()
    }

    fun String.toPersianDigits(): String {
        val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
        return map { char -> if (char in '0'..'9') digits[char - '0'] else char }.joinToString("")
    }
}
