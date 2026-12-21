package app.lawnchair.search.algorithms.engine.provider

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import android.util.Log
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.search.algorithms.data.SmsInfo
import app.lawnchair.search.algorithms.engine.SearchPermission
import app.lawnchair.search.algorithms.engine.SearchProvider
import app.lawnchair.search.algorithms.engine.SearchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * Searches SMS messages by sender address or message body.
 *
 * Privacy: this provider only runs when the user enabled the SMS search
 * source in Settings (default off) and granted READ_SMS. When the
 * permission is missing or denied it simply returns no results — it never
 * prompts by itself. Message content is never logged or stored; matches
 * live only in memory for the current query and only a short snippet of
 * each match is shown.
 */
object SmsSearchProvider : SearchProvider, SearchPermission {
    override val id: String = "sms"

    override fun search(
        context: Context,
        query: String,
    ): Flow<List<SearchResult>> = flow {
        val prefs = PreferenceManager.getInstance(context)
        val prefs2 = PreferenceManager2.getInstance(context)

        if (query.isBlank() || !prefs.searchResultSms.get() || !checkPermission(context)) {
            emit(emptyList())
            return@flow
        }

        // A newer keystroke cancels this flow, so nothing is read while the user is still typing.
        delay(TYPING_PAUSE_MS)

        val maxResults = prefs2.maxSmsResultCount.firstCached()
        val messages = findSmsByQuery(context, query, maxResults)
        emit(messages.map { SearchResult.Sms(data = it) })
    }

    override fun checkPermission(context: Context): Boolean {
        return context.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    }

    private suspend fun findSmsByQuery(context: Context, query: String, max: Int): List<SmsInfo> {
        if (query.isBlank() || max <= 0) return emptyList()
        return try {
            withContext(Dispatchers.IO) {
                val results = ArrayList<SmsInfo>()
                val seenThreads = HashSet<Long>()

                val projection = arrayOf(
                    Telephony.Sms.THREAD_ID,
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                )
                // % and _ typed by the user are text to find, not wildcards.
                val needsEscape = query.any { it == '%' || it == '_' || it == '\\' }
                val escape = if (needsEscape) " ESCAPE '\\'" else ""
                val selection =
                    "${Telephony.Sms.ADDRESS} LIKE ?$escape OR ${Telephony.Sms.BODY} LIKE ?$escape"
                val literal = if (needsEscape) {
                    query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
                } else {
                    query
                }
                val likeArg = "%$literal%"
                val senderNames = HashMap<String, String?>()
                val selectionArgs = arrayOf(likeArg, likeArg)

                // Newest first; one row per conversation (the latest match wins).
                context.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    "${Telephony.Sms.DATE} DESC",
                )?.use { cursor ->
                    val threadIdIndex = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
                    val addressIndex = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIndex = cursor.getColumnIndex(Telephony.Sms.BODY)
                    val dateIndex = cursor.getColumnIndex(Telephony.Sms.DATE)
                    var scanned = 0
                    while (cursor.moveToNext() && results.size < max && scanned < MAX_ROWS_SCANNED) {
                        ensureActive()
                        scanned++
                        val threadId = cursor.getLong(threadIdIndex)
                        if (!seenThreads.add(threadId)) continue
                        val address = cursor.getString(addressIndex) ?: continue
                        val body = cursor.getString(bodyIndex) ?: ""
                        val date = cursor.getLong(dateIndex)
                        results.add(
                            SmsInfo(
                                threadId = threadId,
                                address = address,
                                senderName = if (address in senderNames) {
                                    senderNames[address]
                                } else {
                                    resolveSenderName(context, address).also { senderNames[address] = it }
                                },
                                snippet = body
                                    .replace('\n', ' ')
                                    .replace('\r', ' ')
                                    .trim()
                                    .take(MAX_SNIPPET_LENGTH),
                                date = date,
                            ),
                        )
                    }
                }
                results
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "SMS search failed", e)
            emptyList()
        }
    }

    /**
     * Best-effort sender name lookup, only when contacts permission is
     * also granted. Never throws: a missing name just shows the address.
     */
    private fun resolveSenderName(context: Context, address: String): String? {
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        return try {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(address),
            )
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private const val TAG = "SmsSearchProvider"
    private const val MAX_ROWS_SCANNED = 200
    private const val TYPING_PAUSE_MS = 200L
    private const val MAX_SNIPPET_LENGTH = 80
}
