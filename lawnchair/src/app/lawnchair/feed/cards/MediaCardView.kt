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
import android.media.AudioManager
import android.util.AttributeSet
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.TextView
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R

/**
 * Media card: now-playing state plus previous / play-pause / next controls.
 * Uses [AudioManager.isMusicActive] and media key events only — no media
 * session or notification-listener permission is needed, so this card never
 * asks for a permission.
 */
class MediaCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SolinaFeedCardView(context, attrs, defStyleAttr) {

    override val cardTitleRes: Int = R.string.solina_feed_card_media

    private val statusView: TextView = makeBodyText("")

    init {
        contentLayout.addView(statusView)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        row.addView(
            makeActionButton(context.getString(R.string.solina_feed_media_previous)) {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            },
        )
        row.addView(
            makeActionButton(context.getString(R.string.solina_feed_media_play_pause)) {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            },
        )
        row.addView(
            makeActionButton(context.getString(R.string.solina_feed_media_next)) {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            },
        )
        contentLayout.addView(row)
        val musicIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
        if (musicIntent.resolveActivity(context.packageManager) != null) {
            contentLayout.addView(
                makeActionButton(context.getString(R.string.solina_feed_media_open_app)) {
                    musicIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(musicIntent)
                },
            )
        }
    }

    override fun refreshContent() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        statusView.text = context.getString(
            if (audioManager.isMusicActive) {
                R.string.solina_feed_media_playing
            } else {
                R.string.solina_feed_media_nothing
            },
        )
    }

    private fun sendMediaKey(keyCode: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        // The player updates asynchronously; re-read the state shortly after.
        postDelayed({ refreshContent() }, 400)
    }
}
