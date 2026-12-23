package mihon.dualscreen

import android.content.Context
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import mihon.app.di.appGraph

/** Whether windows on the second display have to be secure. Upstream only sets this for its own activities. */
internal fun Context.secureScreenChanges(): Flow<Boolean> = combine(
    appGraph.securityPreferences.secureScreen.changes(),
    appGraph.basePreferences.incognitoMode.changes(),
) { mode, incognito ->
    mode == SecurityPreferences.SecureScreenMode.ALWAYS ||
        (mode == SecurityPreferences.SecureScreenMode.INCOGNITO && incognito)
}
