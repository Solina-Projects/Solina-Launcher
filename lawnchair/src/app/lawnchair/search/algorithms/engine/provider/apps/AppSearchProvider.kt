package app.lawnchair.search.algorithms.engine.provider.apps

import android.content.Context
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.search.algorithms.SearchUtils
import app.lawnchair.search.algorithms.engine.SearchResult
import com.android.launcher3.model.AllAppsList

/**
 * App results for the local search algorithm. Ranking itself lives in
 * [SearchUtils] — the single implementation shared with the app-only search
 * algorithm; this provider only reads the search preferences.
 */
object AppSearchProvider {

    fun search(context: Context, query: String, allApps: AllAppsList): List<SearchResult.App> {
        val prefs = PreferenceManager2.getInstance(context)
        val hiddenApps = prefs.hiddenApps.firstCached()
        val hiddenAppsInSearch = prefs.hiddenAppsInSearch.firstCached()
        val maxAppResults = prefs.maxAppSearchResultCount.firstCached()
        val enableFuzzySearch = prefs.enableFuzzySearch.firstCached()

        if (SearchTextNormalizer.normalize(query).isEmpty() || maxAppResults <= 0) {
            return emptyList()
        }

        val appResults = if (enableFuzzySearch) {
            SearchUtils.fuzzySearch(allApps.data, query, maxAppResults, hiddenApps, hiddenAppsInSearch)
        } else {
            SearchUtils.normalSearch(allApps.data, query, maxAppResults, hiddenApps, hiddenAppsInSearch)
        }

        return appResults.map { SearchResult.App(data = it) }
    }
}
