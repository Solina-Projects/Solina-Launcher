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

import android.annotation.SuppressLint
import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.lawnchair.feed.cards.CalendarCardView
import app.lawnchair.feed.cards.CountdownCardView
import app.lawnchair.feed.cards.CustomCardView
import app.lawnchair.feed.cards.DeviceCardView
import app.lawnchair.feed.cards.MediaCardView
import app.lawnchair.feed.cards.NotesCardView
import app.lawnchair.feed.cards.StarredContactsCardView
import app.lawnchair.feed.cards.TodayCardView
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.theme.color.tokens.ColorTokens
import com.android.launcher3.R
import com.android.launcher3.Utilities
import kotlin.math.abs

/** What the feed view asks its overlay manager to do. */
interface SolinaFeedViewHost {
    fun requestCardPermission(type: FeedCardType)
    fun requestClose()

    /** The page is being dragged closed; [fraction] runs from 0 (open) to 1 (closed). */
    fun onCloseDrag(fraction: Float)
    fun onCloseDragEnd(close: Boolean)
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

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var velocityTracker: VelocityTracker? = null
    private var dragging = false

    /** +1 when the page closes by swiping right (RTL), -1 when it closes by swiping left. */
    private val closeDirection: Float
        get() = if (Utilities.isRtl(resources)) 1f else -1f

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

    init {
        setBackgroundColor(ColorTokens.ColorBackground.resolveColor(context))
        addView(scrollView)
        refresh()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startGesture(ev)
                // Keep the app drawer and notification swipes of the home screen from
                // stealing vertical scrolls that happen on this page.
                parent?.requestDisallowInterceptTouchEvent(true)
            }

            MotionEvent.ACTION_MOVE -> {
                track(ev)
                if (isCloseDrag(ev)) dragging = true
            }
        }
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> return true

            MotionEvent.ACTION_MOVE -> {
                track(ev)
                if (!dragging && isCloseDrag(ev)) dragging = true
                if (dragging && width > 0) {
                    val distance = (ev.rawX - downX) * closeDirection
                    host?.onCloseDrag((distance / width).coerceIn(0f, 1f))
                }
            }

            MotionEvent.ACTION_UP -> if (dragging) {
                track(ev)
                velocityTracker?.computeCurrentVelocity(1000)
                val velocity = (velocityTracker?.xVelocity ?: 0f) * closeDirection
                val distance = (ev.rawX - downX) * closeDirection
                val flung = velocity > dp(600)
                val close = flung || (distance > width * 0.35f && velocity > -dp(600))
                host?.onCloseDragEnd(close)
                endGesture()
            }

            MotionEvent.ACTION_CANCEL -> if (dragging) {
                host?.onCloseDragEnd(false)
                endGesture()
            }
        }
        return true
    }

    private fun startGesture(ev: MotionEvent) {
        endGesture()
        downX = ev.rawX
        downY = ev.rawY
        velocityTracker = VelocityTracker.obtain()
        track(ev)
    }

    private fun endGesture() {
        dragging = false
        velocityTracker?.recycle()
        velocityTracker = null
    }

    /** The page moves under the finger, so velocity is measured in screen coordinates. */
    private fun track(ev: MotionEvent) {
        val copy = MotionEvent.obtain(ev)
        copy.setLocation(ev.rawX, ev.rawY)
        velocityTracker?.addMovement(copy)
        copy.recycle()
    }

    private fun isCloseDrag(ev: MotionEvent): Boolean {
        val dx = (ev.rawX - downX) * closeDirection
        val dy = abs(ev.rawY - downY)
        return dx > touchSlop && dx > dy * 1.5f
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
        headerDate?.text = JalaliDate.localizedToday(context)
        for (i in 0 until container.childCount) {
            (container.getChildAt(i) as? SolinaFeedCardView)?.refreshContent()
        }
    }

    private fun createCard(type: FeedCardType): SolinaFeedCardView = when (type) {
        FeedCardType.CALENDAR -> CalendarCardView(context)
        FeedCardType.MEDIA -> MediaCardView(context)
        FeedCardType.CONTACTS -> StarredContactsCardView(context)
        FeedCardType.CUSTOM -> CustomCardView(context)
        FeedCardType.TODAY -> TodayCardView(context)
        FeedCardType.NOTES -> NotesCardView(context)
        FeedCardType.COUNTDOWN -> CountdownCardView(context)
        FeedCardType.DEVICE -> DeviceCardView(context)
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
            text = JalaliDate.localizedToday(context)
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

    // ---- Long-press then drag a card to reorder; lifting without moving opens the menu. ----
    private var dragCard: SolinaFeedCardView? = null
    private var dragLastY = 0f
    private var dragTotal = 0f

    override fun onCardDragStart(card: SolinaFeedCardView) {
        dragCard = card
        dragTotal = 0f
        // The finger is already down on a child; end that gesture for the children.
        val cancel = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
        card.animate().scaleX(1.03f).scaleY(1.03f).translationZ(dp(8).toFloat()).setDuration(120).start()
        parent?.requestDisallowInterceptTouchEvent(true)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val card = dragCard
        if (card == null) {
            lastRawY = ev.rawY
            return super.dispatchTouchEvent(ev)
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                dragTotal += ev.rawY - lastRawY
                card.translationY = dragTotal
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragCard = null
                card.animate().scaleX(1f).scaleY(1f).translationZ(0f).translationY(0f).setDuration(120).start()
                if (ev.actionMasked == MotionEvent.ACTION_UP) finishDrag(card)
            }
        }
        lastRawY = ev.rawY
        return true
    }

    private var lastRawY = 0f

    private fun finishDrag(card: SolinaFeedCardView) {
        val id = card.cardId ?: return
        if (abs(dragTotal) < touchSlop) {
            card.showCardMenu()
            return
        }
        val cards = (0 until container.childCount).mapNotNull { container.getChildAt(it) as? SolinaFeedCardView }
        val from = cards.indexOf(card)
        val centre = card.top + card.height / 2f + dragTotal
        val before = cards.indexOfFirst { centre < it.top + it.height / 2f }
        // `before` is the card to insert in front of; dragging downwards leaves a gap at `from`.
        val target = when {
            before < 0 -> cards.lastIndex
            before > from -> before - 1
            else -> before
        }
        val steps = target - from
        if (from < 0 || steps == 0) return
        repeat(abs(steps)) { SolinaFeedStore.moveCard(context, id, if (steps > 0) 1 else -1) }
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
