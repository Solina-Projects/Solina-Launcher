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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.util.AttributeSet
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationManagerCompat
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R
import com.android.launcher3.notification.NotificationListener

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

    private var controller: MediaController? = null
    private var accessButton: TextView? = null

    private val hasNotificationAccess: Boolean
        get() = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    override fun refreshContent() {
        controller = findController()
        val current = controller
        val title = current?.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val artist = current?.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        statusView.text = when {
            !title.isNullOrBlank() -> if (artist.isNullOrBlank()) title else "$title — $artist"
            audioManager.isMusicActive -> context.getString(R.string.solina_feed_media_playing)
            else -> context.getString(R.string.solina_feed_media_nothing)
        }
        // Song names need notification access; offer it once, until it is granted.
        val showAccess = !hasNotificationAccess
        if (showAccess && accessButton == null) {
            accessButton = makeActionButton(context.getString(R.string.solina_feed_media_allow_info)) {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.also { contentLayout.addView(it) }
        } else if (!showAccess && accessButton != null) {
            contentLayout.removeView(accessButton)
            accessButton = null
        }
    }

    /** The active player, preferring one that is playing. Null without notification access. */
    private fun findController(): MediaController? {
        if (!hasNotificationAccess) return null
        return try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions = manager.getActiveSessions(ComponentName(context, NotificationListener::class.java))
            sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
        } catch (_: SecurityException) {
            null
        }
    }

    private fun sendMediaKey(keyCode: Int) {
        val controls = controller?.transportControls
        if (controls != null) {
            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> controls.skipToPrevious()
                KeyEvent.KEYCODE_MEDIA_NEXT -> controls.skipToNext()
                else -> if (controller?.playbackState?.state == PlaybackState.STATE_PLAYING) controls.pause() else controls.play()
            }
            postDelayed({ refreshContent() }, 400)
            return
        }
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        // The player updates asynchronously; re-read the state shortly after.
        postDelayed({ refreshContent() }, 400)
    }
}
