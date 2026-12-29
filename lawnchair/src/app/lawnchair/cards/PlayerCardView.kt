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

package app.lawnchair.cards

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.text.TextUtils
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.lawnchair.preferences.PreferenceManager
import com.android.launcher3.R
import kotlin.math.roundToInt

/** The media player card shown in the app drawer. Style comes from Settings > Cards. */
@SuppressLint("ViewConstructor")
class PlayerCardView(context: Context) : FrameLayout(context) {

    private val prefs = PreferenceManager.getInstance(context)
    private val density = resources.displayMetrics.density
    private val card = LinearLayout(context)
    private val art = ImageView(context)
    private val title = TextView(context)
    private val artist = TextView(context)
    private val previous = ImageButton(context)
    private val playPause = ImageButton(context)
    private val next = ImageButton(context)
    private val elapsed = TextView(context)
    private val total = TextView(context)
    private val times = LinearLayout(context)
    private val progressStyle = prefs.cardsPlayerProgress.get()
    private val seekBar = WavySeekBar(context, progressStyle == "wavy", ::seekTo)
    private var controller: MediaController? = null

    private val ticker = object : Runnable {
        override fun run() {
            updatePosition()
            if (controller?.playbackState?.state != PlaybackState.STATE_PLAYING || !isShown) return
            if (seekBar.waving) seekBar.advance()
            postDelayed(this, if (seekBar.waving) 50L else 500L)
        }
    }

    init {
        // Transport controls keep the same order in right-to-left languages.
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(14), dp(14), dp(14), dp(10))
        card.isClickable = true
        card.setOnClickListener { openPlayer() }
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        setPadding(dp(12), dp(6), dp(12), dp(6))

        val top = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        if (prefs.cardsPlayerArtwork.get()) {
            art.scaleType = ImageView.ScaleType.CENTER_CROP
            art.clipToOutline = true
            art.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, 16 * density)
                }
            }
            top.addView(art, LinearLayout.LayoutParams(dp(56), dp(56)))
        }
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, dp(6), 0)
        }
        listOf(title, artist).forEach {
            it.maxLines = 1
            it.ellipsize = TextUtils.TruncateAt.END
            texts.addView(it)
        }
        title.textSize = 15f
        title.typeface = Typeface.DEFAULT_BOLD
        artist.textSize = 13f
        top.addView(texts, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        button(top, previous, R.drawable.ic_card_previous, R.string.solina_feed_media_previous, 44) {
            controller?.transportControls?.skipToPrevious()
        }
        button(top, playPause, R.drawable.ic_card_play, R.string.solina_feed_media_play_pause, 62) {
            val controls = controller?.transportControls
            if (controller?.playbackState?.state == PlaybackState.STATE_PLAYING) controls?.pause() else controls?.play()
        }
        button(top, next, R.drawable.ic_card_next, R.string.solina_feed_media_next, 44) {
            controller?.transportControls?.skipToNext()
        }
        card.addView(top, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(56)))

        if (progressStyle != "none") {
            card.addView(seekBar, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(28)))
            times.addView(elapsed, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            times.addView(total)
            elapsed.textSize = 12f
            total.textSize = 12f
            card.addView(times)
        }
        applyColors()
    }

    private fun button(row: LinearLayout, view: ImageButton, icon: Int, label: Int, width: Int, action: () -> Unit) {
        view.setImageResource(icon)
        view.contentDescription = context.getString(label)
        view.setOnClickListener { action() }
        row.addView(view, LinearLayout.LayoutParams(dp(width), dp(52)).apply { marginStart = dp(6) })
    }

    private fun applyColors() {
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val accent = context.getColor(if (night) R.color.accent_dark else R.color.accent_light)
        val style = prefs.cardsPlayerStyle.get()
        val background: Int
        val ink: Int
        val soft: Int
        val main: Int
        when (style) {
            "accent" -> {
                background = blend(accent, if (night) 0xFF000000.toInt() else 0xFFFFFFFF.toInt(), 0.72f)
                ink = if (night) 0xFFF4F4FA.toInt() else 0xFF1D1E26.toInt()
                soft = blend(accent, background, 0.65f)
                main = accent
            }

            "dark" -> {
                background = 0xFF1F2027.toInt()
                ink = 0xFFF4F4FA.toInt()
                soft = 0xFF34353F.toInt()
                main = 0xFFF4F4FA.toInt()
            }

            else -> {
                background = if (night) 0xFF25262E.toInt() else 0xFFFFFFFF.toInt()
                ink = if (night) 0xFFF4F4FA.toInt() else 0xFF2F3138.toInt()
                soft = if (night) 0xFF3A3B46.toInt() else 0xFFE3E2EE.toInt()
                main = ink
            }
        }
        val onMain = if (android.graphics.Color.luminance(main) > 0.4f) 0xFF1D1E26.toInt() else 0xFFFFFFFF.toInt()
        card.background = shape(background, prefs.cardsPlayerCorner.get().toFloat())
        card.elevation = 4 * density
        title.setTextColor(ink)
        listOf(artist, elapsed, total).forEach { it.setTextColor(blend(ink, background, 0.35f)) }
        listOf(previous to soft, next to soft, playPause to main).forEach { (view, color) ->
            view.background = RippleDrawable(ColorStateList.valueOf(0x337F80FF), shape(color, 18f), null)
            view.setColorFilter(if (view === playPause) onMain else ink)
        }
        seekBar.setColors(main, soft)
    }

    private fun shape(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusDp * density
    }

    private fun blend(from: Int, to: Int, amount: Float) = androidx.core.graphics.ColorUtils.blendARGB(from, to, amount)

    fun bind(current: MediaController?) {
        controller = current
        if (current == null) return
        val metadata = current.metadata
        val appName = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(current.packageName, 0))
        }.getOrNull()
        title.text = metadata?.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: metadata?.getText(MediaMetadata.METADATA_KEY_TITLE) ?: appName
        artist.text = metadata?.getText(MediaMetadata.METADATA_KEY_ARTIST) ?: appName
        val bitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (bitmap != null) {
            art.setImageBitmap(bitmap)
        } else {
            art.setImageDrawable(runCatching { context.packageManager.getApplicationIcon(current.packageName) }.getOrNull())
        }
        val playing = current.playbackState?.state == PlaybackState.STATE_PLAYING
        playPause.setImageResource(if (playing) R.drawable.ic_card_pause else R.drawable.ic_card_play)
        seekBar.waving = playing && progressStyle == "wavy" && prefs.solimaMotion.get()
        seekBar.invalidate()
        restartTicker()
    }

    private val duration: Long
        get() = controller?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L

    private fun updatePosition() {
        val state = controller?.playbackState ?: return
        var position = state.position
        if (state.state == PlaybackState.STATE_PLAYING) {
            position += ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
        }
        val length = duration
        // Live streams have no length: keep the row, but there is nothing to seek through.
        seekBar.visibility = if (length > 0) View.VISIBLE else View.INVISIBLE
        times.visibility = seekBar.visibility
        if (length <= 0) return
        position = position.coerceIn(0, length)
        seekBar.progress = position.toFloat() / length
        elapsed.text = DateUtils.formatElapsedTime(position / 1000)
        total.text = DateUtils.formatElapsedTime(length / 1000)
    }

    private fun seekTo(fraction: Float) {
        controller?.transportControls?.seekTo((duration * fraction).toLong())
    }

    private fun openPlayer() {
        val current = controller ?: return
        runCatching {
            val session = current.sessionActivity
            if (session != null) {
                session.send()
            } else {
                context.packageManager.getLaunchIntentForPackage(current.packageName)?.let(context::startActivity)
            }
        }
    }

    private fun restartTicker() {
        removeCallbacks(ticker)
        post(ticker)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) restartTicker() else removeCallbacks(ticker)
    }

    private fun dp(value: Int) = (value * density).roundToInt()
}
