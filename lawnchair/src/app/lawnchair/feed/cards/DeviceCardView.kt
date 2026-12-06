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
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import android.util.AttributeSet
import app.lawnchair.feed.JalaliDate.toPersianDigits
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R

/** Battery level and free storage. Needs no permission. */
class DeviceCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SolinaFeedCardView(context, attrs, defStyleAttr) {

    override val cardTitleRes: Int = R.string.solina_feed_card_device

    override fun refreshContent() {
        contentLayout.removeAllViews()
        val persian = resources.configuration.locales[0].language == "fa"
        val fix = { text: String -> if (persian) text.toPersianDigits() else text }
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) {
            val percent = level * 100 / scale
            val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val label = context.getString(
                if (charging) R.string.solina_feed_device_battery_charging else R.string.solina_feed_device_battery,
                percent,
            )
            contentLayout.addView(makeBodyText(fix(label)))
        }
        val stat = StatFs(Environment.getDataDirectory().path)
        val free = Formatter.formatFileSize(context, stat.availableBytes)
        val total = Formatter.formatFileSize(context, stat.totalBytes)
        contentLayout.addView(
            makeBodyText(fix(context.getString(R.string.solina_feed_device_storage, free, total))),
        )
    }
}
