package tachiyomi.domain.history.model

import kotlin.time.Instant

/**
 * When a chapter was last read, and for how long in all.
 *
 * @property duration In milliseconds.
 */
data class ReadingTime(
    val mangaId: Long,
    val readAt: Instant,
    val duration: Long,
)
