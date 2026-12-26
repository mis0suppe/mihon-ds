package mihon.dualscreen.companion

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.time.Duration
import kotlin.time.toKotlinDuration

/** Today, and every new day from its first moment on. */
fun days(now: () -> ZonedDateTime = ZonedDateTime::now): Flow<LocalDate> = flow {
    while (true) {
        val time = now()
        emit(time.toLocalDate())
        delay(timeUntilNextDay(time))
    }
}.distinctUntilChanged()

/** Not always 24 hours after midnight, because of daylight saving time. */
fun timeUntilNextDay(now: ZonedDateTime): Duration =
    java.time.Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(now.zone)).toKotlinDuration()
