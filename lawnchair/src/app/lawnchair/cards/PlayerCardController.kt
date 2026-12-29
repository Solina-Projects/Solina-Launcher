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

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.core.app.NotificationManagerCompat
import com.android.launcher3.notification.NotificationListener

/**
 * Follows the system's media sessions (music and video alike). The card appears once something
 * starts playing and stays while that session is paused, so it can be resumed.
 */
class PlayerCardController(
    private val context: Context,
    private val onChange: (MediaController?) -> Unit,
) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private var sessions: List<MediaController> = emptyList()
    private var listening = false
    private var shownToken: MediaSession.Token? = null

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = pick()
        override fun onMetadataChanged(metadata: android.media.MediaMetadata?) = pick()
        override fun onSessionDestroyed() = refresh()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        track(list.orEmpty())
    }

    /** Safe to call repeatedly; also picks up notification access granted since the last call. */
    fun refresh() {
        if (!hasAccess(context)) {
            stop()
            return
        }
        val component = ComponentName(context, NotificationListener::class.java)
        try {
            if (!listening) {
                manager.addOnActiveSessionsChangedListener(sessionsListener, component)
                listening = true
            }
            track(manager.getActiveSessions(component))
        } catch (_: SecurityException) {
            stop()
        }
    }

    fun stop() {
        if (listening) {
            manager.removeOnActiveSessionsChangedListener(sessionsListener)
            listening = false
        }
        sessions.forEach { it.unregisterCallback(callback) }
        sessions = emptyList()
        shownToken = null
        onChange(null)
    }

    private fun track(list: List<MediaController>) {
        sessions.forEach { it.unregisterCallback(callback) }
        sessions = list
        sessions.forEach { it.registerCallback(callback) }
        pick()
    }

    private fun pick() {
        val shown = sessions.firstOrNull { it.sessionToken == shownToken }
        val current = shown?.takeIf { it.isPlaying() }
            ?: sessions.firstOrNull { it.isPlaying() }
            ?: shown?.takeIf { it.playbackState?.state != PlaybackState.STATE_STOPPED }
        shownToken = current?.sessionToken
        onChange(current)
    }

    private fun MediaController.isPlaying() = playbackState?.state == PlaybackState.STATE_PLAYING

    companion object {
        fun hasAccess(context: Context) = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
    }
}
