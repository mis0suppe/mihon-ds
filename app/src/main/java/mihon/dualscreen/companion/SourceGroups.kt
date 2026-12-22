package mihon.dualscreen.companion

import eu.kanade.presentation.browse.SourceUiModel
import tachiyomi.domain.source.model.Source

/** The sources below the header [group] in the list of the sources screen. */
fun sourcesOfGroup(items: List<SourceUiModel>, group: String): List<Source> = items
    .dropWhile { it != SourceUiModel.Header(group) }
    .drop(1)
    .takeWhile { it is SourceUiModel.Item }
    .filterIsInstance<SourceUiModel.Item>()
    .map { it.source }
