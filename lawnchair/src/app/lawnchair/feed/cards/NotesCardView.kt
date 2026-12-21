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
import android.content.Context
import android.util.AttributeSet
import android.widget.EditText
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R

/** A quick note kept on the device. Tap the card to edit it. */
class NotesCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SolinaFeedCardView(context, attrs, defStyleAttr) {

    override val cardTitleRes: Int = R.string.solina_feed_card_notes

    private val prefs = context.getSharedPreferences("solina_feed", Context.MODE_PRIVATE)

    init {
        setOnClickListener { editNote() }
    }

    override fun refreshContent() {
        contentLayout.removeAllViews()
        val note = prefs.getString(KEY_NOTE, "").orEmpty()
        val view = makeBodyText(note.ifBlank { context.getString(R.string.solina_feed_notes_empty) })
        view.maxLines = 8
        contentLayout.addView(view)
    }

    private fun editNote() {
        val input = EditText(context).apply {
            setText(prefs.getString(KEY_NOTE, "").orEmpty())
            setSelection(text.length)
            minLines = 3
        }
        AlertDialog.Builder(context)
            .setTitle(R.string.solina_feed_card_notes)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                prefs.edit().putString(KEY_NOTE, input.text.toString()).apply()
                refreshContent()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private companion object {
        const val KEY_NOTE = "note_text"
    }
}
