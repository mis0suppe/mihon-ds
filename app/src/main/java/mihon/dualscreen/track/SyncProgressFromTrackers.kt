package mihon.dualscreen.track

import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.model.toDomainTrack
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.domain.track.model.Track
import tachiyomi.i18n.MR

/**
 * Marks local chapters as read up to the progress of the logged in trackers. Never writes to a tracker.
 */
@Inject
class SyncProgressFromTrackers(
    private val preferences: TrackSyncPreferences,
    private val getTracks: GetTracks,
    private val trackerManager: TrackerManager,
    private val upsertTrack: UpsertTrack,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val updateChapter: UpdateChapter,
) {

    /**
     * Does nothing unless the user enabled the sync. Entries that are missing on the tracker are skipped.
     *
     * @return Failed updates.
     */
    suspend fun await(mangaId: Long): List<Pair<Tracker?, Throwable>> {
        if (!preferences.syncProgressFromTrackers.get()) return emptyList()

        return supervisorScope {
            getTracks.await(mangaId)
                .mapNotNull { track -> trackerManager.get(track.trackerId)?.let { track to it } }
                .filter { (_, tracker) -> tracker.isLoggedIn }
                .map { (track, tracker) ->
                    async(Dispatchers.IO) {
                        try {
                            fetchRemoteTrack(track, tracker)?.let { remoteTrack ->
                                upsertTrack.await(remoteTrack)
                                markChaptersRead(mangaId, remoteTrack, tracker)
                            }
                            null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Throwable) {
                            tracker to e
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
    }

    private suspend fun fetchRemoteTrack(track: Track, tracker: Tracker): Track? {
        val dbTrack = track.toDbTrack()
        return try {
            // MyAnimeList's refresh adds a missing entry to the user's list
            if (tracker is MyAnimeList) tracker.findRemoteTrack(dbTrack) else tracker.refresh(dbTrack)
        } catch (e: Exception) {
            if (!e.isMissingEntry()) throw e
            null
        }?.toDomainTrack()
    }

    private suspend fun markChaptersRead(mangaId: Long, remoteTrack: Track, tracker: Tracker) {
        if (tracker.getStatus(remoteTrack.status) in notStartedStatuses) return
        // Nothing is read yet, not even a chapter 0
        if (remoteTrack.lastChapterRead <= 0) return

        var previousChapterNumber = 0.0
        // Use source order to stop at volume resets or other non-continuous chapter numbering.
        val chapterUpdates = getChaptersByMangaId.await(mangaId)
            .sortedByDescending { it.sourceOrder }
            .filter { it.isRecognizedNumber }
            .takeWhile { chapter ->
                val isContinuous = chapter.chapterNumber >= previousChapterNumber
                previousChapterNumber = chapter.chapterNumber
                isContinuous && chapter.chapterNumber <= remoteTrack.lastChapterRead
            }
            .filter { !it.read }
            .map { ChapterUpdate(it.id) { read = true } }

        if (chapterUpdates.isNotEmpty()) {
            updateChapter.awaitAll(chapterUpdates)
        }
    }

    /** Trackers have no common error for this. An unknown message is only reported as a failure. */
    private fun Exception.isMissingEntry(): Boolean {
        return (this is HttpException && code == 404) || message == "Could not find manga"
    }

    private companion object {
        /** Every tracker labels its "not started" status with one of these. */
        val notStartedStatuses = setOf(MR.strings.plan_to_read, MR.strings.unread, MR.strings.wish_list)
    }
}
