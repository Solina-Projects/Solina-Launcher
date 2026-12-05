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
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.lawnchair.feed.cards.CalendarCardView
import app.lawnchair.feed.cards.CustomCardView
import app.lawnchair.feed.cards.MediaCardView
import app.lawnchair.feed.cards.StarredContactsCardView
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.theme.color.tokens.ColorTokens
import com.android.launcher3.R

/** What the feed view asks its overlay manager to do. */
interface SolinaFeedViewHost {
    fun requestCardPermission(type: FeedCardType)
    fun requestClose()
}

/**
 * The Solina Feed page: a header (title + today's Jalali date + close) above
 * a vertical list of cards from [SolinaFeedStore]. The list is rebuilt from
 * the store on every [refresh]; card actions go through [FeedCardHost] and
 * persist back to the store.
 *
 * A rightward swipe across the page asks the host to close the feed (the
 * overlay edge effect only sees touches that start on the workspace, so the
 * feed handles its own close swipe).
 */
class SolinaFeedView(
    context: Context,
) : FrameLayout(context),
    FeedCardHost {

    var host: SolinaFeedViewHost? = null

    private val container: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(32))
    }

    private val scrollView: ScrollView = ScrollView(context).apply {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        addView(container)
    }

    private var builtCards: List<FeedCardConfig> = emptyList()
    private var headerDate: TextView? = null
    private var downX = 0f
    private var downY = 0f
    private var closeSwipeFired = false

    init {
        setBackgroundColor(ColorTokens.ColorBackground.resolveColor(context))
        addView(scrollView)
        scrollView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    closeSwipeFired = false
                }

                MotionEvent.ACTION_MOVE -> {
                    if (!closeSwipeFired) {
                        val dx = event.x - downX
                        val dy = event.y - downY
                        if (dx > dp(120) && dx > Math.abs(dy) * 1.5f) {
                            closeSwipeFired = true
                            host?.requestClose()
                        }
                    }
                }
            }
            // Never consume: the ScrollView still needs the events.
            false
        }
        refresh()
    }

    /** Rebuild the header and the enabled cards from the store. */
    fun refresh() {
        val motionEnabled = runCatching {
            PreferenceManager.getInstance(context).solimaMotion.get()
        }.getOrDefault(true)
        container.removeAllViews()
        container.addView(buildHeader())
        container.addView(buildHint())
        val cards = SolinaFeedStore.load(context).filter { it.enabled }
        builtCards = cards
        cards.forEachIndexed { index, config ->
            val card = createCard(config.type)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(10)
            }
            container.addView(card, params)
            card.bind(config, this)
            if (motionEnabled) {
                card.alpha = 0f
                card.translationY = dp(24).toFloat()
                card.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay((index * 60).toLong())
                    .setDuration(220)
                    .start()
            }
        }
    }

    /** Rebuilds only when the card list changed; otherwise just updates the data. */
    fun refreshIfChanged() {
        if (SolinaFeedStore.load(context).filter { it.enabled } != builtCards) {
            refresh()
        } else {
            refreshCards()
        }
    }

    /** Re-read each visible card's data without rebuilding the list. */
    private fun refreshCards() {
        headerDate?.text = JalaliDate.todayText()
        for (i in 0 until container.childCount) {
            (container.getChildAt(i) as? SolinaFeedCardView)?.refreshContent()
        }
    }

    private fun createCard(type: FeedCardType): SolinaFeedCardView = when (type) {
        FeedCardType.CALENDAR -> CalendarCardView(context)
        FeedCardType.MEDIA -> MediaCardView(context)
        FeedCardType.CONTACTS -> StarredContactsCardView(context)
        FeedCardType.CUSTOM -> CustomCardView(context)
    }

    private fun buildHeader(): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val title = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(resolveTextColor(android.R.attr.textColorPrimary))
            setText(R.string.solina_feed_title)
        }
        val date = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(resolveTextColor(android.R.attr.textColorSecondary))
            text = JalaliDate.todayText()
        }
        headerDate = date
        titles.addView(title)
        titles.addView(date)
        val close = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(resolveTextColor(android.R.attr.textColorPrimary))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setText(R.string.solina_feed_close)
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
            setOnClickListener { host?.requestClose() }
        }
        row.addView(titles)
        row.addView(close)
        return row
    }

    private fun buildHint(): TextView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setTextColor(resolveTextColor(android.R.attr.textColorSecondary))
        setPadding(0, dp(8), 0, dp(4))
        setText(R.string.solina_feed_hint)
    }

    override fun onCardRemove(cardId: String) {
        SolinaFeedStore.updateCard(context, cardId) { it.copy(enabled = false) }
        refresh()
    }

    override fun onCardResize(cardId: String, span: FeedCardSpan) {
        SolinaFeedStore.updateCard(context, cardId) { it.copy(span = span) }
        refresh()
    }

    override fun onCardRecolor(cardId: String, colorIndex: Int) {
        SolinaFeedStore.updateCard(context, cardId) { it.copy(colorIndex = colorIndex) }
        refresh()
    }

    override fun onCardMove(cardId: String, delta: Int) {
        SolinaFeedStore.moveCard(context, cardId, delta)
        refresh()
    }

    override fun onCardUpdate(cardId: String, update: (FeedCardConfig) -> FeedCardConfig) {
        SolinaFeedStore.updateCard(context, cardId, update)
        refresh()
    }

    override fun requestCardPermission(type: FeedCardType) {
        host?.requestCardPermission(type)
    }

    override fun requestClose() {
        host?.requestClose()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun resolveTextColor(attr: Int): Int {
        val typedValue = TypedValue()
        return if (context.theme.resolveAttribute(attr, typedValue, true)) {
            typedValue.data
        } else {
            android.graphics.Color.WHITE
        }
    }
}
