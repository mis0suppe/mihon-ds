package mihon.dualscreen.companion

import eu.kanade.presentation.browse.SourceUiModel
import eu.kanade.tachiyomi.ui.browse.source.SourcesViewModel
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Pins
import tachiyomi.domain.source.model.Source

class BrowseSourcesTest {

    private fun source(id: Long, pinned: Boolean = false, lastUsed: Boolean = false) = Source(
        id = id,
        lang = "en",
        name = "Source $id",
        supportsLatest = true,
        isStub = false,
        pin = if (pinned && !lastUsed) Pins.pinned else Pins.unpinned,
        isUsedLast = lastUsed,
    )

    private fun title(id: Long, source: Long, vararg genres: String) =
        Manga.create().copy(id = id, source = source, genre = genres.toList())

    private fun list(vararg groups: Pair<String, List<Source>>): List<SourceUiModel> =
        groups.flatMap { (key, sources) -> listOf(SourceUiModel.Header(key)) + sources.map { SourceUiModel.Item(it) } }

    @Test
    fun `the cards are the pinned sources with up to three of their titles`() {
        val sources = listOf(source(1), source(2, pinned = true), source(2, pinned = true, lastUsed = true))
        val titles = listOf(title(10, 2), title(11, 1), title(12, 2), title(13, 2), title(14, 2))
        val cards = BrowseSources.cards(sources, titles)
        cards.map { it.source.id } shouldBe listOf(2L)
        (Pin.Actual in cards.single().source.pin) shouldBe true
        cards.single().titles.map { it.id } shouldBe listOf(10L, 12L, 13L)
    }

    @Test
    fun `without a pinned source all of them are cards, each once`() {
        val sources = listOf(source(1), source(1, lastUsed = true), source(2))
        BrowseSources.cards(sources, emptyList()).map { it.source.id } shouldBe listOf(1L, 2L)
        BrowseSources.cards(emptyList(), emptyList()) shouldBe emptyList()
    }

    @Test
    fun `what the cards show leaves the list above`() {
        val rest = "en" to listOf(source(1))
        val items = list(
            SourcesViewModel.LAST_USED_KEY to listOf(source(1, lastUsed = true)),
            SourcesViewModel.PINNED_KEY to listOf(source(2, pinned = true)),
            rest,
        )
        BrowseSources.above(items) shouldBe list(rest)
        BrowseSources.above(list(rest)) shouldBe list(rest)
        BrowseSources.above(emptyList()) shouldBe emptyList()
    }

    @Test
    fun `the list above keeps the pinned sources when there are no others`() {
        val pinned = SourcesViewModel.PINNED_KEY to listOf(source(2, pinned = true))
        val items = list(SourcesViewModel.LAST_USED_KEY to listOf(source(2, lastUsed = true)), pinned)
        BrowseSources.above(items) shouldBe list(pinned)
    }

    @Test
    fun `the genres of most titles come first, each with a cover of its own`() {
        val titles = listOf(
            title(1, 1, "Drama", "Comedy"),
            title(2, 1, "drama ", "Fantasy"),
            title(3, 1, "Drama", "", "Comedy"),
        )
        val genres = BrowseSources.genres(titles)
        genres.map { it.name to it.count } shouldBe listOf("Drama" to 3, "Comedy" to 2, "Fantasy" to 1)
        genres.map { it.cover.id }.distinct().size shouldBe 3
        genres.last().cover.id shouldBe 2L
    }

    @Test
    fun `there are at most six genres, and one title counts once`() {
        val many = (1..9).map { "Genre $it" }.toTypedArray()
        BrowseSources.genres(listOf(title(1, 1, *many))).size shouldBe 6
        BrowseSources.genres(listOf(title(1, 1, "Drama", "drama"))).single().count shouldBe 1
        BrowseSources.genres(listOf(Manga.create())) shouldBe emptyList()
    }

    @Test
    fun `a source that is gone and left no name shows its number, as in the list of Mihon`() {
        BrowseSources.nameOf(source(7)) shouldBe "Source 7"
        BrowseSources.nameOf(source(7).copy(name = "", isStub = true)) shouldBe "7"
    }
}
