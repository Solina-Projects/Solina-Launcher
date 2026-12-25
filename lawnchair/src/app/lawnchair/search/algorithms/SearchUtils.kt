package app.lawnchair.search.algorithms

import android.content.Context
import android.content.pm.ShortcutInfo
import app.lawnchair.launcher
import app.lawnchair.search.algorithms.engine.provider.apps.AppMatcher
import app.lawnchair.search.algorithms.engine.provider.apps.MatchType
import app.lawnchair.search.algorithms.engine.provider.apps.SearchTextNormalizer
import app.lawnchair.security.AppUsageStore
import app.lawnchair.ui.preferences.components.HiddenAppsInSearch
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.popup.PopupPopulator
import com.android.launcher3.shortcuts.ShortcutRequest

/**
 * The one app-search ranking used by every search algorithm (settings
 * cleanup). Normal search: PersianSearch score, usage count as tie-break.
 * Fuzzy search: AppMatcher match-type priority, then match score — this was
 * the ranking of the default local-search path (AppSearchProvider), so the
 * ordering users actually see is unchanged; the app-only algorithm's old
 * fuzzy ordering (fuzzywuzzy WeightedRatio over section+title, threshold
 * 65, via the Rust batch port when present) is retired in favor of it.
 */
object SearchUtils {
    fun normalSearch(apps: List<AppInfo>, query: String, maxResultsCount: Int, hiddenApps: Set<String>, hiddenAppsInSearch: String): List<AppInfo> {
        // Do an intersection of the words in the query and each title, and filter out all the
        // apps that don't match all of the words in the query.
        val queryTextLower = SearchTextNormalizer.normalize(query)
        if (queryTextLower.isEmpty() || maxResultsCount <= 0) return emptyList()
        val queries = PersianSearch.expand(queryTextLower)
        return apps.asSequence()
            .map { it to PersianSearch.score(SearchTextNormalizer.normalize(it.title.toString()), queries, it.targetPackage) }
            .filter { it.second >= 0 }
            .sortedWith(compareBy({ it.second }, { -AppUsageStore.count(it.first.targetPackage) }))
            .map { it.first }
            .filterHiddenApps(queryTextLower, hiddenApps, hiddenAppsInSearch)
            .take(maxResultsCount)
            .toList()
    }

    fun fuzzySearch(apps: List<AppInfo>, query: String, maxResultsCount: Int, hiddenApps: Set<String>, hiddenAppsInSearch: String): List<AppInfo> {
        val queryTextLower = SearchTextNormalizer.normalize(query)
        if (queryTextLower.isEmpty() || maxResultsCount <= 0) return emptyList()
        val filteredApps = apps.asSequence()
            .filterHiddenApps(queryTextLower, hiddenApps, hiddenAppsInSearch)
            .toList()

        return filteredApps
            .mapNotNull { app ->
                val matchResult = AppMatcher.match(SearchTextNormalizer.normalize(app.title.toString()), queryTextLower)
                if (matchResult.type == MatchType.NO_MATCH) null else Pair(app, matchResult)
            }
            .sortedWith(
                compareBy(
                    { it.second.type.priority },
                    { -it.second.score },
                ),
            )
            .map { it.first }
            .take(maxResultsCount)
    }

    fun getShortcuts(app: AppInfo, context: Context): List<ShortcutInfo> {
        val shortcuts = ShortcutRequest(context.launcher, app.user)
            .withContainer(app.targetComponent)
            .query(ShortcutRequest.PUBLISHED)
        return PopupPopulator.sortAndFilterShortcuts(shortcuts)
    }
}

fun Sequence<AppInfo>.filterHiddenApps(
    query: String,
    hiddenApps: Set<String>,
    hiddenAppsInSearch: String,
): Sequence<AppInfo> {
    return when (hiddenAppsInSearch) {
        HiddenAppsInSearch.ALWAYS -> {
            this
        }

        HiddenAppsInSearch.IF_NAME_TYPED -> {
            filter {
                it.toComponentKey().toString() !in hiddenApps ||
                    SearchTextNormalizer.normalize(it.title.toString()) == query
            }
        }

        else -> {
            filter { it.toComponentKey().toString() !in hiddenApps }
        }
    }
}

/** Compatibility wrapper retained for existing search normalization callers and tests. */
fun normalizeSearchText(value: String): String = SearchTextNormalizer.normalize(value)
