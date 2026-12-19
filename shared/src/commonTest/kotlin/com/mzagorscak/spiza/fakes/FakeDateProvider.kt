package com.mzagorscak.spiza.fakes

import com.mzagorscak.spiza.domain.time.DateProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.datetime.LocalDate

/** A fixed [today] (a Tuesday by default); tests move it to simulate time passing, and [startNewDay] to simulate midnight. */
class FakeDateProvider(
    var today: LocalDate = LocalDate(year = 2026, month = 12, day = 22),
) : DateProvider {
    private val dayChanges = MutableSharedFlow<LocalDate>()

    /** Like midnight passing: [today] becomes [date] and every collector of [dayChanges] is told. */
    suspend fun startNewDay(date: LocalDate) {
        today = date
        dayChanges.emit(date)
    }

    override fun today(): LocalDate = today

    override fun dayChanges(): Flow<LocalDate> = dayChanges
}
