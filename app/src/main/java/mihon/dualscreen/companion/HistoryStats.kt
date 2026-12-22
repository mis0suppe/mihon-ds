package mihon.dualscreen.companion

import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.updates.model.UpdatesWithRelations
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/**
 * The newest unread chapter of each title in the history.
 *
 * @param updates Newest first.
 */
fun newChaptersOfReadTitles(
    updates: List<UpdatesWithRelations>,
    history: List<HistoryWithRelations>,
): List<UpdatesWithRelations> {
    val readTitles = history.mapTo(mutableSetOf()) { it.mangaId }
    return updates.filter { !it.read && it.mangaId in readTitles }.distinctBy { it.mangaId }
}

/** How many of the [times] are on [day]. */
fun countReadOn(day: LocalDate, zone: ZoneId, times: List<Instant?>): Int =
    times.count { it?.toJavaInstant()?.atZone(zone)?.toLocalDate() == day }
