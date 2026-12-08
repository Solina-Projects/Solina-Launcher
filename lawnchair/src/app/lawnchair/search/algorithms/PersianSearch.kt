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

package app.lawnchair.search.algorithms

import com.android.launcher3.search.StringMatcherUtility

/**
 * Persian-friendly app search: the query is also tried as the other keyboard layout
 * (typed English letters on a Persian keyboard and the reverse) and through a small table of
 * Persian names for well-known apps. Results are ranked: exact, prefix, word prefix, other.
 * All inputs are expected to be normalized with SearchTextNormalizer already.
 */
object PersianSearch {

    private const val PERSIAN_KEYS = "ضصثقفغعهخحجچشسیبلاتنمکگظطزرذدپو"
    private const val LATIN_KEYS = "qwertyuiop[]asdfghjkl;'zxcvbnm,"

    private val faToEn: Map<Char, Char> = PERSIAN_KEYS.zip(LATIN_KEYS).toMap()
    private val enToFa: Map<Char, Char> = LATIN_KEYS.zip(PERSIAN_KEYS).toMap()

    /** Persian spelling → words that appear in the app's Latin name. */
    private val aliases: Map<String, List<String>> = mapOf(
        "تلگرام" to listOf("telegram"),
        "اینستاگرام" to listOf("instagram"),
        "اینستا" to listOf("instagram"),
        "واتساپ" to listOf("whatsapp"),
        "واتس اپ" to listOf("whatsapp"),
        "یوتیوب" to listOf("youtube"),
        "گوگل" to listOf("google"),
        "کروم" to listOf("chrome"),
        "نقشه" to listOf("maps", "map"),
        "دوربین" to listOf("camera"),
        "گالری" to listOf("gallery", "photos"),
        "عکس" to listOf("photos", "gallery"),
        "تنظیمات" to listOf("settings"),
        "ماشین حساب" to listOf("calculator"),
        "تقویم" to listOf("calendar"),
        "ساعت" to listOf("clock"),
        "مخاطبین" to listOf("contacts"),
        "شماره گیر" to listOf("phone", "dialer"),
        "تلفن" to listOf("phone"),
        "پیام" to listOf("messages", "message"),
        "فایل" to listOf("files", "file"),
        "موزیک" to listOf("music"),
        "ویدیو" to listOf("video"),
        "دانلود" to listOf("download"),
        "ایمیل" to listOf("gmail", "mail"),
        "دیجی کالا" to listOf("digikala"),
        "دیجیکالا" to listOf("digikala"),
        "اسنپ" to listOf("snapp"),
        "تپسی" to listOf("tapsi"),
        "بله" to listOf("bale"),
        "ایتا" to listOf("eitaa"),
        "روبیکا" to listOf("rubika"),
        "آپارات" to listOf("aparat"),
        "اپارات" to listOf("aparat"),
        "بلد" to listOf("balad"),
        "نشان" to listOf("neshan"),
        "شاد" to listOf("shad"),
        "ایرانسل" to listOf("irancell", "myirancell"),
        "همراه اول" to listOf("mci", "hamrah"),
        "رایتل" to listOf("rightel"),
        "دیوار" to listOf("divar"),
        "شیپور" to listOf("sheypoor"),
        "اسپاتیفای" to listOf("spotify"),
        "نتفلیکس" to listOf("netflix"),
        "توییتر" to listOf("twitter", "x"),
        "اسکایپ" to listOf("skype"),
        "زوم" to listOf("zoom"),
        "اکسل" to listOf("excel"),
        "ورد" to listOf("word"),
    )

    /** The query plus every other form it could have been meant as, without duplicates. */
    fun expand(query: String): List<String> {
        if (query.isEmpty()) return emptyList()
        val result = linkedSetOf(query)
        val persian = query.count { it in faToEn }
        val latin = query.count { it in enToFa }
        if (persian > 0 && persian >= query.count { !it.isWhitespace() } / 2) {
            result += query.map { faToEn[it] ?: it }.joinToString("")
        }
        if (latin > 0 && latin >= query.count { !it.isWhitespace() } / 2) {
            result += query.map { enToFa[it] ?: it }.joinToString("")
        }
        for ((name, words) in aliases) {
            if (name.startsWith(query) || query.startsWith(name)) result += words
        }
        return result.toList()
    }

    /** Lower is better; -1 when [title] matches none of [queries]. */
    fun score(title: String, queries: List<String>, packageName: String? = null): Int {
        val matcher = StringMatcherUtility.StringMatcher.getInstance()
        var best = -1
        for (q in queries) {
            val s = when {
                title == q -> 0
                title.startsWith(q) -> 1
                title.split(' ').any { it.startsWith(q) } -> 2
                StringMatcherUtility.matches(q, title, matcher) -> 3
                else -> -1
            }
            if (s >= 0 && (best < 0 || s < best)) best = s
        }
        // Last resort: the package name, so "com.zhiliaoapp" or "whatsapp" find the app.
        if (best < 0 && packageName != null) {
            val pkg = packageName.lowercase()
            if (queries.any { it.length >= 3 && ' ' !in it && pkg.contains(it) }) best = 4
        }
        return best
    }
}
