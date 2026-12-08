package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class PeriodsTest {
    private val jkt = ZoneId.of("Asia/Jakarta")
    private val now = ZonedDateTime.of(2026, 12, 9, 14, 30, 0, 0, jkt) // Wednesday
    private fun at(y: Int, m: Int, d: Int) = ZonedDateTime.of(y, m, d, 0, 0, 0, 0, jkt).toInstant()

    @Test fun daily() = assertEquals(at(2026, 12, 9) to at(2026, 12, 10), periodRange(Period.DAILY, now))
    @Test fun weeklyStartsMonday() = assertEquals(at(2026, 12, 7) to at(2026, 12, 14), periodRange(Period.WEEKLY, now))
    @Test fun monthly() = assertEquals(at(2026, 12, 1) to at(2027, 1, 1), periodRange(Period.MONTHLY, now))

    @Test fun allowanceSplitsRemainderOverDaysLeft() =
        assertEquals(100_434L, dailyAllowance(3_000_000, 690_000, LocalDate.of(2026, 12, 9)))

    @Test fun allowanceZeroWhenOverBudget() =
        assertEquals(0L, dailyAllowance(1_000_000, 1_200_000, LocalDate.of(2026, 12, 9)))

    @Test fun allowanceLastDayIsWholeRemainder() =
        assertEquals(50_000L, dailyAllowance(1_000_000, 950_000, LocalDate.of(2026, 12, 31)))
}
