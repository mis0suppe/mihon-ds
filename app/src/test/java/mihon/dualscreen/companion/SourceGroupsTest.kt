package mihon.dualscreen.companion

import eu.kanade.presentation.browse.SourceUiModel
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.model.Source

class SourceGroupsTest {

    private fun source(id: Long) = Source(
        id = id,
        lang = "en",
        name = "Source $id",
        supportsLatest = true,
        isStub = false,
    )

    private val items = listOf(
        SourceUiModel.Header("last_used"),
        SourceUiModel.Item(source(1)),
        SourceUiModel.Header("pinned"),
        SourceUiModel.Item(source(1)),
        SourceUiModel.Item(source(2)),
        SourceUiModel.Header("en"),
        SourceUiModel.Item(source(3)),
    )

    @Test
    fun `takes the sources up to the next header`() {
        sourcesOfGroup(items, "pinned") shouldContainExactly listOf(source(1), source(2))
    }

    @Test
    fun `takes the last group to the end`() {
        sourcesOfGroup(items, "en") shouldContainExactly listOf(source(3))
    }

    @Test
    fun `is empty without the header`() {
        sourcesOfGroup(items, "de").shouldBeEmpty()
    }
}
