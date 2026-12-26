package mihon.dualscreen.track

import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import eu.kanade.tachiyomi.network.HttpException
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.domain.track.model.Track
import tachiyomi.i18n.MR

class SyncProgressFromTrackersTest {

    private val preferences = TrackSyncPreferences(InMemoryPreferenceStore())
    private val upserted = mutableListOf<Track>()
    private val markedRead = mutableListOf<Long>()

    @Test
    fun `sync is disabled by default`() = runTest {
        val tracker = tracker<BaseTracker>()

        preferences.syncProgressFromTrackers.get() shouldBe false
        sync(tracker, chapters(1.0)).await(MANGA_ID).shouldBeEmpty()

        coVerify(exactly = 0) { tracker.refresh(any()) }
    }

    @Test
    fun `chapters up to the remote progress are marked as read without writing to the tracker`() = runTest {
        val tracker = tracker<BaseTracker> { coEvery { refresh(any()) } returns remote(2.0) }

        enabledSync(tracker, chapters(1.0, 2.0, 3.0)).await(MANGA_ID).shouldBeEmpty()

        markedRead shouldContainExactly listOf(1L, 2L)
        upserted.map { it.lastChapterRead } shouldContainExactly listOf(2.0)
        coVerify(exactly = 0) { tracker.update(any(), any()) }
    }

    @Test
    fun `sync stops where the chapter numbers start again`() = runTest {
        val tracker = tracker<BaseTracker> { coEvery { refresh(any()) } returns remote(3.0) }

        enabledSync(tracker, chapters(1.0, 2.0, 1.0, 2.0)).await(MANGA_ID)

        markedRead shouldContainExactly listOf(1L, 2L)
    }

    @Test
    fun `nothing is marked as read while the remote entry is not started`() = runTest {
        listOf(MR.strings.plan_to_read, MR.strings.unread, MR.strings.wish_list).forEach { label ->
            val tracker = tracker<BaseTracker> {
                coEvery { refresh(any()) } returns remote(2.0)
                every { getStatus(any()) } returns label
            }
            enabledSync(tracker, chapters(1.0, 2.0)).await(MANGA_ID).shouldBeEmpty()
        }

        markedRead.shouldBeEmpty()
    }

    @Test
    fun `a chapter 0 stays unread while the tracker counts nothing as read`() = runTest {
        val tracker = tracker<BaseTracker> { coEvery { refresh(any()) } returns remote(0.0) }

        enabledSync(tracker, chapters(0.0, 1.0)).await(MANGA_ID).shouldBeEmpty()

        markedRead.shouldBeEmpty()
    }

    @Test
    fun `missing remote entries are skipped`() = runTest {
        listOf(HttpException(404), Exception("Could not find manga")).forEach { error ->
            val tracker = tracker<BaseTracker> { coEvery { refresh(any()) } throws error }
            enabledSync(tracker, chapters(1.0)).await(MANGA_ID).shouldBeEmpty()
        }

        upserted.shouldBeEmpty()
        markedRead.shouldBeEmpty()
    }

    @Test
    fun `a missing MyAnimeList entry is not added to the list`() = runTest {
        val tracker = tracker<MyAnimeList> { coEvery { findRemoteTrack(any()) } returns null }

        enabledSync(tracker, chapters(1.0)).await(MANGA_ID).shouldBeEmpty()

        coVerify(exactly = 0) { tracker.refresh(any()) }
        upserted.shouldBeEmpty()
    }

    @Test
    fun `other failures are reported`() = runTest {
        val error = HttpException(500)
        val tracker = tracker<BaseTracker> { coEvery { refresh(any()) } throws error }

        val failures = enabledSync(tracker, chapters(1.0)).await(MANGA_ID)

        failures.map { it.first } shouldContainExactly listOf(tracker)
        (failures.single().second as HttpException).code shouldBe 500
        markedRead.shouldBeEmpty()
    }

    private inline fun <reified T : BaseTracker> tracker(block: T.() -> Unit = {}): T {
        return mockk<T> {
            every { isLoggedIn } returns true
            every { getStatus(any()) } returns MR.strings.reading
        }.apply(block)
    }

    private fun enabledSync(tracker: BaseTracker, chapters: List<Chapter>): SyncProgressFromTrackers {
        preferences.syncProgressFromTrackers.set(true)
        return sync(tracker, chapters)
    }

    private fun sync(tracker: BaseTracker, chapters: List<Chapter>): SyncProgressFromTrackers {
        return SyncProgressFromTrackers(
            preferences = preferences,
            getTracks = mockk<GetTracks> { coEvery { await(MANGA_ID) } returns listOf(track(0.0)) },
            trackerManager = mockk<TrackerManager> { every { get(TRACKER_ID) } returns tracker },
            upsertTrack = mockk<UpsertTrack> { coEvery { await(any()) } answers { upserted += firstArg<Track>() } },
            getChaptersByMangaId = mockk<GetChaptersByMangaId> {
                coEvery { await(MANGA_ID, any()) } returns chapters
            },
            updateChapter = mockk<UpdateChapter> {
                coEvery { awaitAll(any()) } answers {
                    markedRead += firstArg<List<ChapterUpdate>>().filter { it.read == true }.map { it.id }
                }
            },
        )
    }

    /** In reading order, so the first chapter has the highest source order. */
    private fun chapters(vararg numbers: Double): List<Chapter> {
        return numbers.mapIndexed { index, number ->
            Chapter.create().copy(
                id = index + 1L,
                mangaId = MANGA_ID,
                sourceOrder = (numbers.size - index).toLong(),
                chapterNumber = number,
            )
        }
    }

    private fun remote(lastChapterRead: Double) = track(lastChapterRead).toDbTrack()

    private fun track(lastChapterRead: Double): Track {
        return Track(
            id = 1,
            mangaId = MANGA_ID,
            trackerId = TRACKER_ID,
            remoteId = 10,
            libraryId = null,
            title = "Test",
            lastChapterRead = lastChapterRead,
            totalChapters = 0,
            status = 1,
            score = 0.0,
            remoteUrl = "",
            startDate = null,
            finishDate = null,
            private = false,
        )
    }

    private companion object {
        const val MANGA_ID = 100L
        const val TRACKER_ID = 1L
    }
}
