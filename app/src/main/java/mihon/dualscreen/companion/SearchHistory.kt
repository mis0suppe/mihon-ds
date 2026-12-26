package mihon.dualscreen.companion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.interactor.GetIncognitoState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mihon.dualscreen.DualScreenPreferences
import mihon.dualscreen.display.dualScreenGraph

/** The searches that Browse offers again. Only the companion shows them, so nothing is stored without one. */
@Inject
class SearchHistory(
    preferences: DualScreenPreferences,
    private val getIncognitoState: GetIncognitoState,
) {

    private val stored = preferences.recentSearches

    val searches: Flow<List<String>> = stored.changes().map(RecentSearches::read)

    /** @param sourceId Null for a search in several sources. */
    suspend fun record(query: String?, sourceId: Long? = null) {
        if (query.isNullOrBlank() || CompanionBridge.companion == null) return
        if (getIncognitoState.await(sourceId)) return
        stored.set(RecentSearches.write(RecentSearches.add(RecentSearches.read(stored.get()), query)))
    }

    fun clear() = stored.delete()
}

@Composable
internal fun rememberSearchHistory(): SearchHistory {
    val context = LocalContext.current
    return remember(context) { context.dualScreenGraph.searchHistory }
}
