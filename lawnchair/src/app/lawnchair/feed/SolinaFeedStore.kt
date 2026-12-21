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
import org.json.JSONArray
import org.json.JSONObject

/**
 * Card types the Solina Feed can host. New types are added here and in
 * [SolinaFeedView.createCard]; the store only persists the type name.
 */
enum class FeedCardType {
    CALENDAR,
    MEDIA,
    CONTACTS,
    CUSTOM,
    TODAY,
    NOTES,
    COUNTDOWN,
    DEVICE,
}

/** Card height presets. The user picks one per card from the long-press menu. */
enum class FeedCardSpan(val heightDp: Int) {
    SMALL(132),
    MEDIUM(196),
    LARGE(280),
    ;

    companion object {
        fun fromName(name: String): FeedCardSpan = entries.find { it.name == name } ?: MEDIUM
    }
}

data class FeedCardConfig(
    val id: String,
    val type: FeedCardType,
    val enabled: Boolean,
    val span: FeedCardSpan,
    val colorIndex: Int,
    /** CUSTOM cards only: the pinned app. */
    val targetPackage: String? = null,
    val targetClass: String? = null,
    val targetLabel: String? = null,
)

/**
 * Persists the Solina Feed card list in a private SharedPreferences file as a
 * JSON array. Order in the array is the display order. Kept deliberately
 * dependency-free (org.json only) so the feed never depends on the settings
 * Compose stack.
 *
 * NOTE (license): the card-feed *idea* (reorderable / resizable / recolorable
 * cards with a long-press menu) is borrowed from Supernova (AGPL-3.0). No
 * Supernova code was read or copied; every line here is written from scratch.
 */
object SolinaFeedStore {

    private const val PREFS_NAME = "solina_feed"
    private const val KEY_CARDS = "cards_json"

    /** Six Solina accent colors a card can be tinted with (index 0 = Solina purple). */
    val CARD_COLORS = intArrayOf(
        0xFF7C4DFF.toInt(),
        0xFF2196F3.toInt(),
        0xFF43A047.toInt(),
        0xFFEC407A.toInt(),
        0xFFFF7043.toInt(),
        0xFF00ACC1.toInt(),
    )

    /** Color names, in the same order as [CARD_COLORS]. */
    val CARD_COLOR_NAME_RES = intArrayOf(
        com.android.launcher3.R.string.solina_feed_color_purple,
        com.android.launcher3.R.string.solina_feed_color_blue,
        com.android.launcher3.R.string.solina_feed_color_green,
        com.android.launcher3.R.string.solina_feed_color_pink,
        com.android.launcher3.R.string.solina_feed_color_orange,
        com.android.launcher3.R.string.solina_feed_color_teal,
    )

    fun defaultCards(): List<FeedCardConfig> = listOf(
        FeedCardConfig("calendar", FeedCardType.CALENDAR, enabled = true, FeedCardSpan.MEDIUM, 0),
        FeedCardConfig("media", FeedCardType.MEDIA, enabled = true, FeedCardSpan.SMALL, 0),
        FeedCardConfig("contacts", FeedCardType.CONTACTS, enabled = false, FeedCardSpan.MEDIUM, 0),
        FeedCardConfig("custom", FeedCardType.CUSTOM, enabled = false, FeedCardSpan.SMALL, 0),
        FeedCardConfig("today", FeedCardType.TODAY, enabled = false, FeedCardSpan.SMALL, 1),
        FeedCardConfig("notes", FeedCardType.NOTES, enabled = false, FeedCardSpan.MEDIUM, 4),
        FeedCardConfig("countdown", FeedCardType.COUNTDOWN, enabled = false, FeedCardSpan.SMALL, 3),
        FeedCardConfig("device", FeedCardType.DEVICE, enabled = false, FeedCardSpan.SMALL, 2),
    )

    fun load(context: Context): List<FeedCardConfig> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CARDS, null) ?: return defaultCards()
        return try {
            val array = JSONArray(raw)
            val parsed = (0 until array.length()).mapNotNull { i ->
                parseCard(array.optJSONObject(i))
            }
            if (parsed.isEmpty()) defaultCards() else mergeDefaults(parsed)
        } catch (_: Exception) {
            defaultCards()
        }
    }

    /** Keeps cards added in newer versions while preserving the user's order. */
    private fun mergeDefaults(parsed: List<FeedCardConfig>): List<FeedCardConfig> {
        val known = parsed.map { it.id }.toSet()
        val missing = defaultCards().filter { it.id !in known }
        return parsed + missing
    }

    private fun parseCard(json: JSONObject?): FeedCardConfig? {
        if (json == null) return null
        return try {
            val type = FeedCardType.valueOf(json.optString("type", ""))
            FeedCardConfig(
                id = json.optString("id", type.name.lowercase()),
                type = type,
                enabled = json.optBoolean("enabled", false),
                span = FeedCardSpan.fromName(json.optString("span", "MEDIUM")),
                colorIndex = json.optInt("color", 0).coerceIn(0, CARD_COLORS.size - 1),
                targetPackage = json.optString("targetPackage", null),
                targetClass = json.optString("targetClass", null),
                targetLabel = json.optString("targetLabel", null),
            )
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun save(context: Context, cards: List<FeedCardConfig>) {
        val array = JSONArray()
        cards.forEach { card ->
            val json = JSONObject()
            json.put("id", card.id)
            json.put("type", card.type.name)
            json.put("enabled", card.enabled)
            json.put("span", card.span.name)
            json.put("color", card.colorIndex)
            card.targetPackage?.let { json.put("targetPackage", it) }
            card.targetClass?.let { json.put("targetClass", it) }
            card.targetLabel?.let { json.put("targetLabel", it) }
            array.put(json)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CARDS, array.toString()).apply()
    }

    fun setEnabled(context: Context, type: FeedCardType, enabled: Boolean) {
        val updated = load(context).map {
            if (it.type == type) it.copy(enabled = enabled) else it
        }
        save(context, updated)
    }

    fun updateCard(context: Context, cardId: String, update: (FeedCardConfig) -> FeedCardConfig) {
        val updated = load(context).map { if (it.id == cardId) update(it) else it }
        save(context, updated)
    }

    fun moveCard(context: Context, cardId: String, delta: Int) {
        val cards = load(context).toMutableList()
        val index = cards.indexOfFirst { it.id == cardId }
        if (index < 0 || delta == 0) return
        // Hidden cards are skipped, so one tap always moves past the next visible card.
        var target = index + delta
        while (target in cards.indices && !cards[target].enabled) target += delta
        if (target !in cards.indices) return
        val card = cards.removeAt(index)
        cards.add(target, card)
        save(context, cards)
    }
}
