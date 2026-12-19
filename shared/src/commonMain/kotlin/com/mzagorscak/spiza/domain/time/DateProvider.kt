package com.mzagorscak.spiza.domain.time

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

// Keeps a clock that wakes up a moment before midnight from spinning: the next wait is then at least this long.
private val MIN_DAY_CHANGE_DELAY = 1.seconds

/** The current local date; injected so that date logic can be tested with a fixed day. */
interface DateProvider {
    fun today(): LocalDate

    /**
     * Emits the new local date every time a day starts (at its first moment, which is not always 0:00 on a time zone
     * transition), for as long as it is collected. A timer rather than a polling loop in the caller, so tests drive it directly.
     */
    fun dayChanges(): Flow<LocalDate>
}

/** The device clock in the device time zone. The zone is read on every call, so a change of the zone is picked up. */
internal class SystemDateProvider(
    private val clock: Clock = Clock.System,
) : DateProvider {
    override fun today(): LocalDate = clock.todayIn(TimeZoneContext.System.currentTimeZone())

    override fun dayChanges(): Flow<LocalDate> =
        flow {
            while (true) {
                val timeZone = TimeZoneContext.System.currentTimeZone()
                val now = clock.now()
                val tomorrow = now.toLocalDateTime(timeZone).date.plus(1, DateTimeUnit.DAY)
                delay((tomorrow.atStartOfDayIn(timeZone) - now).coerceAtLeast(MIN_DAY_CHANGE_DELAY))
                emit(today())
            }
        }
}
