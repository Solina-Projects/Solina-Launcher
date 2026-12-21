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

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.AttributeSet
import androidx.core.content.ContextCompat
import app.lawnchair.feed.FeedCardType
import app.lawnchair.feed.SolinaFeedCardView
import com.android.launcher3.R

/**
 * Starred-contacts card: up to four starred contacts; tapping one opens the
 * dialer with its number (ACTION_DIAL needs no permission). READ_CONTACTS is
 * requested only when the user enables this card (or taps its allow button).
 */
class StarredContactsCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SolinaFeedCardView(context, attrs, defStyleAttr) {

    override val cardTitleRes: Int = R.string.solina_feed_card_contacts

    private data class StarredContact(val id: Long, val name: String)

    override fun refreshContent() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            contentLayout.removeAllViews()
            contentLayout.addView(
                makeBodyText(context.getString(R.string.solina_feed_contacts_no_permission)),
            )
            contentLayout.addView(
                makeActionButton(context.getString(R.string.solina_feed_contacts_allow)) {
                    host?.requestCardPermission(FeedCardType.CONTACTS)
                },
            )
            return
        }
        loadInBackground(::readStarredContacts, ::showContacts)
    }

    private fun showContacts(contacts: List<StarredContact>) {
        contentLayout.removeAllViews()
        if (contacts.isEmpty()) {
            contentLayout.addView(
                makeBodyText(context.getString(R.string.solina_feed_contacts_empty)),
            )
            return
        }
        contacts.forEach { contact ->
            contentLayout.addView(
                makeActionButton(contact.name) { dialContact(contact.id) },
            )
        }
    }

    private fun readStarredContacts(): List<StarredContact> {
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME,
        )
        val selection = "${ContactsContract.Contacts.STARRED} = 1 AND " +
            "${ContactsContract.Contacts.HAS_PHONE_NUMBER} = 1"
        val contacts = mutableListOf<StarredContact>()
        try {
            context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                projection,
                selection,
                null,
                "${ContactsContract.Contacts.DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val nameIndex = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                while (cursor.moveToNext() && contacts.size < 4) {
                    val name = if (nameIndex >= 0) cursor.getString(nameIndex) ?: "" else ""
                    if (idIndex >= 0 && name.isNotBlank()) {
                        contacts.add(StarredContact(cursor.getLong(idIndex), name))
                    }
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        return contacts
    }

    private fun dialContact(contactId: Long) {
        val number = readFirstNumber(contactId) ?: return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun readFirstNumber(contactId: Long): String? {
        val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)
        val selection = "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?"
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                arrayOf(contactId.toString()),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                    )
                    if (index >= 0) return cursor.getString(index)
                }
            }
        } catch (_: SecurityException) {
            return null
        }
        return null
    }
}
