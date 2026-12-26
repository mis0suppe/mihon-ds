package mihon.dualscreen.companion

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinDuration

/** How many of the [times] are on [day]. */
fun countReadOn(day: LocalDate, zone: ZoneId, times: List<Instant?>): Int =
    times.count { it?.toJavaInstant()?.atZone(zone)?.toLocalDate() == day }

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
