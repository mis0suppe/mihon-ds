package mihon.dualscreen.companion

import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsScreen
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen

/** The pages of Browse, with the numbers they have in the pager of the main display. */
internal object BrowsePages {

    const val SOURCES = 0
    const val EXTENSIONS = 1
    const val MIGRATION = 2

    /**
     * The page the panel belongs to.
     *
     * @param shownOnMain A screen over the pager decides by itself, because the pager is gone then.
     * @param pager Where the pager is or is going to, null without one.
     */
    fun of(shownOnMain: Screen?, pager: Int?): Int = when (shownOnMain) {
        is ExtensionDetailsScreen -> EXTENSIONS
        is MigrateMangaScreen -> MIGRATION
        else -> pager ?: SOURCES
    }
}
