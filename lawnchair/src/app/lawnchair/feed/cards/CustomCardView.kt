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

import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.LinearLayout
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R

/**
 * Custom card: the user pins one app of their choice as a card. Tapping the
 * card launches the app; the long-press menu offers "Choose app" to change
 * it. Needs no permission.
 */
class CustomCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SolinaFeedCardView(context, attrs, defStyleAttr) {

    override val cardTitleRes: Int = R.string.solina_feed_card_custom

    override fun extraMenuItems(): List<Pair<String, () -> Unit>> = listOf(
        context.getString(R.string.solina_feed_card_choose_app) to { showAppPicker() },
    )

    override fun refreshContent() {
        contentLayout.removeAllViews()
        val config = cardConfig
        val targetPackage = config?.targetPackage
        if (targetPackage.isNullOrBlank()) {
            contentLayout.addView(
                makeBodyText(context.getString(R.string.solina_feed_custom_empty)),
            )
            contentLayout.addView(
                makeActionButton(context.getString(R.string.solina_feed_custom_choose)) {
                    showAppPicker()
                },
            )
            return
        }
        val label = config.targetLabel ?: targetPackage
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val iconView = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                marginEnd = dp(12)
            }
            setImageDrawable(
                try {
                    context.packageManager.getApplicationIcon(targetPackage)
                } catch (_: PackageManager.NameNotFoundException) {
                    context.getDrawable(android.R.drawable.sym_def_app_icon)
                },
            )
        }
        row.addView(iconView)
        row.addView(makeBodyText(label))
        row.isClickable = true
        row.isFocusable = true
        row.setOnClickListener { launchTarget() }
        contentLayout.addView(row)
    }

    private fun launchTarget() {
        val config = cardConfig ?: return
        val targetPackage = config.targetPackage ?: return
        val intent = if (!config.targetClass.isNullOrBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(targetPackage, config.targetClass)
                addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            context.packageManager.getLaunchIntentForPackage(targetPackage)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        if (intent != null) {
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                // App was uninstalled between picking and tapping; stay on the feed.
            }
        }
    }

    private fun showAppPicker() {
        val config = cardConfig ?: return
        val host = host ?: return
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = context.packageManager.queryIntentActivities(mainIntent, 0)
            .sortedBy {
                it.loadLabel(context.packageManager).toString().lowercase()
            }
        val labels = apps.map { it.loadLabel(context.packageManager).toString() }.toTypedArray()
        AlertDialog.Builder(context)
            .setTitle(R.string.solina_feed_card_pick_app)
            .setItems(labels) { _, which ->
                val chosen = apps[which]
                val info = chosen.activityInfo
                host.onCardUpdate(config.id) {
                    it.copy(
                        targetPackage = info.packageName,
                        targetClass = info.name,
                        targetLabel = chosen.loadLabel(context.packageManager).toString(),
                    )
                }
            }
            .show()
    }
}
