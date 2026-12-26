package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.ReadingTime
import tachiyomi.domain.history.repository.HistoryRepository
import kotlin.time.Instant

@Inject
class GetHistory(
    private val repository: HistoryRepository,
) {

    suspend fun await(mangaId: Long): List<History> {
        return repository.getHistoryByMangaId(mangaId)
    }

    fun subscribe(query: String): Flow<List<HistoryWithRelations>> {
        return repository.getHistory(query)
    }

    /** Every chapter by the time it was last read, the newest first. */
    fun subscribe(from: Instant, until: Instant): Flow<List<HistoryWithRelations>> {
        return repository.getChaptersReadBetween(from, until)
    }

    /** The oldest first. */
    fun subscribeTimes(): Flow<List<ReadingTime>> {
        return repository.getReadingTimes()
    }
}
