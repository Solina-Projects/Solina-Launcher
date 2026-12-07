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

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import com.android.launcher3.R
import com.android.launcher3.util.Executors

/**
 * Callbacks a card uses to ask the feed to change it. The feed persists the
 * change in [SolinaFeedStore] and rebuilds.
 */
interface FeedCardHost {
    fun onCardRemove(cardId: String)
    fun onCardResize(cardId: String, span: FeedCardSpan)
    fun onCardRecolor(cardId: String, colorIndex: Int)
    fun onCardMove(cardId: String, delta: Int)
    fun onCardDragStart(card: SolinaFeedCardView)
    fun onCardUpdate(cardId: String, update: (FeedCardConfig) -> FeedCardConfig)
    fun requestCardPermission(type: FeedCardType)
    fun requestClose()
}

/**
 * Base class for every Solina Feed card: a frosted-glass squircle tinted with
 * the card's accent color, a title row, and a long-press menu with
 * remove / resize / recolor / move. Subclasses only fill [contentLayout] and
 * implement [refreshContent].
 *
 * The card-feed *behavior* (reorderable / resizable / recolorable cards with
 * a long-press menu) is borrowed from Supernova (AGPL-3.0) as an idea only;
 * no Supernova code was read or copied.
 */
abstract class SolinaFeedCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    protected var cardConfig: FeedCardConfig? = null
        private set
    protected var host: FeedCardHost? = null
        private set

    val cardId: String?
        get() = cardConfig?.id

    @get:StringRes
    protected abstract val cardTitleRes: Int

    protected val contentLayout: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
    }

    private val titleView: TextView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setTextColor(resolveThemeColor(android.R.attr.textColorPrimary))
        setPadding(0, 0, 0, dp(4))
    }

    init {
        val inner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            addView(titleView)
            addView(contentLayout)
        }
        addView(inner)
        isLongClickable = true
        setOnLongClickListener {
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            val host = host
            if (host != null) host.onCardDragStart(this) else showCardMenu()
            true
        }
    }

    fun bind(config: FeedCardConfig, host: FeedCardHost) {
        cardConfig = config
        this.host = host
        titleView.setText(cardTitleRes)
        applyConfig()
        refreshContent()
    }

    private var loadGeneration = 0

    /**
     * Runs [load] on a background thread and hands the result to [show] on the
     * main thread. A newer call supersedes an older one that is still running.
     */
    protected fun <T> loadInBackground(load: () -> T, show: (T) -> Unit) {
        val generation = ++loadGeneration
        Executors.UI_HELPER_EXECUTOR.execute {
            val result = load()
            Executors.MAIN_EXECUTOR.execute {
                if (generation == loadGeneration) show(result)
            }
        }
    }

    /** Subclasses reload their data here (events, contacts, playback state...). */
    abstract fun refreshContent()

    /** Extra menu entries a subclass wants, e.g. "Choose app" on the custom card. */
    protected open fun extraMenuItems(): List<Pair<String, () -> Unit>> = emptyList()

    private fun applyConfig() {
        val config = cardConfig ?: return
        val accent = SolinaFeedStore.CARD_COLORS[config.colorIndex]
        val radius = dp(28).toFloat()
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.argb(0x2E, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setStroke(dp(1), Color.argb(0x66, Color.red(accent), Color.green(accent), Color.blue(accent)))
        }
        // The size is a minimum: a card always grows to show all of its content.
        minimumHeight = (config.span.heightDp * resources.displayMetrics.density).toInt()
    }

    /** Opens the remove / resize / recolor menu; also used when a drag ends without moving. */
    fun showCardMenu() {
        val config = cardConfig ?: return
        val host = host ?: return
        val labels = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()
        fun add(labelRes: Int, action: () -> Unit) {
            labels.add(context.getString(labelRes))
            actions.add(action)
        }
        add(R.string.solina_feed_card_remove) { host.onCardRemove(config.id) }
        add(R.string.solina_feed_card_resize_small) {
            host.onCardResize(config.id, FeedCardSpan.SMALL)
        }
        add(R.string.solina_feed_card_resize_medium) {
            host.onCardResize(config.id, FeedCardSpan.MEDIUM)
        }
        add(R.string.solina_feed_card_resize_large) {
            host.onCardResize(config.id, FeedCardSpan.LARGE)
        }
        add(R.string.solina_feed_card_recolor) { showRecolorDialog() }
        add(R.string.solina_feed_card_move_up) { host.onCardMove(config.id, -1) }
        add(R.string.solina_feed_card_move_down) { host.onCardMove(config.id, 1) }
        extraMenuItems().forEach { (label, action) ->
            labels.add(label)
            actions.add(action)
        }
        AlertDialog.Builder(context)
            .setTitle(R.string.solina_feed_card_menu)
            .setItems(labels.toTypedArray()) { _, which -> actions[which]() }
            .show()
    }

    private fun showRecolorDialog() {
        val config = cardConfig ?: return
        val host = host ?: return
        val names = SolinaFeedStore.CARD_COLOR_NAME_RES.map { context.getString(it) }.toTypedArray()
        AlertDialog.Builder(context)
            .setTitle(R.string.solina_feed_card_recolor)
            .setItems(names) { _, which -> host.onCardRecolor(config.id, which) }
            .show()
    }

    protected fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    protected fun resolveThemeColor(attr: Int): Int {
        val typedValue = TypedValue()
        return if (context.theme.resolveAttribute(attr, typedValue, true)) {
            typedValue.data
        } else {
            Color.WHITE
        }
    }

    protected fun makeBodyText(text: CharSequence): TextView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTextColor(resolveThemeColor(android.R.attr.textColorSecondary))
        setText(text)
    }

    protected fun makeActionButton(text: CharSequence, onClick: () -> Unit): TextView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setTextColor(resolveThemeColor(android.R.attr.textColorPrimary))
        setPadding(dp(12), dp(10), dp(12), dp(10))
        setText(text)
        isClickable = true
        isFocusable = true
        val outValue = TypedValue()
        if (context.theme.resolveAttribute(
                android.R.attr.selectableItemBackground,
                outValue,
                true,
            )
        ) {
            setBackgroundResource(outValue.resourceId)
        }
        setOnClickListener { onClick() }
    }
}
